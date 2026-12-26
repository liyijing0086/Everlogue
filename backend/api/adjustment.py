"""P4.5 read-only orchestration over a single trusted local trip."""
import json
from uuid import uuid4

import httpx
from fastapi import APIRouter, Depends
from fastapi.responses import JSONResponse
from pydantic import StringConstraints
from collections.abc import Callable
from typing import Annotated
from os import getenv
from backend.agents import demo
from backend.agents.a45_api import fingerprint
from backend.agents.adapters.planning import failure
from backend.api.agent_tools import review
from backend.api.plan import PlanSource, plan_source
from backend.api.replan import read_context
from backend.models.planning import Contract, ToolRequest, Versions
from backend.repair.inputs import normalize
from backend.repair.gaps import analyze_gaps
from backend.services.llm.chat import Chat, Intent

router = APIRouter()


class Adjustment(Contract):
    text: Annotated[str, StringConstraints(min_length=1, max_length=300)]
    base: Versions


def intent_parser(text, correction=False):
    # Restrict fallback to the explicit request. A controls the single correction.
    literal = text.rstrip("。！! ")
    if literal in ("我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事",
                   "我不想去下一站了，而且只剩半小时，希望还能继续这个故事"):
        return demo.interpret("跳过下一站，换个地方，30分钟继续故事")
    return None, {"source": "clarify"}


def parser():
    if getenv("EVERLOGUE_ADJUST_ONLINE") != "1":
        return intent_parser
    def online(text, correction=False):
        client = Chat()
        client.retries = 0
        return demo.online(text, correction=correction, client=client)
    return online


def safe_parser(parse, budget):
    def guarded(text, correction=False):
        try:
            intent, log = parse(text, correction=correction)
            known, _ = intent_parser(text)
            if known and intent != known:
                intent = None
            if (isinstance(intent, Intent) and intent.remainingMinutes <= budget
                    and intent.skipNext and intent.continueStory and intent.replacePlace):
                return intent, {"source": "rule" if parse is intent_parser else "model"}
        except (ValueError, TypeError, KeyError, TimeoutError, httpx.HTTPError):
            pass
        if correction:
            fallback, log = intent_parser(text)
            if fallback and fallback.remainingMinutes <= budget:
                return fallback, log
        return None, {"invalidOutput": True}
    return guarded


class Changed(Exception):
    pass


def proposal_editor():
    """Optional A-side callback. It only sees authorized tool fields and feedback."""
    return None


@router.post("/a4/v2/adjust")
def adjust(body: Adjustment, source: Annotated[PlanSource, Depends(plan_source)],
           parse: Annotated[Callable, Depends(parser)],
           editor: Annotated[Callable | None, Depends(proposal_editor)]):
    trace = dict(traceId=uuid4().hex, base=body.base.model_dump(exclude={"tripId"}), writes=0)

    def stop(code, status=409):
        return JSONResponse(dict(trace=trace, code=code, requiresConfirmation=False), status_code=status)

    try:
        context = read_context()
        if context is None:
            return stop("DATA_NOT_READY", 503)
        pack_digest = fingerprint(source)
        state = context.state
        snap = state.snapshot
        if body.base != snap.request.base or (source.pack_id, source.version) != (
                body.base.scenePackId, body.base.scenePackVersion):
            return stop("STALE_VERSION")
        ids = [s.stopId for s in snap.route.stops]
        pending = [key for key in ids[ids.index(snap.currentStopId):] if key not in snap.visitedStopIds]
        if not pending:
            return stop("NO_NEXT_STOP")
        target = pending[0]
        approved = []
        calls = []

        def current():
            if read_context() != context or fingerprint(source) != pack_digest:
                raise Changed()
            return body.base

        def invoke(raw):
            request = ToolRequest.model_validate_json(raw)
            args = request.arguments
            if (request.tool != "replan" or args.skipStopIds != [target] or args.refusedTaskInstanceIds
                    or args.remainingMinutes > state.remainingMinutes or args.snapshot != snap):
                return failure("INVALID_REFERENCE", "skipStopIds", "请刷新下一站。").model_dump_json()
            current()
            repair = normalize(state, args)
            gaps = analyze_gaps(repair, context.endingId, root=source.root,
                                consequence_rules=context.consequenceRules)
            trace.update(skipStopIds=args.skipStopIds, remainingMinutes=args.remainingMinutes,
                         gapCount=len(gaps["conflicts"]), calls=calls)
            raw_proposal = dict(tool="replan", base=body.base.model_dump())
            feedback = None
            for attempt in range(2):
                current()
                raw = editor(json.loads(json.dumps(raw_proposal)), feedback) if editor else json.dumps(raw_proposal)
                result = review(raw, request=request, source=source, current=current)
                if not result.feedback or not editor:
                    break
                feedback = result.public()["conflict"]
                if attempt or result.feedback.code not in {"EVIDENCE_REQUIRED", "CAUSAL_GAP",
                                                           "INVALID_REFERENCE", "UNAPPROVED_ROUTE"}:
                    break
                calls.append(result.feedback.code)
            if result.feedback:
                error = result.feedback
                calls.append(error.code)
                code = error.code if error.code in ("TIMEOUT", "STALE_VERSION", "CAUSAL_GAP",
                                                    "BUDGET_EXCEEDED") else "INVALID_REFERENCE"
                return failure(code, error.field, error.reason).model_dump_json()
            calls.append("VALID")
            approved.append(result.candidate)
            return result.candidate.model_dump_json()

        outcome = demo.run(body.text, snap, invoke, safe_parser(parse, state.remainingMinutes),
                           place=state.currentPlaceId, now=state.currentTime.isoformat(),
                           read_base=current, permitted=lambda _, p: bool(approved) and p == approved[-1].candidate,
                           skip_target=target, content_root=source.root)
        current()
        trace["intentAttempts"] = len(outcome.calls)
        trace["intentSource"] = outcome.calls[-1].get("source", "invalid")
        trace["stages"] = [step.split()[0] for step in outcome.trace]
        if not outcome.proposal or not approved:
            code = outcome.error.code if outcome.error else "NO_PREVIEW"
            return stop(code, 504 if code == "TIMEOUT" else 409)
        candidate = approved[-1].candidate
        trace["proposalId"] = candidate.proposalId
        trace.update(changes=[c.kind for c in candidate.repair.changes],
                     deltaMinutes=candidate.repair.deltaMinutes)
        # Keep the complete candidate local for TripService. UI projects only public fields.
        return dict(trace=trace, candidate=candidate.model_dump(mode="json"),
                    requiresConfirmation=True, dialogue=outcome.dialogue, culture=outcome.culture)
    except (TimeoutError, httpx.TimeoutException):
        return stop("TIMEOUT", 504)
    except Changed:
        return stop("STALE_VERSION")
    except (OSError, ValueError, KeyError, TypeError, IndexError):
        return stop("DATA_ERROR", 503)

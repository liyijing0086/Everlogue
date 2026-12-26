"""Read-only T1 bridge. Only the public projection crosses the Android boundary."""
import logging
from dataclasses import dataclass
from typing import Annotated
from uuid import uuid4

from fastapi import APIRouter, Depends
from fastapi.responses import JSONResponse
from pydantic import Field, ValidationError

from backend.a3_api import Start
from backend.agents.adapters.planning import check, initial, tool_request
from backend.api.plan import PlanBody, PlanSource, ServiceProblem, plan, plan_source
from backend.content.causality import satisfied_group
from backend.content.reader import DEFAULT_ROOT, read_array
from backend.models.planning import CandidateResult, Failure, PlanRequest, Proposal, Versions
from backend.planner.checker import RouteChecker

router = APIRouter()
log = logging.getLogger("uvicorn.error")
ERRORS = {
    "INVALID_REFERENCE": (422, "请检查主题、身份、起终点和带时区的出发时间。"),
    "STALE_VERSION": (409, "版本已过期，请刷新旅程状态后重新规划。"),
    "BUDGET_EXCEEDED": (409, "预算不足，请增加时长或调整起终点。"),
    "CAUSAL_GAP": (409, "当前条件无法连成完整故事，请调整身份、地点或时间。"),
    "TIMEOUT": (504, "求解超时，已重试一次，仍不能确定是否有解。请稍后重新规划。"),
    "DATA_NOT_READY": (503, "正式规划数据尚未就绪，缺少核验地点、事件或结局规则。"),
    "DATA_ERROR": (503, "规划资料加载失败，请联系维护者。"),
    "MODEL_INVALID": (500, "规划模型复核失败，未采用路线。"),
    "NETWORK_ERROR": (503, "规划服务连接异常，请稍后再试。"),
    "INVALID_RESPONSE": (502, "规划响应未通过校验，未采用路线。"),
}


class Selection(Start):
    end: str = Field(max_length=60)
    startTime: str = Field(max_length=48)
    preferences: list[str] = Field(default_factory=list, max_length=20)


class Reject(Exception):
    def __init__(self, code, detail=None):
        self.code = code
        self.detail = detail or ERRORS[code][1]
        super().__init__(code)


@dataclass(frozen=True)
class Skeleton:
    request: PlanRequest
    proposal: Proposal
    source: str

    def chapters(self):
        # Each chapter retains every task instance, including same-stop sequences.
        p = self.proposal
        evidence = iter(p.details.evidence)
        return [dict(story=p.details.storyId, stop=stop, timing=timing,
                     actions=[(task, next(evidence)) for task in stop.tasks])
                for stop, timing in zip(p.remainingRoute.stops, p.details.stops, strict=True)]

    def public(self):
        # Do not forward free text, proposal tokens, hidden facts or ending details.
        return dict(source=self.source, **self.proposal.preview.model_dump(
            include={"totalMinutes", "placeIdsInOrder"}))


def convert(selection: Selection, source: PlanSource):
    base = Versions(schemaVersion="p0.4-draft", scenePackId=source.pack_id,
                    scenePackVersion=source.version, tripId=uuid4().hex, planVersion=0, stateVersion=0)
    if "T" not in selection.startTime:
        raise Reject("INVALID_REFERENCE")
    try:
        return initial(base=base, startPoint=selection.start, endPlaceId=selection.end,
                       startTime=selection.startTime, themeId=selection.theme, roleId=selection.role,
                       budgetMinutes=selection.minutes, preferences=selection.preferences)
    except ValidationError as exc:
        raise Reject("INVALID_REFERENCE") from exc


def permitted(checker, proposal):
    d = proposal.details
    report = checker.check_proposal(proposal)
    if not d or not report["valid"]:
        return False
    timings = d.model_dump()
    if any(timings[key] != report[key] for key in ("stops", "endPlaceId", "endWalkMinutes")):
        return False
    nodes = checker.graphs.causality.nodes
    ending = nodes["ending", proposal.endingId]
    if d.storyId != ending["storyId"]:
        return False
    known = {key[1] for key, row in nodes(data=True)
             if key[0] == "fact" and row["storyId"] == d.storyId and row["initial"]}
    for proof in d.evidence:
        row = nodes["event", proof.eventId]
        if (row["storyId"] != d.storyId or proof.produces != row["producesFactIds"]
                or proof.requires != satisfied_group(row["requiresAny"], known)):
            return False
        known.update(proof.produces)
    return d.endingRequires == satisfied_group(ending["requiresAny"], known)


def deny_candidate(_tool, _candidate):
    # A non-success response can only carry a failure.
    return False


def resolve(request, source, mode):
    tool = tool_request(request)
    body = PlanBody.model_validate(tool.arguments.model_dump(mode="json"))
    for attempt in range(2):
        try:
            response = plan(body, source)
        except TimeoutError:
            if not attempt:
                continue
            raise Reject("TIMEOUT")
        except ConnectionError as exc:
            raise Reject("NETWORK_ERROR") from exc
        if isinstance(response, JSONResponse):
            raw = response.body
            if response.status_code in (500, 503):
                try:
                    raise Reject(ServiceProblem.model_validate_json(raw).status)
                except ValidationError as exc:
                    raise Reject("INVALID_RESPONSE") from exc
            try:
                failure = Failure.model_validate_json(raw)
            except ValidationError as exc:
                raise Reject("INVALID_RESPONSE") from exc
            checked = check(tool, raw.decode(), request.base, deny_candidate)
            code = failure.error.code
            expected = (400, 422) if code == "INVALID_REFERENCE" else (ERRORS[code][0],)
            if checked.result != failure or response.status_code not in expected:
                raise Reject("INVALID_RESPONSE")
            if code == "TIMEOUT" and not attempt:
                continue
            if code == "DATA_NOT_READY" or (
                code == "INVALID_REFERENCE" and failure.error.field in ("startPlaceId", "endPlaceId")
            ):
                checker = RouteChecker(request, source.root)
                if (request.startPlaceId not in checker.places or request.endPlaceId not in checker.places):
                    raise Reject("DATA_NOT_READY", "正式规划数据尚未就绪，起点或终点尚未核验。")
            raise Reject(code)
        if not isinstance(response, CandidateResult) or response.candidate.details is None:
            raise Reject("INVALID_RESPONSE")
        checker = RouteChecker(request, source.root)
        result = check(tool, response.model_dump_json(), request.base,
                       lambda t, p: t == tool and permitted(checker, p))
        if not result.preview:
            raise Reject("STALE_VERSION" if result.result.error.code == "STALE_VERSION" else "INVALID_RESPONSE")
        return Skeleton(request, result.result.candidate, mode)


def solve_selection(selection: Selection, source: PlanSource):
    mode = "T1" if source.root.resolve() == DEFAULT_ROOT.resolve() else "SYNTHETIC"
    try:
        request = convert(selection, source)
        if mode == "T1":
            stations = {s["placeId"] for s in read_array(source.root / "stations.json")}
            themes = {row["themeId"]: row["playableCharacterIds"]
                      for row in read_array(source.root / "themes.json")}
            if selection.role not in themes.get(selection.theme, ()):
                raise Reject("INVALID_REFERENCE")
            if not {selection.start, selection.end} <= stations:
                raise Reject("INVALID_REFERENCE")
        result = resolve(request, source, mode)
        log.info("A4 %s %s", mode, result.proposal.details.status)
        return result
    except Reject as exc:
        error = exc
    except (KeyError, ValueError, OSError, TypeError, IndexError):
        error = Reject("DATA_ERROR")
    log.info("A4 %s %s", mode, error.code)
    return JSONResponse(dict(source=mode, code=error.code, detail=error.detail),
                        status_code=ERRORS[error.code][0])


@router.post("/a4/preview")
def preview(selection: Selection, source: Annotated[PlanSource, Depends(plan_source)]):
    result = solve_selection(selection, source)
    return result.public() if isinstance(result, Skeleton) else result

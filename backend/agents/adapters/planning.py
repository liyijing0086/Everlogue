"""A-side projections only. All wire types belong to backend.models.planning."""
import json
from collections.abc import Callable
from dataclasses import dataclass
from typing import Literal

from pydantic import BaseModel, ConfigDict, TypeAdapter, ValidationError

from backend.models.planning import (
    CandidateResult, Conflict, Failure, PlanRequest, Preview, Proposal,
    ReplanRequest, Route, Snapshot, ToolRequest, Versions,
)

Response = CandidateResult | Failure
RESPONSE = TypeAdapter(Response)
CODE_MAP = {"BUDGET": "BUDGET_EXCEEDED", "INVALID": "INVALID_REFERENCE",
            **{c: c for c in ("CAUSAL_GAP", "STALE_VERSION", "TIMEOUT")}}
ADVICE = {
    "BUDGET_EXCEEDED": "时间不足，请缩减行程或调整预算后重新规划。",
    "CAUSAL_GAP": "跳站会缺少必要线索，当前分支无法继续。可保留原站或另选分支。",
    "STALE_VERSION": "旅程已更新，请刷新快照后重新规划。",
    "TIMEOUT": "暂未得到结果，请稍后重试。",
    "INVALID_REFERENCE": "请核对地点、任务和输入后再试。",
}


def failure(code: str, field: str, message: str) -> Failure:
    code = CODE_MAP.get(code, code)
    return Failure(error=Conflict(code=code, field=field, message=message, retryable=code == "TIMEOUT"))


def initial(*, base: Versions, startPoint: str, **fields) -> PlanRequest:
    if base.planVersion or base.stateVersion:
        raise ValueError("first plan must start at 0/0")
    return PlanRequest.model_validate_json(json.dumps({
        **fields, "base": base.model_dump(), "startPlaceId": startPoint}))


def snapshot(request: PlanRequest, route: Route, *, nextStopId: str, facts: list[str],
             choices: list[str], completedTasks: list[str], visitedStopIds: list[str]) -> Snapshot:
    return Snapshot(request=request, route=route, currentStopId=nextStopId,
                    acquiredFactIds=facts, selectedChoiceIds=choices,
                    completedTaskInstanceIds=completedTasks, visitedStopIds=visitedStopIds)


def replan(snap: Snapshot, *, place: str, now: str, minutes: int,
           skip: list[str], refused: list[str]) -> ReplanRequest:
    return ReplanRequest.model_validate_json(json.dumps(dict(
        snapshot=snap.model_dump(mode="json"), currentPlaceId=place, currentTime=now,
        remainingMinutes=minutes, skipStopIds=skip, refusedTaskInstanceIds=refused)))


def tool_request(request: PlanRequest | ReplanRequest) -> ToolRequest:
    tool = "plan" if isinstance(request, PlanRequest) else "replan"
    return ToolRequest.model_validate_json(json.dumps({
        "tool": tool, "arguments": request.model_dump(mode="json")}))


def base_of(request: ToolRequest) -> Versions:
    args = request.arguments
    return args.base if isinstance(args, PlanRequest) else args.snapshot.request.base


class AgentProposal(BaseModel):
    """Only this projection can be rendered. No token, facts, commands or ending."""
    model_config = ConfigDict(extra="forbid", frozen=True)
    preview: Preview
    requiresConfirmation: Literal[True] = True


@dataclass(frozen=True)
class Exchange:
    result: Response
    preview: AgentProposal | None = None


def check(request: ToolRequest, raw: str, local: Versions,
          permitted: Callable[[ToolRequest, Proposal], bool]) -> Exchange:
    """Reference policy comes from a trusted pack, never from a model response."""
    def reject(code, field):
        return Exchange(failure(code, field, ADVICE[code]))

    if local != base_of(request):
        return reject("STALE_VERSION", "base")
    try:
        result = RESPONSE.validate_json(raw)
    except ValidationError:
        return reject("INVALID_REFERENCE", "response")
    if isinstance(result, Failure):
        if result.error.retryable != (result.error.code == "TIMEOUT"):
            return reject("INVALID_REFERENCE", "error.retryable")
        return Exchange(result)
    p = result.candidate
    if p.base != local:
        return reject("STALE_VERSION", "candidate.base")
    if p.operation != request.tool.upper():
        return reject("INVALID_REFERENCE", "candidate.operation")
    args = request.arguments
    stops = p.remainingRoute.stops
    if isinstance(args, ReplanRequest):
        limit = args.remainingMinutes
        snap = args.snapshot
        forbidden = set(args.skipStopIds + snap.visitedStopIds)
        blocked = set(args.refusedTaskInstanceIds + snap.completedTaskInstanceIds)
        old = {s.stopId: s for s in snap.route.stops}
        owners = {t.taskInstanceId: (s.stopId, t) for s in old.values() for t in s.tasks}
        for s in stops:
            if s.stopId in forbidden or (s.stopId in old and s.placeId != old[s.stopId].placeId):
                return reject("INVALID_REFERENCE", "stopId")
            for t in s.tasks:
                key = t.taskInstanceId
                if key in blocked or (key in owners and owners[key] != (s.stopId, t)):
                    return reject("INVALID_REFERENCE", "taskInstanceId")
        if set(p.projectedFactIds).intersection(snap.acquiredFactIds + snap.selectedChoiceIds):
            return reject("INVALID_REFERENCE", "projectedFactIds")
    else:
        limit = args.budgetMinutes
    if p.preview.totalMinutes > limit:
        return reject("BUDGET_EXCEEDED", "preview.totalMinutes")
    if not permitted(request, p):
        return reject("INVALID_REFERENCE", "candidate")
    return Exchange(result, AgentProposal(preview=p.preview.model_copy(deep=True)))


def valid_transition(before: Versions, after: Versions, action: str) -> bool:
    """Check an observed receipt without generating or writing a version."""
    delta = {"preview": (0, 0), "reject": (0, 0), "adopt": (1, 1),
             "arrival": (0, 1), "task": (0, 1), "choice": (0, 1)}[action]
    keys = {"planVersion", "stateVersion"}
    return (before.model_dump(exclude=keys) == after.model_dump(exclude=keys)
            and (after.planVersion - before.planVersion, after.stateVersion - before.stateVersion) == delta)

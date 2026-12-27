"""Read-only T2 previews. Only the trusted reader supplies completion records."""

import os
from datetime import datetime
from pathlib import Path
from typing import Annotated
from uuid import uuid4

from fastapi import APIRouter, Depends
from pydantic import field_validator

from backend.api.plan import PlanBody, PlanSource, ServiceProblem, _failure, _problem, plan_source
from backend.models.planning import (
    CandidateResult, Contract, Failure, Id, Proposal, ReplanRequest, RequiredIds, Snapshot,
)
from backend.planner.solver import Settings
from backend.repair.inputs import CommittedState, normalize
from backend.repair.solver import repair_plan

router = APIRouter()


class SnapshotBody(Snapshot):
    request: PlanBody


class ReplanBody(ReplanRequest):
    snapshot: SnapshotBody

    @field_validator("currentTime", mode="before")
    @classmethod
    def iso_time(cls, value):
        if not isinstance(value, str) or "T" not in value:
            raise ValueError("expected ISO timestamp")
        return datetime.fromisoformat(value)


class RepairContext(Contract):
    state: CommittedState
    endingId: Id
    consequenceRules: dict[Id, list[RequiredIds]]


from contextvars import ContextVar

# Scoped to a single synchronous synthetic request. Never change the process environment.
_demo_context = ContextVar("a6_demo_context", default=None)


def read_context():
    """Local single-trip adapter. No lookup path comes from the HTTP request."""
    if _demo_context.get() is not None:
        return _demo_context.get().model_copy(deep=True)
    path = os.getenv("EVERLOGUE_REPAIR_CONTEXT")
    if not path:
        return None
    return RepairContext.model_validate_json(Path(path).read_bytes())


def _proposal(state, best, change):
    snap = state.snapshot
    before = []
    for stop in snap.route.stops:
        tasks = [t for t in stop.tasks if t.taskInstanceId not in snap.completedTaskInstanceIds]
        if tasks:
            before.append(stop.model_copy(update={"tasks": tasks}))

    replay = best["replay"]
    terminal = best["route"] is None
    route = best["route"] or dict(stops=[dict(stopId="end_" + uuid4().hex,
                                             placeId=replay["endPlaceId"], tasks=[])])
    places = [stop["placeId"] for stop in route["stops"]]
    costs = best["costs"]
    minutes = replay["totalMinutes"]
    summary = "只剩终点接驳" if terminal else f"剩余 {len(places)} 站"
    if change.skipStopIds:
        summary += f"，跳过 {len(change.skipStopIds)} 站"
    if change.refusedTaskInstanceIds:
        summary += f"，不再安排已拒绝的 {len(change.refusedTaskInstanceIds)} 项任务实例"
    if costs["taskEdits"]:
        summary += f"，另调整 {costs['taskEdits']} 项任务"
    summary += f"，预计 {minutes} 分钟"
    delta = best["deltaMinutes"]
    if delta:
        summary += f"，比原余程{'增加' if delta > 0 else '减少'} {abs(delta)} 分钟"
    summary += "。确认后生效。"
    details = {k: best[k] for k in ("status", "originalMinutes", "deltaMinutes", "changes",
                                     "droppedTaskInstanceIds", "preservedConsequences", "costs")}
    details.update(before=before, terminalOnly=terminal, stops=replay["stops"],
                   endPlaceId=replay["endPlaceId"], endWalkMinutes=replay["endWalkMinutes"])
    return CandidateResult(candidate=Proposal(
        proposalId="repair_" + uuid4().hex, base=snap.request.base, operation="REPLAN",
        preview=dict(summary=summary, totalMinutes=minutes, placeIdsInOrder=places),
        remainingRoute=route, reason="保留原结局和必要选择后果，依次减少站次变化、任务改动、顺序变化与用时。",
        projectedFactIds=replay["projectedFactIds"], endingId=best["endingId"], repair=details))


@router.post("/replan", response_model=CandidateResult, responses={
    **{code: {"model": Failure} for code in (400, 409, 422, 504)},
    **{code: {"model": ServiceProblem} for code in (500, 503)},
})
def replan(body: ReplanBody, source: Annotated[PlanSource, Depends(plan_source)]):
    try:
        context = read_context()
    except (OSError, ValueError):
        return _problem(503, "DATA_ERROR", "无法读取已确认的旅程记录。")
    if context is None:
        return _problem(503, "DATA_NOT_READY", "尚未接入可信旅程记录。")
    state = context.state
    base = state.snapshot.request.base
    if base != body.snapshot.request.base or (base.scenePackId, base.scenePackVersion) != (
            source.pack_id, source.version):
        return _failure(409, "STALE_VERSION", "snapshot.request.base", "请刷新旅程及内容版本。")
    # Drop the HTTP-only timestamp parsing subclasses before snapshot comparison.
    request = ReplanRequest.model_validate_json(body.model_dump_json())
    try:
        repair = normalize(state, request)
    except ValueError:
        return _failure(422, "INVALID_REFERENCE", "snapshot", "请核对已确认进度、当前位置、时刻和剩余预算。")
    try:
        report = repair_plan(repair, context.endingId, root=source.root,
                             consequence_rules=context.consequenceRules,
                             settings=Settings(top_k=1, seconds=source.seconds))
    except (OSError, KeyError, ValueError):
        return _problem(503, "DATA_ERROR", "内容或选择后果规则无法核验。")
    status = report["status"]
    if status == "UNKNOWN":
        return _failure(504, "TIMEOUT", "replan", "限时内未找到方案，可稍后重试。")
    if status == "INVALID_REFERENCE":
        return _failure(422, "INVALID_REFERENCE", "placeId", "当前位置或终点尚未核验。")
    if status == "INFEASIBLE":
        advice = {"REVIEW_TIME_OR_OPENING_WINDOWS": "核对时间和开放窗口",
                  "RECONSIDER_SKIPPED_STOPS": "考虑保留原站",
                  "REVIEW_TASK_ALTERNATIVES": "检查可替代任务",
                  "REQUEST_BRANCH_CHANGE": "经确认后再考虑换分支"}
        return _failure(409, "CAUSAL_GAP", "remainingRoute",
                        "当前条件下无合法余程。可" + "、".join(advice[k] for k in report["suggestions"]) + "。")
    if status not in ("OPTIMAL", "FEASIBLE"):
        return _problem(500, "MODEL_INVALID", "修复候选未通过复核。")
    return _proposal(state, report["candidates"][0], request)

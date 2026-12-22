"""Read-only initial plans. Trusted content and search limits are server-side."""

from copy import copy
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Annotated, Literal
from uuid import uuid4

from fastapi import APIRouter, Depends, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import field_validator

from backend.content.reader import DEFAULT_ROOT
from backend.models.planning import (
    CandidateResult, Conflict, Contract, Failure, PlanRequest, Proposal,
)
from backend.planner.checker import RouteChecker
from backend.planner.solver import Settings, solve_loaded

router = APIRouter()


@dataclass(frozen=True)
class PlanSource:
    root: Path = DEFAULT_ROOT
    pack_id: str = "demo_west_lake"
    version: int = 1
    seconds: float = 5.0


def plan_source() -> PlanSource:
    return PlanSource()


class PlanBody(PlanRequest):
    # FastAPI decodes JSON before strict Pydantic validation.
    @field_validator("startTime", mode="before")
    @classmethod
    def iso_time(cls, value):
        if not isinstance(value, str) or "T" not in value:
            raise ValueError("expected ISO timestamp")
        return datetime.fromisoformat(value)


class ServiceProblem(Contract):
    status: Literal["DATA_NOT_READY", "DATA_ERROR", "MODEL_INVALID"]
    message: str


def _problem(http, status, message):
    body = ServiceProblem(status=status, message=message)
    return JSONResponse(body.model_dump(), status_code=http)


def _failure(http, code, field, message):
    body = Failure(error=Conflict(code=code, field=field, message=message, retryable=code == "TIMEOUT"))
    return JSONResponse(body.model_dump(), status_code=http)


async def invalid_request(request: Request, exc: RequestValidationError):
    # Do not echo raw request values or validation internals.
    return _failure(400, "INVALID_REFERENCE", "body", "请检查请求格式、必填字段和带时区的出发时间。")


def _infeasible(checker, result, seconds):
    # The first solve already proved infeasibility. A diagnostic timeout
    # cannot undo that proof. Only report a budget conflict with a witness.
    remaining = seconds - result["elapsedSeconds"]
    if checker.plan.budgetMinutes < 1440 and remaining > 0:
        relaxed = copy(checker)
        relaxed.plan = checker.plan.model_copy(update={"budgetMinutes": 1440})
        probe = solve_loaded(relaxed, Settings(top_k=1, seconds=remaining))
        if probe["status"] in ("OPTIMAL", "FEASIBLE"):
            minutes = probe["candidates"][0]["replay"]["totalMinutes"]
            return _failure(409, "BUDGET_EXCEEDED", "budgetMinutes",
                            f"原预算无解。仅放宽预算后有一条 {minutes} 分钟的可行路线。")
    if not any(checker.graphs.by_event.values()):
        return _failure(409, "CAUSAL_GAP", "roleId", "当前主题和身份下没有可用的事件任务组合。")
    return _failure(409, "CAUSAL_GAP", "arguments",
                    "在当前预算、通行方向、开放时段与剧情条件下，没有能达成结局并抵达终点的路线。")


def _candidate(checker, best):
    route, replay = best["route"], best["replay"]
    stops = route["stops"]
    proposal = Proposal(
        proposalId="plan_" + uuid4().hex, base=checker.plan.base, operation="PLAN",
        preview=dict(summary=f"共 {len(stops)} 站，预计用时 {replay['totalMinutes']} 分钟。",
                     totalMinutes=replay["totalMinutes"], placeIdsInOrder=[s["placeId"] for s in stops]),
        remainingRoute=route, reason="已复核任务前置条件、开放窗口和终点接驳。",
        projectedFactIds=replay["projectedFactIds"], endingId=best["endingId"],
        details={k: best[k] for k in ("status", "storyId", "evidence", "endingRequires",
                                       "score", "points")} |
                {k: replay[k] for k in ("stops", "endPlaceId", "endWalkMinutes")})
    if not checker.check_proposal(proposal)["valid"]:
        raise ValueError("proposal failed replay")
    return CandidateResult(candidate=proposal)


@router.post("/plan", response_model=CandidateResult, responses={
    **{code: {"model": Failure} for code in (400, 409, 422, 504)},
    **{code: {"model": ServiceProblem} for code in (500, 503)},
})
def plan(body: PlanBody, source: Annotated[PlanSource, Depends(plan_source)]):
    base = body.base
    if base.scenePackId != source.pack_id:
        return _failure(422, "INVALID_REFERENCE", "base.scenePackId", "未配置该内容包。")
    if base.scenePackVersion != source.version or base.planVersion or base.stateVersion:
        return _failure(409, "STALE_VERSION", "base", "请核对内容版本，首次规划的计划和状态版本应为 0。")
    try:
        checker = RouteChecker(body, source.root)
    except (ValueError, KeyError, OSError, TypeError):
        return _problem(503, "DATA_ERROR", "内容包加载失败，请检查数据格式和引用。")
    graph = checker.graphs.causality
    if not checker.places or not checker.graphs.by_event or not any(k[0] == "ending" for k in graph):
        return _problem(503, "DATA_NOT_READY", "尚缺核验地点、机器事件或结局规则。")
    for field, valid in (("themeId", graph.graph["validTheme"]), ("roleId", graph.graph["validRole"]),
                         ("startPlaceId", body.startPlaceId in checker.places),
                         ("endPlaceId", body.endPlaceId in checker.places)):
        if not valid:
            return _failure(422, "INVALID_REFERENCE", field, "引用不存在、尚未核验或不适用于该主题。")

    result = solve_loaded(checker, Settings(top_k=1, seconds=source.seconds))
    status = result["status"]
    if status == "INFEASIBLE":
        return _infeasible(checker, result, source.seconds)
    if status == "UNKNOWN":
        return _failure(504, "TIMEOUT", "plan", "限时内尚未得到结果，可稍后重试。")
    if status in ("OPTIMAL", "FEASIBLE"):
        try:
            return _candidate(checker, result["candidates"][0])
        except (ValueError, KeyError, IndexError):
            return _problem(500, "MODEL_INVALID", "候选未通过独立复核。")
    return _problem(500, "MODEL_INVALID", "求解模型校验失败。")

"""B4 read-only tools. The host owns the request, disclosure policy and live versions."""
import json
import re
from collections.abc import Callable
from dataclasses import dataclass

from pydantic import Field, ValidationError

from backend.api.plan import PlanBody, PlanSource, plan
from backend.api.replan import ReplanBody, replan
from backend.models.planning import (
    CandidateResult, Contract, Failure, Id, Ids, Preview, ReplanRequest, Route,
    ToolRequest, Versions,
)
from backend.planner.checker import RouteChecker


class Feedback(Contract):
    code: str
    field: str
    relatedIds: list[str]
    reason: str
    allowedChanges: list[str]
    retryable: bool = False


class Suggestion(Contract):
    tool: str
    base: Versions
    citedFactIds: Ids = Field(default_factory=list)
    route: Route | None = None
    endingId: Id | None = None


class Display(Contract):
    preview: Preview
    requiresConfirmation: bool = True


@dataclass(frozen=True)
class Review:
    # The host retains the candidate. Only feedback or display goes to the agent.
    candidate: CandidateResult | None = None
    feedback: Feedback | None = None

    def public(self) -> dict:
        if self.feedback:
            return {"conflict": self.feedback.model_dump()}
        return Display(preview=self.candidate.candidate.preview).model_dump(mode="json")


def reject(code, field, reason, allowed=(), ids=()):
    return Review(feedback=Feedback(code=code, field=field, reason=reason,
                                    relatedIds=list(ids), allowedChanges=list(allowed),
                                    retryable=code == "TIMEOUT"))


def replay_error(report, route):
    code = report["code"]
    path = "route.stops"
    for i, stop in enumerate(route.stops):
        if stop.stopId == report.get("stopId"):
            path += f"[{i}]"
            for j, task in enumerate(stop.tasks):
                if task.taskInstanceId == report.get("taskInstanceId"):
                    path += f".tasks[{j}]"
            break
    ids = [report[k] for k in ("stopId", "placeId", "eventId", "taskInstanceId", "taskId", "endingId")
           if report.get(k)]
    if code in {"UNKNOWN_ENDING", "INELIGIBLE_ENDING"}:
        return reject("INVALID_REFERENCE", "endingId", "结局不存在或与当前身份和故事不匹配。", ["endingId"], ids)
    if code in {"BUDGET_EXCEEDED", "DAY_EXCEEDED"}:
        return reject(code, path, f"重放共需 {report['totalMinutes']} 分钟，超出限制 {report['overMinutes']} 分钟。",
                      ["route", "requestUserBudgetChange"], ids)
    if code in {"CAUSAL_GAP", "NO_LEGAL_ENDING", "EXCLUSIVE_EVENTS"}:
        counts = [len(group) for group in report.get("missingByGroup", [])]
        reason = f"各前置组仍缺 {counts} 项证据，请先安排合法来源。" if counts else "事件与已选分支互斥。"
        return reject("CAUSAL_GAP", "endingId" if code == "NO_LEGAL_ENDING" else path + ".eventId",
                      reason, ["route"], ids)
    if code in {"NO_WINDOW", "NO_WALK", "NO_END_WALK"}:
        return reject(code, path, "开放窗口不足或步行方向不可用。", ["route"], ids)
    return reject("INVALID_REFERENCE", path, "地点、任务绑定或故事引用无效。", ["route"], ids)


def unique_fields(pairs):
    row = dict(pairs)
    if len(row) != len(pairs):
        raise ValueError("duplicate key")
    return row


def same_repair(route, approved, snapshot):
    """Only fresh IDs vary across T2 solves. Keep historical identities exact."""
    stops = {s.stopId for s in snapshot.route.stops}
    tasks = {t.taskInstanceId for s in snapshot.route.stops for t in s.tasks}

    def matches(left, right, existing, prefix):
        return left == right or (left not in existing and right not in existing and
                                 all(re.fullmatch(prefix + "[a-f0-9]{32}", k) for k in (left, right)))

    if len(route.stops) != len(approved.stops):
        return False
    for left, right in zip(route.stops, approved.stops):
        if (left.placeId != right.placeId or len(left.tasks) != len(right.tasks)
                or not matches(left.stopId, right.stopId, stops, "stop_")):
            return False
        for task, bound in zip(left.tasks, right.tasks):
            if ((task.eventId, task.taskId) != (bound.eventId, bound.taskId)
                    or not matches(task.taskInstanceId, bound.taskInstanceId, tasks, "item_")):
                return False
    return True


def review(raw: str, *, request: ToolRequest, source: PlanSource,
           current: Callable[[], Versions], visible: frozenset[str] = frozenset()) -> Review:
    """Use a freshly authorized request per invocation. Never populate it from model history."""
    try:
        request = ToolRequest.model_validate_json(request.model_dump_json())
    except ValueError:
        return reject("INVALID_REFERENCE", "arguments", "请重新绑定可信请求。", ["refresh"])
    args = request.arguments
    repair = isinstance(args, ReplanRequest)
    base = args.snapshot.request.base if repair else args.base
    try:
        data = json.loads(raw, object_pairs_hook=unique_fields)
    except (ValueError, TypeError, RecursionError):
        return reject("INVALID_REFERENCE", "$", "请提交完整 JSON 对象。", ["format"])
    if not isinstance(data, dict):
        return reject("INVALID_REFERENCE", "$", "工具输入必须为对象。", ["format"])
    if data.get("tool") != request.tool:
        return reject("FORBIDDEN_OPERATION", "tool", "只允许本次授权的预览操作。", [request.tool])
    extra = data.keys() - Suggestion.model_fields.keys()
    if extra:
        return reject("FORBIDDEN_OPERATION", sorted(extra)[0], "禁止写入进度、版本或预计事实。", ["removeField"])
    try:
        proposal = Suggestion.model_validate(data)
    except ValidationError as exc:
        issue = exc.errors(include_input=False)[0]
        field = ".".join(map(str, issue["loc"]))
        return reject("FORBIDDEN_OPERATION" if issue["type"] == "extra_forbidden" else "INVALID_REFERENCE",
                      field, "字段未授权、缺失或引用重复。", ["correctField"])

    def stale():
        return reject("STALE_VERSION", "base", "旅程或内容已变化，请重新读取。", ["refresh"])

    if (proposal.base != base or current() != base or
            (base.scenePackId, base.scenePackVersion) != (source.pack_id, source.version)):
        return stale()
    if bool(proposal.route) != (proposal.endingId is not None):
        return reject("INVALID_REFERENCE", "route", "路线与结局须一起提交。", ["route", "endingId"])
    acquired = set(args.snapshot.acquiredFactIds) if repair else set()
    for i, fact in enumerate(proposal.citedFactIds):
        if fact not in visible or fact not in acquired:
            return reject("EVIDENCE_REQUIRED", f"citedFactIds[{i}]", "该引用缺少已确认且获准披露的证据。",
                          ["removeCitation", "refresh"])
    try:
        if repair:
            result = replan(ReplanBody.model_validate_json(args.model_dump_json()), source)
        else:
            result = plan(PlanBody.model_validate_json(args.model_dump_json()), source)
        if current() != base:
            return stale()
        if not isinstance(result, CandidateResult):
            if result.status_code >= 500 and result.status_code != 504:
                return reject("DATA_NOT_READY", request.tool, "当前内容或服务无法完成核验。")
            error = Failure.model_validate_json(result.body).error
            options = {"TIMEOUT": ["retry"], "STALE_VERSION": ["refresh"],
                       "CAUSAL_GAP": ["reviewConstraints"], "BUDGET_EXCEEDED": ["requestUserBudgetChange"]}
            return reject(error.code, error.field, error.message, options.get(error.code, ["reviewInput"]))
        result = CandidateResult.model_validate_json(result.model_dump_json())
        candidate = result.candidate
        if candidate.base != base:
            return stale()
        if candidate.operation != request.tool.upper():
            return reject("FORBIDDEN_OPERATION", "operation", "候选操作与请求不符。")
        checker = RouteChecker(args, source.root)
        approved = True
        if proposal.route is not None:
            approved = (same_repair(proposal.route, candidate.remainingRoute, args.snapshot)
                        if repair else proposal.route == candidate.remainingRoute)
        if proposal.endingId is not None and proposal.endingId != candidate.endingId:
            return reject("INVALID_REFERENCE", "endingId", "请使用当前获准的结局。", ["useSolverRoute"])
        if not approved:
            # Replay alternative suggestions for diagnostics only. T2 also needs trusted
            # substitutions and preserved choice effects from the solver.
            report = checker.check(proposal.route, proposal.endingId)
            if not report["valid"]:
                return replay_error(report, proposal.route)
            return reject("UNAPPROVED_ROUTE", "route", "该路线超出当前求解器核准的方案。", ["useSolverRoute"])
        report = checker.check_proposal(candidate)
        if not report["valid"]:
            return replay_error(report, candidate.remainingRoute)
        if current() != base:
            return stale()
        return Review(candidate=result)
    except (ValueError, OSError, KeyError, TypeError, IndexError, RecursionError):
        return reject("DATA_ERROR", request.tool, "无法复核内容或工具结果，请核对可信输入。")

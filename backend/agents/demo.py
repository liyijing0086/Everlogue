"""A0 internal drafts. No persistence or commit capability."""
import json
import re
from pathlib import Path
from typing import Literal, Protocol

from langgraph.graph import END, START, StateGraph
from pydantic import BaseModel, ConfigDict, PositiveInt, ValidationError, model_validator

from backend.services.llm.chat import Intent as UserIntent, QUESTION


class Draft(BaseModel):
    model_config = ConfigDict(extra="forbid", frozen=True, str_strip_whitespace=True,
                              str_min_length=1)


class Version(Draft):
    tripId: str
    planVersion: PositiveInt
    stateVersion: PositiveInt


class TripSnapshot(Version):
    themeId: str
    roleId: str
    originalMinutes: PositiveInt
    placeId: str
    nextStopId: str
    nextPlaceId: str
    facts: tuple[str, ...]
    choices: tuple[str, ...]
    completedTasks: tuple[str, ...]


class PlanningRequest(Draft):
    snapshot: TripSnapshot
    intent: UserIntent
    excludedStopId: str


class ConstraintViolation(Draft):
    code: Literal["CAUSAL_GAP", "STALE_VERSION", "BUDGET", "TIMEOUT", "INVALID"]
    path: str
    reason: str


class RepairRequest(Draft):
    plan: PlanningRequest
    goal: str
    missingFacts: tuple[str, ...]
    allowTestimony: bool
    feedback: ConstraintViolation | None = None


class Candidate(Draft):
    stopId: str
    placeId: str
    taskId: str
    minutes: PositiveInt
    preservedChoices: tuple[str, ...]
    pendingFact: str
    validationRef: str


class ToolResult(Version):
    candidate: Candidate | None = None
    violation: ConstraintViolation | None = None

    @model_validator(mode="after")
    def exclusive(self):
        if (self.candidate is None) == (self.violation is None):
            raise ValueError("expected one candidate or violation")
        return self


class NPCDialogue(Draft):
    npcId: str
    knownFacts: tuple[str, ...]
    text: str


class AgentProposal(Version):
    operation: Literal["PREVIEW_REPAIR"] = "PREVIEW_REPAIR"
    requiresConfirmation: Literal[True] = True
    removedStopId: str
    reason: str
    change: Candidate


class AgentTrace(Draft):
    node: str
    detail: str


class AgentState(Draft):
    text: str
    snapshot: TripSnapshot
    intent: UserIntent | None = None
    plan: PlanningRequest | None = None
    requests: tuple[RepairRequest, ...] = ()
    responses: tuple[ToolResult, ...] = ()
    trace: tuple[AgentTrace, ...] = ()
    culture: tuple[dict, ...] = ()
    dialogue: NPCDialogue | None = None
    proposal: AgentProposal | None = None
    error: ConstraintViolation | None = None


SAMPLE = TripSnapshot(tripId="demo", planVersion=2, stateVersion=5,
                      themeId="draft_romance", roleId="draft_xu", originalMinutes=120,
                      placeId="draft_duanqiao", nextStopId="s2", nextPlaceId="draft_baidi",
                      facts=("met_bai",), choices=("trust_bai",), completedTasks=("meet",))
MAX_REVISIONS = 1


def version(s):
    return s.model_dump(include=set(Version.model_fields))


class RepairTool(Protocol):
    def repair(self, request: RepairRequest) -> ToolResult: ...


class MockB:
    """Scripted fixture only. Never infer feasibility."""
    def repair(self, request):
        if request.plan.snapshot != SAMPLE:
            return ToolResult(**version(request.plan.snapshot), violation=ConstraintViolation(
                code="INVALID", path="snapshot", reason="无匹配样例"))
        if not request.allowTestimony:
            return ToolResult(**version(SAMPLE), violation=ConstraintViolation(
                code="CAUSAL_GAP", path="s2.doubt", reason="跳过白堤后缺少疑点来源"))
        return ToolResult(**version(SAMPLE), candidate=Candidate(
            stopId="s4", placeId="ex_su", taskId="ask_qing", minutes=48,
            preservedChoices=("trust_bai",), pendingFact="heard_doubt",
            validationRef="mock-only"))


def culture(place_id, places):
    return tuple(n for p in places if p["placeId"] == place_id for n in p["cultureNotes"]
                 if n.get("verificationStatus") == "VERIFIED" and n.get("text")
                 and n.get("kind") in {"HISTORY", "LEGEND", "POETRY", "LOCAL"}
                 and n.get("sourceUrls") and all(url.startswith("https://") for url in n["sourceUrls"]))


def character(snapshot):
    if (snapshot.roleId == "draft_xu" and snapshot.placeId == "draft_duanqiao"
            and "met_bai" in snapshot.facts and "trust_bai" in snapshot.choices):
        return NPCDialogue(npcId="draft_bai", knownFacts=("met_bai",),
                           text="许公子，多谢你肯信我。换条路走也好。")


def interpret(text):
    match = re.search(r"(一|两|[1-9][0-9]*)个?(小时|分钟)", text)
    if not match:
        return None
    value, unit = match.groups()
    return UserIntent(remainingMinutes=int({"一": "1", "两": "2"}.get(value, value))
                      * (60 if unit == "小时" else 1),
                      skipNext=bool(re.search("不想去下一站|跳过下一站", text)),
                      replacePlace="换个地方" in text, continueStory="继续" in text and "故事" in text)


def run(text: str, snapshot: TripSnapshot, tool: RepairTool, parser=interpret):
    graph = StateGraph(AgentState)

    def event(s, node, detail, **changes):
        return dict(trace=s.trace + (AgentTrace(node=node, detail=detail),), **changes)

    def supervise(s):
        intent = parser(s.text)
        if s.snapshot != SAMPLE or not intent or not (intent.skipNext and intent.continueStory and intent.replacePlace):
            return event(s, "Supervisor", "询问需求", error=ConstraintViolation(
                code="INVALID", path="intent", reason="请确认剩余时间、换站与续篇需求"))
        return event(s, "Supervisor", "读取快照，分派换站续篇",
                     intent=intent)

    def itinerary(s):
        return event(s, "Itinerary", f"从 {s.snapshot.placeId} 出发，限 {s.intent.remainingMinutes} 分钟",
                     plan=PlanningRequest(snapshot=s.snapshot, intent=s.intent,
                                          excludedStopId=s.snapshot.nextStopId))

    def director(s):
        feedback = s.responses[-1].violation if s.responses else None
        request = RepairRequest(plan=s.plan, goal="保留信任回应，查明疑点",
                                missingFacts=() if "heard_doubt" in s.snapshot.facts else ("doubt",),
                                allowTestimony=bool(feedback), feedback=feedback)
        try:
            result = ToolResult.model_validate(tool.repair(request))
        except ValidationError:
            result = ToolResult(**version(snapshot), violation=ConstraintViolation(
                code="INVALID", path="repair", reason="工具响应格式错误"))
        except TimeoutError:
            result = ToolResult(**version(snapshot), violation=ConstraintViolation(
                code="TIMEOUT", path="repair", reason="暂未找到方案"))
        return event(s, "StoryDirector", "请求证词替代" if feedback else "请求保留原依赖",
                     requests=s.requests + (request,), responses=s.responses + (result,))

    def review(s):
        result = s.responses[-1]
        error = result.violation
        if version(result) != version(snapshot):
            error = ConstraintViolation(code="STALE_VERSION", path="snapshot", reason="刷新后重算")
        elif (error and error.code == "CAUSAL_GAP" and error.path == "s2.doubt"
              and len(s.requests) <= MAX_REVISIONS):
            return event(s, "Supervisor", "退回导演核对替代条件")
        elif c := result.candidate:
            if c.minutes > s.intent.remainingMinutes:
                error = ConstraintViolation(code="BUDGET", path="minutes", reason="候选超出剩余时间")
            elif (c.stopId == snapshot.nextStopId or c.placeId != "ex_su" or c.taskId != "ask_qing"
                    or c.placeId == snapshot.nextPlaceId or c.preservedChoices != snapshot.choices
                    or c.pendingFact != "heard_doubt" or not s.requests[-1].allowTestimony):
                error = ConstraintViolation(code="INVALID", path="candidate", reason="候选与请求不符")
            else:
                return event(s, "Supervisor", "仅预览", proposal=AgentProposal(
                    **version(snapshot), removedStopId=snapshot.nextStopId, change=c,
                    reason="缩时并跳过白堤，保留信任选择。完成询问后才可获得传闻。"))
        return event(s, "Supervisor", "保持原进度，提示调整", error=error)

    def guide(s):
        path = Path(__file__).resolve().parents[2] / "west-lake-content/places.json"
        notes = culture(snapshot.placeId, json.loads(path.read_text("utf-8-sig")))
        return event(s, "Culture", "仅返回有出处的已核验条目", culture=notes)

    def speak(s):
        return event(s, "Character", "按当前事实回应", dialogue=character(snapshot))

    for node in (supervise, itinerary, director, review, guide, speak):
        graph.add_node(node.__name__, node)
    graph.add_edge(START, "supervise")
    graph.add_conditional_edges("supervise", lambda s: END if s.error else "itinerary")
    graph.add_edge("itinerary", "director")
    graph.add_edge("director", "review")
    graph.add_conditional_edges("review", lambda s: END if s.error else "guide" if s.proposal else "director")
    graph.add_edge("guide", "speak")
    graph.add_edge("speak", END)
    return AgentState.model_validate(graph.compile().invoke(AgentState(text=text, snapshot=snapshot)))


if __name__ == "__main__":
    import sys
    from backend.services.llm.chat import Chat

    def online(text):
        message, log = Chat().call(
            "仅输出 JSON，remainingMinutes 整数，skipNext、continueStory、replacePlace 布尔。" + text,
            response_format={"type": "json_object"})
        print(json.dumps(log), file=sys.stderr)
        try:
            return UserIntent.model_validate_json(message["content"])
        except (ValueError, TypeError, KeyError):
            return None

    print(run(QUESTION, SAMPLE, MockB(), online if "--live" in sys.argv else interpret).model_dump_json(indent=2, exclude_none=True))

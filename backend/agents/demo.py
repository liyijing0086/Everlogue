"""A0.5: synthetic, read-only T3 orchestration. Use --live only for a paid intent call."""
import json
import re
import sys
from typing import Callable

from langgraph.graph import END, START, StateGraph
from pydantic import BaseModel, ValidationError

from backend.agents.adapters.planning import (
    ADVICE, AgentProposal, Response, check, failure, replan, tool_request,
)
from backend.agents.mock_planning import MockB, ROOT, WITNESS, demo_policy, sample_snapshot
from backend.models.planning import Conflict, Snapshot, ToolRequest, Versions
from backend.services.llm.chat import Chat, Intent, QUESTION


class NPCDialogue(BaseModel):
    npcId: str
    knownFacts: tuple[str, ...]
    text: str


class AgentState(BaseModel):
    text: str
    snapshot: Snapshot
    place: str
    now: str
    intent: Intent | None = None
    analysis: list[str] = []
    calls: list[dict] = []
    requests: list[ToolRequest] = []
    responses: list[Response] = []
    trace: list[str] = []
    error: Conflict | None = None
    advice: str | None = None
    proposal: AgentProposal | None = None
    culture: tuple[dict, ...] = ()
    dialogue: NPCDialogue | None = None


def culture(place_id, places):
    return tuple(n for p in places if p["placeId"] == place_id for n in p["cultureNotes"]
                 if n.get("verificationStatus") == "VERIFIED" and n.get("text")
                 and n.get("kind") in {"HISTORY", "LEGEND", "POETRY", "LOCAL"}
                 and n.get("sourceUrls") and all(url.startswith("https://") for url in n["sourceUrls"]))


def character(snap, place):
    if (snap.request.roleId == "draft_xu" and place == "draft_duanqiao"
            and "met_bai" in snap.acquiredFactIds and "trust_bai" in snap.selectedChoiceIds):
        return NPCDialogue(npcId="draft_bai", knownFacts=("met_bai",),
                           text="许公子，多谢你肯信我。换条路走也好。")


def interpret(text, correction=False):
    match = re.search(r"半小时|([1-9][0-9]*)分钟", text)
    intent = None
    if match:
        intent = Intent(remainingMinutes=int(match[1] or 30),
                        skipNext=bool(re.search("不想去下一站|跳过下一站", text)),
                        replacePlace="换个地方" in text,
                        continueStory="继续" in text and "故事" in text)
    return intent, {"source": "rule"}


def online(text, correction=False, *, client=None):
    prompt = "仅输出 JSON，remainingMinutes 正整数，skipNext、continueStory、replacePlace 布尔。replacePlace 表示允许在其他地点延续故事，跳过下一站且要求继续故事时为 true，明确不换地点时为 false。游客原话如下。\n"
    if correction:
        prompt += "上次结构不合规，请按字段类型修正，不要添加字段。"
    message, log = (client or Chat()).call(prompt + text, response_format={"type": "json_object"})
    if not message:
        return None, log
    try:
        return Intent.model_validate_json(message["content"]), log
    except (ValidationError, KeyError, TypeError):
        return None, dict(log, invalidOutput=True)


def run(text: str, snap: Snapshot, tool: Callable[[str], str], parser=interpret, *,
        place="draft_duanqiao", now="2026-12-21T10:30:00+08:00",
        read_base: Callable[[], Versions] | None = None, permitted=None, skip_target=None, content_root=None):
    graph = StateGraph(AgentState)
    if permitted is None:
        permitted = tool.permits if isinstance(tool, MockB) else demo_policy
    current = read_base or (lambda: snap.request.base)

    def supervise(s):
        intent, log = parser(s.text)
        calls = [log]
        if log.get("invalidOutput"):
            intent, log = parser(s.text, correction=True)
            calls.append(log)
        if not intent or not (intent.skipNext and intent.replacePlace and intent.continueStory):
            return dict(calls=calls, error=failure("INVALID", "intent", "请确认换站续篇需求").error,
                        advice="请确认剩余时间和换站需求。", trace=["Supervisor 询问需求"])
        return dict(intent=intent, calls=calls, trace=["Supervisor 分派换站续篇"])

    def itinerary(s):
        try:
            args = replan(s.snapshot, place=s.place, now=s.now, minutes=s.intent.remainingMinutes,
                          skip=[skip_target or s.snapshot.currentStopId], refused=[])
        except ValidationError:
            return dict(error=failure("INVALID_REFERENCE", "arguments", "请核对活动站与时间").error,
                        advice=ADVICE["INVALID_REFERENCE"], trace=[*s.trace, "Itinerary 拒绝无效上下文"])
        return dict(requests=[*s.requests, tool_request(args)],
                    trace=[*s.trace, f"Itinerary 排除 {args.skipStopIds}，剩余 {args.remainingMinutes} 分钟"])

    def director(s):
        request = s.requests[-1]
        skipped = [t.taskId for stop in s.snapshot.route.stops
                   if stop.stopId in request.arguments.skipStopIds for t in stop.tasks]
        notes = [f"需保留选择 {choice}" for choice in s.snapshot.selectedChoiceIds]
        if "observe" in skipped and "doubt" not in s.snapshot.acquiredFactIds:
            notes.append("跳站可能失去亲见疑点的机会，交 B 检查是否存在合法替代")
        trace = [*s.trace, "Story Director 核对选择与观察依赖，向 B 请求替代方案"]
        if current() != request.arguments.snapshot.request.base:
            result = failure("STALE_VERSION", "base", "先刷新快照")
            return dict(error=result.error, advice=ADVICE[result.error.code],
                        trace=[*trace, "Supervisor 阻止过期请求"])
        try:
            raw = tool(request.model_dump_json())
        except TimeoutError:
            raw = failure("TIMEOUT", "tool", "请求超时").model_dump_json()
        exchange = check(request, raw, current(), permitted)
        return dict(analysis=notes, responses=[*s.responses, exchange.result], proposal=exchange.preview,
                    trace=[*trace, "replan 返回并完成程序校验"])

    def review(s):
        result = s.responses[-1]
        if s.proposal:
            if current() == result.candidate.base:
                return dict(trace=[*s.trace, "Supervisor 仅预览，等待游客确认"])
            error = failure("STALE_VERSION", "base", "刷新快照").error
        else:
            error = result.error
        if error.code == "TIMEOUT" and len(s.requests) == 1:
            return dict(trace=[*s.trace, "Supervisor 超时，仅重试一次"])
        advice = ADVICE[error.code]
        if error.code == "CAUSAL_GAP" and error.field == "doubt":
            advice = "这条分支需要亲眼观察疑点，听闻不能替代。请保留白堤或另选分支。"
        detail = f"Supervisor {error.code} at {error.field}"
        if error.code == "CAUSAL_GAP":
            detail += "，导演保留事实缺口，不生成证词"
        return dict(proposal=None, error=error, advice=advice, trace=[*s.trace, detail])

    def guide(s):
        root = content_root or ROOT / "west-lake-content"
        if content_root and (root / "stations.json").exists():
            from backend.services.knowledge.catalogue import Catalogue, load
            catalogue = Catalogue(load(root))
            notes = catalogue.knowledge(s.place) if s.place in catalogue.db["stations"] else []
            return dict(culture=tuple(notes), trace=[*s.trace, "Culture 核验当前包来源"])
        rows = json.loads((root / "places.json").read_text("utf-8-sig"))
        return dict(culture=culture(s.place, rows), trace=[*s.trace, "Culture 过滤未核验资料"])

    def speak(s):
        line = character(s.snapshot, s.place)
        if content_root and line is None:
            line = NPCDialogue(npcId="guide", knownFacts=(),
                               text="可以沿新路线继续故事，等你确认再出发。")
        return dict(dialogue=line,
                    trace=[*s.trace, "Character 仅回应已发生的选择"])

    for node in (supervise, itinerary, director, review, guide, speak):
        graph.add_node(node.__name__, node)
    graph.add_edge(START, "supervise")
    graph.add_conditional_edges("supervise", lambda s: END if s.error else "itinerary")
    graph.add_conditional_edges("itinerary", lambda s: END if s.error else "director")
    graph.add_conditional_edges("director", lambda s: END if s.error else "review")
    graph.add_conditional_edges("review", lambda s: END if s.error else "guide" if s.proposal else "itinerary")
    graph.add_edge("guide", "speak")
    graph.add_edge("speak", END)
    state = AgentState(text=text, snapshot=snap.model_copy(deep=True), place=place, now=now)
    return AgentState.model_validate(graph.compile().invoke(state))


if __name__ == "__main__":
    mock = MockB(WITNESS) if "--witness" in sys.argv else MockB()
    state = run(QUESTION, sample_snapshot(), mock, online if "--live" in sys.argv else interpret)
    print(state.model_dump_json(indent=2, exclude_none=True))

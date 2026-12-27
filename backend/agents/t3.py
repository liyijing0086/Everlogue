"""One short-lived LangGraph per request. Only director and character use Chat."""
import json
from typing import TypedDict

from langgraph.graph import START, END, StateGraph
from pydantic import ValidationError

from backend.agents.narrative import RULES, encode
from backend.agents.t3_context import retrieve, route_agent, History
from backend.agents.t3_check import Arc, Beat, Opening, Speech, check_beat, check_copy, issue, visible, risks
from backend.content.reader import DEFAULT_ROOT
from backend.services.knowledge.catalogue import obj


class StopGeneration(RuntimeError):
    pass


class State(TypedDict, total=False):
    stage: str
    index: int
    attempts: int
    errors: list
    draft: object
    context: object
    plan: dict
    arc: object
    opening: object
    speech: object


INSTRUCTIONS = {
    "arc": "写一条不剧透的意象线thread；按给定顺序逐章填goal、transition与每个guide。伏笔在后章回应，不预设成功。",
    "repair": "只重写指定章节，保留thread。返回单个章节对象。",
    "opening": "写标题、你的处境与动机、具体目标、无剧透引言及约250字第二人称文学开场。用身份特有的行为切入。"
               "正文不写对白。结合所引材料，标明传说版本或艺术演绎，不当作史实。",
    "character": "只写当前角色约80字的一段话，给对方一个具体选择。回应获准分享的选择与任务结果，未知则追问。"
                 "SELF_MEMORY为自述，MEDIATED仅作旁白，不模仿本尊面谈。",
}
BOUNDARY = """仅输出一个合法JSON对象，照template结构，ID、顺序与时间原样保留。
禁止将输入中的feedback、stops等附加到输出。只替换创作字段，严禁新增字段。
所有字段必须保留，输出template对象本身而不是包裹在template字段中，空列表用[]，仅JSON，无Markdown。
不得捏造眼前天气、桥上人流、具体地形、现场物件或游客手里已有信物。虚构场景用“设想”“画中”“传说里”明确限定。
游客本人就是role。全篇用第二人称，不把书生、画师等游客身份写成同行者。没有现场证据时，雪景只能出现在明确的传说或假设中。
禁止写其他站点、未来情节、结局、其他人物姓名、具体地理或时间数字。事实引用数组只能取自known，未发生不写。
用条件或邀请而非代替游客行动。不得写“请完成任务”“恭喜获得线索”。每个短字段少于150字。"""

TASK_RULES = """goal、transition只放在章级，tasks数组每项只按模板填写，不能漏项。
每个任务都要有具体可操作且有故事动机的guide。materialId只能取该任务materials中一个，无则空字符串。
guide只用旁白向“你”提议行动，不编造角色对白或已做的决定。"""


def template(c):
    t = c.binding()
    for task, a in zip(t["tasks"], c.actions, strict=True):
        task.update(materialId=next(iter(a["materials"]), ""), guide="任务引导")
    return dict(**t, goal="目标", transition="衔接动机")


def notes(c):
    return {key: dict(kind=n["kind"], text=n["text"]) for key, n in c.culture.items()}


class Production:
    def __init__(self, chat, guard=lambda: None):
        self.chat = chat
        self.guard = guard
        self.trace = []
        self.capture = False  # Opt-in only for isolated fixtures.

    def run(self, proposal, root=DEFAULT_ROOT, history=History(), index=0, previous=None):
        self.current = index
        # previous is a server-side, already validated arc for later stations.
        def planner(_):
            self.guard()
            plan = proposal if isinstance(proposal, dict) else route_agent(proposal)
            self.trace.append(dict(node="planner", source=plan["source"], budget=plan["budget"],
                                   stops=[x["id"] for x in plan["rows"]],
                                   tasks=[len(x["actions"]) for x in plan["rows"]]))
            return {"plan": plan}

        def culture(state):
            ctx = retrieve(state["plan"], root, history)
            if not 0 <= index < len(ctx.chapters):
                raise StopGeneration("STAGE")
            self.trace.append(dict(node="culture", materials=[list(c.culture) for c in ctx.chapters]))
            if previous is not None:
                if len(previous.chapters) != len(ctx.chapters) or any(
                    check_beat(ctx, c, b) for c, b in zip(ctx.chapters, previous.chapters)
                ):
                    raise StopGeneration("STALE_ARC")
                return dict(context=ctx, arc=previous, stage="opening", index=index)
            return dict(context=ctx, stage="arc", index=index)

        def dispatch(state):
            self.guard()
            if state["attempts"] > 2:
                raise StopGeneration("CONSTRAINT:" + state["errors"][0].conflictType)
            return {"draft": None}

        graph = StateGraph(State)
        for key, fn in [("planner", planner), ("culture", culture), ("dispatch", dispatch),
                        ("director", self.direct), ("character", self.perform), ("review", self.review)]:
            graph.add_node(key, fn)
        graph.add_edge(START, "planner")
        graph.add_edge("planner", "culture")
        graph.add_edge("culture", "dispatch")
        graph.add_conditional_edges("dispatch", lambda s: "character" if s["stage"] == "character" else "director")
        graph.add_edge("director", "review")
        graph.add_edge("character", "review")
        graph.add_conditional_edges("review", lambda s: END if s["stage"] == "done" else "dispatch")
        state = graph.compile().invoke(dict(attempts=0, errors=[]), {"recursion_limit": 75 + 12 * (
            len(proposal["rows"]) if isinstance(proposal, dict) else len(proposal.proposal.remainingRoute.stops))})
        self.guard()
        return state

    def generate(self, state, schema, data):
        stage = state["stage"]
        data["feedback"] = [dict(type=e.conflictType, field=e.violatedConstraint,
                                 fix={"NPC": "npcId 必须逐字符照抄 template.npcId，不填人物姓名、玩家编号或空字符串。",
                                        "NPC_SCOPE": "删去人名，用他、她或对方指代。",
                                      "LOCATION": "去掉地名，只围绕当前章节的行动写。",
                                      "UNSUPPORTED_OBSERVATION": "去掉现场断言，改为设想或询问。"
                                      }.get(e.conflictType, e.repairAdvice),
                                 chapter=e.chapterId, task=e.taskInstanceId)
                            for e in state["errors"]]
        record = dict(node=stage, round=state["attempts"], index=state["index"],
                      source=state["context"].source, chapter=state["context"].chapters[state["index"]].id,
                      feedback=[e.conflictType for e in state["errors"]])
        self.trace.append(record)
        self.guard()
        try:
            rules = TASK_RULES if stage in ("arc", "repair") else ""
            message, stats = self.chat.call(encode(data), system=RULES + BOUNDARY + rules + INSTRUCTIONS[stage] +
                                            "用身份独有的动作和语气回应，少用反问。让意象自然复现，不复述操作。"
                                            "只用获准的材料和共享记忆。传说须有传说口吻，地名不能证明天气或现场。"
                                            "任务写明动作和动机。意愿不代表已送达，听闻不代表亲见。",
                                            response_format={"type": "json_object"},
                                            max_tokens=min(6500, 1200 + 650 * len(data.get("stops", []))),
                                            temperature=0.55)
        except TimeoutError as exc:
            record["status"] = "TIMEOUT"
            raise StopGeneration("TIMEOUT") from exc
        record.update(stats)
        self.guard()
        if not message:
            raise StopGeneration("TIMEOUT" if "timeout" in stats["status"].lower() else "MODEL")
        try:
            raw = json.loads(message["content"], object_pairs_hook=obj)
            draft = schema.model_validate(raw)
        except ValidationError as exc:
            record["invalidFields"] = [dict(path=".".join(map(str, e["loc"])), reason=e["type"])
                                       for e in exc.errors(include_input=False)[:4]]
            # A structurally damaged chapter must not discard its valid neighbours.
            # Empty tasks force an explicit repair; never silently fill generated content.
            if (schema is Arc and isinstance(raw, dict) and isinstance(raw.get("chapters"), list)
                    and len(raw["chapters"]) == len(state["context"].chapters)):
                damaged = []
                for i, row in enumerate(raw["chapters"]):
                    try:
                        Beat.model_validate(row)
                    except ValidationError:
                        damaged.append(i)
                        raw["chapters"][i] = template(state["context"].chapters[i]) | {"tasks": []}
                if damaged:
                    try:
                        return {"draft": Arc.model_validate(raw)}
                    except ValidationError:
                        pass
            return {"draft": None}
        except (KeyError, TypeError, ValueError):
            return {"draft": None}
        # Only store summaries here. The isolated fixture runner exports complete synthetic samples.
        record["proposal"] = dict(type=schema.__name__, size=len(draft.model_dump_json()))
        if isinstance(draft, (Arc, Beat)):
            beats = draft.chapters if isinstance(draft, Arc) else [draft]
            record["proposal"]["bindings"] = [
                dict(chapter=b.chapterId, place=b.placeId, tasks=[
                    (t.taskInstanceId, t.taskId, t.eventId, t.materialId) for t in b.tasks]) for b in beats]
        if self.capture:
            record["sample"] = draft.model_dump()
        return {"draft": draft}

    def direct(self, s):
        ctx, stage = s["context"], s["stage"]
        c = ctx.chapters[s["index"]]
        data = dict(role=ctx.role, theme=ctx.theme, motif=ctx.story, budget=ctx.budget)
        if s["plan"].get("tour"):
            data["授权旁白摘要，不代表确认事实"]=s["plan"].get("priorNotes",[])
        if stage in ("arc", "repair"):
            data["style"] = "章节目标、衔接和引导一律省略人名与地名。只用你和对方指代人物。"
            chapters = ctx.chapters if stage == "arc" else [c]
            data["stops"] = [dict(name=x.name, actions=x.actions, culture=notes(x)) for x in chapters]
            if stage == "arc":
                data["template"] = dict(thread="不含谜底的意象", chapters=[template(x) for x in chapters])
                return self.generate(s, Arc, data)
            if s["plan"].get("tour") and s["attempts"] >= 2:
                # Rebuild only this beat from its original bindings. review() still
                # checks the complete arc, including IDs, materials and disclosure.
                raw = template(c)
                raw.update(goal="从本站材料里辨认一处值得追问的细节",
                           transition="带着尚未解开的疑问，换一个角度再看。")
                for task, action in zip(raw["tasks"], c.actions, strict=True):
                    task["guide"] = action["action"] if not risks(ctx,c,action["action"]) else "请按下方任务说明选择你的回应。"
                self.trace.append(dict(node="repair",fallback="bound_beat",index=s["index"]))
                return {"draft": Beat.model_validate(raw)}
            data.update(thread=s["arc"].thread, template=template(c))
            return self.generate(s, Beat, data)
        data.update(thread=s["arc"].thread, localGoal=s["arc"].chapters[s["index"]].goal,
                    place=c.name, culture=notes(c), known=visible(ctx, c, False),
                    chapterIndex=s["index"], priorDecisions=ctx.history.narrator(),
                    template=dict(title="标题", motive="动机", goal="目标", introduction="无剧透引言",
                                  opening="开场", factIds=[], choiceIds=[], completedIds=[],
                                  materialIds=list(c.culture)[:1]))
        return self.generate(s, Opening, data)

    def perform(self, s):
        ctx = s["context"]
        c = ctx.chapters[s["index"]]
        who = c.voice["characterId"]
        # No future chapters, solver proofs, narrator notes or private task text.
        allowed = visible(ctx, c, True)
        summaries = ctx.history.disclosed.get(who, {}).get("summaries", {})
        public = {k: summaries[k] for ids in allowed.values() for k in ids if k in summaries}
        data = dict(voice={k: v for k, v in c.voice.items() if k in
                           ("displayName", "speechStyle", "behavior", "initialKnowledge", "relation", "motive")},
                    player=ctx.role["displayName"], place=c.name, mode=c.mode, known=allowed,
                    shared=public, invitation=[dict(goal=a["goal"], action=a["action"]) for a in c.actions],
                    template=dict(npcId=who, line="角色回应", factIds=[], choiceIds=[], completedIds=[]))
        data["style"] = ("npcId 字段严格复制 template.npcId。对白只用我、你称呼，省略人物姓名、官衔、年代与地名。"
                         "只围绕本站动作提问，不猜测你已持有物品，不照抄字段或编号。"
                         "若为跨时代的文字或题刻，只以文字寄语发问，不写当面相遇。")
        return self.generate(s, Speech, data)

    def review(self, s):
        ctx, draft, stage, idx = s["context"], s["draft"], s["stage"], s["index"]
        c = ctx.chapters[idx]
        owner = "character" if stage == "character" else "director"
        changes = {}
        errors = []
        if draft is None:
            fields = self.trace[-1].get("invalidFields", [])
            path = ", ".join(x["path"] + " " + x["reason"] for x in fields)
            errors = [issue(c, "INVALID_JSON", path or stage, "valid schema", "invalid", owner=owner)]
        elif stage in ("arc", "repair"):
            arc = draft if stage == "arc" else s["arc"].model_copy(deep=True)
            if stage == "repair":
                arc.chapters[idx] = draft
            if len(arc.chapters) != len(ctx.chapters):
                errors = [issue(c, "CHAPTER_COUNT", "chapters", len(ctx.chapters), len(arc.chapters))]
            else:
                errors = risks(ctx, ctx.chapters[0], arc.thread)
                if not errors:
                    changes["arc"] = arc
                    for n, (ch, beat) in enumerate(zip(ctx.chapters, arc.chapters, strict=True)):
                        errors = check_beat(ctx, ch, beat)
                        if errors:
                            changes.update(index=n, stage="repair")
                            break
        else:
            errors = check_copy(ctx, c, draft)
        self.trace[-1].update(conflicts=[e.model_dump() for e in errors], accepted=not errors)
        if errors and stage == "character" and s["attempts"] >= 2 and s.get("plan", {}).get("tour"):
            # An invalid line never becomes dialogue. Retain the validated opening and
            # validate a question with no claims or disclosures under the same rules.
            line = ("我愿先留一个疑问，等读过这里的材料，再决定如何落笔。"
                    if c.mode == "SELF_MEMORY" else
                    "读到这里，你最想追问哪一句？不妨先留个疑问，等有了依据再下判断。")
            safe = Speech(npcId=c.voice["characterId"], line=line,
                          factIds=[], choiceIds=[], completedIds=[])
            if not check_copy(ctx,c,safe):
                self.trace[-1]["fallback"]="checked_question"
                return dict(stage="done", speech=safe, attempts=0, errors=[])
        if errors:
            same = changes.get("index", idx) == idx
            changes.update(errors=errors, attempts=s["attempts"] + 1 if same else 1)
            return changes
        if stage in ("arc", "repair"):
            changes.update(stage="opening", index=self.current)
        elif stage == "opening":
            changes.update(stage="character", opening=draft)
        else:
            changes.update(stage="done", speech=draft)
        return dict(**changes, attempts=0, errors=[])


def public(state):
    ctx, index = state["context"], state["index"]
    chapter = ctx.chapters[index]
    return dict(source=ctx.source, identity=ctx.role["displayName"],
                **state["opening"].model_dump(include={"title", "motive", "goal", "introduction", "opening"}),
                speaker=chapter.voice["displayName"], line=state["speech"].line,
                attribution="故事演绎 · " + ctx.story["category"] + "，场景以现场为准",
                guides=[a.guide for a in state["arc"].chapters[index].tasks])

"""One short-lived LangGraph per request. Only director and character use Chat."""
import json
from typing import TypedDict

from langgraph.graph import START, END, StateGraph
from pydantic import ValidationError

from backend.agents.narrative import RULES, encode
from . import story_direction as fiction
from backend.agents.t3_context import retrieve, route_agent, History
from backend.agents.t3_check import Arc, Beat, Opening, Speech, check_beat, check_copy, check_story_graph, issue, visible, risks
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
    "arc": "写一条清楚、不剧透的人物处境和关系线thread；按给定顺序逐章填goal、transition与每个guide。前因后果要能连起来，人物有自己的生活和目的，不堆砌比喻、象征或谜语，不预设成功，不为串联各章硬造物件。"
           "thread、goal、transition、guide 不写人名、站名、路名、门名，用“你”“对方”“这里”指代。",
    "repair": "只重写指定章节，保留thread。返回单个章节对象。",
    "opening": "写标题（四到六字，概括本章际遇或关系变化，不用站名、景点名或物件名）、你的处境与动机、具体目标、无剧透引言，以及一段约900到1100字的第二人称开场，写在 opening 字段。"
               "先用约350到500字的引子：写时代、眼前生活和主角自己的一件挂心的事，尽快引出今天要见的人或要做的事；家人经历、朋友往事、人物前史不要在前情里讲完，放到后面的对话和动作中。"
               "其余部分用对白和动作展开。每段以【背景】【旁白】【心理】【动作】【引路人】之一开头；对话可写在【引路人】后；每段是一段连续文字，不要每句换行。"
               "主角要有自己的小选择，不要只当看客；不要围绕单件信物或谜题，不要为了首尾呼应和以小见大牺牲故事，不要每段都制造悬念。"
               "用偏白话的叙述，少比喻、排比、四字成语；前因后果清楚。保持当前身份（data.role）的职业、知识与语气；不要写“你以……的身份”等元叙述。"
               "只围绕本章提供的传说材料和事件，材料里出现什么就写什么，不自行添加别的信物或人物。opening 总长不超过1150字。",
    "character": "只写当前角色约160到220字、4到6句的自然对白。人物有自己今天在忙的事、认识的人和没说出口的顾虑，不要只承担撮合、解谜或推动主线的功能。"
                 "先接住游客刚才说的话，再给对方一个与当前处境相关的回应或小请求；用日常口语，句子短，因果直接，少用反问、比喻和文绉绉的词。"
                 "不直接说“任务”或复述玩法，可有一两处括号动作或停顿。回应获准分享的选择与任务结果，未知则追问。"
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
每个任务的 title/action/options 也要写：title 是这一场里人物会怎么称呼这项互动；action 是游客此刻看到的具体任务说明；options 数量按 stops.actions[].optionCount，选项文字根据当前故事新写。现在不提供旧任务名或旧选项，不要复述金钗、伞、两件信物等旧说法，也不改 taskInstanceId、taskId、eventId、materialId、guide。
每个 task 的 outcomes 与 options 一样长，每项写 {fact,text}：fact 是故事标记（不要冒充 T1/T2 的真实事实 ID，也不要用字、纸、信、伞等物件作标记），text 是选择的直接后果，落在人物关系、去留、信任、误解或代价上。Arc 顶层 ending 写 {title,required,text}，required 是该结局需要的故事标记，必须来自某些选项的 outcomes；结局写人物后来怎样，不写物件归宿。可再写 fallbackEnding 作为主结局未达成时的备选收束，required 同样来自选项 outcomes，门槛低于或不同于主结局，也必须落在人物关系、去留、信任或代价上。即使 taskType 是 CLUE/READ/DIALECT_TEXT，也要把任务写成人物要做的选择或回应，不要写成辨字、认物、借伞或猜谜；全章以人物关系为主，不要围绕一个字、张纸或一件小物展开。
guide约100到150字、2到3句：从这一场人物关系或处境自然生出一个下一步，先讲眼前看得见的事，再讲为什么留意，最后给一个可以答或拒绝的邀请；不要谜语、不要比喻堆叠、不要为了串章硬造信物，不要写成任务清单，不编造角色对白或已做的决定。"""


def template(c):
    t = c.binding()
    for task, a in zip(t["tasks"], c.actions, strict=True):
        task.update(materialId=next(iter(a["materials"]), ""), guide="任务引导",
                    taskType=a.get("taskType", ""), title="任务名", action="任务说明",
                    options=list(a.get("options") or []), outcomes=[])
    return dict(**t, goal="目标", transition="衔接动机")


def blank_task_copy(tasks):
    for task in tasks:
        task.update(title="任务名", action="任务说明", options=[], outcomes=[])
    return tasks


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
                                 fix={"SCENE_FORMAT": "首章至少1000字、前260字连贯叙事，续章至少450字。按speakers逐行标记，至少六句对白，含【我】和另一人。", "NPC": "npcId 必须逐字符照抄 template.npcId，不填人物姓名、玩家编号或空字符串。",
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
            directed = bool(state["plan"].get("direction"))
            instructions = INSTRUCTIONS[stage]
            if directed:
                rules = fiction.STYLE
                instructions = {"arc": fiction.ARC, "repair": INSTRUCTIONS["repair"] + fiction.ARC,
                                "opening": fiction.OPENING, "character": fiction.VOICE}[stage]
                if stage in ("arc", "repair"):
                    rules += "任务只按模板填写，materialId取自该任务materials，无则空字符串。"
            guidance = ("把任务的操作留在guide，不在人物对白和旁白中讲解玩法。" if directed else
                        "任务写明动作和动机。")
            boundary = BOUNDARY
            story = isinstance(state["plan"].get("direction"), dict) and bool(
                state["plan"]["direction"].get("story"))
            if directed and stage == "opening":
                boundary = ("只输出template对应JSON，保留全部字段。materialIds保留template原值，"
                            "事实、选择、完成记录仅取自known。开场可以写到本故事设定中的其他人物、地点和时代生活，"
                            "作为前因后果；不写结局、未来剧透，也不新增无关专名或具体数字。")
                if story:
                    boundary += " 以direction.story为这本书的世界、人物和章目；本期旧任务材料只作游戏接口，不要用它们代替故事。"
            elif story:
                boundary = ("只输出template对应JSON，保留全部字段。materialIds取自该任务materials，"
                            "事实、选择、完成记录仅取自known。可按direction.story中的其他人物、地点和时代生活来写，"
                            "不写结局、未来剧透，也不新增无关专名或具体数字。")
            message, stats = self.chat.call(encode(data), system=RULES + boundary + rules + instructions +
                                            "用身份独有的动作和语气回应，少用反问，不复述操作。"
                                            "只用获准的材料和共享记忆。传说须有传说口吻，地名不能证明天气或现场。"
                                            + guidance + "意愿不代表已送达，听闻不代表亲见。",
                                            response_format={"type": "json_object"},
                                            max_tokens=5600 if directed and stage == "opening" else
                                            min(6500, 1200 + 650 * len(data.get("stops", []))),
                                            temperature=0.85 if directed and stage == "arc" else 0.55)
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
        directed = s["plan"].get("direction")
        story = directed.get("story") if isinstance(directed, dict) else None
        if directed:
            data["direction"] = directed
            if s["plan"].get("continuation"):
                data["原故事，保留人物关系与矛盾"] = s["plan"]["continuation"]
                if stage == "opening":
                    data["原有身世，仅用于保持一致"] = s["plan"].get("backstory","")
        if s["plan"].get("tour") and (not directed or stage == "opening"):
            data["授权旁白摘要，不代表确认事实"]=s["plan"].get("priorNotes",[])
        if stage in ("arc", "repair"):
            data["style"] = "章节目标、衔接和引导一律省略人名与地名。只用你和对方指代人物。"
            chapters = ctx.chapters if stage == "arc" else [c]
            data["stops"] = [dict(name=x.name, actions=x.actions, culture=notes(x)) for x in chapters]
            if directed:
                data["style"] = "用稳定的关系称谓区分人物，不要全写成对方。"
                for row, chapter in zip(data["stops"], chapters):
                    row.update(fiction.scene_notes(chapter))
                for row in data["stops"]:
                    row["culture"] = {}
                    row["actions"] = [
                        {k: a.get(k) for k in ("taskInstanceId", "taskId", "eventId", "taskType")}
                        | {"optionCount": len(a.get("options") or [])}
                        for a in row["actions"]
                    ]
            if story:
                offset = s["plan"].get("storyOffset", 0)
                for i, row in enumerate(data["stops"]):
                    row["culture"] = {"本章故事": story["chapters"][
                        min(offset + i, len(story["chapters"]) - 1)]["summary"]}
            if stage == "arc":
                templates = [template(x) for x in chapters]
                if directed:
                    for row in templates:
                        blank_task_copy(row["tasks"])
                data["template"] = dict(thread="具体人物关系和起因" if directed else "不含谜底的意象",
                                        chapters=templates,
                                        ending=dict(title="结局", required=[], text="结局说明"))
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
            if directed:
                i = s["index"]
                data["priorTurn"] = s["arc"].chapters[i-1].transition if i else ""
                data["last"] = i == len(ctx.chapters)-1
            beat_template = template(c)
            if directed:
                blank_task_copy(beat_template["tasks"])
            data.update(thread=s["arc"].thread, template=beat_template)
            return self.generate(s, Beat, data)
        data.update(thread=s["arc"].thread, localGoal=s["arc"].chapters[s["index"]].goal,
                    place=c.name, culture=notes(c), known=visible(ctx, c, False),
                    chapterIndex=s["index"], priorDecisions=ctx.history.narrator(),
                    template=dict(title="标题", motive="动机", goal="目标", introduction="无剧透引言",
                                  opening="开场", factIds=[], choiceIds=[], completedIds=[],
                                  materialIds=list(c.culture)[:1]))
        if directed:
            data.update(fiction.scene_notes(c), turn=s["arc"].chapters[s["index"]].transition,
                        invitation=s["arc"].chapters[s["index"]].tasks[0].guide)
            data["speakers"] = fiction.speakers(ctx,c)
            data.update(culture={}, known={}, motif=ctx.theme, priorDecisions=[])
            if story:
                story_index = s["plan"].get("storyOffset", 0) + s["index"]
                chapter = story["chapters"][min(story_index, len(story["chapters"]) - 1)]
                data.update(
                    motif=story["title"], culture={}, known={},
                    localGoal=chapter["summary"],
                    firstChapter=story["firstChapter"] if story_index == 0 else chapter["summary"],
                )
                if story_index == 0:
                    data.update(turn="雨中共船，小青私下问起许仙的婚事。",
                                invitation="许仙的婚事，你打算怎样回答小青？")
            return self.generate(s, fiction.ChapterOpening, data)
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
        direction = s["plan"].get("direction")
        story = direction.get("story") if isinstance(direction, dict) else None
        if direction:
            data["scene"] = s["arc"].chapters[s["index"]].goal
            data["stance"] = s["arc"].chapters[s["index"]].transition
            data["style"] = "照抄npcId；先按当前故事说心里话，可说故事里人物的名字，不写未来、结局、地名，也不复述旧任务或旧信物。互动交给后面的引导，不重复发问。"
            # A replanned introduction can contain narrator-only player memory.
            if not s["plan"].get("priorNotes"):
                data["cue"] = s["opening"].opening.splitlines()[-1].split("】", 1)[-1][-180:]
            data.update(known={}, shared={})
            data["voice"].pop("initialKnowledge", None)
            arc_model = s.get("arc")
            if arc_model and 0 <= s["index"] < len(arc_model.chapters):
                chapter_tasks = arc_model.chapters[s["index"]].tasks
                if chapter_tasks:
                    copy = chapter_tasks[0]
                    if copy.title and copy.title != "任务名" and copy.action and copy.action != "任务说明":
                        data["invitation"] = [dict(goal=copy.title, action=copy.action)]
        if story:
            story_index = s["plan"].get("storyOffset", 0) + s["index"]
            chapter = story["chapters"][min(story_index, len(story["chapters"]) - 1)]
            data["voice"].pop("initialKnowledge", None)
            data.update(
                known={}, shared={},
                scene=chapter["summary"],
                stance="把话头留给游客，先请对方说说自己的意思。",
                invitation=[dict(goal=chapter["title"], action=(
                    "小青私下问起许仙可曾婚配、为人如何，她替姐姐留意，又不想显得唐突。"
                    if story_index == 0 else "顺着本章的处境，问一句眼前人的打算。"))],
                style="照抄npcId；可以说到故事里的许仙、白素贞、小青、周伯，不再提旧任务里的金钗、伞。"
                      "先说心里话，互动交给后面的引导，不重复发问。只依据当前故事处境。",
            )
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
            direction = s.get("plan", {}).get("direction")
            story_mode = isinstance(direction, dict) and bool(direction.get("story"))
            directed = isinstance(direction, dict) and bool(direction)
            arc = draft if stage == "arc" else s["arc"].model_copy(deep=True)
            if stage == "repair":
                arc.chapters[idx] = draft
            if len(arc.chapters) != len(ctx.chapters):
                errors = [issue(c, "CHAPTER_COUNT", "chapters", len(ctx.chapters), len(arc.chapters))]
            else:
                arc_ctx = fiction.scene_context(ctx, ctx.chapters[0]) if (story_mode or directed) else ctx
                errors = risks(arc_ctx, ctx.chapters[0], arc.thread)
                if not errors:
                    changes["arc"] = arc
                    for n, (ch, beat) in enumerate(zip(ctx.chapters, arc.chapters, strict=True)):
                        errors = check_beat(arc_ctx, ch, beat)
                        if errors:
                            changes.update(index=n, stage="repair")
                            break
                    if not errors:
                        errors = check_story_graph(arc, ctx.chapters[0], arc_ctx)
        else:
            direction = s.get("plan", {}).get("direction")
            story_mode = isinstance(direction, dict) and bool(direction.get("story"))
            directed = isinstance(direction, dict) and bool(direction)
            novel = stage == "opening" and directed
            if novel:
                draft.opening = fiction.normalize(draft.opening)
            check_ctx = fiction.scene_context(ctx, c) if (
                novel or (directed and stage == "character")) else ctx
            errors = check_copy(check_ctx, c, draft)
            if novel and not fiction.readable(draft.opening, fiction.speakers(ctx,c),
                                              first=not s["plan"].get("continuation"),
                                              relaxed=s["attempts"] >= 2):
                errors.append(issue(c, "SCENE_FORMAT", "opening", "连续铺垫和多轮对话", "格式有误"))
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
        if errors and s["attempts"] >= 2 and s.get("plan", {}).get("tour"):
            if stage in ("arc", "repair"):
                direction = s["plan"].get("direction")
                thread = s["plan"].get("continuation") or (direction["question"] if direction else
                          "眼前的线索要分开看，先听清，再决定下一步。")
                safe_arc = Arc(thread=thread, chapters=[])
                for ch in ctx.chapters:
                    raw = template(ch)
                    raw.update(goal="双方都觉得自己是在为对方着想，却谁也没问过本人的意思。",
                               transition="这件事还有另一种讲法，先前的判断也许下早了。")
                    for task, action in zip(raw["tasks"], ch.actions, strict=True):
                        task["guide"] = action["action"].split("角色切入")[0].strip()
                        if not 1 <= len(task["guide"]) <= 240 or risks(ctx, ch, task["guide"]):
                            task["guide"] = "还有疑问的话，可以先听听这里的说法。"
                    safe_arc.chapters.append(Beat.model_validate(raw))
                if (not risks(ctx, ctx.chapters[0], safe_arc.thread)
                        and not any(check_beat(ctx, ch, beat) for ch, beat in zip(ctx.chapters, safe_arc.chapters))):
                    self.trace[-1]["fallback"]="bound_arc"
                    return dict(stage="opening", index=self.current, arc=safe_arc, attempts=0, errors=[])
            elif stage == "opening":
                safe = Opening(
                    title="眼前旧事",
                    motive="你想先听清这段旧话",
                    goal="弄明白眼前这件事的来龙去脉",
                    introduction="先把材料听清，再决定下一步",
                    opening="【背景】此刻你停在这里，眼前是一段旧事的起点。\n"
                            "【旁白】刚才有人提起两种说法，你需要先听清来处。\n"
                            "【心理】你不急着替人下结论，只想弄明白事情的因果。\n"
                            "【动作】你放慢脚步，听对方把话说完。\n"
                            "【引路人】“你想先听哪一层？我们慢慢说。”",
                    factIds=[], choiceIds=[], completedIds=[], materialIds=list(c.culture)[:1])
                if s["plan"].get("direction") and s.get("arc"):
                    beat = s["arc"].chapters[idx]
                    safe.opening = fiction.short_scene(s["arc"].thread, beat.goal)
                story_mode = isinstance(s["plan"].get("direction"), dict) and bool(
                    s["plan"]["direction"].get("story"))
                if story_mode:
                    idx_story = s["plan"].get("storyOffset", 0) + idx
                    chapters = s["plan"]["direction"]["story"]["chapters"]
                    safe.title = chapters[min(idx_story, len(chapters) - 1)]["title"]
                safe_ctx = fiction.scene_context(ctx, c) if story_mode else ctx
                if not check_copy(safe_ctx, c, safe):
                    self.trace[-1]["fallback"]="bound_opening"
                    return dict(stage="character", opening=safe, attempts=0, errors=[])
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

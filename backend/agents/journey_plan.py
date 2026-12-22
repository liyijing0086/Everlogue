"""Candidate selection and revision previews for the A2 development tour."""
import re

from backend.agents.journey_types import Outline, OutlineCopy, Replan, StopPlan
from backend.agents.narrative import GenerationError

MIN_STOP = 12
RESERVE = 6  # Reading and transition reserve. This is not a walking time.
KINDS = {"对话": {"DIALOGUE"}, "创作": {"WRITE", "CHOICE"}, "拍照": {"PHOTO"},
         "方言": {"DIALECT", "DIALECT_TEXT"}}


def request_kind(text):
    text = text.strip().rstrip("。！？")
    match = re.fullmatch(r"(?:我)?(?:现在)?(?:只)?剩(?:下)?[ ]*(\d{1,4})[ ]*(?:分钟|分)(?:了)?", text)
    if match:
        return "shorten", int(match[1])
    if text in {"我只剩半小时了", "只剩半小时", "我只剩半小时"}:
        return "shorten", 30
    if text in {"我不想去下一站", "不想去下一站", "跳过下一站", "我想跳过下一站"}:
        return "skip", None
    if text in {"我不想拍照", "不想拍照", "我不拍照", "不要拍照"}:
        return "text", None
    if re.fullmatch(r"(?:我想|我还想|我)?继续(?:和.+)?(?:聊天|聊一会儿|聊)", text):
        return "chat", None
    return None


class Planning:
    def option(self, setup, place, *, preferred_story=None, exclude=None, minutes=18):
        options = []
        for event, story in self.candidates(setup, place):
            ctx = self.catalogue.context(place, setup.theme, setup.role, event, story)
            all_tasks = self.catalogue.tasks(place, setup.theme, setup.role, event)
            for task in all_tasks:
                if task["taskId"] == exclude:
                    continue
                kind = task["taskType"]
                wants = KINDS.get(setup.interaction, {"DIALOGUE", "WRITE"})
                score = 7 * (kind in wants) + 3 * (story == preferred_story) + (len(all_tasks) > 1)
                if setup.interaction == "纯文字" and kind in {"PHOTO", "DIALECT", "DIALECT_TEXT"}:
                    score -= 8
                options.append((score, event, story, ctx, task, all_tasks))
        if not options:
            raise ValueError("此景点没有适合当前主题及身份的任务。")
        _, event, story, ctx, task, all_tasks = max(options, key=lambda row: row[0])
        alternate = next((t["taskId"] for t in all_tasks if t["taskId"] != task["taskId"]
                          and t["taskId"] != exclude), None)
        return StopPlan(place=place, event=event, story=story,
                        npc=ctx["npc"]["characterId"] if ctx["npc"] else None, mode=ctx["mode"],
                        goal=ctx["event"]["goal"], task=task["taskId"], alternate=alternate,
                        minutes=minutes)

    def stops_for(self, setup):
        end = setup.end or setup.start
        maximum = min(3, (setup.minutes + RESERVE) // (MIN_STOP + RESERVE))
        if maximum < (1 if end == setup.start else 2):
            raise ValueError("当前预算不足以安排所选起终点。请增加预算或将终点设为起点。")
        start = self.option(setup, setup.start)
        places = [start]
        if maximum == 3 and setup.minutes >= 55 and end != setup.start:
            common = self.catalogue.db["storyLinks"][start.story]["placeIds"]
            middle = next((key for key in common if key not in {start.place, end}
                           and self.candidates(setup, key)), None)
            if middle:
                places.append(self.option(setup, middle, preferred_story=start.story))
        if end != setup.start:
            places.append(self.option(setup, end, preferred_story=places[-1].story))
        minutes = min(25, (setup.minutes - (len(places) - 1) * RESERVE) // len(places))
        return [StopPlan.model_validate(p.model_dump() | {"minutes": minutes}) for p in places]

    def preview(self, setup):
        stops = self.stops_for(setup)
        first = stops[0]
        ctx = self.catalogue.context(first.place, setup.theme, setup.role, first.event, first.story)
        copy = self._request(
            "outline", {"setup": setup.model_dump(), "theme": ctx["theme"], "role": ctx["role"],
                        "stops": [self.stop_display(s) for s in stops],
                        "openingEventId": first.event, "openingStoryId": first.story},
            """构思中文大纲，依据给定站序和任务建立虚构背景和伏笔。数组 directions、turns、foreshadow 各 1～3 项，每项不超过80字。
只输出 JSON，字段与范例一致。
{"premise":{"title":"两处旧字","background":"为友校读旧札","reason":"核对线索","goal":"分清两个说法",
"hook":"旧札留了一处空白","emotion":"从疑虑到理解","directions":["保留异议"],
"eventId":"原样复制 openingEventId","storyId":"原样复制 openingStoryId"},
"turns":["先问来历再听另一份说法"],"foreshadow":["同一枚印留下两种记忆"],"endingDirection":"回到如何理解与信任"}。
只按范例的字段和类型输出，禁止添加字段、空数组或 Markdown。计划不预定正式结局及游客选择，结尾方向只描述情感。""", 1150, schema=OutlineCopy)
        if (copy.premise.eventId, copy.premise.storyId) != (first.event, first.story):
            raise GenerationError("大纲没有使用已校验的开场事件。")
        return Outline(**copy.model_dump(), stops=stops, budget=setup.minutes)

    def stop_display(self, stop):
        return {"place": self.catalogue.db["stations"][stop.place]["displayName"],
                "npc": self.catalogue.person(stop.npc)["displayName"] if stop.npc else stop.mode,
                "goal": stop.goal, "task": self.catalogue.tasks_by_id[stop.task]["displayName"],
                "minutes": stop.minutes, "eventId": stop.event, "storyId": stop.story}

    def start_confirmed(self, setup, outline, on_delta=None):
        if outline.stops != self.stops_for(setup) or outline.budget != setup.minutes:
            raise ValueError("需求已变化，请重新生成并确认大纲。")
        first = outline.stops[0]
        if (outline.premise.eventId, outline.premise.storyId) != (first.event, first.story):
            raise ValueError("开场与大纲不符。")
        context = self.catalogue.context(first.place, setup.theme, setup.role, first.event, first.story)
        journey = self.prologue(setup, outline.premise, context, on_delta,
                                outline={"foreshadow": outline.foreshadow,
                                         "startGoal": first.goal, "endDirection": outline.endingDirection})
        journey.outline = outline
        journey.itinerary = list(outline.stops)
        return journey

    def revision(self, journey, kind, value=None):
        if not journey.outline or journey.recap:
            raise ValueError("当前没有可调整的大纲。")
        if kind not in {"shorten", "skip", "text"}:
            raise ValueError("无法识别该项调整。")
        future = list(journey.itinerary[len(journey.scenes):])
        budget = journey.revisions[-1].remainingBudget if journey.revisions else journey.setup.minutes
        if kind == "shorten":
            if type(value) is not int or not 0 <= value <= 1440:
                raise ValueError("剩余时间须为 0～1440 分钟。")
            budget = value
            maximum = budget // (MIN_STOP + RESERVE)
            if maximum < len(future):
                # When possible retain the planned destination and drop middle stops.
                future = future[-maximum:] if maximum else []
            if future:
                minutes = min(25, (budget - len(future) * RESERVE) // len(future))
                future = [StopPlan.model_validate(p.model_dump() | {"minutes": minutes}) for p in future]
        elif kind == "skip":
            future = future[1:]
        else:
            setup = journey.setup.model_copy(update={"interaction": "纯文字"})
            future = [self.option(setup, p.place, preferred_story=p.story, minutes=p.minutes)
                      if self.catalogue.tasks_by_id[p.task]["taskType"] == "PHOTO" else p for p in future]
        prior_text = journey.revisions[-1].textOnly if journey.revisions else False
        return Replan(reason={"shorten": f"剩余时间调整为 {budget} 分钟", "skip": "跳过原定下一站",
                              "text": "不拍照，使用文字互动"}[kind],
                      visited=[s.place for s in journey.scenes], baseRevision=len(journey.revisions),
                      activeTasks={s.place: s.chosenTask for s in journey.scenes if s.chosenTask},
                      remainingBudget=budget, remaining=future, textOnly=kind == "text" or prior_text)

    def apply_revision(self, journey, revision):
        if (journey.recap or revision.baseRevision != len(journey.revisions)
                or revision.visited != [s.place for s in journey.scenes]
                or revision.activeTasks != {s.place: s.chosenTask for s in journey.scenes if s.chosenTask}):
            raise ValueError("旅程已变化，请重新预览调整。")
        previous = journey.itinerary[len(journey.scenes):]
        indexes = {p.place: i for i, p in enumerate(previous)}
        if any(p.place not in indexes for p in revision.remaining):
            raise ValueError("调整包含未经批准的站点。")
        order = [indexes[p.place] for p in revision.remaining]
        if sorted(set(order)) != order:
            raise ValueError("调整顺序无效。")
        if sum(p.minutes for p in revision.remaining) + max(0, len(order) - 1) * RESERVE > revision.remainingBudget:
            raise ValueError("调整超出剩余时间。")
        for stop in revision.remaining:
            self.check_stop(journey.setup, stop)
        journey.itinerary = journey.itinerary[:len(journey.scenes)] + revision.remaining
        journey.revisions.append(revision)

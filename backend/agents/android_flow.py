"""A-owned Android demo. All station and task bindings come from the A1 catalogue."""
from random import Random

from backend.agents.journey import DONE, JourneyFlow
from backend.agents.journey_types import StopPlan
from backend.agents.narrative import GenerationError, Short, Shape


# These adapters describe how an existing semantic task can be experienced.
PHOTO_STYLES = {
    "task_span": "PHOTO", "task_gate": "EXPLORE", "task_inscription": "EXPLORE",
    "task_wall": "EXPLORE", "task_poem": "CREATE", "task_wish": "CREATE",
}
LABELS = {"PHOTO": "实景摄影", "EXPLORE": "寻物识读", "CREATE": "实景共创",
          "VOICE": "方言录音", "CHOICE": "剧情选择"}


class SharedMoment(Shape):
    place: Short
    task: Short
    content: Short


def task_style(task):
    kind = task["taskType"]
    return PHOTO_STYLES.get(task["taskId"],
                            "PHOTO" if kind == "PHOTO" else
                            "VOICE" if kind in {"DIALECT", "DIALECT_TEXT"} else
                            "CREATE" if kind == "WRITE" else
                            "EXPLORE" if kind in {"CLUE", "READ", "OBSERVE"} else "CHOICE")


class AndroidFlow(JourneyFlow):
    def __init__(self, chat, catalogue=None, *, seed=0):
        self.seed = seed
        super().__init__(chat, catalogue)

    def stops_for(self, setup):
        # A stable per-preview seed allows a user to regenerate, without reselecting on confirm.
        rng = Random(self.seed)
        count = min(3, (setup.minutes + 6) // 18)
        if count < 1:
            raise ValueError("请选择至少 12 分钟。")
        if setup.end is not None:
            return super().stops_for(setup)
        options = {}
        for place in self.catalogue.db["stations"]:
            rows = {}
            for event, story in self.candidates(setup, place):
                ctx = self.catalogue.context(place, setup.theme, setup.role, event, story)
                for task in ctx["taskOptions"]:
                    key = task["taskId"]
                    style = task_style(task)
                    dis = ctx["npc"]["characterId"] if ctx["npc"] else None
                    other = next((t["taskId"] for t in ctx["taskOptions"]
                                  if t["taskId"] != key and task_style(t) != style), None)
                    rows[(event, story, key)] = (StopPlan(
                        place=place, event=event, story=story, npc=dis, mode=ctx["mode"],
                        goal=ctx["event"]["goal"], task=key, alternate=other, minutes=12), style)
            if rows:
                options[place] = list(rows.values())
        if setup.start not in options:
            raise ValueError("该身份在此起点没有可用故事。")
        stops, styles = [], []
        while options and len(stops) < count:
            pairs = options[setup.start] if not stops else [pair for rows in options.values() for pair in rows]
            priorities = {"PHOTO": 4, "VOICE": 6, "EXPLORE": 2,
                          "CREATE": 3, "CHOICE": 1}
            if setup.interaction == "纯文字":
                priorities["PHOTO"] = priorities["VOICE"] = -6
            def score(pair):
                stop, style = pair
                return (priorities[style] + 12 * (style not in styles)
                        + 3 * (bool(stops) and stop.story == stops[-1].story)
                        + int(stop.alternate is not None) + rng.random() * 2)
            stop, style = max(pairs, key=score)
            stops.append(stop)
            styles.append(style)
            del options[stop.place]
        minutes = min(30, (setup.minutes - 6 * (len(stops) - 1)) // len(stops))
        return [s.model_copy(update={"minutes": minutes}) for s in stops]

    def plan_task(self, journey):
        scene, stop, task = super().plan_task(journey)
        if task["taskId"] in PHOTO_STYLES:
            task = task | {"taskType": "PHOTO", "originalType": task["taskType"]}
        return scene, stop, task

    def guide(self, journey):
        guide = super().guide(journey)
        _, stop, task = self.plan_task(journey)
        original = self.catalogue.tasks_by_id[task["taskId"]]
        style = task_style(original)
        guide.update(style=style, label=LABELS[style], minutes=min(8, stop.minutes), media=[])
        if style == "VOICE":
            guide["media"] = ["audio"]
        elif task["taskType"] == "PHOTO" and not (journey.revisions and journey.revisions[-1].textOnly):
            guide["media"] = ["photo"]
            guide["output"] = "拍摄或选取获准的照片，检查预览再提交。也可输入你的文字观察。"
            if style == "CREATE":
                guide["output"] = "用照片和身份生成一段题名、诗或书信。收到后可修改并带入故事。"
        if task["taskId"] in PHOTO_STYLES:
            guide["formalComponent"] = None
        return guide

    def _assess(self, journey, task, text, channel):
        original = self.catalogue.tasks_by_id[task["taskId"]]
        style = task_style(original)
        if channel == "photo" and style == "CREATE":
            task = task | {"action": "基于图中可见细节和本站主题写原创题名、诗或信札（两至四句），"
                           "请游客选择或补写。任务只判断照片是否有与本站主题相关的创作素材，"
                           "以当前 NPC 本人的声音回应。只写本次原创，不可伪托旧题、古诗或原话。草稿可用时 achieved 为 true。不要把草稿当成游客已经承诺。"}
        elif channel == "photo" and style == "EXPLORE":
            task = task | {"action": task["action"] + "；只报告清楚可读的字或可见结构。若模糊或缺少目标，"
                           "说明应靠合法观察点如何重新取景，不补写疑似文字。"}
        elif channel == "photo":
            task = task | {"action": task["action"] + "；如果照片没有表现指定景物，判定未达到目标，"
                           "具体指出缺少的构图元素，并邀请重拍。"}
        result, context = super()._assess(journey, task, text, channel)
        if channel == "photo" and style == "CREATE":
            if any(term in result.feedback for term in ("旧题", "按古诗", "古人原话", "史载")):
                self.calls[-1]["validation"] = "unverified_attribution"
                raise GenerationError("创作草稿混入未核验的旧题或引语。请重试生成原创草稿。")
        return result, context

    def share(self, journey, content):
        scene, _, task = self.plan_task(journey)
        record = scene.tasks.get(task["taskId"])
        if not record or record.status not in DONE:
            raise ValueError("请先完成本站的互动再选择带入故事的内容。")
        moment = SharedMoment(place=scene.place, task=task["taskId"], content=content)
        journey.publicMoments = [m for m in journey.publicMoments if m["place"] != moment.place]
        journey.publicMoments.append(moment.model_dump())

    def revision(self, journey, kind, value=None):
        draft = super().revision(journey, kind, value)
        played = [next(s.task for s in journey.itinerary if s.place == scene.place)
                  for scene in journey.scenes]
        seen = [task_style(self.catalogue.tasks_by_id[key]) for key in played]
        rebuilt = []
        for stop in draft.remaining:
            rows = self.catalogue.tasks(stop.place, journey.setup.theme, journey.setup.role, stop.event)
            if draft.textOnly:
                rows = [r for r in rows if task_style(r) != "PHOTO"
                        and r["taskId"] not in PHOTO_STYLES] or rows
            preferred = sorted(rows, key=lambda t: (task_style(t) not in seen,
                               not seen or task_style(t) != seen[-1], t["taskId"] == stop.task), reverse=True)
            key = preferred[0]["taskId"]
            extra = next((t["taskId"] for t in rows if t["taskId"] != key), None)
            rebuilt.append(stop.model_copy(update={"task": key, "alternate": extra}))
            seen.append(task_style(preferred[0]))
        return draft.model_copy(update={"remaining": rebuilt})

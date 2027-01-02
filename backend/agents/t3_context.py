"""Trusted T1 projection. Test editorial plans have no route, time or authority."""
from dataclasses import dataclass, field

from backend.agents.t1 import Skeleton
from backend.content.reader import DEFAULT_ROOT, read_array
from backend.services.knowledge.catalogue import Catalogue, load, pick


@dataclass(frozen=True)
class History:
    # Only a future TripService adapter may supply these. No HTTP deserialization.
    facts: tuple[str, ...] = ()
    choices: tuple[str, ...] = ()
    completed: tuple[str, ...] = ()
    # Explicitly disclosed summaries, keyed by speaker ID. Never pass raw submissions.
    disclosed: dict[str, dict] = field(default_factory=dict)
    summaries: dict[str, str] = field(default_factory=dict)

    def narrator(self):
        return {key: self.summaries[key] for key in self.facts + self.choices + self.completed
                if key in self.summaries}


@dataclass(frozen=True)
class Chapter:
    id: str
    place: str
    name: str
    minutes: int | None
    actions: list[dict]
    voice: dict
    mode: str
    culture: dict
    constraints: dict

    def binding(self):
        return dict(chapterId=self.id, placeId=self.place, minutes=self.minutes,
                    tasks=[pick(a, "taskInstanceId", "taskId", "eventId") for a in self.actions])


@dataclass(frozen=True)
class Context:
    source: str
    role: dict
    theme: str
    story: dict
    chapters: list[Chapter]
    history: History
    budget: int | None
    hidden: tuple[str, ...]
    places: dict
    people: dict


def route_agent(skeleton: Skeleton):
    # Scheduling/branch evidence stays internal. Projected facts are never history.
    rows = []
    for chapter in skeleton.chapters():
        stop, timing = chapter["stop"], chapter["timing"]
        rows.append(dict(id=stop.stopId, place=stop.placeId,
                         minutes=timing.visitMinutes + timing.taskMinutes - timing.overlapMinutes,
                         actions=[(a.taskInstanceId, a.taskId, a.eventId) for a, _ in chapter["actions"]],
                         constraints=dict(timing=timing.model_dump(),
                                          prerequisites=[ev.requires for _, ev in chapter["actions"]])))
    return dict(rows=rows, story=skeleton.proposal.details.storyId,
                role=skeleton.request.roleId, theme=skeleton.request.themeId,
                budget=skeleton.request.budgetMinutes, source=skeleton.source)


def editorial(role="scholar", alternate=False):
    # Path B is deliberately separate from Skeleton and has no T1 authority.
    rows = []
    for place, suffix in [("duanqiao", "span" if alternate else "token"),
                          ("qingbo_gate", "trust"), ("leifeng_pagoda", "wish")]:
        rows.append(dict(id="test_" + place, place=place, minutes=None, constraints={},
                         actions=[("sample_" + suffix, "task_" + suffix, "event_" + suffix)]))
    return dict(rows=rows, story="bridge_meeting", role=role, theme="romance",
                source="NARRATIVE_TEST", budget=None)


def synthetic(plan, root, history):
    # Only for B's injected fixture lacking the editorial tables.
    places = {p["placeId"]: p for p in read_array(root / "places.json")}
    tasks = {t["taskId"]: t for t in read_array(root / "tasks.json")}
    portrait = plan.get("portrait", {})
    chapters = []
    for row in plan["rows"]:
        actions = [dict(taskInstanceId=i, taskId=t, eventId=e, action=tasks[t]["action"],
                        goal="从湖水的不同取景中辨认心境", materials=[]) for i, t, e in row["actions"]]
        chapters.append(Chapter(**(row | dict(actions=actions)), name=places[row["place"]]["displayName"],
                                voice=dict(characterId=plan["role"], displayName="取景人",
                                           speechStyle="用构图记录心绪，少反问，向"+portrait.get("person","取景人")+"示范如何取景"), mode="SELF_MEMORY", culture={}))
    return Context(plan["source"], dict(characterId=plan["role"], displayName=portrait.get("person","取景人"),
                   approach=portrait.get("approach","用画面回应朋友的信")+"，构图偏好"+portrait.get("focus","自然")), portrait.get("emotion",plan["theme"]), dict(storyId=plan["story"],
                   conflict="同一片水能否留下两种不同记忆", category="合成演绎"),
                   chapters, history, plan["budget"], (), {}, {})


def retrieve(plan, root=DEFAULT_ROOT, history=History()):
    if plan["source"] == "SYNTHETIC" and not (root / "stations.json").exists():
        return synthetic(plan, root, history)
    cat = Catalogue(load(root))
    chapters = []
    for row in plan["rows"]:
        actions, notes = [], {}
        for instance, task, event in row["actions"]:
            info = cat.context(row["place"], plan["theme"], plan["role"], event,
                               row.get("story",plan["story"]), allowed={task})
            if info["mode"] == "PAUSED" or info["executableTaskIds"] != [task]:
                raise ValueError("no editorial binding")
            if not chapters:
                first_story = info["story"]
            refs = []
            for note in info["narratorOnly"]:
                if (note["placeId"] == row["place"] and note["verificationStatus"] == "VERIFIED"
                        and note["sourceUrls"] and all(u in cat.db["sources"] for u in note["sourceUrls"])):
                    refs.append(note["materialId"])
                    notes[note["materialId"]] = pick(note, "kind", "text", "sourceUrls", "observable")
            option = info["taskOptions"][0]
            actions.append(dict(taskInstanceId=instance, taskId=task, eventId=event,
                                action=option["action"], goal=info["event"]["goal"],
                                taskName=option.get("displayName", ""), taskType=option.get("taskType", ""),
                                options=list(option.get("observe", [])),
                                phrases=option.get("phrases", []), materials=refs))
        voice = info["npc"] or (info["role"] if info["mode"] == "SELF_MEMORY"
                                else dict(characterId="", displayName="旁白"))
        chapters.append(Chapter(**({k:row[k] for k in ("id","place","minutes","constraints")} | dict(actions=actions)), name=info["place"]["displayName"],
                                voice=voice, mode=info["mode"], culture=notes))
    hidden = tuple(x["displayName"] for x in cat.db["endings"].values())
    return Context(plan["source"], info["role"], info["theme"]["displayName"], first_story if plan.get("tour") else info["story"],
                   chapters, history, plan["budget"], hidden,
                   {k: v["displayName"] for k, v in cat.db["stations"].items()},
                   {k: v["displayName"] for k, v in cat.db["characters"].items() if v["canBeNpc"]})

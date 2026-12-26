"""Server-selected editorial tasks. No route feasibility or formal state."""
from fastapi import HTTPException
from .t3_context import Catalogue, DEFAULT_ROOT, load
from .narrative_types import Shape


class Menu(Shape):
    theme: str
    role: str


class Practice(Menu):
    story: str
    task: str
    series: bool = False
    online: bool = False


def available(selection):
    cat = Catalogue(load(DEFAULT_ROOT))
    theme, role = selection.theme, selection.role
    if theme not in cat.db["themes"] or role not in cat.db["themes"][theme]["playableCharacterIds"]:
        raise HTTPException(422, "主题与身份不匹配")
    choices = {}
    for place, station in cat.db["stations"].items():
        for event in cat.events(place, theme, role):
            eid = event["eventId"]
            for task in cat.tasks(place, theme, role, eid):
                tid = task["taskId"]
                for sid in event["storyIds"]:
                    choices.setdefault((sid, tid), dict(
                        story=sid, title=cat.db["stories"][sid]["motif"],
                        task=tid, name=task["displayName"], kind=task["taskType"],
                        station=station["displayName"], place=place, event=eid))
    return choices


def proposal(selection):
    choices = available(selection)
    first = choices.get((selection.story, selection.task))
    if not first:
        raise HTTPException(422, "当前故事不支持这项任务")
    stops = {first["place"]: first}
    if selection.series:
        for opt in choices.values():
            if opt["story"] == selection.story:
                stops.setdefault(opt["place"], opt)
    rows = [dict(id="practice_"+place, place=place, minutes=None, constraints={},
                 actions=[("practice_"+opt["task"], opt["task"], opt["event"])])
            for place, opt in stops.items()]
    return dict(rows=rows, story=selection.story, role=selection.role,
                theme=selection.theme, source="NARRATIVE_TEST", budget=None,
                practice=selection.model_dump())

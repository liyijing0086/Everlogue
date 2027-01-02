"""Deterministic binding checks plus explicitly limited text risk signals."""
import re
from typing import Literal

from backend.agents.narrative_types import Shape, Short, Line


class TaskOutcome(Shape):
    fact: Short
    text: Short


class StoryEnding(Shape):
    title: Short
    required: list[Short]
    text: Short


class TaskCopy(Shape):
    taskInstanceId: Short
    taskId: Short
    eventId: Short
    materialId: str
    guide: Short
    # Display copy is generated from the current scene and story. The task's
    # type and its hidden choices/facts remain the realtime route's bindings.
    taskType: str | None = None
    title: Short | None = None
    action: Short | None = None
    options: list[Short] | None = None
    outcomes: list[TaskOutcome] | None = None


class Beat(Shape):
    chapterId: Short
    placeId: Short
    minutes: int | None
    goal: Short
    transition: Short
    tasks: list[TaskCopy]


class Arc(Shape):
    thread: Short
    chapters: list[Beat]
    ending: StoryEnding | None = None
    fallbackEnding: StoryEnding | None = None


class Opening(Shape):
    title: Short
    motive: Short
    goal: Short
    introduction: Short
    opening: Line
    factIds: list[Short]
    choiceIds: list[Short]
    completedIds: list[Short]
    materialIds: list[Short]


class Speech(Shape):
    npcId: str
    line: Line
    factIds: list[Short]
    choiceIds: list[Short]
    completedIds: list[Short]


class Conflict(Shape):
    conflictType: str
    chapterId: str
    taskInstanceId: str | None
    violatedConstraint: str
    expectedValue: object
    actualValue: object
    repairAdvice: str
    retryable: bool = True
    owner: Literal["director", "character"] = "director"


def issue(chapter, kind, field, expected, actual, task=None, owner="director"):
    return Conflict(conflictType=kind, chapterId=chapter.id, taskInstanceId=task,
                    violatedConstraint=field, expectedValue=expected, actualValue=actual,
                    repairAdvice="只改本段。按许可清单修正 " + field + "，不改既定行程。", owner=owner)


def risks(ctx, chapter, text, owner="director", task=None):
    # Warning heuristic, not a factual entailment proof. Never send matched secrets back.
    checks = {
        "DUPLICATE_PLAYER": bool(re.search(re.escape(ctx.role["displayName"]) +
            r"(?:向你|对你|问你|把|取出|轻声|合上|望向|说[：，])", text)),
        "UNSUPPORTED_OBSERVATION": bool(re.search(
            r"(?:眼前|桥边|此刻|现在).{0,5}(?:积雪|残雪|雪线|正在下雨)|你手里.{0,4}(?:信物|金钗|两件东西)|"
            r"(?:刚才|已经).{0,4}(?:拍下|拾起|拿到|拍好)|(?:桥栏|桥缝).{0,5}(?:卡着|藏着)", text)),
        "HIDDEN_ENDING": any(name in text for name in ctx.hidden) or "结局是" in text,
        "FUTURE": bool(re.search("下一站.{0,10}(将会|必然|已经|得到|揭开)|后来你|原来真相", text)),
        "COMPLETION": bool(re.search("已(?:经)?(?:完成|获得|解锁|拍下|提交|抵达)|恭喜获得|任务完成", text)),
        "FACT_LEAK": bool(re.search(r"[a-z]+_[a-z0-9_]+|(?:event|task|fact|end)\d+", text)) or any(
            word in text for word in ("taskInstanceId", "chapterId", "placeId", "npcId", "factIds", "choiceIds", "completedIds", "projectedFactIds", "candidateRef", "endingId", "producesFactIds")),
        "TIME_CLAIM": bool(re.search(r"\d+\s*(?:分钟|公里|米|点钟|年)|开放时间|[0-9]:[0-9]", text)),
        "LOCATION": any(k != chapter.place and name in text for k, name in ctx.places.items()),
        "NPC_SCOPE": any(k not in (chapter.voice["characterId"], ctx.role["characterId"])
                         and name in text for k, name in ctx.people.items()),
    }
    return [issue(chapter, k, "text", "只写本站当前可知内容，不断言结果或行程数字", "受限表达", task, owner)
            for k, hit in checks.items() if hit]


def check_beat(ctx, chapter, beat):
    errors = []
    for key, kind in (("chapterId", "ORDER"), ("placeId", "PLACE"), ("minutes", "TIME")):
        value = chapter.binding()[key]
        if getattr(beat, key) != value:
            errors.append(issue(chapter, kind, key, value, getattr(beat, key)))
    errors += risks(ctx, chapter, beat.goal + beat.transition)
    for i in range(max(len(chapter.actions), len(beat.tasks))):
        if i >= len(chapter.actions):
            extra = beat.tasks[i].taskInstanceId
            errors.append(issue(chapter, "EXTRA_TASK", "tasks", None, extra, extra))
            continue
        row = chapter.actions[i]
        tid = row["taskInstanceId"]
        if i >= len(beat.tasks):
            errors.append(issue(chapter, "MISSING_TASK", "tasks", tid, None, tid))
            continue
        t = beat.tasks[i]
        for key, kind in (("taskInstanceId", "INSTANCE"), ("taskId", "TASK"), ("eventId", "EVENT")):
            if getattr(t, key) != row[key]:
                errors.append(issue(chapter, kind, key, row[key], getattr(t, key), tid))
        allowed = row["materials"] or [""]
        if t.materialId not in allowed:
            errors.append(issue(chapter, "CULTURE", "materialId", allowed, t.materialId, tid))
        errors += risks(ctx, chapter, t.guide, task=tid)
    return errors


def check_story_graph(arc, chapter, ctx=None):
    """The story-level flags are AI-authored; they are not T1/T2 route facts yet."""
    errors = []
    produced = set()
    for ch in arc.chapters:
        for t in ch.tasks:
            if t.options and t.outcomes and len(t.outcomes) != len(t.options):
                errors.append(issue(chapter, "STORY_GRAPH", "outcomes", len(t.options), len(t.outcomes)))
            for out in (t.outcomes or []):
                produced.add(out.fact)
    for ending in (arc.ending, arc.fallbackEnding):
        if not ending:
            continue
        missing = [f for f in ending.required if f not in produced]
        if missing:
            errors.append(issue(chapter, "STORY_GRAPH", "ending.required",
                                sorted(produced), missing))
        elif not _cover(ending.required, arc.chapters):
            # Each task can choose only one option. Two required facts that
            # belong to different options of the same task cannot both happen.
            errors.append(issue(chapter, "STORY_GRAPH", "ending.reachable",
                                sorted(ending.required), "有互斥选项无法同时满足"))
        # The ending is deliberately a future-facing promise ("后来你……");
        # do not run the in-scene FUTURE/observation checks on it.
    return errors


def _cover(required, chapters):
    tasks = []
    for ch in chapters:
        for t in ch.tasks:
            tasks.append({o.fact for o in (t.outcomes or [])})
    by_fact = {}
    for i, facts in enumerate(tasks):
        for fact in facts:
            by_fact.setdefault(fact, []).append(i)
    matched = {}

    def assign(fact, seen):
        for task in by_fact.get(fact, []):
            if task in seen:
                continue
            seen.add(task)
            if task not in matched or assign(matched[task], seen):
                matched[task] = fact
                return True
        return False

    return all(assign(fact, set()) for fact in set(required))


def visible(ctx, chapter, actor):
    h = ctx.history
    permitted = dict(factIds=list(h.facts), choiceIds=list(h.choices), completedIds=list(h.completed))
    if not actor:
        return permitted
    shared = h.disclosed.get(chapter.voice["characterId"], {})
    return {k: [x for x in v if x in shared.get(k, ())] for k, v in permitted.items()}


def check_copy(ctx, chapter, copy):
    actor = isinstance(copy, Speech)
    owner = "character" if actor else "director"
    errors = []
    if actor:
        npc = chapter.voice["characterId"]
        if copy.npcId != npc:
            errors.append(issue(chapter, "NPC", "npcId", npc, copy.npcId, owner=owner))
        text = copy.line
    else:
        text = " ".join((copy.title, copy.motive, copy.goal, copy.introduction, copy.opening))
        if not set(copy.materialIds) <= chapter.culture.keys() or (chapter.culture and not copy.materialIds):
            errors.append(issue(chapter, "CULTURE", "materialIds", list(chapter.culture), copy.materialIds))
    for key, allowed in visible(ctx, chapter, actor).items():
        if not set(getattr(copy, key)) <= set(allowed):
            errors.append(issue(chapter, {"choiceIds": "CHOICE", "factIds": "FACT_LEAK",
                                          "completedIds": "COMPLETION"}[key],
                                key, allowed, getattr(copy, key), owner=owner))
    return errors + risks(ctx, chapter, text, owner)

"""Per-journey story catalog: choices, facts and the ending condition.

This is the bridge between the AI story graph and the formal T1/T2 planning
catalog. It is deliberately separate from T1's file-based Catalog until T1's
events gain explicit choice branches; the current T1/T2 solver does not consume
this object yet.
"""
from backend.agents.narrative_types import Shape, Short
from backend.agents.t3_check import Arc, StoryEnding


class StoryChoice(Shape):
    text: Short
    fact: Short
    outcome: Short


class StoryTask(Shape):
    taskInstanceId: Short
    taskId: Short
    placeId: Short
    taskType: Short
    options: list[StoryChoice]


class StoryCatalog(Shape):
    tasks: list[StoryTask]
    ending: StoryEnding | None = None
    fallbackEnding: StoryEnding | None = None

    @classmethod
    def compile(cls, arc: Arc):
        tasks = []
        for chapter in arc.chapters:
            for task in chapter.tasks:
                if not task.options or not task.outcomes:
                    continue
                if len(task.options) != len(task.outcomes):
                    raise ValueError("story options/outcomes differ")
                options = [
                    StoryChoice(text=text, fact=out.fact, outcome=out.text)
                    for text, out in zip(task.options, task.outcomes, strict=True)
                ]
                tasks.append(StoryTask(
                    taskInstanceId=task.taskInstanceId, taskId=task.taskId,
                    placeId=chapter.placeId, taskType=task.taskType or task.taskId,
                    options=options,
                ))
        return cls(tasks=tasks, ending=arc.ending,
                   fallbackEnding=getattr(arc, "fallbackEnding", None))

    def reachable(self, remaining_task_ids=None, acquired=()):
        endings = [e for e in (self.ending, self.fallbackEnding) if e]
        if not endings:
            return True
        tasks = [t for t in self.tasks
                 if remaining_task_ids is None or t.taskInstanceId in remaining_task_ids]
        by_fact = {}
        for i, task in enumerate(tasks):
            for option in task.options:
                by_fact.setdefault(option.fact, []).append(i)

        def covers(ending):
            required = set(ending.required) - set(acquired)
            if not required:
                return True
            matched = {}

            def assign(fact, seen):
                for i in by_fact.get(fact, []):
                    if i in seen:
                        continue
                    seen.add(i)
                    if i not in matched or assign(matched[i], seen):
                        matched[i] = fact
                        return True
                return False

            return all(assign(fact, set()) for fact in required)

        return any(covers(ending) for ending in endings)

    def selected(self, flags):
        endings = [e for e in (self.ending, self.fallbackEnding) if e]
        if not endings:
            return True
        return any(set(ending.required) <= set(flags) for ending in endings)

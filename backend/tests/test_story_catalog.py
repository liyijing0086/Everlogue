from backend.agents.closing import choose_ending
from backend.agents.story_catalog import StoryCatalog
from backend.agents.t3_check import Arc, Beat, StoryEnding, TaskCopy, TaskOutcome


def task(i, facts):
    return TaskCopy(taskInstanceId=i, taskId=tid(i), eventId=eid(i), materialId="",
                    guide="g", taskType="CHOICE", title="任务", action="说明",
                    options=["选%d" % n for n in range(len(facts))],
                    outcomes=[TaskOutcome(fact=f, text="后果") for f in facts])


def tid(i):
    return "task_" + i


def eid(i):
    return "event_" + i


def test_story_catalog_compiles_and_handles_skipped_tasks():
    arc = Arc(thread="人物关系", chapters=[Beat(
        chapterId="c", placeId="p", minutes=None, goal="目标", transition="变化",
        tasks=[task("one", ["f1", "f2"]), task("two", ["f3"])])],
        ending=StoryEnding(title="结局", required=["f1", "f3"], text="后来"))
    catalog = StoryCatalog.compile(arc)
    assert [t.taskType for t in catalog.tasks] == ["CHOICE", "CHOICE"]
    assert catalog.reachable()
    assert not catalog.reachable({"one"})
    assert catalog.reachable({"two"}, acquired={"f1"})
    assert not catalog.reachable({"one"}, acquired={"f1"})
    assert catalog.selected(["f1", "f3"])


def test_fallback_ending_is_used_when_primary_is_not_met():
    fallback = StoryEnding(title="各退一步", required=["f2"], text="后来")
    arc = Arc(thread="人物关系", chapters=[Beat(
        chapterId="c", placeId="p", minutes=None, goal="目标", transition="变化",
        tasks=[task("one", ["f1", "f2"])])],
        ending=StoryEnding(title="主结局", required=["f1"], text="后来"),
        fallbackEnding=fallback)
    catalog = StoryCatalog.compile(arc)
    assert catalog.fallbackEnding.title == "各退一步"
    chosen, met = choose_ending(arc, ["f2"])
    assert met and chosen.title == "各退一步"
    assert not catalog.selected(["other"])

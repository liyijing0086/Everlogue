"""Offline director/actor contracts with real T1 slots and editorial content."""
import json
from uuid import uuid4

from backend.agents import a8, story_direction as fiction
from backend.agents.continuity import compose, Record
from backend.agents.closing import finish


def trip(seed="1"):
    q = a8.Setup(theme="romance", role="scholar", start="duanqiao", end="leifeng_pagoda",
                 minutes=90, hour=9, preference="故事", variant=seed)
    return a8.make(q, uuid4().hex)


OPENING = """【背景】戏里，两个约好一起开铺的人整整三天没说话。两人一同学做绣活，头一回领到工钱，就商量好了将来各管一半。
【旁白】昨天掌柜来请其中一个去外地教徒弟。她还没来得及听完，另一人便替她应了下来。
【动作】说起这件事，替人答应的那位低头理了理袖口。她记得朋友从前最盼着有这样一个机会。
【心理】可那是三年前的事了。这三年里，她们攒下的钱已经够付头一个月的租，连铺子叫什么都想好了。
【引路人】“她想请你听听，那天她究竟漏听了哪一句。”"""


# Synthetic padding exercises the long-output schema without a network request.
OPENING = OPENING.replace("【引路人】", "".join(
    f"【旁白】第{i}日，她照旧在屋里等着朋友来商量店里的事，手上的活计也没停下。\n" for i in range(32)
) + "【同行者】你记得开铺的事吗？\n【我】怎么说？\n【动作】她顿了顿。\n"
    "【同行者】我还以为她要走。\n【我】你问过她吗？\n【同行者】没有。\n【引路人】")


class Writer:
    def __init__(self):
        self.calls = []

    def call(self, prompt, **kwargs):
        data = json.loads(prompt)
        self.calls.append((data, kwargs))
        out = data["template"].copy()
        if "chapters" in out:
            out["thread"] = "两位绣工因一人替人应下远行的邀请闹了别扭。"
            for i, beat in enumerate(out["chapters"]):
                beat.update(goal=f"第{i}场，朋友不明白她为何沉默。", transition=f"第{i}次重提旧约。")
                beat["tasks"][0]["guide"] = "不妨听听她自己的解释。"
        elif "opening" in out:
            out["opening"] = OPENING
        elif "line" in out:
            out["line"] = "她从前天天盼着这一天，我怎么会想到她已经改了主意。"
        else:
            out = {k:dict(text="这一次，她等朋友自己开口。",refs=list(data["memory"])) for k in out}
        return {"content":json.dumps(out)}, {"ms":1,"status":"ok"}


def test_scene_flow_and_revocation(monkeypatch):
    item = trip()
    writer = Writer()
    monkeypatch.setattr(a8, "Chat", lambda:writer)
    a8.generate(item)
    assert len(writer.calls) == 3
    assert writer.calls[0][0]["direction"] == item.direction
    assert writer.calls[2][0]["cue"].startswith("“她想")
    ctx = item.result["context"]
    c = ctx.chapters[1]
    a = ctx.chapters[0].actions[0]
    record = Record("m",item.trip,0,0,a["eventId"],a["taskInstanceId"],"visitor","自述观察主题：沿岸")
    item.journal.records.append(record)
    page = compose(item,1,c,c.actions[0],writer,lambda:None)
    narrator, actor = [d for d,_ in writer.calls[-2:]]
    assert narrator["turningPoint"] == record.summary
    assert narrator["开篇身世，仅用于保持一致"] == OPENING[:560]
    assert "开篇身世，仅用于保持一致" not in actor
    assert narrator["drama"]["prior"].startswith("第0次")
    assert narrator["priorScene"]["line"] == item.journal.shown[0]["line"]
    assert len(page["opening"]) > 180 and not page.get("fallback")
    assert actor["memory"] == {} and "priorScene" not in actor and "turningPoint" not in actor
    assert set(actor["drama"]) == {"scene", "stance"}
    item.journal.shown[1] = page
    item.early = True
    finish(item,lambda:None,writer)
    end = writer.calls[-1][0]
    assert len(end["已展开的戏中矛盾"]) == 2 and "提前" in end["收束"]
    item.journal.revoked.add("m")
    compose(item,1,c,c.actions[0],writer,lambda:None)
    narrator = writer.calls[-2][0]
    assert not narrator["turningPoint"] and not narrator["memory"] and "priorScene" not in narrator


def test_repair_relative_index(monkeypatch):
    item = trip()
    writer = Writer()
    monkeypatch.setattr(a8, "Chat", lambda:writer)
    a8.generate(item)
    first = item.result["arc"].thread
    item.cursor = 2
    a8.generate(item)
    assert writer.calls[3][0]["原故事，保留人物关系与矛盾"] == first
    assert writer.calls[4][0]["原有身世，仅用于保持一致"] == OPENING[:560]
    assert fiction.chapter_brief(item.result,2)["scene"].startswith("第0场")
    assert fiction.chapter_brief(item.result,3)["scene"].startswith("第1场")
    assert fiction.chapter_brief(item.result,1) == {}


def test_story_preference_rotates_and_replays():
    item = trip()
    from types import SimpleNamespace
    stops = [SimpleNamespace(placeId="p"+str(i), tasks=[SimpleNamespace(eventId=str(i))])
             for i in range(3)]
    def choose(i):
        return a8.layout(item.setup,stops,str(i))["0"]["task"]
    tasks = [choose(i) for i in range(100)]
    assert set(tasks) == {"task_token","task_guard","task_span","task_escort"}
    assert tasks.count("task_token") < 50
    assert tasks == [choose(i) for i in range(100)]
    assert len({fiction.direction(item.setup,str(i))["question"] for i in range(100)}) >= 5


def test_reading_order():
    cast = ["我", "同行者", "引路人"]
    assert len(OPENING) > 1200
    assert fiction.normalize(OPENING.replace("\n","")) == OPENING
    shorter = "\n".join(OPENING.splitlines()[:18] + OPENING.splitlines()[-7:])
    assert not fiction.readable(shorter,cast,first=True)
    assert fiction.readable(shorter,cast,first=True,relaxed=True)
    assert not fiction.readable(shorter+"\n【陌生人】你好。",cast,first=True,relaxed=True)
    assert fiction.readable(OPENING, cast, first=True)
    assert not fiction.readable(OPENING+"\n【陌生人】她回过头。",cast)
    assert not fiction.readable("【旁白】缺少铺垫。",cast)
    assert not fiction.readable(OPENING+"\n"+OPENING.splitlines()[-1],cast)
    assert not fiction.readable(OPENING+"\n【引路人】因为",cast)
    assert fiction.title("临安初逢") == "临安初逢"
    assert not fiction.title("多出来的凳子")


def test_story_graph_cannot_cover_two_required_facts_with_one_choice():
    from types import SimpleNamespace
    from backend.agents.t3_check import Arc, Beat, TaskCopy, TaskOutcome, StoryEnding, check_story_graph
    def task(i, facts):
        return TaskCopy(taskInstanceId=i, taskId="t"+i, eventId="e"+i, materialId="", guide="g",
                        title="任务", action="说明", options=["甲", "乙"][:len(facts)],
                        outcomes=[TaskOutcome(fact=f, text="后果") for f in facts])
    arc = Arc(thread="人物关系", chapters=[Beat(
        chapterId="c", placeId="p", minutes=None, goal="目标", transition="变化",
        tasks=[task("one", ["f1", "f2"])])],
        ending=StoryEnding(title="结局", required=["f1", "f2"], text="后来"))
    errors = check_story_graph(arc, SimpleNamespace(id="c"))
    assert any(e.conflictType == "STORY_GRAPH" for e in errors)
    arc.chapters[0].tasks.append(task("two", ["f2"]))
    assert not check_story_graph(arc, SimpleNamespace(id="c"))


def test_scoped_cast_and_natural_recall():
    from backend.agents.continuity import inspect_output
    from backend.agents.t3_check import risks
    item = trip()
    ctx = a8.retrieve(item.proposal)
    c = ctx.chapters[0]
    scoped = fiction.scene_context(ctx,c)
    assert "许仙" in fiction.speakers(ctx,c)
    assert risks(ctx,c,"许仙正要开口。")
    assert not risks(scoped,c,"许仙正要开口。")
    assert risks(scoped,c,"梁山伯正要开口。")
    mem = {"key":"选择传说说明"}
    assert not inspect_output(scoped,c,"她把传说和亲见的事分开讲了。",["key"],mem,{},False,narrative=True)
    assert inspect_output(scoped,c,"她把话说完。",["private"],mem,{},False,narrative=True)
    assert inspect_output(scoped,c,"你选了前者。",[],{"key":"拒绝"}, {},False,narrative=True)

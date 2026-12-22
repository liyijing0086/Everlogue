import json

import pytest

from backend.agents.journey import JourneyFlow
from backend.agents.journey_media import local_media
from backend.agents.journey_plan import request_kind
from backend.agents.journey_types import TaskInput
from backend.agents.narrative import GenerationError, Setup, save


class ChatFixture:
    def __init__(self):
        self.inputs = []
        self.bad_evidence = False
        self.bad_recap = False

    def call(self, *, messages, **options):
        data = json.loads(messages[0]["content"])
        self.inputs.append(data)
        if "openingEventId" in data:
            draft = {"title": "寻信", "background": "替友人读旧信", "reason": "核出处",
                     "goal": "分清来处", "hook": "旧信有一个空格", "emotion": "谨慎",
                     "directions": ["留一处未解"], "eventId": data["openingEventId"],
                     "storyId": data["openingStoryId"]}
            result = dict(premise=draft, turns=["见到新的材料"], foreshadow=["未填的空格"],
                          endingDirection="理解说法之间的距离")
        elif "startPlace" in data:
            return {"content": "我把信搁在桌上，纸声轻得像一阵雨。" * 24}, {"status": "ok"}
        elif "from" in data:
            return {"content": "旅客带着疑问走向下一处。还有一封信暂且留在手里。" * 4}, {"status": "ok"}
        elif "actualInput" in data:
            result = dict(achieved=True, feedback="我听见了你具体的追问。", nextBeat="保留原说法和所见。",
                          evidence="不存在的证据" if self.bad_evidence else data["actualInput"][:14])
        elif "publicHistory" in data:
            result = dict(story=("于谦祠里发生了别的事。" if self.bad_recap else "那封信还是有个空格。") * 21,
                          cardTitle="旧信", cardText="空格留给下一次对话。")
        else:
            spoke = bool(data["context"]["npc"])
            result = dict(narration="纸上落下一点浮光。" * 36, dialogue="请讲。" if spoke else None,
                          stage="初见", attitude="谨慎" if spoke else None,
                          suggestions=[], offerTaskId=None)
        return {"content": json.dumps(result, ensure_ascii=False)}, {"status": "ok"}


def engine_trip(minutes=68):
    chat = ChatFixture()
    engine = JourneyFlow(chat)
    setup = Setup(theme="romance", role="scholar", nick="云笺", start="duanqiao",
                  end="qingbo_gate", minutes=minutes, interaction="对话")
    outline = engine.preview(setup)
    assert len(chat.inputs) == 1 and not any("startPlace" in p for p in chat.inputs)
    trip = engine.start_confirmed(setup, outline)
    return engine, chat, trip


def accept_submit(engine, trip):
    key = engine.guide(trip)["taskId"]
    engine.decide(trip, key, "ACCEPTED")
    result = engine.submit(trip, TaskInput(content="请问这件传闻是谁亲眼见到的？能否只转达已得到许可的部分？"))
    assert result.achieved
    return key


def test_confirm_bind_and_finish(tmp_path):
    e, chat, trip = engine_trip(minutes=45)
    assert len(trip.itinerary) == 2
    assert sum(s.minutes for s in trip.itinerary) + 6 <= 45
    with pytest.raises(ValueError):
        e.arrive(trip, "qingbo_gate")
    with pytest.raises(ValueError):
        e.start_confirmed(trip.setup.model_copy(update={"minutes": 17}), trip.outline)
    for stop in trip.itinerary:
        e.arrive(trip, stop.place)
        key = accept_submit(e, trip)
        assert trip.scenes[-1].tasks[key].status == "TEXT_DONE"
        e.close_station(trip)
    report = e.finish(trip)
    assert report.kind == "COMPLETE_DEMO_RECAP" and report.formalEndingId is None
    assert set(report.completedTaskIds) == {"task_escort", "task_rumor"}
    before = len(chat.inputs)
    assert e.finish(trip) == report and len(chat.inputs) == before
    path = tmp_path / "trip.json"
    save(trip, path)
    assert e.restore(path) == trip


def test_refuse_and_shorten_keeps_started_station():
    e, _, trip = engine_trip()
    original = list(trip.itinerary)
    assert len(original) == 3
    e.arrive(trip, trip.itinerary[0].place)
    scene = trip.scenes[-1]
    key = scene.chosenTask
    e.decide(trip, key, "REFUSED")
    scene.promises.append("不传不明来处的话")
    revision = e.revision(trip, *request_kind("我只剩30分钟了。"))
    assert len(revision.remaining) == 1
    assert [s.place for s in revision.remaining] == ["qingbo_gate"]
    assert trip.itinerary == original
    e.apply_revision(trip, revision)
    assert scene.tasks[key].status == "REFUSED" and scene.promises
    assert trip.outline.stops == original
    with pytest.raises(ValueError):
        e.apply_revision(trip, revision)
    e.close_station(trip, omit=True)
    e.arrive(trip, "qingbo_gate")
    accept_submit(e, trip)
    e.close_station(trip)
    assert e.finish(trip).kind == "EARLY_RECAP"


def test_submit_requires_task_and_exact_evidence():
    e, chat, trip = engine_trip(45)
    e.arrive(trip, "duanqiao")
    key = e.guide(trip)["taskId"]
    with pytest.raises(ValueError):
        e.submit(trip, TaskInput(content="请问话从谁来？"))
    e.decide(trip, key, "ACCEPTED")
    with pytest.raises(ValueError):
        e.submit(trip, TaskInput(content="我已经完成了任务"))
    with pytest.raises(ValueError):
        e.decide(trip, key, "SIMULATED_DONE")
    chat.bad_evidence = True
    with pytest.raises(GenerationError):
        e.submit(trip, TaskInput(content="请问话从谁来？"))
    assert trip.scenes[-1].tasks[key].status == "ACCEPTED"
    assert not trip.scenes[-1].turns


def test_alternate_does_not_complete_original():
    e, _, trip = engine_trip(45)
    e.arrive(trip, "duanqiao")
    key = e.guide(trip)["taskId"]
    assert e.switch_task(trip) == "task_token"
    assert trip.scenes[-1].tasks[key].status == "REFUSED"
    with pytest.raises(ValueError):
        e.decide(trip, key, "ACCEPTED")


def test_early_recap_cannot_invent_an_unvisited_stop():
    e, chat, trip = engine_trip(45)
    e.arrive(trip, "duanqiao")
    chat.bad_recap = True
    with pytest.raises(GenerationError):
        e.finish(trip)
    assert trip.recap is None and not trip.scenes[-1].closed
    chat.bad_recap = False
    assert e.finish(trip).kind == "EARLY_RECAP"


@pytest.mark.parametrize(("sentence", "expected"), [
    ("我只剩30分钟了。", ("shorten", 30)), ("我不想去下一站", ("skip", None)),
    ("我不想拍照", ("text", None)), ("我想继续和小青聊天。", ("chat", None)),
    ("书上说他不想拍照", None),
])
def test_request_routing(sentence, expected):
    assert request_kind(sentence) == expected


def test_media_rejects_unrecognized_file(tmp_path):
    no = tmp_path / "not-a-photo.png"
    no.write_bytes(b"not png")
    with pytest.raises(ValueError):
        local_media(str(no), "photo")

def test_guided_terminal_complete_and_restore(monkeypatch, tmp_path, capsys):
    from backend.agents.journey_cli import guided_play
    from backend.agents.play import multiline, print_beat

    engine, _, trip = engine_trip(45)
    inputs = iter(["T", "A", "请问你亲眼看过哪一段？", "N",
                   "A", "请问这段说法具体来自哪位讲述者？", "N"])
    monkeypatch.setattr("builtins.input", lambda _: next(inputs))
    path = tmp_path / "tour.json"
    guided_play(engine, trip, path, lambda action: action(), print_beat, multiline)
    output = capsys.readouterr().out
    assert "互动任务" in output and "完整开发旅程回顾" in output and "故事卡" in output
    assert engine.restore(path).recap.formalEndingId is None

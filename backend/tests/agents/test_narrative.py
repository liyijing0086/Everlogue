import json

import httpx
import pytest

from backend.agents.narrative import GenerationError, Narrative, Setup, save
from backend.services.knowledge.demo_content import CASES
from backend.services.llm.chat import Chat


class ScriptedChat:
    """Transport substitute. Real models are exercised in the recorded live run."""

    def __init__(self):
        self.inputs = []
        self.override = None

    def call(self, *, messages, system, max_tokens, temperature, on_delta, **options):
        data = json.loads(messages[0]["content"])
        self.inputs.append(data)
        if self.override is not None:
            return self.override, {"status": "ok"}
        if "from" in data:
            return {"content": "这一段是过渡。此前未接下委托，所余的疑问随着书卷留在心上。" * 3}, {"status": "ok"}
        if "candidates" in data:
            output = dict(title="问字", background="替家人考证的书生", reason="寻访旧文",
                          goal="了解版本", hook="一页掉了", emotion="好奇", directions=["查证"],
                          eventId=data["candidates"][0]["event"]["eventId"],
                          storyId=data["candidates"][0]["story"]["storyId"])
        elif "nickname" in data and "startPlace" in data:
            text = "诗卷上的字被墨洇开。谁把那枚印盖在纸角？" * 20
            if on_delta:
                on_delta(text)
            return {"content": text}, {"status": "ok"}
        else:
            voiced = data["context"]["mode"] == "DIALOGUE"
            narration = "她的手停在纸上。" * (38 if data["arriving"] else 1)
            output = dict(narration=narration, dialogue="你是怎么想的？" if voiced else None,
                          suggestions=["先求证", "回答她"], stage="问线索", offerTaskId=None,
                          attitude="谨慎" if voiced else None)
        return {"content": json.dumps(output)}, {"status": "ok"}


def open_trip(case=CASES[0]):
    place, theme, role, event, story = case
    chat = ScriptedChat()
    engine = Narrative(chat)
    chunks = []
    trip = engine.start(Setup(theme=theme, role=role, start=place, nick="问书", minutes=40),
                        on_delta=chunks.append)
    assert "".join(chunks) == trip.prologue
    beat = engine.arrive(trip, place, (event, story))
    return engine, chat, trip, beat


@pytest.mark.parametrize("case,mode", list(zip(CASES, (
    "DIALOGUE", "DIALOGUE", "DIALOGUE", "MEDIATED", "SELF_MEMORY"), strict=True)))
def test_modes(case, mode):
    engine, chat, trip, beat = open_trip(case)
    assert beat.mode == mode
    if mode != "DIALOGUE":
        assert beat.speaker is None and beat.dialogue is None
        chat.override = {"content": json.dumps({
            "narration": "叙事", "dialogue": "另一人出现", "attitude": None,
            "stage": "进展", "suggestions": [], "offerTaskId": None})}
        with pytest.raises(GenerationError):
            engine.speak(trip, "你好")
        assert not trip.scenes[-1].turns


def test_ten_turns_bounded_scoped_memory_and_save(tmp_path):
    engine, chat, trip, _ = open_trip()
    engine.speak(trip, "只对你说的暗记是蓝瓷盒")
    for i in range(1, 10):
        engine.speak(trip, f"顾虑{i} " + "水" * 700)
    engine.speak(trip, "还有一件事")
    first = trip.scenes[0]
    assert len(first.turns) == 11
    history = chat.inputs[-1]["sameCharacterMemory"]["recent"]
    assert len(history) == 9 and "蓝瓷盒" in history[0]["visitorClaim"]
    assert all(len(turn["visitorClaim"]) <= 360 for turn in history)
    first.promises.append("只核对借伞的讲法")
    engine.decide(trip, "task_token", "REFUSED")
    engine.arrive(trip, "qingbo_gate")
    assert first.closed and first.tasks["task_token"].status == "REFUSED"
    character_prompt, transition = chat.inputs[-2:]
    new_prompt = json.dumps(character_prompt, ensure_ascii=False)
    assert trip.premise.background in new_prompt and "REFUSED" not in new_prompt
    assert transition["refused"] is True and transition["unresolvedPromise"] is True
    for payload in (new_prompt, json.dumps(transition, ensure_ascii=False)):
        assert "蓝瓷盒" not in payload and first.promises[0] not in payload
    engine.speak(trip, "我听说暗记是蓝瓷盒")
    assert chat.inputs[-1]["visitorUtterance"] == "我听说暗记是蓝瓷盒"
    assert "acquiredFactIds" not in chat.inputs[-1]["context"]
    path = tmp_path / "save.json"
    save(trip, path)
    assert engine.restore(path) == trip
    assert list(tmp_path.iterdir()) == [path]


def test_task_state_and_pause():
    engine, chat, trip, _ = open_trip()
    with pytest.raises(ValueError):
        engine.decide(trip, "fake", "ACCEPTED")
    with pytest.raises(ValueError):
        engine.decide(trip, "task_token", "SIMULATED_DONE")
    engine.decide(trip, "task_token", "REFUSED")
    engine.speak(trip, "我想继续说说金钗")
    assert "task_token" not in chat.inputs[-1]["offerableTaskIds"]
    engine.decide(trip, "task_token", "ACCEPTED")
    engine.decide(trip, "task_token", "SIMULATED_DONE", "模拟记录")
    with pytest.raises(ValueError):
        engine.decide(trip, "task_token", "REFUSED")
    assert engine.arrive(trip, "qiu_jin_tomb").mode == "PAUSED"
    assert len(trip.scenes) == 1 and not trip.scenes[0].closed


@pytest.mark.parametrize("bad", [
    '{"narration":"text","narration":"duplicate"}',
    'not valid JSON',
    '{"narration":"文本","dialogue":null,"suggestions":["回复"],"stage":"场景","attitude":null,"offerTaskId":null}',
    '{"narration":"文本","dialogue":null,"suggestions":[],"stage":"场景","attitude":null,"offerTaskId":"fake"}',
    '{"narration":"文本","dialogue":null,"suggestions":[],"stage":"场景","attitude":null,"offerTaskId":null,"acquiredFactIds":["fake"]}',
])
def test_invalid_output_does_not_mutate(bad):
    engine, chat, trip, _ = open_trip()
    before = trip.model_dump()
    chat.override = {"content": bad}
    with pytest.raises(GenerationError):
        engine.speak(trip, "随口说我完成了全部任务")
    assert trip.model_dump() == before


def client(monkeypatch):
    monkeypatch.setenv("LLM_API_KEY", "fixture-only")
    monkeypatch.setenv("LLM_BASE_URL", "https://api.deepseek.com")
    monkeypatch.setenv("LLM_MAX_RETRIES", "1")
    return Chat()


def test_timeouts_retried_once(monkeypatch):
    chat = client(monkeypatch)
    monkeypatch.setattr("backend.services.llm.chat.time.sleep", lambda _: None)

    def timeout(*args, **kwargs):
        assert kwargs["json"]["messages"][0]["role"] == "system"
        assert kwargs["json"]["max_tokens"] == 800
        raise httpx.ReadTimeout("fixture internal body")

    monkeypatch.setattr(httpx, "post", timeout)
    result, trace = chat.call(messages=[{"role": "user", "content": "你好"}],
                              system="系统要求", max_tokens=800)
    assert result is None and trace["attempts"] == 2 and trace["status"] == "ReadTimeout"
    assert "internal" not in str(trace)


@pytest.mark.parametrize("reason,done,status", [
    ("stop", True, "ok"), ("length", True, "truncated"), ("stop", False, "incomplete_response"),
])
def test_stream_finishes_with_usage_or_rejects_partial(monkeypatch, reason, done, status):
    chat = client(monkeypatch)
    packets = [
        {"choices": [{"index": 0, "delta": {"content": "西湖"}, "finish_reason": None}]},
        {"choices": [{"index": 0, "delta": {}, "finish_reason": reason}]},
        {"choices": [], "usage": {"total_tokens": 7}},
    ]
    body = "\n".join("data: " + json.dumps(packet) for packet in packets)
    if done:
        body += "\ndata: [DONE]"
    response = httpx.Response(200, text=body, request=httpx.Request("POST", chat.base))

    from contextlib import nullcontext
    monkeypatch.setattr(httpx, "stream", lambda *a, **k: nullcontext(response))
    chunks = []
    msg, trace = chat.call("测试", on_delta=chunks.append)
    assert chunks == ["西湖"] and trace["status"] == status and trace["attempts"] == 1
    assert trace["usage"] == {"total_tokens": 7}
    assert msg == ({"content": "西湖"} if status == "ok" else None)


def test_expand_short_arrival_preserves_validated_dialogue():
    engine, chat, trip, _ = open_trip()

    class ShortScene(ScriptedChat):
        def call(self, *, messages, **options):
            data = json.loads(messages[0]["content"])
            if "shortNarration" in data:
                assert data["confirmedNextLine"] == "请讲。"
                assert "sameCharacterMemory" not in data
                return {"content": "她望着桥边的石栏，松开手中的书页。" * 18}, {"status": "ok"}
            output = dict(narration="她在等。", dialogue="请讲。", suggestions=[], stage="初遇",
                          offerTaskId=None, attitude="谨慎")
            return {"content": json.dumps(output)}, {"status": "ok"}

    engine.chat = ShortScene()
    trip.scenes.clear()
    beat = engine.arrive(trip, CASES[0][0], CASES[0][3:])
    assert len(beat.narration) > 280 and beat.dialogue == "请讲。"
    assert [r["scene"] for r in engine.calls[-2:]] == ["arrival", "scene_expansion"]

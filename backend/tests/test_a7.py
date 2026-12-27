import pytest
from fastapi import HTTPException
from backend.agents import a7


def setup_request():
    return a7.Input(run="c"*32, role="书生", theme="友情", minutes=75)


def test_repair_projection_and_replay():
    q = setup_request()
    result = a7.propose(q)
    assert result["trace"]["calls"] == ["VALID"]
    candidate = result["candidate"]
    data = dict(q.model_dump(), plan=3, state=8, completed=["item_0","item_1"], believed=True,
                proposal=candidate["proposalId"],
                actions=[[t["taskInstanceId"], t["taskId"], t["eventId"]]
                         for p in candidate["remainingRoute"]["stops"] for t in p["tasks"]])
    snap = a7.Snapshot(**data)
    plan, memories, delta = a7.branch(snap)
    assert len(plan["rows"]) == 2 and not memories.disclosed
    assert set(memories.facts) == {"seen","trusted"}
    assert len(delta["changed"]) == 3 and "event_3" in delta["dropped"]
    for patch in (dict(state=9),dict(plan=2),dict(run="d"*32),dict(believed=False),
                  dict(actions=[]),dict(completed=[]),dict(role="信使")):
        with pytest.raises(HTTPException):
            a7.branch(snap.model_copy(update=patch))


def test_model_timeout_preserves_request(monkeypatch):
    q = setup_request()
    before = a7.context(q).model_dump_json()
    def fail(*args):
        raise TimeoutError()
    monkeypatch.setattr(a7,"render",fail)
    with pytest.raises(HTTPException) as e:
        a7.start(q)
    assert e.value.status_code == 503
    assert a7.context(q).model_dump_json() == before


def test_cache_per_run(monkeypatch):
    calls = []
    def render(q,*args):
        calls.append(q.run)
        return {"opening":"fixture"}
    monkeypatch.setattr(a7,"render",render)
    a7.initial.cache_clear()
    try:
        a=setup_request()
        b=a.model_copy(update={"run":"d"*32})
        for q in [a,a,b]:
            assert a7.start(q)["base"]["tripId"]==q.run
        assert calls == [a.run,b.run]
    finally:
        a7.initial.cache_clear()


def test_reply_does_not_expose_field_names(monkeypatch):
    class Stub:
        def call(self, prompt, **options):
            assert "留白" in prompt and "focus" not in prompt
            return {"content": '{"line":"选 focus 构图"}'}, {}
    monkeypatch.setattr(a7,"Chat",Stub)
    with pytest.raises(HTTPException) as exc:
        a7.feedback(setup_request())
    assert exc.value.status_code==422

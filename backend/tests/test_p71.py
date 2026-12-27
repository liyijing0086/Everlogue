"""P7.1: preserve the last acknowledged A8 observation on failures."""
from threading import Timer

import pytest
from fastapi import HTTPException

from backend.agents import a8
from backend.tests.test_a8 import begin, step, uid


@pytest.fixture
def send(monkeypatch):
    monkeypatch.setattr(a8, "sessions", {})
    return begin(monkeypatch)


@pytest.fixture
def ready(send):
    step(send)
    step(send, "NEXT")
    step(send)
    return send


def test_failed_recap_can_retry_without_advancing(send, monkeypatch):
    before = send("resume")
    real = a8.handle

    def fail(item, *args):
        if getattr(item, "early", False):
            raise TimeoutError()
        return real(item, *args)

    with monkeypatch.context() as patch:
        patch.setattr(a8, "handle", fail)
        with pytest.raises(HTTPException):
            send("finish")
    assert send("resume") == before
    assert send("finish")["phase"] == "end"


def test_stale_accept_does_not_commit_new_preview(ready):
    first = ready("adjust")
    ready("decline")
    new = ready("adjust")
    with pytest.raises(HTTPException) as exc:
        ready("accept", first["version"])
    assert exc.value.status_code == 409 and ready("resume") == new
    cmd = uid()
    result = ready("accept", command=cmd)
    assert ready("accept", new["version"], command=cmd) == result


def test_hint_alone_is_not_a_visited_station(send):
    step(send, "HINT")
    assert send("finish")["card"]["summary"]["stations"] == "尚未互动"


@pytest.mark.parametrize("fault", ["choice", "budget", "base", "timeout"])
def test_untrusted_repair(ready, monkeypatch, fault):
    before = ready("resume")
    real = a8.a7.propose

    def altered(q):
        if fault == "timeout":
            raise TimeoutError()
        data = real(q)
        candidate = data["candidate"]
        if fault == "choice":
            candidate["repair"]["preservedConsequences"] = {}
        elif fault == "budget":
            candidate["preview"]["totalMinutes"] = 31
        else:
            candidate["base"]["tripId"] = uid()
        return data

    monkeypatch.setattr(a8.a7, "propose", altered)
    with pytest.raises(HTTPException) as exc:
        ready("adjust")
    assert exc.value.status_code == (504 if fault == "timeout" else 409)
    assert ready("resume") == before


def test_busy_session_has_bounded_wait(send, monkeypatch):
    before = send("resume")
    item = a8.sessions[before["trip"]]
    monkeypatch.setattr(a8, "LOCK_SECONDS", .01, raising=False)
    item.lock.acquire()
    timer = Timer(1, item.lock.release)
    timer.start()
    try:
        with pytest.raises(HTTPException) as exc:
            send("resume")
        assert exc.value.status_code == 503
    finally:
        timer.join()
    assert send("resume") == before

def test_last_next_failure_keeps_receipt(send, monkeypatch):
    from backend.agents import a47

    item = a8.sessions[send("resume")["trip"]]
    while item.cursor < len(item.proposal["rows"]) - 1:
        step(send)
        step(send, "NEXT")
    before = step(send)
    with monkeypatch.context() as patch:
        patch.setattr(a47, "finish", lambda *args: (_ for _ in ()).throw(TimeoutError()))
        with pytest.raises(HTTPException):
            step(send, "NEXT")
    assert send("resume") == before
    assert step(send, "NEXT")["phase"] == "end"


def test_invalid_decision_does_not_change_progress(ready):
    previous = ready("resume")
    with pytest.raises(HTTPException):
        ready("decline")
    assert ready("resume") == previous

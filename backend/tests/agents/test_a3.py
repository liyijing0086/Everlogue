"""Android development API stays separate from production planning and progress."""
import pytest
from fastapi.testclient import TestClient

from backend.a3_api import build_app
from backend.agents.android_flow import AndroidFlow, task_style
from backend.agents.narrative import Setup
from backend.tests.agents.test_journey import ChatFixture


def test_diverse_seeded_compatible_route():
    flow = AndroidFlow(None, seed=28)
    setup = Setup(theme="romance", role="scholar", start="duanqiao", minutes=60, nick="西湖旅人")
    stops = flow.stops_for(setup)
    assert len(stops) == 3
    assert len({task_style(flow.catalogue.tasks_by_id[s.task]) for s in stops}) == 3
    assert stops == flow.stops_for(setup)
    assert all(flow.check_stop(setup, s) is None for s in stops)


def test_android_confirm_resume_and_review(tmp_path, monkeypatch):
    # This flow specifically exercises PHOTO submission. Other seeds can select EXPLORE.
    monkeypatch.setattr("backend.a3_api.randbits", lambda bits: 0)
    chat = ChatFixture()
    app = TestClient(build_app(lambda: chat, tmp_path))
    items = app.get("/a3/catalog").json()
    assert len(items["themes"]) == 3 and len(items["roles"]) == 6
    p = app.post("/a3/preview", json={"theme":"romance","role":"scholar","minutes":30,"start":"duanqiao"})
    assert p.status_code == 200, p.text
    data = p.json()
    assert data["prologue"] is None
    path = "/a3/session/" + data["token"]
    client_rev = 0
    def command(action, **fields):
        nonlocal client_rev
        r = app.post(path, json={"rev": client_rev, "action": action, **fields})
        assert r.status_code == 200, r.text
        result = r.json()
        client_rev = result["rev"]
        return result
    command("confirm")
    assert app.post(path,json={"rev":0,"action":"arrive"}).status_code == 409
    arrived = command("arrive")
    assert arrived["guide"]["style"] == "PHOTO"
    command("accept")
    command("submit", text="我看见桥面在偏左一侧，桥下湖面占据画面的三分之二。")
    command("share", text="桥下湖面出现一线浅光。")
    assert command("close")["visited"] == ["duanqiao"]
    after = command("arrive")
    assert after["opening"]
    assert any(p.get("publicTravelJournal") for p in chat.inputs)
    adjusted = command("adjust", text="我只剩30分钟了。")
    assert adjusted["pending"]
    command("apply")
    ended = command("finish")
    assert ended["recap"]["formalEndingId"] is None
    assert ended["recap"]["visited"] == ended["visited"]
    assert app.get(path).json() == ended


def test_bad_requests_do_not_echo_media(tmp_path):
    app = TestClient(build_app(ChatFixture, tmp_path))
    r = app.post("/a3/session/not-a-token", json={"rev": -1, "action": "submit", "encoded": "sensitive"})
    assert r.status_code == 422 and "sensitive" not in r.text

def test_creative_review_rejects_unverified_attribution(monkeypatch):
    from backend.agents.journey import JourneyFlow
    from backend.agents.journey_types import Assessment
    from backend.agents.narrative import GenerationError

    flow = AndroidFlow(None)
    flow.calls.append({"status": "ok"})
    sample = flow.catalogue.tasks_by_id["task_wish"]
    def draft(self, *args):
        return Assessment(achieved=True, evidence="湖上孤舟", feedback="按旧题题诗", nextBeat="继续"), {}
    monkeypatch.setattr(JourneyFlow, "_assess", draft)
    with pytest.raises(GenerationError):
        flow._assess(None, sample, "湖上孤舟", "photo")
    assert flow.calls[-1]["validation"] == "unverified_attribution"

import pytest
from fastapi.testclient import TestClient

from backend.agents import t1, a4_mapping
from backend.api.plan import PlanSource, plan_source, _failure, _problem
from backend.joint_api import app
from backend.tests import plan_http_smoke
from backend.tests.test_joint import data, plan, root, small


@pytest.fixture
def selection(plan):
    return dict(theme=plan.themeId, role=plan.roleId, start=plan.startPlaceId, end=plan.endPlaceId,
                startTime=plan.startTime.isoformat(), minutes=plan.budgetMinutes, preferences=plan.preferences)


@pytest.fixture
def source(root, small, plan, monkeypatch):
    src = PlanSource(root, plan.base.scenePackId, plan.base.scenePackVersion)
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: src)
    return src


def test_request_and_chapters(selection, source, plan):
    req = t1.convert(t1.Selection(**selection), source)
    assert req.base.planVersion == req.base.stateVersion == 0
    assert req == plan.model_copy(update={"base": req.base})
    result = t1.resolve(req, source, "SYNTHETIC")
    assert result.public() == dict(source="SYNTHETIC", totalMinutes=27, placeIdsInOrder=["p1", "p4"])
    assert result.proposal.details.endWalkMinutes == 3
    assert result.proposal.details.status == "OPTIMAL"
    chapters = result.chapters()
    assert [a.taskInstanceId for c in chapters for a, e in c["actions"]] == ["item_0", "item_1", "item_2"]
    assert chapters[1]["actions"][0][1].requires == ["fact6"]
    assert chapters[0]["story"] == "story0"
    assert req.base == result.proposal.base


@pytest.mark.parametrize("change", [dict(startTime="2026-12-21T10:00:00"), dict(base={}),
                                    dict(scenePackId="mine"), dict(minutes=0)])
def test_bad_selection(selection, source, change):
    with TestClient(app) as client:
        assert client.post("/a4/preview", json=selection | change).json()["code"] == "INVALID_REFERENCE"


@pytest.mark.parametrize("kind,code", [("version", "STALE_VERSION"), ("timing", "INVALID_RESPONSE"),
                                      ("proof", "INVALID_RESPONSE"), ("route", "INVALID_RESPONSE"),
                                      ("invalid", "INVALID_RESPONSE")])
def test_candidate_fail_closed(source, selection, monkeypatch, kind, code):
    original = t1.plan

    def corrupt(body, src):
        response = original(body, src)
        p = response.candidate
        if kind == "version":
            p.base = p.base.model_copy(update={"stateVersion": 5})
        elif kind == "proof":
            p.details.evidence[0].produces = ["fake"]
        elif kind == "timing":
            p.details.endPlaceId = "p0"
        elif kind == "route":
            p.remainingRoute.stops[0].tasks[0].taskId = "fake"
        else:
            return {}
        return response

    monkeypatch.setattr(t1, "plan", corrupt)
    with TestClient(app) as client:
        assert client.post("/a4/preview", json=selection).json()["code"] == code


@pytest.mark.parametrize("status,code", [(504, "TIMEOUT"), (409, "BUDGET_EXCEEDED"),
                                         (409, "CAUSAL_GAP"), (500, "MODEL_INVALID"),
                                         (503, "DATA_ERROR"), (503, "DATA_NOT_READY"),
                                         (503, "NETWORK_ERROR")])
def test_failure(source, selection, monkeypatch, status, code):
    calls = []

    def fail(body, src):
        calls.append(body)
        if code == "NETWORK_ERROR":
            raise ConnectionError()
        if code in ("MODEL_INVALID", "DATA_ERROR", "DATA_NOT_READY"):
            return _problem(status, code, "secret")
        return _failure(status, code, "plan", "secret")

    monkeypatch.setattr(t1, "plan", fail)
    with TestClient(app) as client:
        r = client.post("/a4/preview", json=selection)
        assert r.status_code == status and r.json()["code"] == code
        assert "secret" not in r.text and len(calls) == (2 if code == "TIMEOUT" else 1)


def test_loopback(source, selection, monkeypatch):
    monkeypatch.setattr(plan_http_smoke, "app", app)
    with plan_http_smoke.localhost() as client:
        assert client.get("/health").status_code == 200
        assert client.get("/a3/catalog").json()["t1Available"]
        assert client.post("/a3/preview", json={}).status_code == 422
        r = client.post("/a4/preview", json=selection)
        assert r.json() == dict(source="SYNTHETIC", totalMinutes=27, placeIdsInOrder=["p1", "p4"])
        monkeypatch.delitem(app.dependency_overrides, plan_source)
        real = dict(theme="romance", role="scholar", start="duanqiao", end="qingbo_gate",
                    minutes=90, startTime="2026-12-23T09:00:00+08:00")
        r = client.post("/a4/preview", json=real)
        assert r.json()["source"] == "T1"
        assert r.status_code == 200 or r.json()["code"] in ("DATA_NOT_READY", "CAUSAL_GAP", "BUDGET_EXCEEDED")
        print("official", r.status_code, r.json())


def test_mapping_and_bridge():
    report = a4_mapping.audit()
    assert all(row["linked"] for row in report["bridgeAudit"])
    assert len(report["tasks"]) == report["counts"]["taskLinks"] == 40
    assert len(report["events"]) == 45
    assert all(row["paths"] for row in report["events"].values())
    assert not any("culture.json" in i for i in report["issues"])
    assert "task_token" in a4_mapping.render(report)


def test_mapping_detects_bad_references(monkeypatch):
    raw = a4_mapping.load()
    raw["taskLinks"].append(raw["taskLinks"][0])
    raw["events"][0]["themeIds"] = ["unknown"]
    raw["stations"][0]["npcId"] = "missing"
    monkeypatch.setattr(a4_mapping, "load", lambda _: raw)
    result = a4_mapping.audit()
    assert any("duplicate" in i for i in result["issues"])
    assert any("unreachable" in i for i in result["issues"])
    assert not result["bridgeAudit"][0]["linked"]


def test_timeout_once_then_real_solution(source, selection, monkeypatch):
    original = t1.plan
    attempts = []

    def slow(body, src):
        attempts.append(body.base.tripId)
        if len(attempts) == 1:
            raise TimeoutError()
        return original(body, src)

    monkeypatch.setattr(t1, "plan", slow)
    with TestClient(app) as client:
        assert client.post("/a4/preview", json=selection).json()["totalMinutes"] == 27
    assert len(attempts) == 2 and len(set(attempts)) == 1


def test_unknown_station_is_not_data_gap():
    with TestClient(app) as client:
        r = client.post("/a4/preview", json=dict(theme="romance", role="scholar", start="made_up",
                        end="qingbo_gate", minutes=90, startTime="2026-12-23T09:00:00+08:00"))
    assert r.status_code == 422 and r.json()["code"] == "INVALID_REFERENCE"

"""Joint ASGI + A graph + real T2. Model transport replaced at the chat boundary."""
import json
import os
from pathlib import Path

import httpx
import pytest
from fastapi.testclient import TestClient

from backend import joint_api
from backend.api import adjustment
from backend.api.plan import PlanSource, plan_source
from backend.services.llm.chat import Chat
from backend.tests.test_replan_api import context, state, root, data, scenario, story, write

TEXT = "我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事。"
PATH = "/a4/v2/adjust"


@pytest.fixture
def host(context, state, root, monkeypatch):
    app = joint_api.app
    monkeypatch.delenv("EVERLOGUE_ADJUST_ONLINE", raising=False)
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: PlanSource(root, "fixture_lake"))
    body = dict(text=TEXT, base=state.snapshot.request.base.model_dump())
    with TestClient(app) as client:
        yield client, body


def test_joint_adjust(host, context, monkeypatch):
    client, body = host
    before = context.read_bytes()
    calls = []

    def call(self, prompt, **kwargs):
        calls.append(prompt)
        if len(calls) == 1:
            return {"content": "bad"}, {}
        return {"content": json.dumps(dict(skipNext=True, replacePlace=True, continueStory=True,
                                            remainingMinutes=30))}, {}

    monkeypatch.setenv("EVERLOGUE_ADJUST_ONLINE", "1")
    monkeypatch.setattr(Chat, "__init__", lambda self: None)
    monkeypatch.setattr(Chat, "call", call)
    result = client.post(PATH, json=body)
    assert result.status_code == 200, result.text
    record = result.json()
    assert record["trace"]["gapCount"] > 0
    assert record["trace"]["deltaMinutes"] == -5
    assert record["requiresConfirmation"] and len(calls) == 2
    assert record["trace"]["skipStopIds"] == ["s2"]
    assert record["trace"]["remainingMinutes"] == 30
    assert record["candidate"]["preview"]["totalMinutes"] == 27
    assert "SUBSTITUTE" in record["trace"]["changes"]
    assert context.read_bytes() == before
    assert TEXT not in result.text
    reference = json.loads(Path("backend/tests/fixtures/p34/exchange.json").read_bytes())
    expected = reference["response"]["candidate"]
    pick = lambda c: [(stop["placeId"], [(task["eventId"], task["taskId"]) for task in stop["tasks"]])
                      for stop in c["remainingRoute"]["stops"]]
    assert pick(record["candidate"]) == pick(expected)
    assert record["candidate"]["base"] == expected["base"]
    assert record["candidate"]["endingId"] == expected["endingId"]
    assert record["trace"]["traceId"] and record["trace"]["writes"] == 0


@pytest.mark.parametrize("failure", [TimeoutError, httpx.ReadTimeout, ValueError, None])
def test_recovery(host, context, monkeypatch, failure):
    client, body = host
    before = context.read_bytes()
    attempts = []

    def broken(text, correction=False):
        attempts.append(correction)
        if failure:
            raise failure("redacted")
        return None, {}

    monkeypatch.setitem(joint_api.app.dependency_overrides, adjustment.parser, lambda: broken)
    assert client.post(PATH, json=body | {"text": " "}).status_code == 422
    assert client.post(PATH, json=body | {"visitedStopIds": ["s2"]}).status_code == 422
    assert client.post(PATH, json=body | {"base": body["base"] | {"stateVersion": 8}}).status_code == 409
    assert not attempts
    response = client.post(PATH, json=body | {"text": "暂时休息"})
    assert response.status_code == 409 and "candidate" not in response.json()
    assert attempts == [False, True]
    assert client.post(PATH, json=body).status_code == 200
    assert context.read_bytes() == before


def test_exhausted_tool_timeout_and_conflict_correction(host, context, monkeypatch):
    client, body = host
    before = context.read_bytes()
    real = adjustment.review
    attempts = []

    def timeout(*args, **kwargs):
        attempts.append(1)
        raise TimeoutError()

    monkeypatch.setattr(adjustment, "review", timeout)
    response = client.post(PATH, json=body)
    assert response.json()["code"] == "TIMEOUT"
    assert len(attempts) == 2
    assert context.read_bytes() == before

    feedback = []

    def injection(base, conflict):
        feedback.append(conflict)
        if conflict is None:
            return json.dumps(base | {"citedFactIds": ["heard"]})
        assert conflict["code"] == "EVIDENCE_REQUIRED"
        assert "removeCitation" in conflict["allowedChanges"]
        return json.dumps(base)

    monkeypatch.setattr(adjustment, "review", real)
    monkeypatch.setitem(joint_api.app.dependency_overrides, adjustment.proposal_editor, lambda: injection)
    fixed = client.post(PATH, json=body)
    assert fixed.status_code == 200 and fixed.json()["trace"]["writes"] == 0
    print("P45", json.dumps(fixed.json()["trace"], ensure_ascii=False))
    assert len(feedback) == 2
    assert fixed.json()["trace"]["calls"] == ["EVIDENCE_REQUIRED", "VALID"]
    assert fixed.json()["dialogue"]["knownFacts"] == []
    assert context.read_bytes() == before


def test_invalidated_context(host, context, monkeypatch):
    client, body = host
    original = adjustment.read_context
    reads = iter([original(), None])
    monkeypatch.setattr(adjustment, "read_context", lambda: next(reads))
    response = client.post(PATH, json=body)
    assert response.json()["code"] == "STALE_VERSION"
    assert "candidate" not in response.json()

def test_no_legal_correction(host, context, monkeypatch):
    client, body = host
    before = context.read_bytes()
    seen = []

    def repeat(base, conflict):
        seen.append(conflict)
        return json.dumps(base | {"citedFactIds": ["heard"]})

    monkeypatch.setitem(joint_api.app.dependency_overrides, adjustment.proposal_editor, lambda: repeat)
    response = client.post(PATH, json=body)
    assert response.status_code == 409
    assert response.json()["trace"]["calls"] == ["EVIDENCE_REQUIRED"] * 2
    assert len(seen) == 2 and "candidate" not in response.json()
    assert context.read_bytes() == before

def test_offline_rule_and_missing_context(host, context, monkeypatch):
    client, body = host
    monkeypatch.delenv("EVERLOGUE_ADJUST_ONLINE", raising=False)
    record = client.post(PATH, json=body).json()
    assert record["trace"]["intentSource"] == "rule"
    assert record["trace"]["calls"] == ["VALID"]
    assert record["requiresConfirmation"]
    monkeypatch.delenv("EVERLOGUE_REPAIR_CONTEXT")
    assert client.post(PATH, json=body).status_code == 503


def test_content_drift(host, monkeypatch):
    client, body = host

    def changed(text, correction=False):
        monkeypatch.setattr(adjustment, "fingerprint", lambda source: b"new-version")
        return adjustment.intent_parser(text)

    monkeypatch.setitem(joint_api.app.dependency_overrides, adjustment.parser, lambda: changed)
    result = client.post(PATH, json=body)
    assert result.json()["code"] == "STALE_VERSION"
    assert "candidate" not in result.json()


@pytest.mark.skipif(os.getenv("EVERLOGUE_ADJUST_ONLINE") != "1",
                    reason="explicit live intent opt-in required")
def test_live_intent_only(host, context, monkeypatch):
    monkeypatch.setenv("EVERLOGUE_ADJUST_ONLINE", "1")
    client, body = host
    before = context.read_bytes()
    response = client.post(PATH, json=body)
    assert response.status_code == 200
    trace = response.json()["trace"]
    assert trace["intentSource"] == "model"
    assert trace["remainingMinutes"] == 30 and trace["calls"] == ["VALID"]
    assert context.read_bytes() == before

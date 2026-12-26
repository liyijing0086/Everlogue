"""P4.4 offline host with real T1/T2 and synthetic content."""
import json

import pytest

from backend.agents.adapters.planning import tool_request
from backend.api.agent_tools import review
from backend.api.plan import PlanSource
from backend.tests.test_joint import data, plan, root, small
from backend.tests.test_replan_api import context, scenario, state, story, change, write


@pytest.fixture
def call(plan, root, small):
    def run(**fields):
        return review(json.dumps(dict(tool="plan", base=plan.base.model_dump()) | fields),
                      request=tool_request(plan), source=PlanSource(root, plan.base.scenePackId),
                      current=lambda: plan.base)
    return run


def test_correct_and_recheck(call, plan):
    before = plan.model_dump_json()
    initial = call()
    assert initial.public()["preview"]["totalMinutes"] == 27
    assert "projectedFactIds" not in str(initial.public())
    p = initial.candidate.candidate
    route = p.remainingRoute.model_dump()
    assert call(route=route, endingId=p.endingId).candidate
    assert call(route=route, endingId="fake").feedback.field == "endingId"
    invalid = dict(stops=[route["stops"][-1]])
    gap = call(route=invalid, endingId=p.endingId)
    assert gap.feedback.code == "CAUSAL_GAP"
    assert "event12" in gap.feedback.relatedIds and "fact6" not in str(gap.public())
    assert call(route=route, endingId=p.endingId).candidate
    route["stops"][0]["tasks"][0]["taskId"] = "fake"
    assert call(route=route, endingId=p.endingId).feedback.code == "INVALID_REFERENCE"
    assert plan.model_dump_json() == before


def test_limits(call, plan):
    assert call(tool="submitTaskResult").feedback.code == "FORBIDDEN_OPERATION"
    assert call(visitedStopIds=["s0"]).feedback.field == "visitedStopIds"
    assert call(citedFactIds=["secret"]).feedback.code == "EVIDENCE_REQUIRED"
    assert call(base=plan.base.model_dump() | {"stateVersion": 1}).feedback.code == "STALE_VERSION"
    valid = call().candidate.candidate
    route = valid.remainingRoute.model_dump()
    route["stops"].append(dict(stopId="extra", placeId="p1", tasks=[]))
    assert call(route=route, endingId=valid.endingId).feedback.code == "BUDGET_EXCEEDED"
    plan.budgetMinutes = 26
    assert call().feedback.code == "BUDGET_EXCEEDED"


def test_skip_and_repair(context, state, root):
    before = context.read_bytes()
    base = state.snapshot.request.base
    request = change(state, skip=["s2"])
    def run(**fields):
        return review(json.dumps(dict(tool="replan", base=base.model_dump()) | fields),
                      request=tool_request(request), source=PlanSource(root, "fixture_lake"),
                      current=lambda: base, visible=frozenset({"trusted", "heard"}))
    original = run(citedFactIds=["trusted"])
    assert original.public()["preview"]["totalMinutes"] == 27
    assert "trusted" not in str(original.public())
    candidate = original.candidate.candidate
    assert run(route=candidate.remainingRoute.model_dump(), endingId=candidate.endingId).candidate
    forged = candidate.remainingRoute.model_dump()
    forged["stops"][0]["tasks"][0]["taskInstanceId"] = "forged"
    assert run(route=forged, endingId=candidate.endingId).feedback
    assert run(citedFactIds=["heard"]).feedback.code == "EVIDENCE_REQUIRED"
    assert run(snapshot={"visitedStopIds": ["s2"]}).feedback.code == "FORBIDDEN_OPERATION"
    request.snapshot.acquiredFactIds.append("fake")
    assert run().feedback.code == "INVALID_REFERENCE"
    assert context.read_bytes() == before


def test_expired_during_call_and_denied_visibility(plan, small, root):
    versions = iter([plan.base, plan.base.model_copy(update={"stateVersion": 1})])
    raw = json.dumps(dict(tool="plan", base=plan.base.model_dump()))
    result = review(raw, request=tool_request(plan), source=PlanSource(root, plan.base.scenePackId),
                    current=lambda: next(versions))
    assert result.feedback.code == "STALE_VERSION"
    assert result.candidate is None


def test_duplicate_fields_and_hidden_snapshot(call, plan, root):
    result = review('{"tool":"commit","tool":"plan"}', request=tool_request(plan),
                    source=PlanSource(root, plan.base.scenePackId), current=lambda: plan.base)
    assert result.feedback.code == "INVALID_REFERENCE"
    assert call(route={"stops": [], "visitedStopIds": ["s0"]}, endingId="end0").feedback
    assert call(citedFactIds=["fact6"]).feedback.code == "EVIDENCE_REQUIRED"


def test_private_acquired_fact_and_failed_replay(context, state, root, monkeypatch):
    from backend.planner.checker import RouteChecker

    base = state.snapshot.request.base
    request = change(state, skip=["s2"])
    raw = dict(tool="replan", base=base.model_dump())
    kwargs = dict(request=tool_request(request), source=PlanSource(root, "fixture_lake"),
                  current=lambda: base)
    denied = review(json.dumps(raw | {"citedFactIds": ["trusted"]}), **kwargs)
    assert denied.feedback.code == "EVIDENCE_REQUIRED"
    assert "trusted" not in str(denied.public())
    monkeypatch.setattr(RouteChecker, "check_proposal", lambda *args: dict(
        valid=False, code="CAUSAL_GAP", eventId="event_4", missingByGroup=[["private"]]))
    refused = review(json.dumps(raw), **kwargs)
    assert refused.feedback.code == "CAUSAL_GAP"
    assert refused.candidate is None and "private" not in str(refused.public())

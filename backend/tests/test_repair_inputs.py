import json
from pathlib import Path

import pytest
from pydantic import ValidationError

from backend.agents.adapters.planning import replan
from backend.models.planning import CandidateResult, PlanRequest
from backend.repair.inputs import CommittedState, normalize

ROOT = Path(__file__).parent / "fixtures"
SAMPLE = json.loads((ROOT / "p31/disturbances.json").read_text("utf8"))


@pytest.fixture
def state():
    return CommittedState.model_validate_json(json.dumps(SAMPLE["state"]))


def change(state, minutes=30, skip=(), refused=()):
    return replan(state.snapshot, place=state.currentPlaceId, now=state.currentTime.isoformat(),
                  minutes=minutes, skip=list(skip), refused=list(refused))


@pytest.mark.parametrize("case", SAMPLE["cases"], ids=lambda c: c["name"])
def test_four_disturbances(state, case):
    action = change(state, case["remainingMinutes"], case["skipStopIds"],
                    case["refusedTaskInstanceIds"])
    before = state.model_dump_json(), action.model_dump_json()
    result = normalize(state, action)
    work = result.remaining
    assert result.history.read().model_dump_json() == before[0]
    assert result.history.matches(state)
    assert (state.model_dump_json(), action.model_dump_json()) == before
    assert [s.stopId for s in work.futureStops] == case["expectedStops"]
    assert work.pendingAtVisited[0].tasks[0].taskInstanceId == "item_2"
    assert work.futureStops[-1].tasks[0].taskInstanceId == "item_4"
    assert work.refusedTaskInstanceIds == case["refusedTaskInstanceIds"]
    assert work.skipStopIds == case["skipStopIds"]
    assert work.shortenedByMinutes == 55 - case["remainingMinutes"]
    assert work.request.budgetMinutes == case["remainingMinutes"]
    assert work.request.startPlaceId == "p1" and work.request.endPlaceId == "p4"
    assert work.request.startTime == state.currentTime
    assert work.request.base == state.snapshot.request.base
    assert work.acquiredFactIds == ["seen", "trusted"]
    assert work.selectedChoiceIds == ["believe"]
    assert work.consequencesByChoice == {"believe": ["preserve_trust"]}


def test_deep_isolation_and_empty_remainder(state):
    result = normalize(state, change(state, skip=["s2", "s3"], refused=["item_2"]))
    assert not result.remaining.futureStops and not result.remaining.pendingAtVisited
    result.remaining.request.base.stateVersion += 1
    result.remaining.consequencesByChoice["believe"].clear()
    result.history.read().results.clear()
    assert result.history.matches(state)
    state.results[0].result.assetId = "changed"
    assert not result.history.matches(state)
    assert result.history.read().results[0].result.assetId == "fixture_0"


@pytest.mark.parametrize("field,value", [
    ("tripId", "other"), ("planVersion", 3), ("stateVersion", 8),
    ("scenePackId", "other"), ("scenePackVersion", 9)])
def test_wrong_base(state, field, value):
    action = change(state)
    setattr(action.snapshot.request.base, field, value)
    with pytest.raises(ValueError, match="STALE_VERSION"):
        normalize(state, action)


@pytest.mark.parametrize("field,value", [
    ("skipStopIds", ["s0"]), ("refusedTaskInstanceIds", ["item_1"]),
    ("remainingMinutes", 56), ("currentPlaceId", "p3")])
def test_invalid_change(state, field, value):
    action = change(state)
    setattr(action, field, value)
    with pytest.raises(ValueError):
        normalize(state, action)


def test_bad_history_and_forged_fact(state):
    action = change(state)
    action.snapshot.acquiredFactIds.append("future")
    with pytest.raises(ValueError, match="snapshot"):
        normalize(state, action)
    for invalid in (dict(results=[]), dict(results=state.results * 2),
                    dict(consequencesByChoice={})):
        with pytest.raises(ValidationError):
            normalize(state.model_copy(update=invalid), change(state))
    state.results[0].stopId = "s1"
    with pytest.raises(ValidationError):
        normalize(state, change(state))


def test_p24_projections_are_never_granted():
    record = json.loads((ROOT / "p24/exchange.json").read_text("utf8"))
    proposal = CandidateResult.model_validate(record["response"]).candidate
    assert proposal.projectedFactIds
    plan = PlanRequest.model_validate_json(json.dumps(record["request"]))
    plan.base.planVersion = plan.base.stateVersion = 1
    state = CommittedState(
        snapshot=dict(request=plan, route=proposal.remainingRoute,
                      currentStopId=proposal.remainingRoute.stops[0].stopId,
                      acquiredFactIds=[], selectedChoiceIds=[], visitedStopIds=[],
                      completedTaskInstanceIds=[]),
        currentTime=plan.startTime, currentPlaceId=plan.startPlaceId,
        remainingMinutes=plan.budgetMinutes, results=[], consequencesByChoice={})
    work = normalize(state, change(state)).remaining
    assert work.acquiredFactIds == []
    assert work.futureStops == proposal.remainingRoute.stops

"""P0.4 consumer checks. No solver, HTTP route or persistence implementation."""

import json
from pathlib import Path

import pytest
from pydantic import ValidationError

from backend.models.planning import (
    CandidateResult, Catalog, ConfirmCommand, Confirmed, Event, EventChoice, Ending,
    Failure, PlanRequest, ReplanRequest, Route, TaskTemplate, ToolRequest, Versions,
)

FIXTURES = Path(__file__).parent / "fixtures" / "p04"


def read(name):
    return json.loads((FIXTURES / f"{name}.json").read_text(encoding="utf-8"))


def round_trip(model, payload):
    decoded = model.model_validate_json(json.dumps(payload))
    assert json.loads(decoded.model_dump_json()) == payload
    return decoded


def test_story_event_choices_and_and_ending_are_valid():
    event = Event(eventId="e1", placeIds=["p1"], taskIds=["t1"], roleIds=["r1"],
                  requiresAny=[], producesFactIds=[], excludesEventIds=[],
                  choices=[EventChoice(choiceId="c1", label="甲", producesFactIds=["f1"]),
                           EventChoice(choiceId="c2", label="乙", producesFactIds=["f2"])])
    ending = Ending(endingId="end1", storyId="s1", requiresAny=[], requiredFactIds=["f1", "f2"])
    assert [c.choiceId for c in event.choices] == ["c1", "c2"]
    assert ending.requiredFactIds == ["f1", "f2"]


def test_story_task_type_is_accepted_by_the_planner_contract():
    task = TaskTemplate(taskId="t_story", placeIds=["p1"], taskType="CHOICE",
                        completion="选择", resultType="CHOICE_EVIDENCE", estimatedMinutes=5,
                        allowedTagIds=[], allowedPhraseIds=[])
    assert task.resultType == "CHOICE_EVIDENCE"
    with pytest.raises(ValidationError):
        TaskTemplate(taskId="t_story", placeIds=["p1"], taskType="CHOICE",
                     completion="选择", resultType="CHOICE_EVIDENCE", estimatedMinutes=5,
                     allowedTagIds=["tag"], allowedPhraseIds=[])


@pytest.mark.parametrize("name,request_type,error", [
    ("plan", PlanRequest, "INVALID_REFERENCE"),
    ("replan", ReplanRequest, "BUDGET_EXCEEDED"),
    ("causal_gap", ReplanRequest, "CAUSAL_GAP"),
    ("tool", ToolRequest, "TIMEOUT"),
    ("confirm", ConfirmCommand, "STALE_VERSION"),
])
def test_exchange(name, request_type, error):
    cases = read(name)
    for outcome, case in cases.items():
        request = round_trip(request_type, case["request"])
        success = outcome == "success"
        if not success:
            failure = round_trip(Failure, case["response"])
            assert failure.error.code == error
            assert failure.error.retryable == (error == "TIMEOUT")
        if name == "confirm":
            assert request.proposal.model_dump(mode="json") == read("replan")["success"]["response"]["candidate"]
            assert request.matches_base(Versions.model_validate(case["local"])) == success
            if success:
                receipt = round_trip(Confirmed, case["response"])
                assert receipt.commandId == request.commandId
                assert receipt.committed.model_dump() == dict(
                    case["local"], planVersion=2, stateVersion=4
                )
            continue
        if name == "tool":
            assert request.arguments.model_dump(mode="json") == read(request.tool)["success"]["request"]
            request = request.arguments
        if not success:
            continue
        proposal = round_trip(CandidateResult, case["response"]).candidate
        if isinstance(request, PlanRequest):
            assert proposal.operation == "PLAN"
            assert proposal.base == request.base
            assert proposal.preview.totalMinutes <= request.budgetMinutes
        else:
            assert proposal.operation == "REPLAN"
            assert proposal.base == request.snapshot.request.base
            assert proposal.preview.totalMinutes <= request.remainingMinutes
            assert not set(request.skipStopIds).intersection(s.stopId for s in proposal.remainingRoute.stops)
            assert not set(request.snapshot.acquiredFactIds).intersection(proposal.projectedFactIds)
        assert set(proposal.preview.model_dump()) == {"summary", "totalMinutes", "placeIdsInOrder"}


def test_fixture_references_and_costs():
    catalog = round_trip(Catalog, read("catalog"))
    places = {p.placeId: p for p in catalog.places}
    tasks = {t.taskId: t for t in catalog.tasks}
    events = {e.eventId: e for e in catalog.events}
    facts = {f.factId for f in catalog.facts}
    edges = {(e.fromPlaceId, e.toPlaceId): e.minutes for e in catalog.edges}
    assert read("plan")["failure"]["request"]["endPlaceId"] not in places
    assert read("replan")["failure"]["request"]["remainingMinutes"] < edges["bridge", "market"]
    for rule in [*catalog.events, *catalog.endings]:
        for group in rule.requiresAny:
            assert set(group) <= facts
    for name in ("plan", "replan"):
        case = read(name)["success"]
        candidate = CandidateResult.model_validate(case["response"]).candidate
        assert candidate.endingId in {e.endingId for e in catalog.endings}
        assert set(candidate.projectedFactIds) <= facts
        here = case["request"].get("currentPlaceId", case["request"].get("startPlaceId"))
        minutes = 0
        for stop in candidate.remainingRoute.stops:
            if here != stop.placeId:
                minutes += edges[here, stop.placeId]
            here = stop.placeId
            minutes += places[here].visitMinutes
            for item in stop.tasks:
                template, event = tasks[item.taskId], events[item.eventId]
                assert here in template.placeIds and here in event.placeIds
                assert item.taskId in event.taskIds
                minutes += template.estimatedMinutes
        assert minutes == candidate.preview.totalMinutes


def test_distinct_instances_and_unknown_targets():
    payload = read("replan")["success"]["request"]
    stops = payload["snapshot"]["route"]["stops"]
    assert stops[0]["tasks"][0]["taskId"] == stops[1]["tasks"][0]["taskId"]
    ReplanRequest.model_validate_json(json.dumps(payload))
    with pytest.raises(ValidationError):
        ReplanRequest.model_validate_json(json.dumps(dict(payload, skipStopIds=["unknown"])))
    stops[1]["tasks"][0]["taskInstanceId"] = stops[0]["tasks"][0]["taskInstanceId"]
    with pytest.raises(ValidationError):
        Route.model_validate({"stops": stops})


@pytest.mark.parametrize("change", [
    {"budgetMinutes": 0}, {"budgetMinutes": "30"}, {"startTime": "2026-12-21T10:00:00"},
    {"acquiredFactIds": ["heard"]}, {"roleId": " "},
])
def test_invalid_input(change):
    payload = read("plan")["success"]["request"]
    with pytest.raises(ValidationError):
        PlanRequest.model_validate_json(json.dumps(payload | change))


@pytest.mark.parametrize("field", ["stateVersion", "planVersion"])
def test_stale_base(field):
    case = read("confirm")["success"]
    command = ConfirmCommand.model_validate(case["request"])
    assert command.matches_base(Versions.model_validate(case["local"]))
    case["local"][field] += 1
    assert not command.matches_base(Versions.model_validate(case["local"]))


def test_preview_and_rejection_do_not_change_input():
    case = read("replan")["success"]
    source = ReplanRequest.model_validate_json(json.dumps(case["request"]))
    response = CandidateResult.model_validate(case["response"])
    assert response.candidate.preview.totalMinutes == 12
    assert "heard" in response.candidate.projectedFactIds
    # Rejection discards the candidate. No confirmation command is emitted.
    del response
    assert source.model_dump(mode="json") == case["request"]
    assert "heard" not in source.snapshot.acquiredFactIds


def test_one_stop_can_host_multiple_instances():
    route = read("plan")["success"]["response"]["candidate"]["remainingRoute"]
    stop = route["stops"][0]
    stop["tasks"].append(dict(stop["tasks"][0], taskInstanceId="extra"))
    assert len(Route.model_validate(route).stops[0].tasks) == 2

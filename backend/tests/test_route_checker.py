"""P2.2 hand-calculated route. No production content is modified."""

from datetime import datetime

import pytest

from backend.models.planning import PlanRequest, Proposal, ReplanRequest, Route, Snapshot
from backend.planner.checker import RouteChecker
from backend.tests.test_content import data, root, write
from backend.tests.test_planning_contract import read


@pytest.fixture
def case(root, data):
    plan = PlanRequest.model_validate(read("plan")["success"]["request"] | dict(
        roleId="role0", themeId="theme0", startPlaceId="p2", endPlaceId="p3",
        startTime=datetime.fromisoformat("2026-12-21T10:00:00+08:00"), budgetMinutes=25))
    data["places"][0]["openingHours"] = "10:05-10:12"
    story = data["stories"][0]
    story["initialFactIds"] = ["fact12"]
    story["events"][1].update(placeIds=["p1"], taskIds=["task6"],
                              requiresAny=[["fact18"], ["fact0", "fact12"]])
    data["tasks"][6]["placeIds"] = ["p0", "p1"]
    story["endingRules"][0]["requiresAny"] = [["fact6"]]
    route = Route(stops=[dict(stopId=f"s{i}", placeId=f"p{i}", tasks=[
        dict(taskId=f"task{j}", taskInstanceId=f"i{i}", eventId=f"event{j}")])
        for i, j in enumerate((0, 6))])
    write(root, data)
    return plan, route


def test_story_catalog_with_unreachable_ending_is_rejected(case, root):
    plan, _ = case
    story = {
        "tasks": [{"taskInstanceId": "story_t1", "taskId": "task0", "placeId": "p0",
                   "taskType": "CHOICE", "options": [
                       {"text": "甲", "fact": "story_f1", "outcome": "后果"}]}],
        "ending": {"title": "结局", "required": ["story_f2"], "text": "后来"},
    }
    with pytest.raises(ValueError, match="story ending unreachable"):
        RouteChecker(plan.model_copy(update={"storyCatalog": story}), root)


def test_exact_budget_and_overrun(case, root):
    plan, route = case
    report = RouteChecker(plan, root).check(route, "end0")
    assert report["valid"] and report["totalMinutes"] == 25
    assert report["projectedFactIds"] == ["fact0", "fact6"]
    assert report["stops"][0]["waitMinutes"] == 2
    assert [s["elapsedMinutes"] for s in report["stops"]] == [12, 22]
    assert report["endWalkMinutes"] == 3
    plan.budgetMinutes -= 1
    error = RouteChecker(plan, root).check(route, "end0")
    assert error["code"] == "BUDGET_EXCEEDED" and error["overMinutes"] == 1


def test_full_window_and_overlap(case, root, data):
    plan, route = case
    data["places"][0]["openingHours"] = "10:05-10:11"
    write(root, data)
    error = RouteChecker(plan, root).check(route, "end0")
    assert error["code"] == "NO_WINDOW" and error["stopId"] == "s0"
    report = RouteChecker(plan, root, included_tasks=frozenset({("p0", "task0")})).check(route, "end0")
    assert report["stops"][0]["overlapMinutes"] == 2 and report["totalMinutes"] == 23


def test_missing_end_leg(case, root, data):
    plan, route = case
    place = data["places"][1]
    place["walkEdges"] = [e for e in place["walkEdges"] if e["toPlaceId"] != "p3"]
    write(root, data)
    error = RouteChecker(plan, root).check(route, "end0")
    assert error == dict(valid=False, code="NO_END_WALK", fromPlaceId="p1", endPlaceId="p3")


def test_no_future_facts_or_false_ending(case, root):
    plan, route = case
    checker = RouteChecker(plan, root)
    route.stops.reverse()
    error = checker.check(route, "end0")
    assert error["eventId"] == "event6" and error["missingByGroup"] == [["fact18"], ["fact0"]]
    route.stops.pop(0)
    error = checker.check(route, "end0")
    assert error["code"] == "NO_LEGAL_ENDING" and error["missingByGroup"] == [["fact6"]]
    assert checker.check(route, "unknown")["code"] == "UNKNOWN_ENDING"


@pytest.mark.parametrize("side", [0, 1])
def test_exclusion_in_either_direction(case, root, data, side):
    plan, route = case
    events = data["stories"][0]["events"]
    events[side]["excludesEventIds"] = [events[1-side]["eventId"]]
    write(root, data)
    error = RouteChecker(plan, root).check(route, "end0")
    assert error["code"] == "EXCLUSIVE_EVENTS" and error["conflicts"] == ["event0"]


def test_invalid_binding(case, root):
    plan, route = case
    plan.roleId = "role3"
    assert RouteChecker(plan, root).check(route, "end0")["code"] == "INVALID_BINDING"
    plan.roleId = "role0"
    route.stops[1].placeId = "p0"
    assert RouteChecker(plan, root).check(route, "end0")["code"] == "INVALID_BINDING"


def test_replan_applies_selected_choice_to_and_ending(case, root, data):
    plan, route = case
    story = data["stories"][0]
    story["facts"].append(dict(factId="choice_fact", acquisition="CHOICE", description="选择产生"))
    story["events"][0]["choices"] = [
        dict(choiceId="choice_a", label="甲", producesFactIds=["choice_fact"]),
        dict(choiceId="choice_b", label="乙", producesFactIds=[]),
    ]
    story["endingRules"][0]["requiredFactIds"] = ["choice_fact"]
    write(root, data)
    snap = Snapshot(request=plan, route=route, currentStopId="s0", visitedStopIds=["s0"],
                    acquiredFactIds=["fact0"], selectedChoiceIds=["choice_a"],
                    completedTaskInstanceIds=["i0"])
    req = ReplanRequest(snapshot=snap, currentPlaceId="p0", currentTime=plan.startTime,
                        remainingMinutes=13, skipStopIds=[], refusedTaskInstanceIds=[])
    remaining = Route(stops=route.stops[1:])
    assert RouteChecker(req, root).check(remaining, "end0")["valid"]
    snap.selectedChoiceIds = []
    assert RouteChecker(req, root).check(remaining, "end0")["code"] == "NO_LEGAL_ENDING"


def test_replan_is_read_only_and_checks_proposal(case, root):
    plan, route = case
    snap = Snapshot(request=plan, route=route, currentStopId="s0", visitedStopIds=["s0"],
                    acquiredFactIds=["fact0"], selectedChoiceIds=[], completedTaskInstanceIds=["i0"])
    req = ReplanRequest(snapshot=snap, currentPlaceId="p0", currentTime=plan.startTime,
                        remainingMinutes=13, skipStopIds=[], refusedTaskInstanceIds=[])
    before = req.model_dump_json()
    checker = RouteChecker(req, root)
    proposal = Proposal(proposalId="example", base=plan.base, operation="REPLAN",
                        preview=dict(summary="test", totalMinutes=13, placeIdsInOrder=["p1"]),
                        remainingRoute=Route(stops=route.stops[1:]), reason="test",
                        projectedFactIds=["fact6"], endingId="end0")
    assert checker.check_proposal(proposal)["valid"]
    proposal.preview.totalMinutes = 10
    assert checker.check_proposal(proposal)["code"] == "TOTAL_MISMATCH"
    proposal.preview.totalMinutes = 13
    proposal.projectedFactIds.append("fact18")
    assert checker.check_proposal(proposal)["code"] == "PROJECTION_MISMATCH"
    assert checker.check(route, "end0")["code"] == "BLOCKED_INSTANCE"
    assert req.model_dump_json() == before


def test_same_stop_order_and_dwell_counted_once(case, root, data):
    plan, route = case
    data["places"][0]["openingHours"] = "全天"
    data["stories"][0]["events"][1]["placeIds"] = ["p0"]
    write(root, data)
    route.stops[0].tasks.extend(route.stops.pop().tasks)
    checker = RouteChecker(plan, root)
    report = checker.check(route, "end0")
    assert report["totalMinutes"] == 3 + 5 + 4 + 3
    route.stops[0].tasks.reverse()
    assert checker.check(route, "end0")["code"] == "CAUSAL_GAP"


def test_exclusion_from_completed_history(case, root, data):
    plan, route = case
    data["stories"][0]["events"][0]["excludesEventIds"] = ["event6"]
    write(root, data)
    snap = Snapshot(request=plan, route=route, currentStopId="s0", visitedStopIds=["s0"],
                    acquiredFactIds=["fact0"], selectedChoiceIds=[], completedTaskInstanceIds=["i0"])
    req = ReplanRequest(snapshot=snap, currentPlaceId="p0", currentTime=plan.startTime,
                        remainingMinutes=13, skipStopIds=[], refusedTaskInstanceIds=[])
    remaining = Route(stops=route.stops[1:])
    assert RouteChecker(req, root).check(remaining, "end0")["code"] == "EXCLUSIVE_EVENTS"


def test_seconds_and_utc_conversion(case, root):
    plan, route = case
    plan.startTime = datetime.fromisoformat("2026-12-21T02:00:30+00:00")
    report = RouteChecker(plan, root).check(route, "end0")
    assert report["totalMinutes"] == 25 and report["stops"][0]["waitMinutes"] == 2
    plan.startTime = datetime.fromisoformat("2026-12-21T02:02:01+00:00")
    assert RouteChecker(plan, root).check(route, "end0")["code"] == "NO_WINDOW"

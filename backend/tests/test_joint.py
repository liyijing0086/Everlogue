"""Exhaustive small-instance oracle independent of the CP-SAT encoding."""

from datetime import datetime
from itertools import permutations, product

import pytest

from backend.models.planning import PlanRequest, Route
from backend.planner.checker import RouteChecker
from backend.planner.solver import Settings, Weights, solve
from backend.tests.test_content import data, root, write
from backend.tests.test_planning_contract import read


@pytest.fixture
def plan():
    return PlanRequest.model_validate(read("plan")["success"]["request"] | dict(
        themeId="theme0", roleId="role0", startPlaceId="p2", endPlaceId="p3",
        startTime=datetime.fromisoformat("2026-12-21T10:00:00+08:00"),
        preferences=["ink", "ink"], budgetMinutes=32))


@pytest.fixture
def small(root, data):
    story = data["stories"][0]
    data["stories"] = [story]
    story["events"] = story["events"][:3]
    story["facts"] = story["facts"][:3]
    story["endingRules"] = story["endingRules"][:1]
    story["endingRules"][0]["requiresAny"] = [["fact12"]]
    one, two, three = story["events"]
    one.update(placeIds=["p0", "p1"], taskIds=["task0", "task1"])
    two.update(placeIds=["p1"], taskIds=["task2"])
    three.update(placeIds=["p4"], taskIds=["task3"],
                 requiresAny=[["fact6"], ["fact0", "fact6"]])
    data["tasks"] = data["tasks"][:4]
    for i, (task, places) in enumerate(zip(data["tasks"], [["p0", "p1"], ["p0"], ["p1"], ["p4"]])):
        task.update(placeIds=places, substitutions=[], tags=["ink"] if i == 1 else [])
    data["tasks"][1]["estimatedMinutes"] = 4
    data["places"][4]["openingHours"] = "10:17-10:30"
    write(root, data)
    return data


def exhaustive(plan, root, weights):
    # Explicit independent domain: one optional event, two mandatory events.
    checker = RouteChecker(plan, root)
    options = {"event0": [("p0", "task0"), ("p1", "task0"), ("p0", "task1")],
               "event6": [("p1", "task2")], "event12": [("p4", "task3")]}
    values = []
    for ids in (["event6", "event12"], list(options)):
        for order in permutations(ids):
            for bindings in product(*(options[e] for e in order)):
                stops = []
                for i, (event, (place, task)) in enumerate(zip(order, bindings)):
                    if not stops or stops[-1]["placeId"] != place:
                        stops.append(dict(stopId=f"s{i}", placeId=place, tasks=[]))
                    stops[-1]["tasks"].append(dict(taskInstanceId=f"t{i}", taskId=task, eventId=event))
                report = checker.check(Route(stops=stops), "end0")
                if report["valid"]:
                    walk = sum(s["walkMinutes"] for s in report["stops"]) + report["endWalkMinutes"]
                    score = (weights.preference * (("p0", "task1") in bindings)
                             + weights.culture * len({p for p, _ in bindings})
                             + weights.plot * len(ids) - weights.walk * walk)
                    values.append((score, report["totalMinutes"]))
    return sorted(values, key=lambda v: (-v[0], v[1]))


@pytest.mark.parametrize("budget", [26, 27, 32, 35])
@pytest.mark.parametrize("weights", [Weights(), Weights(preference=0, culture=0, walk=4)])
def test_all_ranks_match_enumeration(plan, root, small, budget, weights):
    plan.budgetMinutes = budget
    expected = exhaustive(plan, root, weights)
    result = solve(plan, root, settings=Settings(top_k=30, weights=weights))
    assert result["status"] == ("OPTIMAL" if expected else "INFEASIBLE"), result
    candidates = result["candidates"]
    actual = [(c["score"], c["replay"]["totalMinutes"]) for c in candidates]
    assert actual == expected
    assert len({str(c["route"]) for c in candidates}) == len(candidates)
    assert result["reason"] == ("EXHAUSTED" if expected else "NO_LEGAL_ROUTE")
    for run in result["runs"][:-1]:
        assert run["objective"] == pytest.approx(run["upperBound"], abs=1e-7)
    print(budget, weights, actual)


def test_joint_choice(plan, root, small):
    result = solve(plan, root)
    assert result["status"] == "OPTIMAL", result
    best = result["candidates"][0]
    assert best["hits"]["preference"] == []  # three distinct sites need at least 33 minutes
    assert best["hits"]["plot"] == ["fact0", "fact12", "fact6"]
    assert best["evidence"][-1]["requires"] == ["fact6"]
    assert best["endingRequires"] == ["fact12"]
    assert best["walkMinutes"] == 9
    plan.budgetMinutes = 35
    assert solve(plan, root)["candidates"][0]["hits"]["preference"] == []
    small["places"][4]["openingHours"] = "10:17-10:32"
    write(root, small)
    assert exhaustive(plan, root, Weights())[0] == (42, 35)
    best = solve(plan, root)["candidates"][0]
    assert best["hits"]["preference"] == ["ink"]
    assert best["points"] == dict(preference=12, culture=18, plot=24, walk=-12)


def test_exclusive_and_alternative_evidence(plan, root, small):
    story = small["stories"][0]
    story["events"][0]["excludesEventIds"] = ["event6"]
    story["events"][2]["requiresAny"] = [["fact0", "fact6"]]
    write(root, small)
    assert solve(plan, root)["status"] == "INFEASIBLE"
    story["events"][2]["requiresAny"].append(["fact0"])
    write(root, small)
    result = solve(plan, root)
    assert result["status"] == "OPTIMAL"
    assert result["candidates"][0]["evidence"][-1]["requires"] == ["fact0"]


def test_timeout_and_filters(plan, root, small):
    assert solve(plan, root, settings=Settings(seconds=1e-9))["status"] == "UNKNOWN"
    assert solve(plan, root, capabilities=set())["status"] == "INFEASIBLE"
    plan.roleId = "role3"
    assert solve(plan, root)["status"] == "INFEASIBLE"
    plan.endPlaceId = "absent"
    assert solve(plan, root)["status"] == "INVALID_REFERENCE"


def test_split_windows_and_dwell_credit(plan, root, small):
    small["places"][1].update(openingHours="split", openingWindows=[
        dict(opensAt="10:03", closesAt="10:10"), dict(opensAt="10:12", closesAt="10:19")])
    small["stories"][0]["events"][2]["requiresAny"] = [["fact0", "fact6"]]
    small["places"][4]["openingHours"] = "10:17-10:29"
    write(root, small)
    result = solve(plan, root)
    assert result["status"] == "OPTIMAL", result
    best = result["candidates"][0]
    assert [s["placeId"] for s in best["route"]["stops"]] == ["p1", "p1", "p4"]
    assert best["replay"]["totalMinutes"] == 32
    shorter = solve(plan, root, included_tasks=frozenset({("p1", "task0")}))
    best = shorter["candidates"][0]
    assert best["replay"]["stops"][0]["overlapMinutes"] == 2
    assert best["replay"]["totalMinutes"] == 27


def test_seed_and_one_way_final_walk(plan, root, small):
    small["stories"][0]["initialFactIds"] = ["fact6"]
    small["places"][4]["walkEdges"] = [edge for edge in small["places"][4]["walkEdges"]
                                       if edge["toPlaceId"] != "p3"]
    plan.budgetMinutes = 27
    write(root, small)
    # Every permitted route needs event12 at p4. Earlier events may happen
    # afterwards, but their dwell cannot fit in the remaining budget.
    assert solve(plan, root)["status"] == "INFEASIBLE"
    plan.endPlaceId = "p4"
    plan.budgetMinutes = 24
    best = solve(plan, root)["candidates"][0]
    assert "fact6" not in best["hits"]["plot"]
    assert best["replay"]["endWalkMinutes"] == 0


def test_cycle_cannot_bootstrap(plan, root, small):
    small["stories"][0]["events"][1]["requiresAny"] = [["fact12"]]
    write(root, small)
    assert solve(plan, root)["status"] == "INFEASIBLE"


def test_seconds_and_identical_endpoints(plan, root, small):
    plan.startTime = plan.startTime.replace(second=30)
    plan.startPlaceId = plan.endPlaceId = "p1"
    plan.budgetMinutes = 27
    best = solve(plan, root)["candidates"][0]
    assert best["replay"]["totalMinutes"] == 27
    assert best["walkMinutes"] == 6


def test_checked_failure_statuses(plan, root, small, monkeypatch):
    # Exercise the error paths at the OR-Tools boundary, not as optimality evidence.
    from ortools.sat.python import cp_model
    original = cp_model.CpSolver.solve

    def feasible(self, model):
        assert original(self, model) == cp_model.OPTIMAL
        return cp_model.FEASIBLE

    monkeypatch.setattr(cp_model.CpSolver, "solve", feasible)
    result = solve(plan, root)
    assert result["status"] == "FEASIBLE" and len(result["candidates"]) == 1
    assert result["reason"] == "UNPROVEN_RANK"
    monkeypatch.setattr(cp_model.CpModel, "validate", lambda m: "bad domain")
    assert solve(plan, root)["status"] == "MODEL_INVALID"
    with pytest.raises(ValueError):
        Settings(seconds=float("nan"))


def test_multi_story_scale(plan, root, data):
    for task in data["tasks"]:
        task.update(placeIds=[f"p{i}" for i in range(6)], substitutions=[])
    for story in data["stories"]:
        for i, event in enumerate(story["events"]):
            event.update(placeIds=[f"p{i%6}"])
            if i:
                event["requiresAny"] = [story["events"][i-1]["producesFactIds"]]
    write(root, data)
    plan.budgetMinutes = 50
    result = solve(plan, root, settings=Settings(top_k=2))
    print("40 events", result["status"], result["runs"])
    assert result["status"] in {"OPTIMAL", "FEASIBLE"}, result
    for candidate in result["candidates"]:
        assert candidate["replay"]["valid"]
        story = next(s for s in data["stories"] if s["storyId"] == candidate["storyId"])
        assert {step["eventId"] for step in candidate["evidence"]} <= {
            e["eventId"] for e in story["events"]}
        assert candidate["endingId"] in {e["endingId"] for e in story["endingRules"]}


def test_actual_cli_and_incomplete_input(plan, root, small):
    import json
    import subprocess
    import sys

    request = root.parent / "request.json"
    request.write_text(plan.model_dump_json(), encoding="utf8")
    command = [sys.executable, "-X", "utf8", "-m", "backend.planner.solver", str(request),
               "--root", str(root), "--top-k", "1"]
    output = subprocess.run(command, encoding="utf8", capture_output=True, check=True)
    result = json.loads(output.stdout)
    assert result["status"] == "OPTIMAL" and len(result["candidates"]) == 1
    assert result["candidates"][0]["replay"]["totalMinutes"] == 27
    small["stories"] = []
    write(root, small)
    assert solve(plan, root)["status"] == "DATA_NOT_READY"


def test_same_place_partitions_are_not_distinct_plans(plan, root, small):
    small["places"][1].update(openingHours="split", openingWindows=[
        dict(opensAt="10:03", closesAt="10:20"), dict(opensAt="10:25", closesAt="10:40")])
    small["places"][4]["openingHours"] = "全天"
    small["stories"][0]["events"][0].update(taskIds=["task0"], placeIds=["p1"])
    plan.budgetMinutes = 60
    write(root, small)
    result = solve(plan, root, settings=Settings(top_k=10))
    assert result["reason"] == "EXHAUSTED"
    assert len(result["candidates"]) == 4
    # Only the order of the events, not the window choices, can distinguish them.
    assert len({tuple(s["eventId"] for s in c["evidence"]) for c in result["candidates"]}) == 4


def test_seeded_asymmetric_costs(plan, root, small):
    from random import Random

    rng = Random(20261221)
    feasible = 0
    for case in range(20):
        for place in small["places"]:
            for edge in place["walkEdges"]:
                edge["minutes"] = rng.randint(1, 9)
        for task in small["tasks"]:
            task["estimatedMinutes"] = rng.randint(1, 6)
        plan.budgetMinutes = rng.randint(22, 55)
        small["places"][4]["openingHours"] = f"10:12-10:{rng.randint(23, 47)}"
        write(root, small)
        weights = Weights(preference=rng.randint(0, 15), walk=rng.randint(1, 5))
        expected = exhaustive(plan, root, weights)
        result = solve(plan, root, settings=Settings(weights=weights))
        assert result["status"] == ("OPTIMAL" if expected else "INFEASIBLE"), (case, result)
        actual = [(c["score"], c["replay"]["totalMinutes"]) for c in result["candidates"]]
        assert actual == expected[:3], (case, result)
        feasible += bool(expected)
    assert 0 < feasible < 20
    print(f"asymmetric cases: {feasible} feasible, {20-feasible} infeasible")

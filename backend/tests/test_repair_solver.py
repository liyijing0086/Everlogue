"""T2 uses the P3.1 observation and P3.2 story with explicit synthetic alternatives."""

from copy import deepcopy

import pytest

from backend.planner.solver import Settings
from backend.repair.inputs import normalize
from backend.repair.solver import repair_plan
from backend.tests.test_repair_gaps import change, data, root, state, story, write


@pytest.fixture
def scenario(root, data, story, state):
    source = data["tasks"][0]
    source["substitutions"] = [dict(substituteTaskId="interview", factIds=["heard"],
                                    requiresAny=[["trusted"]], condition="trusted witness", extraMinutes=2)]
    target = deepcopy(source)
    target.update(taskId="interview", placeIds=["p3"], estimatedMinutes=3, substitutions=[])
    data["tasks"].append(target)
    story["events"][2]["producesFactIds"] = []
    story["events"][4]["requiresAny"].append(["trusted", "heard"])
    story["events"].append(dict(eventId="testimony", taskIds=["interview"], placeIds=["p3"],
                                roleIds=["role0"], requiresAny=[], producesFactIds=["heard"],
                                excludesEventIds=[]))

    def run(*, minutes=30, skip=("s2",), refused=(), consequence="link", **opts):
        write(root, data)
        before = state.model_dump_json()
        repair = normalize(state, change(state, minutes=minutes, skip=skip, refused=refused))
        result = repair_plan(repair, "end", root=root,
                             consequence_rules={"preserve_trust": [["trusted", consequence]]}, **opts)
        assert repair.history.matches(state) and state.model_dump_json() == before
        return result
    return run


def test_testimony_requires_real_task_and_extra_time(scenario, state):
    result = scenario()
    assert result["status"] == "OPTIMAL", result
    best = result["candidates"][0]
    assert best["costs"] == dict(changedVisits=0, taskEdits=1, inversions=0, totalMinutes=27)
    assert best["preservedConsequences"]["choice:believe:preserve_trust"] == ["trusted", "link"]
    assert best["replay"]["endPlaceId"] == "p4"
    assert best["replay"]["endWalkMinutes"] == 3
    assert best["replay"]["stops"][-1]["taskMinutes"] == 9
    assert "heard" in best["replay"]["projectedFactIds"]
    assert "heard" not in state.snapshot.acquiredFactIds
    stops = best["route"]["stops"]
    assert [s["placeId"] for s in stops] == ["p1", "p3"]
    assert stops[0]["stopId"] != "s1" and stops[1]["stopId"] == "s3"
    assert [t["eventId"] for t in stops[1]["tasks"]] == ["testimony", "event_4", "event_5"]
    assert [t["taskInstanceId"] for t in stops[1]["tasks"][1:]] == ["item_4", "item_5"]
    rule = next(c for c in best["changes"] if c["kind"] == "SUBSTITUTE")
    assert rule["source"]["taskInstanceId"] == "item_3"
    assert rule["basis"]["factIds"] == ["heard"] and rule["basis"]["extraMinutes"] == 2
    assert result["gaps"]["conflicts"]


def test_witness_only_no_relabel_then_valid_relocation(scenario, story):
    story["events"][4]["requiresAny"] = [["trusted", "witness"]]
    story["events"][-1]["producesFactIds"].append("witness")
    failure = scenario()
    assert failure["status"] == "INFEASIBLE" and not failure["candidates"]
    assert "RECONSIDER_SKIPPED_STOPS" in failure["suggestions"]
    story["events"][3]["placeIds"].append("p3")
    best = scenario()["candidates"][0]
    assert best["costs"]["totalMinutes"] == 24
    assert "witness" in best["replay"]["projectedFactIds"]
    assert any(c["kind"] == "RELOCATE" and c["target"]["placeId"] == "p3" for c in best["changes"])


def test_no_implicit_compensation_or_history_conflict(scenario, data, story):
    rule = data["tasks"][0]["substitutions"].pop()
    assert scenario()["status"] == "INFEASIBLE"
    data["tasks"][0]["substitutions"].append(rule)
    rule["requiresAny"] = [["link"]]
    assert scenario()["status"] == "INFEASIBLE"
    rule["requiresAny"] = [["trusted"]]
    story["events"][0]["excludesEventIds"] = ["testimony"]
    assert scenario()["status"] == "INFEASIBLE"


def test_choice_and_endpoint_are_hard(scenario, data):
    assert scenario(consequence="witness")["status"] == "INFEASIBLE"
    assert scenario(minutes=20)["status"] == "OPTIMAL"
    failed = scenario(minutes=19)
    assert failed["status"] == "INFEASIBLE" and failed["suggestions"]
    data["places"][3]["walkEdges"] = [e for e in data["places"][3]["walkEdges"]
                                      if e["toPlaceId"] != "p4"]
    detour = scenario()["candidates"][0]
    assert [s["placeId"] for s in detour["route"]["stops"]] == ["p3", "p1"]
    assert detour["costs"]["totalMinutes"] == 30 and detour["replay"]["endWalkMinutes"] == 3
    assert scenario(minutes=29)["status"] == "INFEASIBLE"
    for place in data["places"]:
        place["walkEdges"] = [e for e in place["walkEdges"] if e["toPlaceId"] != "p4"]
    assert scenario()["status"] == "INFEASIBLE"


def test_refusal_retains_siblings_and_timeout_is_not_infeasibility(scenario):
    result = scenario(skip=(), refused=["item_3"])
    assert result["status"] == "OPTIMAL"
    best = result["candidates"][0]
    assert "item_4" in best["sourceOrder"]
    assert "item_3" not in [t["taskInstanceId"] for s in best["route"]["stops"] for t in s["tasks"]]
    timed = scenario(settings=Settings(seconds=1e-9))
    assert timed["status"] == "UNKNOWN" and not timed["suggestions"]


def test_stability_over_speed_and_signed_delta(scenario):
    result = scenario(skip=(), minutes=40)
    best = result["candidates"][0]
    assert best["costs"] == dict(changedVisits=0, taskEdits=0, inversions=0, totalMinutes=32)
    assert best["originalMinutes"] == 32 and best["deltaMinutes"] == 0
    assert len(result["candidates"]) > 1
    costs = [tuple(c["costs"].values()) for c in result["candidates"]]
    assert costs == sorted(costs)
    shortened = scenario(skip=(), minutes=30)["candidates"][0]
    assert shortened["deltaMinutes"] < 0


def test_repeated_template_cannot_lend_authority(scenario, story):
    # Template matches, but no source now provides the corresponding evidence.
    story["events"][3]["producesFactIds"] = []
    result = scenario()
    assert result["status"] == "INFEASIBLE"


def test_rule_does_not_grant_all_target_outputs(scenario, story):
    story["events"][-1]["producesFactIds"].append("witness")
    result = scenario(consequence="witness")
    assert result["status"] == "INFEASIBLE"
    assert scenario()["candidates"][0]["replay"]["projectedFactIds"] == ["answer", "heard", "link"]


def test_opening_must_include_rule_overhead(scenario, data):
    # 09:35 at p1. Even with item_2 dropped, p3 needs 3 + 5 + 9 minutes.
    data["places"][3]["openingHours"] = "09:00-09:51"
    assert scenario()["status"] == "INFEASIBLE"
    data["places"][3]["openingHours"] = "09:00-09:52"
    result = scenario()
    # Visiting p3 first preserves the pending p1 task. Dropping it is cheaper
    # in minutes but changes a visit, so it ranks second.
    assert [c["costs"]["totalMinutes"] for c in result["candidates"][:2]] == [30, 20]
    assert scenario(minutes=20)["candidates"][0]["costs"]["totalMinutes"] == 20


def test_existing_evidence_avoids_compensation(scenario, state):
    state.snapshot.acquiredFactIds.append("heard")
    best = scenario()["candidates"][0]
    assert not any(c["kind"] == "SUBSTITUTE" for c in best["changes"])
    assert "heard" not in best["replay"]["projectedFactIds"]
    assert best["costs"]["totalMinutes"] == 22


def test_only_terminal_walk_left(scenario, state):
    state.snapshot.acquiredFactIds.extend(["link", "answer"])
    result = scenario(skip=("s2", "s3"), refused=["item_2"])
    assert result["status"] == "OPTIMAL", result
    best = result["candidates"][0]
    assert best["route"] is None and best["replay"]["totalMinutes"] == 3
    assert not best["replay"]["projectedFactIds"]

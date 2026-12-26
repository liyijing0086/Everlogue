"""Ordered replay with P3.1's partial visit, actual result IDs and repeated template."""

import pytest

from backend.repair.gaps import analyze_gaps
from backend.repair.inputs import normalize
from backend.tests.test_content import data, root, write
from backend.tests.test_repair_inputs import change, state


@pytest.fixture
def story(state, data):
    row = data["stories"][0]
    data["stories"] = [row]
    task = data["tasks"][0]
    task.update(taskId="photo", placeIds=["p0", "p1", "p2", "p3"], substitutions=[])
    data["tasks"] = [task]
    row["facts"] = [
        dict(factId=key, acquisition=kind, description=key)
        for key, kind in [("seen", "WITNESSED"), ("trusted", "CHOICE"),
                          ("heard", "HEARD"), ("witness", "WITNESSED"),
                          ("link", "WITNESSED"), ("answer", "WITNESSED")]]
    last = state.snapshot.route.stops[-1]
    last.tasks.append(last.tasks[0].model_copy(update=dict(taskInstanceId="item_5", eventId="event_5")))
    row["events"] = [
        dict(eventId=f"event_{i}", taskIds=["photo"], placeIds=[place], roleIds=["role0"],
             requiresAny=groups, producesFactIds=[fact], excludesEventIds=[])
        for i, (place, groups, fact) in enumerate([
            ("p0", [], "seen"), ("p1", [], "trusted"), ("p1", [], "heard"),
            ("p2", [], "witness"), ("p3", [["trusted", "witness"]], "link"),
            ("p3", [["link"]], "answer")])]
    row["endingRules"] = [dict(endingId="end", storyId=row["storyId"], requiresAny=[["answer"]])]
    return row


@pytest.fixture
def run(state, root, data, story):
    def check(skip=("s2",), refused=()):
        write(root, data)
        repair = normalize(state, change(state, skip=skip, refused=refused))
        report = analyze_gaps(repair, "end", root=root, consequence_rules={
            "preserve_trust": [["trusted", "link"]]})
        assert repair.history.matches(state)
        return report
    return check


def test_held_fact_survives_loss_of_planned_source(run, state):
    state.snapshot.acquiredFactIds.append("witness")
    report = run()
    assert report["conflicts"] == report["lostFactIds"] == []
    assert report["remaining"]["item_4"]["sources"]["witness"] == []
    assert "witness" not in report["projectedFactIds"]


def test_other_group_keeps_chain_and_choice(run, story):
    story["events"][4]["requiresAny"].append(["trusted", "heard"])
    report = run()
    assert report["lostFactIds"] == ["witness"]
    assert not report["conflicts"]
    assert report["original"]["item_4"]["satisfiedBy"] == ["trusted", "witness"]
    assert report["remaining"]["item_4"]["satisfiedBy"] == ["trusted", "heard"]
    assert report["remaining"]["item_4"]["sources"]["heard"] == ["item_2"]
    assert report["remaining"]["choice:believe:preserve_trust"]["status"] == "AVAILABLE"


def test_two_level_loss_and_reverse_paths(run):
    report = run()
    assert report["lostFactIds"] == ["answer", "link", "witness"]
    assert report["projectedFactIds"] == ["heard"]
    assert report["remaining"]["item_3"]["status"] == "SKIPPED"
    conflicts = {c["target"]: c for c in report["conflicts"]}
    assert set(conflicts) == {"item_4", "item_5", "ending:end", "choice:believe:preserve_trust"}
    assert all(c["newlyBlocked"] for c in conflicts.values())
    assert conflicts["item_4"]["missingByGroup"] == [["witness"]]
    assert conflicts["item_4"]["missing"][0]["originalProviders"] == ["item_3"]
    assert report["instances"]["item_3"]["eventId"] == "event_3"
    path = ["item_3", "fact:witness", "item_4", "fact:link"]
    assert conflicts["ending:end"]["paths"] == [path + ["item_5", "fact:answer", "ending:end"]]
    assert conflicts["choice:believe:preserve_trust"]["paths"] == [
        path + ["choice:believe:preserve_trust"]]


def test_all_legal_sources_removed(run, story):
    story["events"][4]["requiresAny"].append(["heard"])
    report = run(refused=["item_2"])
    assert report["remaining"]["item_2"]["status"] == "REFUSED"
    assert report["projectedFactIds"] == []
    conflict = report["conflicts"][0]
    assert conflict["missingByGroup"] == [["witness"], ["heard"]]
    assert [m["acquisition"] for m in conflict["missing"]] == ["WITNESSED", "HEARD"]
    assert {p[0] for p in conflict["paths"]} == {"item_2", "item_3"}


def test_same_fact_other_producer_and_late_producer(run, story):
    story["events"][2]["producesFactIds"].append("witness")
    report = run()
    assert report["original"]["item_4"]["sources"]["witness"] == ["item_2", "item_3"]
    assert report["remaining"]["item_4"]["sources"]["witness"] == ["item_2"]
    assert not report["conflicts"]
    story["events"][2]["producesFactIds"].remove("witness")
    story["events"][5].update(requiresAny=[], producesFactIds=["witness", "answer"])
    report = run()
    assert report["lostFactIds"] == ["link"]
    assert report["conflicts"][0]["missing"][0]["priorInstances"] == ["item_3"]
    assert report["remaining"]["ending:end"]["status"] == "AVAILABLE"


def test_past_completion_does_not_grant_facts_or_blame_skip(state, run):
    state.snapshot.acquiredFactIds.remove("trusted")
    report = run(skip=())
    assert report["conflicts"][0]["missingByGroup"] == [["trusted"]]
    assert report["conflicts"][0]["missing"][0]["completedWithoutAward"] == ["item_1"]
    assert report["conflicts"][0]["paths"] == [["item_1", "fact:trusted", "item_4"]]
    assert not any(c["newlyBlocked"] for c in report["conflicts"])
    assert "trusted" not in report["projectedFactIds"]


def test_absent_provider_and_initial_seed(run, story):
    story["facts"].append(dict(factId="seed", acquisition="HEARD", description="test"))
    story["events"][2]["requiresAny"] = [["seed"]]
    report = run(skip=())
    assert report["conflicts"][0]["paths"] == [["fact:seed", "item_2"]]
    assert report["conflicts"][0]["missing"][0]["originalProviders"] == []
    story["initialFactIds"] = ["seed"]
    report = run(skip=())
    assert not report["conflicts"]
    assert report["initialFactIds"] == ["seed"]
    assert "seed" not in report["acquiredFactIds"] + report["projectedFactIds"]


def test_fail_closed_on_unknown_rule_or_mutated_work(state, story, data, root):
    write(root, data)
    repair = normalize(state, change(state, skip=["s2"]))
    with pytest.raises(ValueError, match="consequence"):
        analyze_gaps(repair, "end", root=root)
    repair.remaining.acquiredFactIds.append("witness")
    with pytest.raises(ValueError, match="normalized history"):
        analyze_gaps(repair, "end", root=root)

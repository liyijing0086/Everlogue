import json
import subprocess
import sys
from pathlib import Path

import pytest

from backend.evaluation.compare import Scenario, compare
from backend.tests.test_repair_solver import data, root, scenario, state, story, write


@pytest.fixture
def case():
    return Scenario.model_validate_json((Path(__file__).parent / "fixtures/p53.json").read_bytes())


def test_clue_before_commitment(root, data, scenario, story, case, state):
    # The cheap optional task closes off the only remaining source of heard.
    story["events"][2]["excludesEventIds"] = ["testimony"]
    write(root, data)
    assert case.state == state
    before = case.model_dump_json()
    output = compare(case, root)
    assert case.model_dump_json() == before and output["input"] == json.loads(before)
    fixed, greedy, joint = output["methods"].values()
    assert fixed["validation"]["code"] == "SKIPPED_STOP"
    assert [s["stopId"] for s in fixed["stops"]] == ["s1", "s2", "s3"]
    assert greedy["status"] == "DEAD_END"
    assert greedy["steps"] == [dict(source="item_2", event="event_2", kind="KEEP", increment=7)]
    assert greedy["validation"]["code"] == "NO_LEGAL_ENDING"
    assert joint["passed"] and joint["status"] == "OPTIMAL"
    assert joint["validation"]["totalMinutes"] == 20
    assert joint["validation"]["endWalkMinutes"] == 3
    assert [t["eventId"] for t in joint["stops"][0]["tasks"]] == ["testimony", "event_4", "event_5"]
    assert "heard" not in case.state.snapshot.acquiredFactIds
    cli = subprocess.run([sys.executable, "-X", "utf8", "-m", "backend.evaluation.compare",
                          "backend/tests/fixtures/p53.json", str(root)], check=True, capture_output=True)
    assert [r["passed"] for r in json.loads(cli.stdout)["methods"].values()] == [False, False, True]
    print("P61", [(m, r["status"], r["validation"].get("code", r["validation"].get("totalMinutes")))
                  for m, r in output["methods"].items()])


def test_greedy_substitution_and_shared_dwell(root, data, scenario, case):
    write(root, data)
    rows = compare(case, root)["methods"]
    greedy = rows["greedy"]
    assert [s["increment"] for s in greedy["steps"]] == [7, 13, 2, 2]
    assert greedy["steps"][1]["kind"] == "SUBSTITUTE"
    for method in ("greedy", "joint"):
        report = rows[method]["validation"]
        assert report["valid"] and report["totalMinutes"] == 27 and report["endPlaceId"] == "p4"


def test_unchanged_suffix_and_refusal(root, data, scenario, case):
    write(root, data)
    case.disturbance.skipStopIds = []
    case.disturbance.remainingMinutes = 32
    rows = compare(case, root)["methods"]
    assert rows["fixed"]["validation"]["totalMinutes"] == 32
    assert all(row["passed"] for row in rows.values())
    case.disturbance.refusedTaskInstanceIds = ["item_3"]
    rows = compare(case, root)["methods"]
    assert rows["fixed"]["validation"]["code"] == "BLOCKED_INSTANCE"
    for method in ("greedy", "joint"):
        assert rows[method]["passed"]
        assert all(t["eventId"] != "event_3" for s in rows[method]["stops"] for t in s["tasks"])


def test_endpoint_and_choice_are_mandatory(root, data, scenario, case):
    write(root, data)
    case.disturbance.remainingMinutes = 19
    rows = compare(case, root)["methods"]
    assert not any(row["passed"] for row in rows.values())
    assert rows["joint"]["status"] == "INFEASIBLE"
    case.disturbance.remainingMinutes = 30
    case.consequenceRules["preserve_trust"] = [["witness"]]
    rows = compare(case, root)["methods"]
    assert not any(row["passed"] for row in rows.values())
    assert rows["greedy"]["validation"]["code"] == "MISSING_CONSEQUENCE"


def test_tie_break_and_no_end_walk(root, data, scenario, case):
    # 11+2 at p1 ties 3+5+3+2 at p3. Place ID breaks the tie.
    data["places"][1]["visitMinutes"] = 11
    case.disturbance.remainingMinutes = 40
    write(root, data)
    rows = compare(case, root)["methods"]
    first = rows["greedy"]["steps"][0]
    assert first["increment"] == 13 and first["source"] == "item_2"
    case.disturbance.skipStopIds = []
    for place in data["places"]:
        place["walkEdges"] = [edge for edge in place["walkEdges"] if edge["toPlaceId"] != "p4"]
    write(root, data)
    rows = compare(case, root)["methods"]
    assert rows["fixed"]["validation"]["code"] == "NO_END_WALK"
    assert not any(row["passed"] for row in rows.values())

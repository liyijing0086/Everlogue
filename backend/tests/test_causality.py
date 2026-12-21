"""Synthetic rule tests. No official identities, routes, media or model calls."""

import json
from pathlib import Path
import random
import subprocess
import sys

import pytest

from backend.content.causality import analyze
from backend.content.reader import load_content
from backend.content.schema import Story
from backend.content.story_check import check_stories

FIXTURE = Path(__file__).parent / "fixtures" / "p13"


@pytest.fixture
def row():
    return json.loads((FIXTURE / "stories.json").read_text("utf-8"))[0]


def check(root, *rows):
    path = root / "stories.json"
    raw = json.dumps(rows, ensure_ascii=False).encode()
    path.write_bytes(raw)
    report = check_stories(root)
    assert path.read_bytes() == raw
    return report


def replay(row, result):
    facts = set(row["initialFactIds"])
    events = {item["eventId"]: item for item in row["events"]}
    executed = set()
    roles = None
    for step in result["path"]:
        event = events[step["eventId"]]
        assert event["eventId"] not in executed
        assert step["requires"] in (event["requiresAny"] or [[]])
        assert facts.issuperset(step["requires"])
        assert step["produces"] == event["producesFactIds"]
        facts.update(step["produces"])
        executed.add(event["eventId"])
        if event["roleIds"]:
            roles = set(event["roleIds"]) if roles is None else roles.intersection(event["roleIds"])
            assert roles
    for key in executed:
        assert executed.isdisjoint(events[key]["excludesEventIds"])
    assert facts.issuperset(result["matchedFactIds"])


def test_cli_and_witnesses(row):
    result = subprocess.run(
        [sys.executable, "-X", "utf8", "-m", "backend.content.story_check", "--root", str(FIXTURE)],
        capture_output=True, encoding="utf-8", check=True,
    )
    report = json.loads(result.stdout)
    assert report["timeFeasibility"] == "NOT_CHECKED"
    assert report["endingStatus"]["REACHABLE"] == 3
    story = report["stories"]["test_branch"]
    assert story["facts"]["seed"]["initial"]
    assert story["facts"]["choice_b"]["producerEventIds"] == ["select_b"]
    assert "listen" in story["facts"]["choice_b"]["consumerEventIds"]
    for end in story["endings"].values():
        replay(row, end)
        assert end["matchedFactIds"] in end["requiresAny"]
    # The optimistic closure chose A for respond. The B ending needs a second proof.
    assert [s["eventId"] for s in story["endings"]["end_heard"]["path"]] == [
        "select_b", "listen", "respond"
    ]


def test_one_missing_and_fact_is_not_replaced_by_hearsay(row, tmp_path):
    row["events"][2]["producesFactIds"] = []
    report = check(tmp_path, row)
    assert not report["passed"]
    story = report["stories"]["test_branch"]
    assert story["endings"]["end_seen"]["missingByGroup"] == [["seen"]]
    assert story["endings"]["end_either"]["matchedFactIds"] == ["heard", "response"]
    assert story["facts"]["seen"]["producerEventIds"] == []
    assert story["unavailableFactIds"] == ["seen"]


def test_cycle_needs_seed_and_can_be_broken_by_or(row, tmp_path):
    row["events"][0]["requiresAny"] = [["seen"]]
    report = check(tmp_path, row)
    story = report["stories"]["test_branch"]
    assert story["blockedCycles"] == [["observe", "select_a"]]
    assert story["events"]["observe"]["status"] == "UNREACHABLE"
    row["events"][0]["requiresAny"].append(["seed"])
    fixed = check(tmp_path, row)
    assert fixed["passed"]
    story = fixed["stories"]["test_branch"]
    assert not story["blockedCycles"]
    assert story["events"]["select_a"]["matchedFactIds"] == ["seed"]


@pytest.mark.parametrize("reverse", [True, False])
def test_cannot_merge_exclusive_choices(row, tmp_path, reverse):
    if reverse:
        row["events"][0]["excludesEventIds"] = []
        row["events"][1]["excludesEventIds"] = ["select_a"]
    row["endingRules"][0]["requiresAny"] = [["seen", "heard"]]
    report = check(tmp_path, row)
    assert not report["passed"]
    blocked = report["stories"]["test_branch"]["endings"]["end_seen"]
    assert blocked["status"] == "UNREACHABLE"
    assert blocked["conflicts"][0]["reason"] == "EXCLUSIVE_EVENTS"
    assert set(blocked["conflicts"][0]["eventIds"]) == {"select_a", "select_b"}


def test_one_role_must_cover_whole_path(row, tmp_path):
    for i, roles in zip((0, 2, 4), (["a", "b"], ["b", "c"], ["a", "c"])):
        row["events"][i]["roleIds"] = roles
    ending = check(tmp_path, row)["stories"]["test_branch"]["endings"]["end_seen"]
    assert ending["conflicts"][0]["reason"] == "INCOMPATIBLE_ROLES"
    row["events"][4]["roleIds"].append("b")
    assert check(tmp_path, row)["passed"]


@pytest.mark.parametrize("bad_field", ["initialFactIds", "excludesEventIds", "producesFactIds", "requiresAny"])
def test_no_evidence_or_exclusion_leakage_between_stories(row, tmp_path, bad_field):
    other = dict(row, storyId="other", initialFactIds=["outside"], events=[], endingRules=[],
                 facts=[dict(row["facts"][0], factId="outside")])
    if bad_field == "initialFactIds":
        row[bad_field] = ["outside"]
    elif bad_field == "requiresAny":
        row["endingRules"][0][bad_field] = [["outside"]]
    else:
        row["events"][0][bad_field] = ["outside"]
    report = check(tmp_path, row, other)
    assert not report["passed"]
    assert any(bad_field in issue["field"] for issue in report["issues"])
    assert report["endingStatus"]["UNKNOWN"] == len(row["endingRules"])
    assert all(e["reason"] == "INVALID_INPUT" for e in report["skippedEndings"])


def test_draft_without_editorial_copy_is_not_a_publishable_story(row, tmp_path):
    rules = {k: row[k] for k in ("storyId", "facts", "initialFactIds", "events", "endingRules")}
    assert check(tmp_path, rules)["endingStatus"]["REACHABLE"] == 3
    assert any(i.file == "stories.json" and i.field.endswith(".motif")
               for i in load_content(tmp_path).issues)


def test_cannot_borrow_another_story_seed(row, tmp_path):
    row["initialFactIds"] = []
    other = dict(row, storyId="second", initialFactIds=["seed"], facts=[], events=[], endingRules=[])
    report = check(tmp_path, row, other)
    assert report["stories"]["test_branch"]["endings"]["end_seen"]["status"] == "UNREACHABLE"
    assert report["endingStatus"]["REACHABLE"] == 0


def test_invalid_scope_also_blocks_seven_table_reader(row, tmp_path):
    row["initialFactIds"] = ["undefined"]
    check(tmp_path, row)
    content = load_content(tmp_path)
    assert content.index["stories"]["test_branch"].state == "invalid"


def test_self_exclusion_and_unknown_limit(row, tmp_path):
    report = analyze(Story.model_validate(row), branch_limit=1)
    assert report["endings"]["end_heard"]["status"] == "UNKNOWN"
    row["events"][0]["excludesEventIds"] = ["select_a"]
    assert not check(tmp_path, row)["passed"]


def test_empty_library_is_not_a_successful_ending(tmp_path):
    report = check(tmp_path)
    assert report["stories"] == {}
    assert report["endingStatus"]["REACHABLE"] == 0
    assert {i["field"] for i in report["issues"]} == {"facts", "events", "endingRules"}


def test_target_scale_with_synthetic_chain(row, tmp_path):
    row["facts"] = [dict(row["facts"][0], factId=f"f{i}") for i in range(30)]
    row["initialFactIds"] = ["f0"]
    row["events"] = [
        dict(row["events"][0], eventId=f"e{i}", requiresAny=[[f"f{i}"]],
             producesFactIds=[f"f{i+1}"] if i < 29 else [], excludesEventIds=[])
        for i in reversed(range(30))
    ] + [dict(row["events"][0], eventId=f"extra{i}", requiresAny=[["f0"]],
              producesFactIds=[], excludesEventIds=[]) for i in range(10)]
    row["endingRules"] = [
        dict(row["endingRules"][0], endingId=f"end{i}", requiresAny=[[f"f{i+18}"]])
        for i in range(12)
    ]
    row["endings"] = [f"测试收束{i}" for i in range(12)]
    report = check(tmp_path, row)
    assert report["passed"]
    assert all(n["actual"] == n["target"] for n in report["counts"].values())
    assert report["endingStatus"]["REACHABLE"] == 12
    for end in report["stories"]["test_branch"]["endings"].values():
        replay(row, end)


def exhaustive(row):
    """Independent small-state oracle: enumerate executable subsets for each role."""
    reached = set()
    for role in ("r0", "r1"):
        stack = [(frozenset(), set(row["initialFactIds"]))]
        visited = set()
        while stack:
            chosen, facts = stack.pop()
            if chosen in visited:
                continue
            visited.add(chosen)
            for end in row["endingRules"]:
                if any(facts.issuperset(group) for group in end["requiresAny"] or [[]]):
                    reached.add(end["endingId"])
            for i, event in enumerate(row["events"]):
                if i in chosen or (event["roleIds"] and role not in event["roleIds"]):
                    continue
                if not any(facts.issuperset(group) for group in event["requiresAny"] or [[]]):
                    continue
                members = chosen | {i}
                ids = {row["events"][j]["eventId"] for j in members}
                if any(ids.intersection(row["events"][j]["excludesEventIds"]) for j in members):
                    continue
                reached.add(event["eventId"])
                stack.append((members, facts.union(event["producesFactIds"])))
    return reached


def test_random_small_stories_against_exhaustive_search(row):
    rng = random.Random(73)
    keys = [f["factId"] for f in row["facts"]]
    ids = [e["eventId"] for e in row["events"]]
    for _ in range(100):
        for rule in row["events"] + row["endingRules"]:
            rule["requiresAny"] = [rng.sample(keys, rng.randint(1, 2)) for _ in range(rng.randrange(3))]
        for event in row["events"]:
            event["producesFactIds"] = rng.sample(keys, rng.randint(1, 2))
            event["roleIds"] = rng.choice([[], ["r0"], ["r1"]])
            event["excludesEventIds"] = [k for k in ids if k != event["eventId"] and rng.random() < .15]
        proof = analyze(Story.model_validate(row))
        reached = set()
        for group in ("events", "endings"):
            for key, result in proof[group].items():
                if result["status"] == "REACHABLE":
                    replay(row, result)
                    reached.add(key)
                else:
                    assert result["status"] == "UNREACHABLE"
        assert reached == exhaustive(row)

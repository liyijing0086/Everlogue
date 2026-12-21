import pytest

from backend.services.knowledge.catalogue import Catalogue, load, obj
from backend.services.knowledge.check_content import check, merge_places, patches
from backend.services.knowledge.demo_content import CASES, examples


def test_catalogue():
    cat = Catalogue()
    report = check(load())
    assert report["combinations"] == 14
    assert len(cat.themes()) == 3
    assert len({r["characterId"] for t in cat.themes()
                for r in cat.players(t["themeId"])}) == 6
    assert len({cat.npc(p)["characterId"] for p in cat.db["stations"]}) == 10
    assert len(cat.db["characters"]) == 13
    with pytest.raises(ValueError):
        obj([("x", 1), ("x", 2)])


@pytest.mark.parametrize("table,key,value", [
    ("characters", "characterId", "ex_sample"),
    ("characters", "characterId", "bad-id"),
    ("characters", "characterId", "romance"),
    ("profiles", "unknown", ""),
    ("stations", "npcId", "absent"),
    ("taskLinks", "materialIds", ["missing"]),
    ("storyLinks", "characterIds", ["absent"]),
    ("storyLinks", "endingIds", []),
    ("storyLinks", "roleIds", ["absent"]),
    ("events", "taskIds", ["absent"]),
    ("endings", "themeId", "other"),
    ("culture", "placeId", "missing"),
    ("culture", "sourceUrls", []),
    ("culture", "text", "未经复核的改动"),
    ("culture", "verificationStatus", "PENDING"),
    ("dialects", "audioAssetId", "absent"),
])
def test_bad_data(table, key, value):
    data = load()
    data[table][0][key] = value
    with pytest.raises(ValueError):
        check(data)


@pytest.mark.parametrize("key,value", [("relationships", []), ("era", "other")])
def test_relationship(key, value):
    data = load()
    person = next(p for p in data["characters"] if p["relationships"])
    person[key] = value
    with pytest.raises(ValueError):
        check(data)


def test_all_paths():
    cat = Catalogue()
    seen, tasks, own = set(), set(), set()
    for theme, t in cat.db["themes"].items():
        for role in t["playableCharacterIds"]:
            for story in cat.stories(theme, role):
                sid = story["storyId"]
                ends = cat.endings(theme, role, sid)
                assert ends and all(r["themeId"] == theme for r in ends)
                for place in story["placeIds"]:
                    events = [e for e in cat.events(place, theme, role) if sid in e["storyIds"]]
                    assert events
                    for event in events:
                        seen.add(event["eventId"])
                        ctx = cat.context(place, theme, role, event["eventId"], sid)
                        assert 0 < len(ctx["narratorOnly"]) <= 4
                        assert ctx["taskOptions"] and not ctx["executableTaskIds"]
                        tasks.update(t["taskId"] for t in ctx["taskOptions"])
                        if cat.npc(place, role) is None:
                            assert ctx["mode"] == "SELF_MEMORY" and ctx["npc"] is None
                            own.add(role)
                        elif ctx["mode"] == "DIALOGUE":
                            assert ctx["npc"]["characterId"] != role
    assert len(own) == 3
    assert seen == cat.db["events"].keys()
    assert tasks == cat.tasks_by_id.keys()


def test_demo():
    assert [r["context"]["mode"] for r in examples(True)] == [
        "DIALOGUE", "DIALOGUE", "DIALOGUE", "MEDIATED", "SELF_MEMORY"]


def test_roles_and_permissions():
    a = Catalogue()
    first = a.context(*CASES[0], facts=["seen", "secret"], disclosed=["seen", "other"],
                      turns=list(range(7)), allowed=["task_token"])
    assert first["npc"]["knownFactIds"] == ["seen"]
    assert first["recentDialogue"] == [3, 4, 5, 6]
    assert first["executableTaskIds"] == ["task_token"]
    assert a.context(*CASES[0], allowed=["task_token"], refused=["task_token"])["mode"] == "PAUSED"
    second = a.context("duanqiao", "romance", "painter", *CASES[0][3:])
    assert first["taskOptions"][0]["action"] != second["taskOptions"][0]["action"]
    with pytest.raises(ValueError):
        a.stories("romance", "yue_fei")
    with pytest.raises(ValueError):
        a.context(*CASES[0][:-1], "loyalty")


def test_preserve_geography():
    patch = next(patches(load()))
    base = [dict(placeId=patch["placeId"], displayName=patch["displayName"],
                 coordinateStatus="PENDING", openingHours=None, visitMinutes=9,
                 sourceUrls=[], restrictions=["local rule"])]
    merged = merge_places(base, [patch])
    assert "cultureNotes" not in base[0]
    assert merged == merge_places(merged, [patch])
    assert merged[0]["visitMinutes"] == 9 and "local rule" in merged[0]["restrictions"]
    base[0]["intro"] = "existing content"
    with pytest.raises(ValueError):
        merge_places(base, [patch])
    with pytest.raises(ValueError):
        merge_places([], [patch])

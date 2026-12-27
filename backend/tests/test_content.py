"""Synthetic authoring data only. Never write to the checked-in content directory."""

import json
import subprocess
import sys

import pytest

from backend.content.reader import check_candidates, load_content
from backend.content.schema import TABLES
from backend.content.task_check import check_tasks


def write(root, data):
    for name, rows in data.items():
        (root / f"{name}.json").write_text(json.dumps(rows), encoding="utf-8")


def run_cli(root, mode):
    result = subprocess.run(
        [sys.executable, "-X", "utf8", "-m", "backend.content", "--root", str(root),
         "--mode", mode, "--json"], capture_output=True, encoding="utf-8", check=False,
    )
    assert result.returncode in (0, 1), result.stderr
    report = json.loads(result.stdout)
    assert report["passed"] == (result.returncode == 0)
    return report


@pytest.fixture
def root(tmp_path):
    folder = tmp_path / "content"
    folder.mkdir()
    return folder


@pytest.fixture
def data(root):
    # Enough synthetic records to exercise the real release thresholds.
    source = dict(verificationStatus="VERIFIED", sourceUrls=["https://example.org/test"])
    people = [
        dict(characterId=f"role{i}", displayName="甲", characterType="ORIGINAL",
             isPlayable=True, canBeNpc=True, era="当代", background="背景", personality="外向",
             abilities=[], behavior="观察", speechStyle="简洁", visual="人物", tags=[])
        for i in range(6)
    ]
    themes = [
        dict(themeId=f"theme{i}", displayName="主题", intro="简介", experience="体验",
             emotion="情感", styles=["写意"], playableCharacterIds=[f"role{i}", f"role{i+3}"],
             culture="文化", directions=[], limits=[], tags=[])
        for i in range(3)
    ]
    places = [
        dict(placeId=f"p{i}", displayName="景点", entrance="南门", area="湖畔", intro="简介",
             coordinateStatus="VERIFIED", latitude=30.0, longitude=120.0, coordinateSystem="WGS84",
             triggerRadiusMeters=20, openingHours="全天", visitMinutes=5, observables=[],
             meaning="含义", restrictions=[], tags=[], sourceUrls=source["sourceUrls"],
             cultureNotes=[dict(kind="LOCAL", text=f"资料{i}_{j}", **source) for j in range(10)],
             walkEdges=[dict(fromPlaceId=f"p{i}", toPlaceId=f"p{j}", minutes=3,
                             source="MEASURED", evidence="测试") for j in range(6) if i != j])
        for i in range(6)
    ]
    tasks = [
        dict(taskId=f"task{i}", displayName="拍照", placeIds=["p0"], taskType="PHOTO",
             action="拍照", observe=[], cultureLink="文化", meaning="含义", plotUses=[],
             tags=[], restrictions=[], completion="选标签", estimatedMinutes=2,
             resultType="PhotoResult", allowedTagIds=["water"], tagLabels={"water": "湖水"},
             allowedPhraseIds=[], substitutions=[
                 dict(substituteTaskId=f"task{i+1}", factIds=[f"fact{i}"], condition="测试条件")
             ] if i < 15 else [])
        for i in range(40)
    ]
    stories = [
        dict(storyId=f"story{i}", motif="母题", conflict="矛盾", emotion="情感", goal="目标",
             turns=["转折"], endings=["甲", "乙"], culture="文化", tags=[],
             facts=[dict(factId=f"fact{j}", acquisition="WITNESSED", description="目击")
                    for j in range(i, 30, 6)],
             events=[dict(eventId=f"event{j}", placeIds=["p0"],
                          taskIds=[f"task{j}", f"task{j+1}"] if j < 15 else [f"task{j}"],
                          roleIds=["role0"], requiresAny=[], producesFactIds=[f"fact{j%30}"],
                          excludesEventIds=[]) for j in range(i, 40, 6)],
             endingRules=[dict(endingId=f"end{j}", storyId=f"story{i}", requiresAny=[[f"fact{i}"]])
                          for j in range(i, 12, 6)])
        for i in range(6)
    ]
    (root.parent / "test.wav").write_bytes(b"fixture")
    assets = [dict(assetId="test_audio", type="DIALECT_AUDIO", scope="TASK",
                   path="test.wav", purpose="测试占位", usage="CLEARED")]
    dialects = [
        dict(phraseId=f"phrase{i}", displayName="短句", dialectText="测试", mandarinMeaning="测试",
             context="场合", culture="文化", placeIds=[], audioAssetId="test_audio", **source)
        for i in range(8)
    ]
    return dict(themes=themes, characters=people, places=places, stories=stories, tasks=tasks,
                dialects=dialects, assets=assets)


def test_empty_library_is_a_gap_not_a_parse_error(root):
    write(root, {key: [] for key in TABLES})
    dev = run_cli(root, "dev")
    assert dev["passed"]
    assert dev["counts"]["tasks"]["missing"] == 40
    assert dev["counts"]["walkEdges"]["missing"] == 30
    assert not run_cli(root, "release")["passed"]


@pytest.mark.parametrize("size", [0, 19, 20, 24])
def test_research_does_not_promote_candidates(root, data, size):
    write(root, data)
    path = root / "research.json"
    rows = [dict(candidatePlaceId=f"research_{i}", displayName=f"候选{i}")
            for i in range(size)]
    if rows:
        rows[0]["relatedCandidateIds"] = ["research_1"]
        rows[0]["cultureNotes"] = [dict(kind="LOCAL", text="待调研", verificationStatus="PENDING",
                                        sourceUrls=[], sourceGap="核实来源")]
    path.write_text(json.dumps(rows), encoding="utf-8")
    before = path.read_bytes()
    report = check_candidates(path)
    assert report["mode"] == "research" and report["passed"]
    assert set(report["counts"]) == {"candidates"}
    count = report["counts"]["candidates"]
    assert count["actual"] == size
    assert count["pending"] == int(size > 0)
    assert count["missing"] == max(20 - size, 0)
    assert any(i["severity"] == "gap" for i in report["issues"]) == (size < 20)
    formal = load_content(root)
    assert formal.report("release")["passed"]
    assert len(formal.index["places"]) == 6
    assert formal.report("dev")["counts"]["walkEdges"]["target"] == 30
    assert path.read_bytes() == before


def test_research_cli_cannot_resolve_formal_ids_or_publish(root, data):
    write(root, data)
    path = root / "survey.json"
    path.write_text(json.dumps([dict(candidatePlaceId="one", displayName="A",
                                    relatedCandidateIds=["p0"])]), encoding="utf-8")
    args = [sys.executable, "-X", "utf8", "-m", "backend.content", "--candidates", str(path), "--json"]
    result = subprocess.run(args, capture_output=True, encoding="utf-8")
    assert result.returncode == 1
    issue = json.loads(result.stdout)["issues"][0]
    assert issue["file"] == path.name
    assert issue["recordId"] == "one"
    assert "relatedCandidateIds" in issue["field"]
    assert subprocess.run(args + ["--mode", "release"], capture_output=True).returncode == 2


def test_research_invalid_sources_and_duplicate_ids(root):
    path = root / "research.json"
    rows = [dict(candidatePlaceId="one", displayName="A"),
            dict(candidatePlaceId="one", displayName="B"),
            dict(candidatePlaceId="three", displayName="C", cultureNotes=[
                dict(kind="LOCAL", text="记录", verificationStatus="VERIFIED", sourceUrls=[])])]
    path.write_text(json.dumps(rows), encoding="utf-8")
    report = check_candidates(path)
    assert not report["passed"]
    assert report["counts"]["candidates"]["invalid"] == 3
    assert any(i["field"].endswith("sourceUrls") for i in report["issues"])


def test_too_many_formal_places_block_release(root, data):
    data["places"].extend(dict(data["places"][0], placeId=f"p{i}", walkEdges=[])
                          for i in range(6, 11))
    write(root, data)
    report = load_content(root).report("release")
    assert not report["passed"]
    assert any(i["field"] == "places" and "超过" in i["reason"] for i in report["issues"])


def test_release_and_read_only_index(root, data):
    write(root, data)
    before = {p: p.read_bytes() for p in root.iterdir()}
    package = load_content(root)
    assert package.index["events"]["event0"].data.taskIds == ["task0", "task1"]
    assert package.index["walkEdges"]["p0:p1"].data.minutes == 3
    report = run_cli(root, "release")
    assert report["issues"] == []
    assert report["passed"]
    assert report["counts"]["cultureNotes"]["usable"] == 60
    assert before == {p: p.read_bytes() for p in root.iterdir()}


def test_full_task_inventory(root, data):
    write(root, data)
    report = check_tasks(root, "release")
    assert report["passed"]
    assert len(report["tasks"]) == 40
    assert report["counts"]["substitutions"]["usable"] == 15
    assert report["referenceIssues"] == report["missingComponents"] == []


def test_wrong_evidence_in_inventory(root, data):
    data["tasks"][0]["substitutions"][0]["factIds"] = ["fact2"]
    write(root, data)
    report = check_tasks(root)
    assert not report["passed"]
    assert report["counts"]["substitutions"]["invalid"] == 1


def test_component_and_reference_inventory(root, data):
    data["tasks"][0]["taskType"] = "UNIMPLEMENTED"
    data["tasks"][1]["roleIds"] = ["absent"]
    write(root, data)
    report = check_tasks(root)
    assert not report["passed"]
    assert report["missingComponents"] == [dict(taskId="task0", taskType="UNIMPLEMENTED")]
    assert any(i["recordId"] == "task1" for i in report["referenceIssues"])


@pytest.mark.parametrize("table,field,value", [
    ("themes", "themeId", "theme1"),
    ("themes", "playableCharacterIds", ["unknown"]),
    ("themes", "playableCharacterIds", ["role0", "role0"]),
    ("places", "coordinateStatus", "UNKNOWN"),
    ("places", "visitMinutes", 0),
    ("tasks", "estimatedMinutes", True),
    ("tasks", "estimatedMinutes", -1),
    ("dialects", "sourceUrls", []),
    ("dialects", "sourceUrls", ["invalid"]),
    ("stories", "schemaVersion", 2),
    ("characters", "schemaVersion", True),
    ("assets", "type", "UNKNOWN"),
    ("assets", "path", "../outside.wav"),
    ("assets", "path", "missing.wav"),
])
def test_bad_row_has_actionable_diagnostic(root, data, table, field, value):
    data[table][0][field] = value
    write(root, data)
    report = load_content(root).report("dev")
    assert not report["passed"]
    assert any(i["file"] == table + ".json" and i["recordId"] and i["field"].startswith("[0]")
               and i["reason"] and i["fix"] for i in report["issues"])


def test_unreachable_event_and_or_alternative(root, data):
    story = data["stories"][0]
    story["events"][2]["requiresAny"] = [["fact12"]]
    write(root, data)
    report = load_content(root).report("dev")
    assert any(i["recordId"] == "event12" and "不可达" in i["reason"] for i in report["issues"])
    story["events"][2]["requiresAny"].append(["fact0"])
    write(root, data)
    assert load_content(root).report("release")["passed"]


def test_pending_audio_blocks_dependent_task(root, data):
    data["assets"][0]["usage"] = "DEBUG_ONLY"
    data["tasks"][0].update(taskType="DIALECT", resultType="DialectResult", tagLabels={},
                            allowedTagIds=[], allowedPhraseIds=["phrase0"])
    write(root, data)
    package = load_content(root)
    assert package.report("dev")["passed"]
    report = package.report("release")
    assert not report["passed"]
    assert report["counts"]["tasks"]["pending"] == 1
    assert report["counts"]["tasks"]["missing"] == 0


def test_nested_references_and_bad_time(root, data):
    data["stories"][0]["events"][0]["requiresAny"] = [["missing"]]
    data["places"][0]["walkEdges"][0]["minutes"] = -1
    write(root, data)
    report = load_content(root).report("dev")
    assert not report["passed"]
    fields = {i["field"] for i in report["issues"]}
    assert "[0].events[0].requiresAny[0]" in fields
    assert "[0].walkEdges.0.minutes" in fields


@pytest.mark.parametrize("raw", [b"{}", b"not json", b"\xff", b'[{"a":1,"a":2}]'])
def test_missing_and_malformed_files(root, raw):
    (root / "themes.json").write_bytes(raw)
    report = load_content(root).report("dev")
    assert not report["passed"]
    assert {i["file"] for i in report["issues"] if i["severity"] == "error"} == {
        f"{key}.json" for key in TABLES
    }


def test_classic_ten_stations_and_directed_gaps(root, data):
    from backend.content.ab3 import missing_geography

    data["places"].extend(dict(data["places"][0], placeId=f"p{i}", walkEdges=[])
                          for i in range(6, 10))
    write(root, data)
    report = load_content(root).report("release")
    assert not any(i["field"] == "places" and "\u8d85\u8fc7" in i["reason"]
                   for i in report["issues"])
    stations = [{"placeId": f"s{i}"} for i in range(10)]
    assert len(missing_geography(dict(stations=stations, places=[]))[1]) == 90
    places = [dict(s, walkEdges=[dict(fromPlaceId=s["placeId"], toPlaceId=t["placeId"],
                                    source="MEASURED", minutes=5, evidence="survey")
                                 for t in stations if s != t])
              for s in stations]
    places[0]["walkEdges"].pop(0)
    assert missing_geography(dict(stations=stations, places=places)) == ([], [("s0", "s1")])


def test_ab3_rejects_wrong_ending_and_unbound_role():
    from backend.content.ab3 import binding_gaps

    data = dict(tasks=[dict(taskId="photo", roleIds=[])],
                taskLinks=[dict(taskId="photo", roleIds=["artist"], adjudication="OK")],
                storyLinks=[dict(storyId="lake", endingIds=["delivery"])],
                endings=[dict(endingId="delivery")], events=[])
    reports = {"lake": dict(events={}, endings={"intent": dict(status="REACHABLE")})}
    gaps = binding_gaps(data, reports)
    assert gaps["missingEndings"] == ["delivery"]
    assert gaps["bindingErrors"] == {"photo": "ROLE_MISMATCH", "intent": "INVALID_ENDING_BINDING"}


def test_ab3_requires_evidence_and_unique_direction():
    from backend.content.ab3 import missing_geography

    a = dict(fromPlaceId="a", toPlaceId="b", source="APPROVED", minutes=5, evidence="survey")
    b = dict(fromPlaceId="b", toPlaceId="a", source="UNREACHABLE", minutes=None, evidence="closed")
    stations = [dict(placeId=i) for i in ("a", "b")]
    for edges in ([a], [a, a], [dict(a, evidence=None)], [dict(a, source="ESTIMATED")],
                  [dict(a, fromPlaceId="c")], [dict(toPlaceId="b")]):
        data = dict(stations=stations, places=[dict(stations[0], walkEdges=edges),
                                               dict(stations[1], walkEdges=[b])])
        assert missing_geography(data) == ([], [] if edges == [a] else [("a", "b")])


def test_ab3_requires_unambiguous_task_links():
    from backend.content.ab3 import binding_gaps

    task = dict(taskId="photo", roleIds=["artist"], completion="OK")
    link = dict(taskId="photo", roleIds=["artist"], adjudication="OK")
    data = dict(tasks=[task], storyLinks=[], endings=[], events=[])
    for links, reason in [([], "NO_TASK_LINK"), ([link, link], "DUPLICATE_TASK_LINK"),
                          ([dict(link, adjudication=" ")], "NO_ADJUDICATION")]:
        assert binding_gaps(dict(data, taskLinks=links), {})["bindingErrors"] == {"photo": reason}
    assert binding_gaps(dict(data, taskLinks=[link], interactions=[task]), {})["bindingErrors"] == {
        "photo": "DUPLICATE_TEMPLATE"}
    assert not binding_gaps(dict(data, taskLinks=[link]), {})["bindingErrors"]


def test_ab3_separates_asset_notices_from_planning_blockers():
    from backend.content.ab3 import issue_summary

    issues = [dict(file="assets.json", severity="pending", field="[0].usage"),
              dict(file="assets.json", severity="error", field="[1].usage"),
              dict(file="places.json", severity="gap", field="walkEdges")]
    issues += [dict(file="places.json", severity="pending", field=f"[{i}].walkEdges[1].source")
               for i in range(2)]
    summary = issue_summary(issues)
    assert summary["planningBlockers"] == 4
    assert summary["assetNotices"] == 1
    assert summary["groups"]["pending"]["places.json:walkEdges.source"] == 2

"""Synthetic P1.2 geography only. No fixture is copied into the formal library."""

import json
import subprocess
import sys

import pytest
from pydantic import ValidationError

from backend.content.matrix import build_matrix
from backend.content.schema import Location, SurveyLocation
from backend.models.planning import WalkEdge


def locations(n):
    return [
        dict(
            placeId=f"point_{i}", displayName=f"测试点 {i}", entrance=f"入口 {i}",
            coordinateStatus="VERIFIED", latitude=10.0 + i / 100, longitude=20.0,
            coordinateSystem="WGS84", triggerRadiusMeters=20, visitMinutes=10,
            restrictions=[], openingHours="08:00-17:00", sourceUrls=["https://example.org/mock"],
            walkEdges=[
                dict(fromPlaceId=f"point_{i}", toPlaceId=f"point_{j}", minutes=i + 2*j + 1,
                     source="MEASURED", evidence="synthetic test")
                for j in range(n) if i != j
            ],
        )
        for i in range(n)
    ]


def save(root, rows):
    path = root / "places.json"
    path.write_text(json.dumps(rows, ensure_ascii=False), encoding="utf-8")
    return path


@pytest.mark.parametrize("n,expected", [(6, 30), (7, 42), (8, 56)])
def test_direction_counts_costs_and_read_only(tmp_path, n, expected):
    rows = locations(n)
    rows[1]["coordinateSystem"] = "GCJ02"
    path = save(tmp_path, rows[::-1])
    original = path.read_bytes()
    report = build_matrix(tmp_path, "release")
    assert report["ready"] and report["passed"]
    assert report["coverage"]["verifiedRatio"] == 1
    assert report["coverage"]["expected"] == report["coverage"]["usable"] == expected
    assert len(report["walkEdges"]) == expected
    assert report["minutes"]["point_0"]["point_1"] == 3
    assert report["minutes"]["point_1"]["point_0"] == 2
    assert report["minutes"]["point_1"]["point_1"] is None
    assert report["places"][1]["coordinateSystem"] == "GCJ02"
    assert report["places"][1]["entrance"] == "入口 1"
    assert path.read_bytes() == original


def test_missing_reverse_is_a_placeholder_only(tmp_path):
    rows = locations(6)
    rows[1]["walkEdges"].pop(0)
    save(tmp_path, rows)
    report = build_matrix(tmp_path)
    assert report["passed"] and not report["ready"]
    assert report["coverage"]["recorded"] == 29
    assert report["coverage"]["missing"] == 1
    assert report["coverage"]["verifiedRatio"] == pytest.approx(29/30)
    assert report["minutes"]["point_1"]["point_0"] is None
    assert report["minutes"]["point_0"]["point_1"] == 3
    assert report["review"][0]["recordId"] == "point_1:point_0"
    assert report["walkEdges"][5] == dict(fromPlaceId="point_1", toPlaceId="point_0",
                                          source="PENDING", minutes=None, evidence=None)
    assert not build_matrix(tmp_path, "release")["passed"]


@pytest.mark.parametrize("source,cost,usable,ready", [
    ("PENDING", None, None, False),
    ("ESTIMATED", 6, None, False),
    ("APPROVED", 7, 7, True),
    ("UNREACHABLE", None, None, True),
])
def test_cost_provenance(tmp_path, source, cost, usable, ready):
    rows = locations(6)
    rows[0]["walkEdges"][0].update(source=source, minutes=cost)
    save(tmp_path, rows)
    report = build_matrix(tmp_path, "release")
    assert report["passed"] is ready
    assert report["coverage"][source.lower()] == 1
    assert report["coverage"]["usable"] == (29 if usable is None else 30)
    assert report["minutes"]["point_0"]["point_1"] == usable
    assert report["walkEdges"][0]["minutes"] == cost
    assert report["walkEdges"][0]["evidence"] == "synthetic test"


@pytest.mark.parametrize("change", [
    dict(source="UNREACHABLE", minutes=2), dict(source="UNREACHABLE", minutes=None, evidence=None),
    dict(source="APPROVED", evidence="  "), dict(source="PENDING", minutes=4),
    dict(minutes=0), dict(minutes=True), dict(toPlaceId="point_0"),
    dict(toPlaceId="unknown"), dict(fromPlaceId="point_2"),
])
def test_invalid_direction_never_returns_partial_costs(tmp_path, change):
    rows = locations(6)
    rows[0]["walkEdges"][0].update(change)
    save(tmp_path, rows)
    report = build_matrix(tmp_path)
    assert not report["passed"]
    assert report["minutes"] is None and report["review"]


def test_duplicate_direction_and_candidate_file(tmp_path):
    rows = locations(6)
    rows[0]["walkEdges"].append(dict(rows[0]["walkEdges"][0], minutes=99))
    save(tmp_path, rows)
    assert build_matrix(tmp_path)["minutes"] is None
    save(tmp_path, [dict(candidatePlaceId="one", displayName="candidate")])
    assert not build_matrix(tmp_path)["passed"]


def test_unknown_entrance_excludes_both_directions(tmp_path):
    rows = locations(6)
    rows[0].update(entrance=None, coordinateStatus="PENDING", latitude=None, longitude=None,
                   coordinateSystem=None, triggerRadiusMeters=None)
    save(tmp_path, rows)
    report = build_matrix(tmp_path)
    assert report["coverage"]["usable"] == 20
    assert not report["places"][0]["usable"]
    assert all(report["minutes"]["point_0"][p] is None and report["minutes"][p]["point_0"] is None
               for p in report["minutes"])
    assert any(item["field"].endswith(".entrance") for item in report["review"])
    assert SurveyLocation.model_validate(rows[0]).earliest_visit(540) is None


def test_visit_fits_continuous_window():
    place = SurveyLocation.model_validate(locations(1)[0])
    assert place.earliest_visit(470).wait_minutes == 10
    assert place.earliest_visit(1005, 5).end_minute == 1020
    assert place.earliest_visit(1006, 5) is None
    assert place.earliest_visit(1020) is None
    with pytest.raises(ValueError):
        place.earliest_visit(480, -1)


def test_cannot_use_closed_interval_for_dwell():
    row = locations(1)[0]
    row.update(openingHours="分段开放", openingWindows=[
        dict(opensAt="08:00", closesAt="12:00"), dict(opensAt="13:30", closesAt="17:00"),
    ])
    place = SurveyLocation.model_validate(row)
    assert place.earliest_visit(710).end_minute == 720
    after_break = place.earliest_visit(711)
    assert (after_break.start_minute, after_break.wait_minutes) == (810, 99)
    assert place.earliest_visit(480, 235) is None


@pytest.mark.parametrize("hours", [None, "开放时间以现场为准"])
def test_no_assumed_opening_hours(tmp_path, hours):
    rows = locations(6)
    rows[0]["openingHours"] = hours
    save(tmp_path, rows)
    report = build_matrix(tmp_path)
    assert not report["ready"]
    assert report["coverage"]["usable"] == 20


@pytest.mark.parametrize("hours", ["09:00-08:00", "00:00-24:01", "25:00-26:00", "17:00-17:00"])
def test_invalid_hours(hours):
    with pytest.raises(ValidationError):
        SurveyLocation.model_validate(dict(locations(1)[0], openingHours=hours))


def test_overlapping_windows_and_impossible_stay(tmp_path):
    rows = locations(6)
    rows[0].update(openingHours="分段开放", openingWindows=[
        dict(opensAt="09:00", closesAt="12:00"), dict(opensAt="11:00", closesAt="15:00"),
    ])
    with pytest.raises(ValidationError):
        SurveyLocation.model_validate(rows[0])
    rows[0].update(openingHours="09:00-09:09", openingWindows=[])
    save(tmp_path, rows)
    assert not build_matrix(tmp_path)["passed"]


@pytest.mark.parametrize("description", [None, "全天", "08:00-12:00"])
def test_conflicting_or_unverified_hours(description):
    row = locations(1)[0]
    row.update(openingHours=description, openingWindows=[dict(opensAt="09:00", closesAt="11:00")])
    with pytest.raises(ValidationError):
        SurveyLocation.model_validate(row)


def test_shared_reader_and_matrix_agree_on_checked_directions(tmp_path):
    from backend.content.reader import load_content

    rows = locations(6)
    for row in rows:
        row.update(area="区域", intro="简介", observables=[], cultureNotes=[], meaning="含义", tags=[])
    rows[0]["walkEdges"][0].update(source="UNREACHABLE", minutes=None)
    rows[0]["walkEdges"][1].update(source="APPROVED")
    rows[0]["walkEdges"][2].update(source="ESTIMATED")
    save(tmp_path, rows)
    content = load_content(tmp_path)
    assert content.report("dev")["counts"]["walkEdges"]["usable"] == 29
    matrix = build_matrix(tmp_path)
    assert matrix["coverage"]["verified"] == 29
    assert matrix["coverage"]["usable"] == 28
    assert matrix["minutes"]["point_0"]["point_1"] is None


def test_geo_draft_keeps_seven_table_contract_strict():
    row = locations(1)[0]
    SurveyLocation.model_validate(row)
    with pytest.raises(ValidationError):
        Location.model_validate(row)
    assert WalkEdge.model_validate(locations(2)[0]["walkEdges"][0]).verified_minutes == 3


def test_cli_empty_then_complete(tmp_path):
    args = [sys.executable, "-X", "utf8", "-m", "backend.content.matrix",
            "--root", str(tmp_path), "--mode", "release"]
    for size, code in [(0, 1), (6, 0)]:
        save(tmp_path, locations(size))
        result = subprocess.run(args, capture_output=True, encoding="utf-8", check=False)
        assert result.returncode == code, result.stderr
        report = json.loads(result.stdout)
        assert report["coverage"]["expected"] == size * (size - 1)
        if not size:
            assert report["coverage"]["verifiedRatio"] is None and not report["ready"]


def test_unknown_dwell_is_only_valid_while_pending():
    row = locations(6)[0]
    row["visitMinutes"] = None
    with pytest.raises(ValidationError):
        SurveyLocation.model_validate(row)
    row.update(coordinateStatus="PENDING", latitude=None, longitude=None,
               coordinateSystem=None, triggerRadiusMeters=None)
    assert SurveyLocation.model_validate(row).earliest_visit(600) is None

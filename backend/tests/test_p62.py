import json

import pytest

from backend.evaluation.batch import METHODS, audit, execute, prepare, scenarios, Scenario


def test_paired(tmp_path):
    prepare(tmp_path)
    cases = scenarios(tmp_path)
    assert len(cases) == 30
    assert len({json.dumps(e["input"]["state"]["snapshot"]["route"]) for e in cases.values()}) == 10
    for key in ("trip_00_skip", "trip_03_refuse", "trip_09_shorten"):
        case = Scenario.model_validate_json(json.dumps(cases[key]["input"]))
        for method in METHODS:
            assert execute(case, tmp_path, method)["status"] != "SERVICE_ERROR"


def test_duplicate_rejected(tmp_path):
    (tmp_path / "scenarios.json").write_text("{}")
    (tmp_path / "results.jsonl").write_text('{"scenario":"a","method":"fixed"}\n' * 90)
    with pytest.raises(ValueError, match="duplicate"):
        audit(tmp_path)

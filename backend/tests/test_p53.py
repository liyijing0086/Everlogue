import json
from pathlib import Path

import pytest

from backend.evaluation.pilot import Scenario, run, verify
from backend.models.planning import Proposal, ReplanRequest
from backend.tests.test_repair_solver import data, root, scenario, state, story, write


def test_pilot(tmp_path, root, data, scenario, state):
    write(root, data)
    source = Path(__file__).parent / "fixtures/p53.json"
    output = tmp_path / "pilot.json"
    row = run(source, root, output)
    assert json.loads(output.read_bytes()) == row
    assert row["pilot"] and not row["formal"] and row["historyUnchanged"]
    assert row["returned"] == row["recovered"] == 1 and not row["timeouts"]
    report = row["validation"]
    assert report["replay"]["totalMinutes"] == 27 and report["replay"]["endPlaceId"] == "p4"
    assert report["preserved"] == ["choice:believe:preserve_trust"]
    print("P53", row["status"], row["elapsedMs"], report["preserved"], output.name)
    with pytest.raises(FileExistsError):
        run(source, root, output)

    case = Scenario.model_validate_json(source.read_bytes())
    assert case.state == state
    request = ReplanRequest(snapshot=case.state.snapshot, currentPlaceId=case.state.currentPlaceId,
                            currentTime=case.state.currentTime, **case.disturbance.model_dump(exclude={"name"}))
    proposal = Proposal.model_validate_json(json.dumps(row["candidate"]))
    proposal.preview.totalMinutes += 1
    bad = verify(case, request, proposal, root)
    assert not bad["passed"] and bad["replay"]["code"] == "TOTAL_MISMATCH"


def test_missing_final_event(tmp_path, root, data, scenario):
    write(root, data)
    sample = json.loads((Path(__file__).parent / "fixtures/p53.json").read_bytes())
    assert sample["state"]["snapshot"]["route"]["stops"][-1]["tasks"].pop()["taskInstanceId"] == "item_5"
    source = tmp_path / "missing.json"
    source.write_text(json.dumps(sample), encoding="utf8")
    row = run(source, root, tmp_path / "failure.json")
    assert row["status"] == "INFEASIBLE" and row["historyUnchanged"]
    assert row["candidate"] is None and row["recovered"] == row["returned"] == 0

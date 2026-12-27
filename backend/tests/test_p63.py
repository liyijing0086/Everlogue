from pathlib import Path

from backend.evaluation.report import distance, generate, summary


def test_run_001():
    table, rows = generate(Path("docs/p62/run-001"))
    assert len(rows) == 90
    assert table == Path("docs/p63/summary.md").read_text(encoding="utf8")
    group = [r for r in rows if r["method"] == "joint" and r["kind"] == "refuse"]
    assert summary(group) == [10, "3/10 (30.0%)", "3/3 (100.0%)", "3/10 (30.0%)",
                              "3/10 (30.0%)", "3/10 (30.0%)", "1.00", "1.00", "-5.00",
                              "20.505", 59.235, 7, 0, 0]
    example = next(r for r in rows if r["method"] == "greedy" and r["scenario"] == "trip_01_refuse")
    assert example["ending"] and not example["success"] and not example["kept"]
    assert example["failure"] == "MISSING_CONSEQUENCE"


def test_zero_and_failures():
    rows = [dict(status=s, ms=i, returned=False, causal=False, ending=False, success=False,
                 kept=0, required=0) for i, s in enumerate(["UNKNOWN", "SERVICE_ERROR", "INFEASIBLE"])]
    values = summary(rows)
    assert values[2] == values[5] == values[6] == "不适用"
    assert values[-3:] == [1, 1, 1]
    assert distance(["a", "b", "a"], ["a", "a"]) == 1
    assert distance([], ["a", "b"]) == 2

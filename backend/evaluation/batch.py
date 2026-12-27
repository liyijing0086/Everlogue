"""P6.2 paired synthetic benchmark. Run from the repository root."""
import argparse
import hashlib
import json
import platform
import subprocess
from importlib.metadata import version
from itertools import product
from pathlib import Path
from tempfile import TemporaryDirectory
from time import perf_counter

from backend.evaluation.compare import Scenario, compare
from backend.planner.checker import RouteChecker

FIXTURES = Path("backend/tests/fixtures")
METHODS = ("fixed", "greedy", "joint")
KINDS = ("skip", "refuse", "shorten")
SECONDS = 5.0


def dump(data):
    return json.dumps(data, ensure_ascii=False, sort_keys=True, allow_nan=False)


def prepare(root):
    pack = json.loads((FIXTURES / "p62-pack.json").read_bytes())
    for name in ("assets", "characters", "dialects", "places", "stories", "tasks", "themes"):
        (root / f"{name}.json").write_text(dump(pack[name]), encoding="utf8")


def scenarios(root):
    template = (FIXTURES / "p53.json").read_bytes()
    paths = list(product(("p0", "p5"), ("p2", "p5", "p0"), ("p3", "p4")))
    paths = [p for p in paths if p[0] != p[1]]
    # Two return visits exercise distinct stops at a previously visited place.
    paths.extend([("p0", "p0", "p3"), ("p5", "p5", "p4")])
    cases = {}
    for i, (start, witness, finish) in enumerate(paths):
        trip = f"trip_{i:02}"
        case = Scenario.model_validate_json(template)
        state = case.state
        snap = state.snapshot
        req = snap.request
        req.base.scenePackId = "p62_synthetic"
        req.base.tripId = trip
        req.roleId = ("role0", "role3")[(i // 2) % 2]
        req.startPlaceId = start
        req.endPlaceId = "p4" if finish == "p3" else "p3"
        req.budgetMinutes = 70 + i * 2
        state.remainingMinutes = req.budgetMinutes - 35
        for result in state.results:
            result.tripId = trip
        for stop, place in zip(snap.route.stops, (start, "p1", witness, finish), strict=True):
            stop.placeId = place
        if i % 2:
            snap.selectedChoiceIds = ["verify"]
            state.consequencesByChoice = {"verify": ["require_witness"]}
            case.consequenceRules = {"require_witness": [["witness", "link"]]}
        baseline = RouteChecker(req, root).check(snap.route, case.endingId)
        if not baseline["valid"]:
            raise ValueError((trip, baseline))
        action = case.disturbance
        action.skipStopIds = []
        action.remainingMinutes = state.remainingMinutes
        control = compare(case, root, methods=("fixed",))["methods"]["fixed"]
        if not control["passed"]:
            raise ValueError((trip, control))
        for kind in KINDS:
            action.name = f"{trip}_{kind}"
            action.skipStopIds = ["s2"] if kind == "skip" else []
            action.refusedTaskInstanceIds = ["item_3"] if kind == "refuse" else []
            action.remainingMinutes = 18 + i if kind == "shorten" else state.remainingMinutes
            cases[action.name] = dict(kind=kind, input=case.model_dump(mode="json"),
                                      initial=baseline, unchanged=control["validation"])
    return cases


def execute(case, root, method):
    start = perf_counter()
    try:
        result = compare(case, root, SECONDS, methods=(method,))["methods"][method]
    except Exception as exc:
        result = dict(status="SERVICE_ERROR", reason=type(exc).__name__, passed=False,
                      validation=None, stops=None)
    wall = perf_counter() - start
    result["wallMs"] = round(wall * 1000, 3)
    if wall > SECONDS:
        result.update(status="UNKNOWN", passed=False, reason="TIME_LIMIT")
    if not result["passed"]:
        result["failure"] = (result["validation"] or {}).get("code") or result["reason"] or result["status"]
    return result


def audit(folder):
    cases = json.loads((folder / "scenarios.json").read_bytes())
    rows = [json.loads(line) for line in (folder / "results.jsonl").read_bytes().splitlines()]
    expected = set(product(cases, METHODS))
    actual = {(r["scenario"], r["method"]) for r in rows}
    if len(rows) != 90 or len(cases) != 30 or actual != expected:
        raise ValueError("missing or duplicate result")
    groups = {}
    for key, entry in cases.items():
        case = Scenario.model_validate_json(dump(entry["input"]))
        if case.disturbance.name != key or not entry["initial"]["valid"] or not entry["unchanged"]["valid"]:
            raise ValueError(key)
        groups.setdefault(case.state.snapshot.request.base.tripId, []).append(entry)
    if len(groups) != 10:
        raise ValueError("trip count")
    for group in groups.values():
        if {e["kind"] for e in group} != set(KINDS) or len({dump(e["input"]["state"]) for e in group}) != 1:
            raise ValueError("unpaired input")
    for row in rows:
        if row["input"] != cases[row["scenario"]]["input"] or row["run"] != folder.name:
            raise ValueError("input or run mismatch")
    return rows


def run(folder):
    folder.mkdir(parents=True, exist_ok=False)
    files = [*Path("backend").rglob("*.py"), FIXTURES / "p53.json", FIXTURES / "p62-pack.json"]
    digest = hashlib.sha256()
    for file in sorted(files):
        digest.update(file.as_posix().encode() + b"\0" + file.read_bytes())
    meta = dict(run=folder.name, commit=subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip(),
                sourceDigest=digest.hexdigest(), platform=platform.platform(), python=platform.python_version(),
                packages={p: version(p) for p in ("ortools", "networkx", "pydantic")},
                seconds=SECONDS, seed=42, workers=1)
    (folder / "environment.json").write_text(dump(meta) + "\n", encoding="utf8")
    with TemporaryDirectory() as temp:
        root = Path(temp)
        prepare(root)
        cases = scenarios(root)
        (folder / "scenarios.json").write_text(dump(cases) + "\n", encoding="utf8")
        with (folder / "results.jsonl").open("x", encoding="utf8", newline="\n") as out:
            for name, entry in cases.items():
                for method in METHODS:
                    case = Scenario.model_validate_json(dump(entry["input"]))
                    result = execute(case, root, method)
                    row = dict(run=folder.name, scenario=name, method=method, input=entry["input"], output=result)
                    print(dump(row), file=out, flush=True)
    rows = audit(folder)
    print(folder.name, len(cases), len(rows), "service errors",
          sum(row["output"]["status"] == "SERVICE_ERROR" for row in rows))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    run(parser.parse_args().folder)

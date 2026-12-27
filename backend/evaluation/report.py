"""Read-only P6.3 replay and paired descriptive statistics."""
import argparse
import json
from math import ceil, isfinite
from pathlib import Path
from statistics import mean, median
from tempfile import TemporaryDirectory

from backend.content.causality import satisfied_group
from backend.content.schema import Substitution
from backend.evaluation.batch import KINDS, METHODS, Scenario, audit, dump, prepare
from backend.evaluation.compare import check_sources, fixed
from backend.models.planning import ReplanRequest, Route
from backend.planner.checker import RouteChecker


def distance(a, b):
    row = list(range(len(b) + 1))
    for i, left in enumerate(a, 1):
        prev, row = row, [i]
        for j, right in enumerate(b, 1):
            row.append(min(prev[j] + 1, row[-1] + 1, prev[j-1] + (left != right)))
    return row[-1]


def measure(row, entry, root):
    out = row["output"]
    case = Scenario.model_validate_json(dump(row["input"]))
    state = case.state
    snap = state.snapshot
    status = out["status"]
    ms = out["wallMs"]
    if not isfinite(ms) or ms < 0:
        raise ValueError("invalid duration")
    obligations = [case.consequenceRules[key] for keys in state.consequencesByChoice.values() for key in keys]
    returned = out["stops"] is not None and status not in ("UNKNOWN", "SERVICE_ERROR", "INFEASIBLE")
    result = dict(method=row["method"], scenario=row["scenario"], kind=entry["kind"], ms=ms,
                  status=status, failure=out.get("failure"), returned=returned, causal=False,
                  ending=False, success=False, required=len(obligations), kept=0)
    if not returned:
        if out["passed"]:
            raise ValueError("success without route")
        return result
    request = ReplanRequest(snapshot=snap, currentPlaceId=state.currentPlaceId, currentTime=state.currentTime,
                            **case.disturbance.model_dump(exclude={"name"}))
    checker = RouteChecker(request, root)
    route = Route.model_validate(dict(stops=out["stops"])) if out["stops"] else None
    stops = route.stops if route else []
    rules = {k: Substitution.model_validate(v) for k, v in out["substitutions"].items()}
    nodes = checker.graphs.causality.nodes
    source_error = check_sources(request, stops, out["sourceOrder"], rules, nodes)
    replay = checker.check_remainder(route, case.endingId, rules)
    # Replay dependencies after removing operations unavailable under the disturbance.
    story = nodes["ending", case.endingId]["storyId"]
    known = set(snap.acquiredFactIds) | {k[1] for k, v in nodes(data=True)
             if k[0] == "fact" and v["storyId"] == story and v["initial"]}
    done = {t.eventId for s in snap.route.stops for t in s.tasks
            if t.taskInstanceId in snap.completedTaskInstanceIds}
    causal = True
    for stop in stops:
        if stop.stopId in request.skipStopIds:
            continue
        for task in stop.tasks:
            if task.taskInstanceId in request.refusedTaskInstanceIds:
                continue
            event = nodes["event", task.eventId]
            rule = rules.get(task.taskInstanceId)
            if (satisfied_group(event["requiresAny"], known) is None
                    or (rule and satisfied_group(rule.requiresAny, known) is None)
                    or set(event["excludesEventIds"]) & done
                    or any(task.eventId in nodes["event", e]["excludesEventIds"] for e in done)):
                causal = False
                continue
            known.update(rule.factIds if rule else event["producesFactIds"])
            done.add(task.eventId)
    causal &= satisfied_group(nodes["ending", case.endingId]["requiresAny"], known) is not None
    ending = replay["valid"] and not source_error
    kept = sum(satisfied_group(groups, known) is not None for groups in obligations) if ending else 0
    success = ending and causal and kept == len(obligations)
    if success != out["passed"]:
        raise ValueError(f"replay mismatch: {row['scenario']} {row['method']}")
    result.update(causal=causal, ending=ending, success=success, kept=kept)
    if success:
        result.update(edits=distance([s.placeId for s in fixed(snap)], [s.placeId for s in stops]),
                      substitutions=len(rules),
                      delta=replay["totalMinutes"] - entry["unchanged"]["totalMinutes"])
    return result


def ratio(a, b):
    return f"{a}/{b} ({a/b:.1%})" if b else "不适用"


def summary(rows):
    def total(key):
        return sum(r[key] for r in rows)
    n = len(rows)
    good = [r for r in rows if r["success"]]
    times = sorted(r["ms"] for r in rows)
    return [n, ratio(total("returned"), n), ratio(total("causal"), total("returned")),
            ratio(total("ending"), n), ratio(len(good), n), ratio(total("kept"), total("required")),
            *[f"{mean(r[k] for r in good):.2f}" if good else "不适用"
              for k in ("edits", "substitutions", "delta")],
            f"{median(times):.3f}" if n else "不适用",
            times[ceil(.95*n)-1] if n else "不适用",
            *[sum(r["status"] == s for r in rows) for s in ("INFEASIBLE", "UNKNOWN", "SERVICE_ERROR")]]


def generate(folder):
    raw = audit(folder)
    cases = json.loads((folder / "scenarios.json").read_bytes())
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        prepare(root)
        rows = [measure(row, cases[row["scenario"]], root) for row in raw]
    header = "方法 扰动 样本 可查路线 因果正确 合法结局 修复成功 后果保留 站序距离 替换数 分钟差 中位ms P95ms 无解 超时 服务错误".split()
    lines = [f"# P6.3 · {folder.name}", "", "| " + " | ".join(header) + " |",
             "|" + "---|" * len(header)]
    for kind in ("全部", *KINDS):
        for method in METHODS:
            group = [r for r in rows if r["method"] == method and kind in ("全部", r["kind"])]
            lines.append("| " + " | ".join(map(str, [method, kind, *summary(group)])) + " |")
    return "\n".join(lines) + "\n", rows


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    table, details = generate(args.folder)
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "summary.md").write_text(table, encoding="utf8", newline="\n")
    (args.output / "details.jsonl").write_text("".join(dump(r) + "\n" for r in details),
                                              encoding="utf8", newline="\n")
    print(table)

"""Compare a single immutable observation. No progress writes or generated results."""
import argparse
import json
from pathlib import Path
from time import perf_counter

from backend.content.causality import satisfied_group
from backend.content.schema import Substitution
from backend.evaluation.pilot import Scenario
from backend.models.planning import ReplanRequest, Route, Stop, TaskInstance
from backend.planner.checker import RouteChecker
from backend.planner.solver import Settings
from backend.repair.gaps import analyze_loaded
from backend.repair.inputs import normalize
from backend.repair.search import options
from backend.repair.solver import repair_plan


def fixed(snapshot):
    stops = []
    for stop in snapshot.route.stops:
        pending = [t for t in stop.tasks if t.taskInstanceId not in snapshot.completedTaskInstanceIds]
        if pending or (not stop.tasks and stop.stopId not in snapshot.visitedStopIds):
            stops.append(stop.model_copy(update={"tasks": pending}))
    return stops


def validate(checker, ending, obligations, stops, rules):
    route = Route(stops=stops) if stops else None
    report = checker.check_remainder(route, ending, rules)
    if not report["valid"]:
        return report
    nodes = checker.graphs.causality.nodes
    story = nodes["ending", ending]["storyId"]
    facts = {k[1] for k, row in nodes(data=True)
             if k[0] == "fact" and row["storyId"] == story and row["initial"]}
    facts.update(checker.replan.snapshot.acquiredFactIds)
    facts.update(report["projectedFactIds"])
    missing = [key for key, groups in obligations.items() if satisfied_group(groups, facts) is None]
    if missing:
        return report | dict(valid=False, code="MISSING_CONSEQUENCE", missing=missing)
    return report


def check_sources(request, stops, sources, rules, nodes):
    """Reject relabelled history, refusals and substitutions without a binding."""
    snap = request.snapshot
    old = {t.taskInstanceId: (s, t) for s in snap.route.stops for t in s.tasks}
    items = [(s, t) for s in stops for t in s.tasks]
    if len(items) != len(sources) or len(set(sources)) != len(sources):
        return "INVALID_SOURCES"
    refused = {(old[k][1].eventId, old[k][1].taskId) for k in request.refusedTaskInstanceIds}
    skipped = {s.placeId for s in snap.route.stops if s.stopId in request.skipStopIds}
    for (stop, task), key in zip(items, sources):
        if key not in old or key in snap.completedTaskInstanceIds:
            return "INVALID_HISTORY"
        owner, original = old[key]
        if (task.eventId, task.taskId) in refused:
            return "REFUSED_BINDING"
        rule = rules.get(task.taskInstanceId)
        if rule:
            if stop.placeId in skipped or rule.model_dump() not in nodes["task", original.taskId]["substitutions"]:
                return "INVALID_SUBSTITUTION"
        elif (task.eventId, task.taskId) != (original.eventId, original.taskId):
            return "INVALID_BINDING"
        elif owner.stopId in request.skipStopIds and stop.placeId == owner.placeId:
            return "SKIPPED_STOP"
        elif stop.placeId != owner.placeId and stop.placeId in skipped:
            return "SKIPPED_STOP"
    return None


def greedy(checker, work, gaps, ending, obligations, deadline):
    # Share the binding catalogue only. No solution, gap explanation or future results.
    choices = list(options(checker, gaps, work, ending, obligations))
    used, events, steps = set(), set(), []
    stops, rules, elapsed = [], {}, 0
    reserved = set(gaps["instances"]) | {s.stopId for s in checker.replan.snapshot.route.stops}
    while True:
        if perf_counter() >= deadline:
            return None, {}, steps, "UNKNOWN"
        if validate(checker, ending, obligations, stops, rules)["valid"]:
            return stops, rules, steps, "FINISHED"
        best = None
        index = len(steps)
        while f"g_stop_{index}" in reserved or f"g_item_{index}" in reserved:
            index += 1
        instance = f"g_item_{index}"
        for action, move in choices:
            if perf_counter() >= deadline:
                return None, {}, steps, "UNKNOWN"
            if move.source in used or action.event in events:
                continue
            task = TaskInstance(taskInstanceId=instance, taskId=action.task, eventId=action.event)
            if stops and stops[-1].placeId == action.place:
                last = stops[-1]
                trial = stops[:-1] + [last.model_copy(update={"tasks": last.tasks + [task]})]
            else:
                trial = stops + [Stop(stopId=f"g_stop_{index}", placeId=action.place, tasks=[task])]
            bindings = rules | {instance: move.rule} if move.rule else rules
            prefix = checker._replay(trial, ending, bindings, prefix_only=True)
            if not prefix["valid"]:
                continue
            minutes = prefix["elapsedMinutes"]
            key = (minutes - elapsed, action.place, action.event, action.task, move.source,
                   move.rule.model_dump_json() if move.rule else "")
            if best is None or key < best[0]:
                best = key, trial, bindings, minutes, action, move
        if best is None:
            return stops, rules, steps, "DEAD_END"
        key, stops, rules, elapsed, action, move = best
        reserved.update([instance, stops[-1].stopId])
        used.add(move.source)
        events.add(action.event)
        steps.append(dict(source=move.source, event=action.event, kind=move.kind, increment=key[0]))


def compare(case: Scenario, root: Path, seconds=5.0, *, methods=("fixed", "greedy", "joint")):
    frozen = case.model_dump_json()
    results = {}
    settings = Settings(top_k=1, seconds=seconds)
    for method in methods:
        if method not in ("fixed", "greedy", "joint"):
            raise ValueError(method)
        local = Scenario.model_validate_json(frozen)
        state, ending = local.state, local.endingId
        request = ReplanRequest(snapshot=state.snapshot, currentPlaceId=state.currentPlaceId,
                                currentTime=state.currentTime, **local.disturbance.model_dump(exclude={"name"}))
        repair = normalize(state, request)
        obligations = {f"choice:{choice}:{key}": local.consequenceRules[key]
                       for choice, keys in state.consequencesByChoice.items() for key in keys}
        rules, steps, sources = {}, [], []
        reason = None
        start = perf_counter()
        if method == "fixed":
            stops, status = fixed(state.snapshot), "UNCHANGED"
            sources = [t.taskInstanceId for s in stops for t in s.tasks]
        elif method == "greedy":
            planner = RouteChecker(request, root)
            gaps = analyze_loaded(repair, state, planner.graphs, ending, local.consequenceRules)
            planner.plan = repair.remaining.request
            stops, rules, steps, status = greedy(planner, repair.remaining, gaps, ending,
                                                obligations, start + seconds)
            sources = [step["source"] for step in steps]
        else:
            result = repair_plan(repair, ending, root=root, consequence_rules=local.consequenceRules,
                                 settings=settings)
            status, stops = result["status"], None
            reason = result["reason"]
            if result["candidates"]:
                candidate = result["candidates"][0]
                sources = candidate["sourceOrder"]
                if candidate["endingId"] != ending:
                    raise ValueError("changed ending")
                stops = Route.model_validate(candidate["route"]).stops if candidate["route"] else []
                rules = {c["target"]["taskInstanceId"]: Substitution.model_validate(c["basis"])
                         for c in candidate["changes"] if c["kind"] == "SUBSTITUTE"}
        elapsed = perf_counter() - start
        if local.model_dump_json() != frozen or not repair.history.matches(state):
            raise RuntimeError("scenario mutated")
        report = None
        if stops is not None:
            checker = RouteChecker(request, root)
            report = validate(checker, ending, obligations, stops, rules)
            if report["valid"]:
                problem = check_sources(request, stops, sources, rules, checker.graphs.causality.nodes)
                if problem:
                    report = dict(valid=False, code=problem)
        results[method] = dict(status=status, reason=reason, elapsedMs=round(elapsed * 1000, 3),
                               stops=None if stops is None else [s.model_dump() for s in stops],
                               substitutions={k: v.model_dump() for k, v in rules.items()},
                               sourceOrder=sources, steps=steps, validation=report, passed=bool(report and report["valid"]))
    return dict(input=json.loads(frozen), methods=results)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scenario", type=Path)
    parser.add_argument("content", type=Path)
    args = parser.parse_args()
    sample = Scenario.model_validate_json(args.scenario.read_bytes())
    print(json.dumps(compare(sample, args.content), ensure_ascii=False, indent=2))

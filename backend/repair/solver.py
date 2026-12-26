"""Internal T2 repair entry point. No HTTP, persistence or automatic relaxation."""

from collections import Counter
from copy import copy
from dataclasses import asdict
from itertools import combinations
from pathlib import Path
from time import perf_counter
from uuid import uuid4

from ortools.sat.python import cp_model

from backend.content.causality import satisfied_group
from backend.content.reader import DEFAULT_ROOT
from backend.models.planning import ReplanRequest, Route
from backend.planner.checker import RouteChecker
from backend.planner.solver import Settings
from .gaps import _validate_input, analyze_loaded
from .inputs import RepairInput
from .search import RepairModel


def _baseline(checker, ending_id):
    """Original unfinished suffix from the same observation, before disruption."""
    original = copy(checker)
    snap = checker.replan.snapshot
    original.replan = checker.replan.model_copy(update=dict(
        remainingMinutes=1440, skipStopIds=[], refusedTaskInstanceIds=[]))
    stops = []
    for stop in snap.route.stops:
        tasks = [t for t in stop.tasks if t.taskInstanceId not in snap.completedTaskInstanceIds]
        if tasks:
            stops.append(stop.model_copy(update={"tasks": tasks}))
    report = original.check_remainder(Route(stops=stops) if stops else None, ending_id, {})
    return report.get("totalMinutes")


def _decode(search, solver, checker, ending_id, obligations, baseline):
    joint = search.joint
    visited = checker.replan.snapshot.visitedStopIds
    groups = []
    for i, row in enumerate(joint.slots):
        for j, flag in enumerate(row):
            if solver.value(flag):
                if solver.value(joint.starts[i]):
                    groups.append([])
                groups[-1].append((joint.actions[j], search.moves[j]))
                break

    stops, changes, sources, rules = [], [], [], {}
    claimed = set()
    for group in groups:
        place = group[0][0].place
        # Never attach new work to a historical stop. Keep instance IDs only
        # when their original owner and binding both survive.
        owners = [search.original[move.source]["stopId"] for _, move in group if move.kind == "KEEP"]
        owner = next((key for key in owners if key not in visited and key not in claimed), None)
        stop_id = owner or "stop_" + uuid4().hex
        claimed.add(stop_id)
        tasks = []
        for action, move in group:
            old = search.original[move.source]
            sources.append(move.source)
            retain = move.kind == "KEEP" and old["stopId"] == stop_id
            instance = move.source if retain else "item_" + uuid4().hex
            tasks.append(dict(taskId=action.task, taskInstanceId=instance, eventId=action.event))
            if move.rule:
                rules[instance] = move.rule
            if not retain:
                changes.append(dict(kind=move.kind if move.kind != "KEEP" else "REBIND",
                                    source=old, target=dict(stopId=stop_id, placeId=place, **tasks[-1]),
                                    basis=move.rule.model_dump() if move.rule else "event/task place binding"))
        stops.append(dict(stopId=stop_id, placeId=place, tasks=tasks))

    route = Route(stops=stops) if stops else None
    replay = checker.check_remainder(route, ending_id, rules)
    if not replay["valid"]:
        raise ValueError(f"replay failed: {replay}")
    nodes = checker.graphs.causality.nodes
    story = nodes["ending", ending_id]["storyId"]
    known = {k[1] for k, row in nodes(data=True)
             if k[0] == "fact" and row["storyId"] == story and row["initial"]}
    known.update(checker.replan.snapshot.acquiredFactIds)
    known.update(replay["projectedFactIds"])
    preserved = {key: satisfied_group(groups, known) for key, groups in obligations.items()}
    if any(group is None for group in preserved.values()):
        raise ValueError("unmet choice obligation")

    old = Counter(search.visits.values())
    new = Counter(s["placeId"] for s in stops)
    order = {key: i for i, key in enumerate(search.original) if key in search.kept}
    ranks = [order[key] for key in sources if key in order]
    dropped = [key for key in search.original if key not in sources]
    total = replay["totalMinutes"]
    costs = dict(changedVisits=sum((old-new).values()) + sum((new-old).values()),
                 taskEdits=sum(c["kind"] != "REBIND" for c in changes) + len(search.kept - set(sources)),
                 inversions=sum(a > b for a, b in combinations(ranks, 2)), totalMinutes=total)
    predicted = [solver.value(term) for term in search.costs]
    if list(costs.values())[:3] != predicted[:3] or total > predicted[3]:
        raise ValueError("repair costs disagree with replay")
    return dict(route=route.model_dump() if route else None, endingId=ending_id,
                replay=replay, preservedConsequences=preserved, changes=changes,
                droppedTaskInstanceIds=dropped, originalMinutes=baseline,
                deltaMinutes=None if baseline is None else total - baseline,
                costs=costs, sourceOrder=sources)


def repair_plan(repair: RepairInput, ending_id: str, *, root: Path = DEFAULT_ROOT,
                consequence_rules: dict[str, list[list[str]]] | None = None,
                settings: Settings = Settings(), capabilities: set[str] | None = None,
                included_tasks: frozenset[tuple[str, str]] = frozenset()) -> dict:
    """Find ranked suffixes only. The history and the selected ending stay fixed."""
    state = _validate_input(repair)
    work = repair.remaining
    request = ReplanRequest(snapshot=state.snapshot, currentPlaceId=state.currentPlaceId,
                            currentTime=state.currentTime, remainingMinutes=work.request.budgetMinutes,
                            skipStopIds=work.skipStopIds, refusedTaskInstanceIds=work.refusedTaskInstanceIds)
    # Original bindings are checked against the pack. Device limits apply only to future work.
    checker = RouteChecker(request, root, included_tasks=included_tasks)
    gaps = analyze_loaded(repair, state, checker.graphs, ending_id, consequence_rules)
    checker.plan = work.request
    obligations = {f"choice:{choice}:{key}": consequence_rules[key]
                   for choice, keys in state.consequencesByChoice.items() for key in keys}
    candidates, runs = [], []

    def result(status, reason, suggestions=()):
        return dict(status=status, reason=reason, candidates=candidates, runs=runs,
                    suggestions=list(suggestions), gaps=gaps, base=work.request.base.model_dump(),
                    settings={k: v for k, v in asdict(settings).items() if k != "weights"})

    for place in (state.currentPlaceId, work.request.endPlaceId):
        if place not in checker.places:
            return result("INVALID_REFERENCE", place)
    baseline = _baseline(checker, ending_id)
    if capabilities is not None:
        nodes = checker.graphs.causality.nodes
        for places in checker.graphs.by_event.values():
            for tasks in places.values():
                tasks[:] = [t for t in tasks if nodes["task", t]["taskType"] in capabilities]

    search = RepairModel(checker, gaps, work, ending_id, obligations)
    joint = search.joint
    error = joint.model.validate()
    if error:
        return result("MODEL_INVALID", error)
    solver = cp_model.CpSolver()
    solver.parameters.random_seed = settings.seed
    solver.parameters.num_workers = settings.workers
    deadline = perf_counter() + settings.seconds
    for rank in range(1, settings.top_k + 1):
        remaining = deadline - perf_counter()
        if remaining <= 0:
            return result(candidates[0]["status"] if candidates else "UNKNOWN", "TIME_LIMIT")
        solver.parameters.max_time_in_seconds = remaining
        status = solver.solve(joint.model)
        runs.append(dict(rank=rank, status=solver.status_name(status), seconds=solver.wall_time))
        if status == cp_model.INFEASIBLE:
            if candidates:
                return result("OPTIMAL", "EXHAUSTED")
            suggestions = ["REVIEW_TIME_OR_OPENING_WINDOWS"]
            if work.skipStopIds:
                suggestions.append("RECONSIDER_SKIPPED_STOPS")
            if work.refusedTaskInstanceIds:
                suggestions.append("REVIEW_TASK_ALTERNATIVES")
            if gaps["conflicts"]:
                suggestions.append("REQUEST_BRANCH_CHANGE")
            return result("INFEASIBLE", "NO_LEGAL_SUFFIX", suggestions)
        if status == cp_model.UNKNOWN:
            return result(candidates[0]["status"] if candidates else "UNKNOWN", "TIME_LIMIT")
        if status == cp_model.MODEL_INVALID:
            return result("MODEL_INVALID", solver.solution_info())
        try:
            candidate = _decode(search, solver, checker, ending_id, obligations, baseline)
        except ValueError as exc:
            return result("MODEL_INVALID", str(exc))
        candidates.append(candidate | dict(rank=rank, status=solver.status_name(status)))
        if status == cp_model.FEASIBLE:
            return result("FEASIBLE" if rank == 1 else "OPTIMAL", "UNPROVEN_RANK")
        if rank < settings.top_k:
            joint.model.add_forbidden_assignments(
                joint.signature, [[solver.value(v) for v in joint.signature]])
    return result("OPTIMAL", "TOP_K")

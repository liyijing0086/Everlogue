"""Rank independently replayed initial itineraries, without HTTP or trip writes."""

from dataclasses import asdict, dataclass
from math import isfinite
from pathlib import Path
from time import perf_counter

from ortools.sat.python import cp_model

from backend.content.causality import satisfied_group
from backend.content.reader import DEFAULT_ROOT
from backend.models.planning import PlanRequest, Route
from .checker import RouteChecker
from .joint import JointModel, SCALE


@dataclass(frozen=True)
class Weights:
    preference: int = 12
    culture: int = 6
    plot: int = 8
    walk: int = 1


@dataclass(frozen=True)
class Settings:
    weights: Weights = Weights()
    seed: int = 42
    workers: int = 1
    seconds: float = 5.0
    top_k: int = 3

    def __post_init__(self):
        if not isinstance(self.weights, Weights) or any(
                type(w) is not int or not 0 <= w <= 1_000_000 for w in asdict(self.weights).values()):
            raise ValueError("Expected non-negative integer weights up to 1000000")
        if (type(self.seed) is not int or not 0 <= self.seed < 2**31
                or type(self.workers) is not int or not 1 <= self.workers <= 64
                or type(self.top_k) is not int or self.top_k < 1
                or type(self.seconds) not in (int, float) or not isfinite(self.seconds)
                or self.seconds <= 0):
            raise ValueError("Invalid CP-SAT settings")


def _decode(joint, solver, checker, weights):
    end = next(k for k, flag in joint.endings.items() if solver.value(flag))
    nodes = checker.graphs.causality.nodes
    story = nodes["ending", end]["storyId"]
    known = {k[1] for k, r in nodes(data=True)
             if k[0] == "fact" and r["storyId"] == story and r["initial"]}
    stops, evidence, features = [], [], set()
    for i, row in enumerate(joint.slots):
        action = next((a for a, flag in zip(joint.actions, row) if solver.value(flag)), None)
        if action is None:
            break
        if solver.value(joint.starts[i]):
            stops.append(dict(stopId=f"stop_{len(stops)}", placeId=action.place, tasks=[]))
        stops[-1]["tasks"].append(dict(taskInstanceId=f"item_{i}", taskId=action.task,
                                       eventId=action.event))
        event = nodes["event", action.event]
        evidence.append(dict(eventId=action.event, requires=satisfied_group(event["requiresAny"], known),
                             produces=event["producesFactIds"]))
        known.update(event["producesFactIds"])
        features.update(action.features)

    route = Route(stops=stops)
    report = checker.check(route, end)
    if not report["valid"]:
        raise ValueError(f"Replay rejected CP-SAT candidate: {report}")
    walk = sum(s["walkMinutes"] for s in report["stops"]) + report["endWalkMinutes"]
    hits = {k: sorted(v for kind, v in features if kind == k)
            for k in ("preference", "culture", "plot")}
    points = {k: len(values) * weights[k] for k, values in hits.items()}
    points["walk"] = -walk * weights["walk"]
    score = sum(points.values())
    if (walk != solver.value(joint.walk) or score != solver.value(joint.score)
            or report["totalMinutes"] > solver.value(joint.elapsed)
            or hits["plot"] != report["projectedFactIds"]):
        raise ValueError("CP-SAT and independent replay disagree on cost or facts")
    return dict(route=route.model_dump(), endingId=end, storyId=story, score=score,
                points=points, hits=hits, walkMinutes=walk, replay=report, evidence=evidence,
                endingRequires=satisfied_group(nodes["ending", end]["requiresAny"], known))


def solve(request: PlanRequest, root: Path = DEFAULT_ROOT, *, settings: Settings = Settings(),
          capabilities: set[str] | None = None,
          included_tasks: frozenset[tuple[str, str]] = frozenset()) -> dict:
    """Search budget is shared across ranks. OPTIMAL describes the first rank."""
    started = perf_counter()
    try:
        checker = RouteChecker(request, root, capabilities=capabilities, included_tasks=included_tasks)
    except (ValueError, KeyError, OSError) as exc:
        return dict(status="DATA_ERROR", reason=str(exc), candidates=[], runs=[],
                    settings=asdict(settings), elapsedSeconds=perf_counter() - started)
    return solve_loaded(checker, settings, started=started)


def solve_loaded(checker: RouteChecker, settings: Settings, *, started=None) -> dict:
    """Use the same request-scoped content for search, diagnosis and verification."""
    if checker.replan:
        raise ValueError("initial plans only")
    request = checker.plan
    if started is None:
        started = perf_counter()
    candidates, runs = [], []
    weights = asdict(settings.weights)

    def result(status, reason):
        return dict(status=status, reason=reason, candidates=candidates, runs=runs,
                    settings=asdict(settings), elapsedSeconds=perf_counter() - started)

    if not checker.places or not checker.graphs.by_event or not any(
            k[0] == "ending" for k in checker.graphs.causality):
        return result("DATA_NOT_READY", checker.graphs.diagnostics)
    for key in (request.startPlaceId, request.endPlaceId):
        if key not in checker.places:
            return result("INVALID_REFERENCE", key)
    try:
        joint = JointModel(checker, weights)
        validation = joint.model.validate()
        if validation:
            return result("MODEL_INVALID", validation)
        solver = cp_model.CpSolver()
        solver.parameters.random_seed = settings.seed
        solver.parameters.num_workers = settings.workers
        deadline = perf_counter() + settings.seconds
        reason = "TOP_K"
        for rank in range(1, settings.top_k + 1):
            remaining = deadline - perf_counter()
            if remaining <= 0:
                reason = "TIME_LIMIT"
                break
            solver.parameters.max_time_in_seconds = remaining
            status = solver.solve(joint.model)
            run = dict(rank=rank, status=solver.status_name(status), seconds=solver.wall_time,
                       branches=solver.num_branches, conflicts=solver.num_conflicts)
            runs.append(run)
            if status == cp_model.MODEL_INVALID:
                return result("MODEL_INVALID", solver.solution_info())
            if status == cp_model.INFEASIBLE:
                if not candidates:
                    return result("INFEASIBLE", "NO_LEGAL_ROUTE")
                reason = "EXHAUSTED"
                break
            if status == cp_model.UNKNOWN:
                reason = "TIME_LIMIT"
                break
            candidate = _decode(joint, solver, checker, weights)
            objective = SCALE * candidate["score"] - candidate["replay"]["totalMinutes"]
            if status == cp_model.OPTIMAL and objective != round(solver.objective_value):
                return result("MODEL_INVALID", "Optimal objective disagrees with replay")
            run.update(objective=objective, upperBound=solver.best_objective_bound,
                       scheduledMinutes=solver.value(joint.elapsed))
            candidates.append(candidate | {"rank": rank, "status": run["status"]})
            if status == cp_model.FEASIBLE:
                reason = "UNPROVEN_RANK"
                break
            # Block the itinerary, not its timing slack or alternative proof witnesses.
            if rank < settings.top_k:
                joint.model.add_forbidden_assignments(
                    joint.signature, [[solver.value(v) for v in joint.signature]])
        return result(candidates[0]["status"] if candidates else "UNKNOWN", reason)
    except (ValueError, TypeError, OverflowError, RuntimeError) as exc:
        return result("MODEL_INVALID", str(exc))


def main():
    import argparse
    import json

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("request", type=Path, help="UTF-8 PlanRequest JSON")
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    parser.add_argument("--seconds", type=float, default=Settings.seconds)
    parser.add_argument("--seed", type=int, default=Settings.seed)
    parser.add_argument("--workers", type=int, default=Settings.workers)
    parser.add_argument("--top-k", type=int, default=Settings.top_k)
    parser.add_argument("--capabilities", nargs="*")
    args = parser.parse_args()
    try:
        request = PlanRequest.model_validate_json(args.request.read_bytes())
        settings = Settings(seed=args.seed, workers=args.workers, seconds=args.seconds,
                            top_k=args.top_k)
    except (ValueError, OSError) as exc:
        parser.error(str(exc))
    result = solve(request, args.root, settings=settings,
                   capabilities=None if args.capabilities is None else set(args.capabilities))
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0 if result["candidates"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

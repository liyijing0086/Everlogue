"""Offline paired disturbances. No feedback into the planner's ranking."""

from pathlib import Path

from pydantic import PositiveInt

from backend.content.reader import DEFAULT_ROOT
from backend.models.planning import Contract, Id, Ids, ReplanRequest
from backend.planner.solver import Settings
from .inputs import CommittedState, normalize
from .solver import repair_plan


class Disturbance(Contract):
    name: Id
    remainingMinutes: PositiveInt
    skipStopIds: Ids
    refusedTaskInstanceIds: Ids


def simulate(candidates: dict[str, CommittedState], cases: list[Disturbance], ending_id: str, *,
             consequence_rules, root: Path = DEFAULT_ROOT, seconds: float = 5.0):
    """Require identical history and stable disturbance targets across candidates."""
    if not candidates or not cases or len({c.name for c in cases}) != len(cases):
        raise ValueError("expected candidates and unique disturbances")
    settings = Settings(top_k=1, seconds=seconds)
    records = {}
    reference = None
    for name, state in candidates.items():
        before = state.model_dump_json()
        history = state.model_dump(exclude={"snapshot": {"route"}})
        history["visited"] = [s for s in state.snapshot.route.stops
                              if s.stopId in state.snapshot.visitedStopIds]
        if reference is None:
            reference = history
        if history != reference:
            raise ValueError("different committed histories")
        runs = []
        required = {f"choice:{k}:{v}" for k, ids in state.consequencesByChoice.items() for v in ids}
        for case in cases:
            request = ReplanRequest(snapshot=state.snapshot, currentPlaceId=state.currentPlaceId,
                                    currentTime=state.currentTime, **case.model_dump(exclude={"name"}))
            result = repair_plan(normalize(state, request), ending_id, root=root,
                                 consequence_rules=consequence_rules, settings=settings)
            if state.model_dump_json() != before:
                raise RuntimeError("history changed during simulation")
            best = next(iter(result["candidates"]), None)
            valid = bool(result["status"] in ("OPTIMAL", "FEASIBLE") and best
                         and best["replay"]["valid"] and best["endingId"] == ending_id
                         and required == best["preservedConsequences"].keys()
                         and all(g is not None for g in best["preservedConsequences"].values()))
            runs.append(dict(case=case.name, status=result["status"], recovered=valid,
                             minutes=best["costs"]["totalMinutes"] if valid else None))
        count = sum(row["recovered"] for row in runs)
        records[name] = dict(total=len(runs), recovered=count, rate=count / len(runs),
                             timeouts=sum(row["status"] == "UNKNOWN" for row in runs), runs=runs)
    return dict(cases=[c.model_dump() for c in cases], candidates=records,
                endingId=ending_id, seconds=seconds, seed=settings.seed, workers=settings.workers)

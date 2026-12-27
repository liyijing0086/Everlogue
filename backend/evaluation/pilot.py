"""One offline P5.3 trial. Never included in the formal experiment."""
import argparse
import json
from pathlib import Path
from time import perf_counter

from backend.api.replan import RepairContext, _proposal
from backend.models.planning import ReplanRequest
from backend.planner.checker import RouteChecker
from backend.planner.solver import Settings
from backend.repair.inputs import normalize
from backend.repair.simulation import Disturbance
from backend.repair.solver import repair_plan


class Scenario(RepairContext):
    disturbance: Disturbance


def verify(case, request, proposal, root):
    report = RouteChecker(request, root).check_proposal(proposal)
    required = {f"choice:{choice}:{key}": case.consequenceRules[key]
                for choice, keys in case.state.consequencesByChoice.items() for key in keys}
    known = set(request.snapshot.acquiredFactIds) | set(report.get("projectedFactIds", []))
    kept = [key for key, groups in required.items()
            if report["valid"] and any(set(group) <= known for group in groups)]
    valid = (report["valid"] and proposal.endingId == case.endingId
             and report["endPlaceId"] == request.snapshot.request.endPlaceId
             and len(kept) == len(required))
    return dict(passed=valid, replay=report, required=list(required), preserved=kept)


def run(source: Path, root: Path, output: Path):
    case = Scenario.model_validate_json(source.read_bytes())
    state = case.state
    before = state.model_dump_json()
    action = case.disturbance
    request = ReplanRequest(snapshot=state.snapshot, currentPlaceId=state.currentPlaceId,
                            currentTime=state.currentTime, **action.model_dump(exclude={"name"}))
    work = normalize(state, request)
    settings = Settings(top_k=1, seconds=5)
    start = perf_counter()
    result = repair_plan(work, case.endingId, consequence_rules=case.consequenceRules,
                         root=root, settings=settings)
    elapsed = (perf_counter() - start) * 1000
    proposal = check = None
    if result["candidates"]:
        proposal = _proposal(state, result["candidates"][0], request).candidate
        check = verify(case, request, proposal, root)
    if state.model_dump_json() != before or not work.history.matches(state):
        raise RuntimeError("committed history changed")
    row = dict(pilot=True, formal=False, scenario=action.name, method="T2",
               input=case.model_dump(mode="json"), settings=result["settings"],
               elapsedMs=round(elapsed, 3), status=result["status"], reason=result["reason"],
               candidate=proposal.model_dump(mode="json") if proposal else None,
               validation=check, historyUnchanged=True,
               returned=int(proposal is not None), recovered=int(bool(check and check["passed"])),
               timeouts=int(result["status"] == "UNKNOWN"))
    with output.open("x", encoding="utf8") as stream:
        json.dump(row, stream, ensure_ascii=False, indent=2)
    return row


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("scenario", "content", "output"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    trial = run(args.scenario, args.content, args.output)
    print(trial["scenario"], trial["status"], trial["recovered"], args.output)
    raise SystemExit(0 if trial["recovered"] else 1)

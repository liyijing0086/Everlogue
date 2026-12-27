"""Paired synthetic pilot. Run python -m backend.agents.a7_eval."""
import json
import random
from itertools import permutations, combinations
from time import perf_counter
from pathlib import Path
from statistics import mean

from backend.agents.a7 import ROOT, RepairContext
from backend.content.schema import Substitution
from backend.agents.adapters.planning import replan


def change(state, minutes, skip, refused):
    return replan(state.snapshot, place=state.currentPlaceId, now=state.currentTime.isoformat(),
                  minutes=minutes, skip=skip, refused=refused)

from backend.models.planning import Route
from backend.planner.solver import solve, Settings
from backend.planner.checker import RouteChecker
from backend.repair.solver import repair_plan
from backend.repair.inputs import normalize

SEED = 731
CFG = Settings(top_k=1, seed=SEED)
CTX = RepairContext.model_validate_json((ROOT.parent / "a6-state.json").read_bytes())
PLACES = {p["placeId"]:p for p in json.loads((ROOT/"places.json").read_bytes())}
TIMES = {t["taskId"]:t["estimatedMinutes"] for t in json.loads((ROOT/"tasks.json").read_bytes())}
EDGES = {(p["placeId"],e["toPlaceId"]):e["minutes"] for p in PLACES.values() for e in p["walkEdges"]}
STOPS = CTX.state.snapshot.route.stops
SUB = Substitution.model_validate(json.loads((ROOT/"tasks.json").read_bytes())[0]["substitutions"][0])


def inputs():
    rng = random.Random(SEED)
    for group in ("normal","time","skip","refuse","combined"):
        for i in range(20):
            yield dict(group=group, i=i, budget=90 if group=="normal" else rng.randint(32,70),
                       remaining=55 if group=="normal" else 17+i,
                       skip=["stop_2" if i%3 else "stop_3"] if group in ("skip","combined") else [],
                       refused=["item_"+str(2+i%3)] if group in ("refuse","combined") else [])


def travel(order, start="p0"):
    ids=[start]+[s.placeId for s in order]+["p4"]
    return sum(EDGES[a,b] for a,b in zip(ids,ids[1:]) if a!=b)+sum(
        PLACES[s.placeId]["visitMinutes"]+sum(TIMES[t.taskId] for t in s.tasks) for s in order)


def options(stops):
    for n in range(1,len(stops)+1):
        yield from permutations(stops,n)


def geography(budget):
    # Fixed base catalogue, without consulting the event prerequisites.
    choices=[s for s in options(STOPS) if travel(s)<=budget]
    return min(choices,key=lambda s:(-len(s),-sum(len(x.tasks) for x in s),travel(s)),default=())


def match(order, checker):
    # Preserve geographical order, find a valid maximum subset of attached tasks.
    for count in range(len(order),0,-1):
        for subset in combinations(order,count):
            route=Route(stops=list(subset))
            if checker.check(route,"end")["valid"]:
                return route
            if subset[-1].placeId=="p3":
                last=route.stops[-1]
                extra=last.tasks[0].model_copy(update=dict(taskId="interview",eventId="testimony",
                                                          taskInstanceId="extra_match"))
                route.stops[-1]=last.model_copy(update=dict(tasks=[extra]+last.tasks))
                if checker.check(route,"end")["valid"]:
                    return route
    return None


def measure(case, phase, method):
    state=CTX.state.model_copy(deep=True)
    before=state.model_dump_json()
    req=state.snapshot.request.model_copy(deep=True)
    req.base.planVersion=req.base.stateVersion=0
    req.budgetMinutes=case["budget"]
    t=perf_counter()
    status="NO_ROUTE"
    route=None
    compensation=None
    if phase=="T1":
        checker=RouteChecker(req,ROOT)
        if method=="joint":
            res=solve(req,ROOT,settings=CFG)
            status=res["status"]
            if res["candidates"]:
                route=Route.model_validate(res["candidates"][0]["route"])
        else:
            order=geography(req.budgetMinutes)
            if order:
                route=Route(stops=list(order)) if method=="geo" else match(order,checker)
        report=checker.check(route,"end") if route else {}
    else:
        request=change(state,minutes=case["remaining"],skip=case["skip"],refused=case["refused"])
        checker=RouteChecker(request,ROOT)
        report={}
        if method=="repair":
            res=repair_plan(normalize(state,request),"end",root=ROOT,
                            consequence_rules=CTX.consequenceRules,settings=CFG)
            status=res["status"]
            if res["candidates"]:
                best=res["candidates"][0]
                report=best["replay"]
                route=Route.model_validate(best["route"]) if best["route"] else None
                compensation=any(x["kind"]=="SUBSTITUTE" for x in best["changes"])
        else:
            suffix=[]
            for stop in STOPS:
                tasks=[x for x in stop.tasks if x.taskInstanceId not in
                       state.snapshot.completedTaskInstanceIds+case["refused"]]
                if tasks and stop.stopId not in case["skip"]:
                    suffix.append(stop.model_copy(update=dict(tasks=tasks)))
            if method=="delete":
                route=Route(stops=suffix) if suffix else None
                report=checker.check_remainder(route,"end",{})
            else:
                # Rebuild the entire suffix, allowing an alternate task at p3.
                variants=[suffix]
                for j,stop in enumerate(suffix):
                    if stop.placeId=="p3":
                        extra=stop.tasks[0].model_copy(update=dict(taskId="interview",
                            eventId="testimony",taskInstanceId="new_testimony"))
                        variants.append(suffix[:j]+[stop.model_copy(update=dict(tasks=[extra]+stop.tasks))]+suffix[j+1:])
                for variant in variants:
                    for order in options(variant):
                        trial=Route(stops=list(order))
                        rules={t.taskInstanceId:SUB for p in order for t in p.tasks if t.eventId=="testimony"}
                        check=checker.check_remainder(trial,"end",rules)
                        if check["valid"] and check["totalMinutes"]<report.get("totalMinutes",1e9):
                            route,report=trial,check
            compensation=bool(route and any(t.eventId=="testimony" for s in route.stops for t in s.tasks))
    valid=bool(report.get("valid"))
    if phase=="T2" and valid:
        known=set(report.get("projectedFactIds",[]))|set(state.snapshot.acquiredFactIds)
        valid=any(set(g)<=known for g in CTX.consequenceRules["preserve_trust"])
    events=[a.eventId for s in route.stops for a in s.tasks] if route else []
    return dict(phase=phase, method=method, status=report.get("code") or ("PASS" if valid else status),
                success=valid, history=before==state.model_dump_json(), minutes=report.get("totalMinutes"),
                covered=len(events) if valid else 0, events=events, substitute=compensation,
                places=[s.placeId for s in route.stops] if route else [],
                elapsedMs=round((perf_counter()-t)*1000,3))


def main():
    rows=[]
    for case in inputs():
        results=[]
        for phase,methods in (("T1",("geo","match","joint")),("T2",("delete","rebuild","repair"))):
            for method in methods:
                results.append(measure(case,phase,method))
        rows.append(dict(case=case,results=results))
    summary={}
    for i in range(6):
        runs=[r["results"][i] for r in rows]
        summary[runs[0]["method"]]=dict(passed=sum(r["success"] for r in runs),
            meanMs=round(mean(r["elapsedMs"] for r in runs),2),
            validTasks=sum(r["covered"] for r in runs),
            substitutions=sum(bool(r["substitute"]) and r["success"] for r in runs))
    print(summary)
    Path("docs/A7-paired.json").write_text(json.dumps(dict(seed=SEED,baseline="4262786",
        fixture="tests/fixtures/a6", topK=1, summary=summary,rows=rows),indent=2),"utf8")


if __name__=="__main__":
    main()

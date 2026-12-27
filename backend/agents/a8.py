"""Visitor-facing rehearsal over T1/T2 time slots and checked editorial tasks."""
from contextlib import contextmanager
from copy import copy
import json
import logging
from dataclasses import replace
from functools import lru_cache
from hashlib import sha256
from itertools import permutations
from threading import RLock
from time import monotonic
from typing import Literal
from uuid import uuid4

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field
from backend.agents import a7
from backend.agents.a45_api import Candidate
from backend.agents.a47 import Attempt, Choice, Consent, feedback, handle, inventory
from backend.agents.a47c import Menu, available
from backend.agents.t1 import resolve
from backend.agents.t3 import Production, public
from backend.agents.t3_context import Catalogue, DEFAULT_ROOT, load, History, retrieve
from backend.api.plan import PlanSource
from backend.models.planning import Proposal, ReplanRequest
from backend.planner.checker import RouteChecker
from backend.services.llm.chat import Chat

router = APIRouter(prefix="/a4/tour")
log = logging.getLogger("uvicorn.error")
sessions = {}
gate = RLock()


@lru_cache(maxsize=1)
def catalog():
    return Catalogue(load(DEFAULT_ROOT))


@lru_cache(maxsize=24)
def choices(theme, role):
    return list(available(Menu(theme=theme, role=role)).values())


@router.get("/menu")
@lru_cache(maxsize=1)
def menu():
    db = catalog().db
    themes = []
    for key, row in db["themes"].items():
        roles = []
        for role in row["playableCharacterIds"]:
            names = {s["place"]:s["station"] for s in choices(key,role)}
            roles.append(dict(id=role,name=db["characters"][role]["displayName"],
                              places=[dict(id=k,name=v) for k,v in names.items()]))
        themes.append(dict(id=key,name=row["displayName"],roles=roles))
    return dict(themes=themes)


class Setup(BaseModel):
    theme: str
    role: str
    start: str
    end: str
    minutes: Literal[36,75,90]
    hour: int = Field(ge=8, le=16)
    preference: Literal["故事","摄影","对话","阅读","创作"]


class Action(BaseModel):
    trip: str = Field(pattern="^[a-f0-9]{32}$")
    command: str = Field(pattern="^[a-f0-9]{32}$")
    op: Literal["plan","resume","start","chat","task","adjust","accept","decline","finish","retry","forget"]
    version: int = 0
    setup: Setup | None = None
    attempt: Attempt | None = None
    text: str = Field(default="",max_length=300)


def layout(q, stops):
    pool = choices(q.theme,q.role)
    by_place = {}
    for x in pool:
        by_place.setdefault(x["place"],{})[x["task"]] = x
    if q.start not in by_place or q.end not in by_place or q.start==q.end:
        raise HTTPException(422,"请选择不同的可用起终点")
    slots = [p.placeId for p in stops]
    need = {s.placeId:len(s.tasks) for s in stops}
    preferred = {"摄影":"PHOTO","对话":"DIALOGUE","阅读":"READ","创作":"WRITE","故事":"CLUE"}[q.preference]
    def rank(order):
        score = 0
        for slot,place in zip(slots,order):
            kinds = {x["kind"] for x in by_place[place].values()}
            score += 10*min(len(kinds),need[slot])+5*(preferred in kinds)
            score += int(slot=="p1" and "DIALECT_TEXT" in kinds)
        return score
    orders = [(q.start,*middle,q.end) for middle in permutations(
        [p for p in by_place if p not in (q.start,q.end)],len(slots)-2)]
    if not orders:
        raise HTTPException(422,"这个身份可用站点较少，请选择短程或其他身份")
    mapping = dict(zip(slots,max(orders,key=rank)))
    used, kinds, bindings = set(), set(), {}
    primary = None
    for stop in stops:
        place = mapping[stop.placeId]
        options = [v for v in pool if v["place"]==place]
        for t in stop.tasks:
            def weight(v):
                return (v["task"] not in used, v["kind"]==preferred and preferred not in kinds,
                        v["kind"] not in kinds, v["story"]==primary,
                        v["kind"] in ("DIALECT_TEXT","WRITE","READ"))
            opt=max(options,key=weight)
            primary = primary or opt["story"]
            bindings[t.eventId] = opt
            used.add(opt["task"])
            kinds.add(opt["kind"])
    if "testimony" not in bindings:
        alternatives = [x for x in pool if x["place"]==q.end and x["task"] not in used]
        if alternatives:
            bindings["testimony"] = max(alternatives,key=lambda v:v["kind"] in ("READ","DIALOGUE","LISTEN"))
    return bindings


def rows_for(stops, bindings):
    rows=[]
    for stop in stops:
        for t in stop["tasks"]:
            opt=bindings[t["eventId"]]
            rows.append(dict(id=stop["stopId"]+"_"+t["taskInstanceId"],place=opt["place"],minutes=None,
                constraints={}, story=opt["story"],slot=stop["stopId"],name=opt["station"],taskName=opt["name"],
                actions=[(t["taskInstanceId"],opt["task"],opt["event"])]))
    return rows


def route(item,rows):
    return dict(rows=rows, source="NARRATIVE_TEST", role=item.setup.role, theme=item.setup.theme,
                budget=item.setup.minutes if item.epoch==1 else 30, story=rows[0]["story"], tour=True)


def make(q, trip):
    payload = a7.Input(run=trip,role="书生",theme="友情",minutes=max(75,q.minutes))
    req=a7.context(payload).state.snapshot.request
    req.base.planVersion=req.base.stateVersion=0
    req.budgetMinutes=q.minutes
    req.startTime=req.startTime.replace(hour=q.hour)
    t=monotonic()
    sk=resolve(req,PlanSource(a7.ROOT,"fixture_lake"),"SYNTHETIC")
    stops=sk.proposal.remainingRoute.stops
    binding=layout(q,stops)
    rows=rows_for(sk.proposal.remainingRoute.model_dump()["stops"],binding)
    item=Candidate(trip,uuid4().hex,PlanSource(),b"tour-test-v1",{},monotonic()+86400)
    item.setup,item.payload,item.bindings,item.epoch=q,payload,binding,1
    item.proposal=route(item,rows)
    item.total=sk.proposal.preview.totalMinutes
    item.dialog=[]
    item.adjustment=None
    item.pending_generation=False
    item.commands={}
    item.metrics=[dict(stage="T1",ms=round((monotonic()-t)*1000),status=sk.proposal.details.status)]
    return item


def generate(item):
    start=item.cursor
    plan=route(item,item.proposal["rows"][start:])
    ctx=retrieve(plan)
    memory={}
    if start:
        memory=item.journal.select(item.trip,item.revision,start,ctx.chapters[0],False)[0]
    history=History()
    plan["priorNotes"]=list(memory.values())
    engine=Production(Chat())
    try:
        state=engine.run(plan,history=history)
    finally:
        metrics=a7.telemetry(engine.trace)
        metrics["checkedQuestion"]=any(row.get("fallback")=="checked_question" for row in engine.trace)
        metrics["boundBeats"]=sum(row.get("fallback")=="bound_beat" for row in engine.trace)
        metrics["issues"]=sorted({v["conflictType"] for row in engine.trace for v in row.get("conflicts",[])})
        item.metrics.append(dict(stage="repair" if start else "opening",**metrics))
        log.info("tour generation %s",metrics)
    if start:
        old=item.result["context"]
        state["context"]=replace(old,chapters=old.chapters[:start]+state["context"].chapters,history=History())
    state["practice"]=True
    state["online"]=True
    item.result=state
    item.journal.shown[start]=dict(previous="沿着已保留的线索继续" if start else "故事序章",
        opening=state["opening"].opening,line=state["speech"].line,guide=state["arc"].chapters[0].tasks[0].guide)
    item.pending_generation=False


def guard():
    return None


def view(item):
    rows=item.proposal["rows"]
    base=dict(trip=item.trip,version=item.revision,route=list(dict.fromkeys(r["name"] for r in rows)),
              minutes=item.total, tasks=[r["taskName"] for r in rows], cursor=item.cursor,
              dialogue=item.dialog,progress=item.epoch)
    if item.pending_generation:
        return dict(**base,phase="repair")
    if not item.result:
        return dict(**base,phase="preview")
    card=handle(item,None,guard)
    if card.get("end"):
        return dict(**base,phase="end",card=card)
    current=rows[item.cursor]
    card["binding"].update(planVersion=item.epoch,stopId=current["slot"])
    c=item.result["context"].chapters[item.cursor]
    culture=[dict(text=x["text"],kind=x["kind"],source=x["sourceUrls"][0]) for x in c.culture.values()]
    next_name=next((r["name"] for r in rows[item.cursor+1:] if r["name"]!=current["name"]),None)
    return dict(**base,phase="play",card=card,culture=culture[:3],next=next_name,
                canAdjust=item.cursor==1 and item.epoch==1 and len(base["route"])==4 and
                "testimony" in item.bindings and bool(item.last and item.last["status"]=="SUBMITTED"),
                adjustment=item.adjustment["display"] if item.adjustment else None)


def measured(stage,trace):
    calls=[r for r in trace if r.get("ms") is not None]
    if calls:
        log.info("tour %s calls=%d tokens=%d ms=%d",stage,len(calls),
                 sum((r.get("usage") or {}).get("total_tokens",0) for r in calls),
                 sum(r["ms"] for r in calls))


LOCK_SECONDS = 5.0


@contextmanager
def session_lock(lock):
    if not lock.acquire(timeout=LOCK_SECONDS):
        raise HTTPException(503, "本次操作仍在处理，请稍后重读进度")
    try:
        yield
    finally:
        lock.release()


def checked_adjustment(item):
    """Bind the A8 rehearsal to its own A6 checkpoint and 30-minute request."""
    result = a7.propose(item.payload)
    if getattr(result, "status_code", None) == 504:
        raise HTTPException(504, "调整超时，请稍后重试")
    try:
        trace = result["trace"]
        candidate = Proposal.model_validate(result["candidate"])
        context = a7.context(item.payload)
        state = context.state
        request = ReplanRequest(snapshot=state.snapshot, currentPlaceId=state.currentPlaceId,
                                currentTime=state.currentTime, remainingMinutes=30,
                                skipStopIds=["stop_2"], refusedTaskInstanceIds=[])
        if (not result["requiresConfirmation"] or trace["calls"][-1] != "VALID"
                or trace["proposalId"] != candidate.proposalId or trace["writes"] != 0
                or trace["remainingMinutes"] != 30 or trace["skipStopIds"] != request.skipStopIds
                or not candidate.repair or candidate.endingId != context.endingId):
            raise ValueError()
        replay = RouteChecker(request, a7.ROOT).check_proposal(candidate)
        if not replay["valid"]:
            raise ValueError()
        facts = set(state.snapshot.acquiredFactIds) | set(replay["projectedFactIds"])
        required = {f"choice:{choice}:{key}": context.consequenceRules[key]
                    for choice, keys in state.consequencesByChoice.items() for key in keys}
        kept = candidate.repair.preservedConsequences
        if kept.keys() != required.keys() or any(
                kept[k] not in groups or not set(kept[k]) <= facts for k, groups in required.items()):
            raise ValueError()
        return candidate.model_dump(mode="json")
    except (KeyError, TypeError, IndexError, ValueError):
        raise HTTPException(409, "没有通过复核的方案，原计划保留") from None


def process(item,a):
    if a.op in ("resume","plan"):
        return view(item)
    if a.version!=item.revision:
        raise HTTPException(409,"进度已更新，请重新读取")
    if item.pending_generation and a.op!="retry":
        raise HTTPException(409,"请重试余章生成")
    if a.op=="start" and item.result is None or a.op=="retry" and item.pending_generation:
        generate(item)
        item.revision+=1
    elif not item.result or item.cursor>=len(item.proposal["rows"]):
        raise HTTPException(409,"当前没有可操作的任务")
    elif a.op=="decline" and item.adjustment:
        item.adjustment=None
        item.revision+=1
    elif a.op=="accept" and item.adjustment:
        update=item.adjustment
        item.proposal["rows"]=update["rows"]
        item.total=update["display"]["minutes"]
        item.adjustment=None
        item.dialog=[]
        item.last=None
        item.cursor+=1
        item.epoch+=1
        item.revision+=1
        item.pending_generation=True
        try:
            generate(item)
        except Exception:
            log.warning("tour repair unavailable; committed test itinerary retained")
    elif item.adjustment:
        raise HTTPException(409,"请先接受或取消调整")
    elif a.op=="adjust" and view(item)["canAdjust"]:
        candidate=checked_adjustment(item)
        old=item.proposal["rows"]
        rest=rows_for(candidate["remainingRoute"]["stops"],item.bindings)
        changed=old[:2]+rest
        item.adjustment=dict(rows=changed,display=dict(
            before=list(dict.fromkeys(x["name"] for x in old[1:])),
            after=list(dict.fromkeys(x["name"] for x in rest)),
            removed=[x["name"] for x in old if x["place"] not in {r["place"] for r in changed}],
            drop=[x["taskName"] for x in old if x["taskName"] not in {r["taskName"] for r in changed}],
            add=[r["taskName"] for r in rest if r["taskName"] not in {x["taskName"] for x in old}],
            previous=candidate["repair"]["originalMinutes"],minutes=candidate["preview"]["totalMinutes"]))
        # Version the pending decision separately from the confirmed plan epoch.
        item.revision+=1
    elif a.op=="chat" and a.text.strip():
        c=item.result["context"].chapters[item.cursor]
        earlier=item.journal.select(item.trip,item.revision,item.cursor+1,c,True)[0]
        state=dict(item.result,replies=item.dialog[-3:])
        ask=Attempt(submissionId=a.command,binding={},status="SUBMITTED",consent=Consent(ai=True,npc=True),
                    evidence=Choice(kind="DIALOGUE",option="自由交流",explanation=a.text))
        trace=[]
        answer=feedback(state,c,ask,trace,guard,earlier)
        measured("chat",trace)
        item.dialog=(item.dialog+[dict(question=a.text,answer=answer)])[-3:]
        item.metrics.append(dict(stage="chat",tokens=sum((r.get("usage") or {}).get("total_tokens",0) for r in trace)))
    elif a.op=="forget":
        item.dialog=[]
        item.result.pop("replies",None)
        item.journal.revoked.update(r.id for r in item.journal.records)
        item.revision+=1
    elif a.op=="task" and a.attempt:
        attempt=a.attempt
        if attempt.binding!=view(item)["card"]["binding"] or attempt.submissionId!=a.command:
            raise HTTPException(409,"此证据所属任务已经失效")
        original=handle(item,None,guard)["binding"]
        prior=item.cursor
        item.result["tour_dialogue"]=item.dialog[-3:]
        count=len(item.journal.audit)
        receipt=handle(item,attempt.model_copy(update=dict(binding=original)),guard)
        if attempt.status!="NEXT":
            measured("feedback",(receipt.get("receipt") or {}).get("usage",[]))
        measured("transition",item.journal.audit[count:])
        if item.cursor!=prior:
            item.dialog=[]
    elif a.op=="finish":
        item.early=True
        item.cursor=len(item.proposal["rows"])
        item.revision+=1
    else:
        raise HTTPException(409,"本次操作暂不可用，原路线保留")
    return view(item)


@router.post("/action")
def action(a: Action):
    with gate:
        for key in list(sessions):
            if sessions[key].expires<monotonic() and not sessions[key].lock.locked():
                del sessions[key]
        item=sessions.get(a.trip)
        if not item and a.op=="plan" and a.setup:
            if len(sessions)>=64:
                raise HTTPException(503,"体验服务繁忙")
            item=make(a.setup,a.trip)
            sessions[a.trip]=item
    if not item:
        raise HTTPException(409,"体验会话已过期，请重新规划。已归档作品仍在行迹。")
    with session_lock(item.lock):
        if a.op in ("plan","resume"):
            return view(item)
        digest=sha256(a.model_dump_json().encode()).digest()
        if a.command in item.commands:
            if item.commands[a.command]!=digest:
                raise HTTPException(409,"重复指令内容不一致")
            return view(item)
        try:
            # A final NEXT can fail while building the recap, after advancing the cursor.
            terminal = a.op == "finish" or (a.op == "task" and a.attempt and (
                a.attempt.status == "FINISH" or
                (a.attempt.status == "NEXT" and item.cursor + 1 == len(item.proposal["rows"]))))
            if terminal and item.result:
                staged = copy(item)
                staged.result = item.result.copy()
                staged.receipts = item.receipts.copy()
                result = process(staged, a)
                item.__dict__.update(vars(staged))
            else:
                result = process(item, a)
        except HTTPException:
            raise
        except TimeoutError:
            raise HTTPException(504, "操作超时，请重读进度") from None
        except Exception as exc:
            log.warning("tour operation failed %s",type(exc).__name__)
            raise HTTPException(503,"生成服务暂不可用，请重读进度再试") from None
        if result.get("phase")=="end":
            measured("summary",getattr(item,"summary_trace",[]))
        item.commands[a.command]=digest
        return result

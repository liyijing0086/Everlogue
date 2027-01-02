"""Local A7 synthetic mode. No authority over Room or release content."""
import json
import logging
import time
from functools import lru_cache
from pathlib import Path
from threading import Lock
from typing import Literal

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, ConfigDict, Field

from backend.agents.a6_history import Confirmed, project
from backend.agents.t1 import resolve
from backend.agents.t3 import Production, public
from backend.agents.t3_context import History, route_agent
from backend.api.adjustment import Adjustment, adjust, intent_parser
from backend.api.plan import PlanSource
from backend.api.replan import RepairContext, _demo_context
from backend.services.llm.chat import Chat

ROOT = Path(__file__).parents[1] / "tests" / "fixtures" / "a6"
router = APIRouter(prefix="/a4/a7")
locks = [Lock() for _ in range(32)]
logger = logging.getLogger("uvicorn.error")
TEXT = "我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事。"


class Input(BaseModel):
    model_config = ConfigDict(frozen=True, extra="forbid", strict=True)
    run: str = Field(pattern="^[a-f0-9]{32}$")
    role: Literal["书生", "画师", "信使"]
    theme: Literal["友情", "爱情", "家国"]
    minutes: Literal[75, 90]
    focus: Literal["留白", "倒影"] = "留白"


def context(q, story=None):
    ctx = RepairContext.model_validate_json((ROOT.parent / "a6-state.json").read_bytes())
    snap = ctx.state.snapshot
    if story is not None:
        snap.request.storyCatalog = story
    # B's checkpoint is 35 minutes into the synthetic schedule.
    snap.request.budgetMinutes = q.minutes
    ctx.state.remainingMinutes = q.minutes - 35
    snap.request.base.tripId = q.run
    for result in ctx.state.results:
        result.tripId = q.run
    return ctx


def style(q):
    return dict(person=q.role, emotion=q.theme, focus=q.focus,
                approach={"书生":"从字义与信中留白理解对方", "画师":"从构图虚实、墨色轻重理解对方",
                          "信使":"从信封、交付与守信理解对方"}[q.role])


def telemetry(rows):
    return dict(calls=sum(x.get("attempts", 1) for x in rows if "ms" in x),
                tokens=sum((x.get("usage") or {}).get("total_tokens", 0) for x in rows),
                ms=sum(x.get("ms", 0) for x in rows),
                nodes=[x["node"] for x in rows], corrections=sum(bool(x.get("round")) for x in rows))


def render(q, plan, history):
    engine = Production(Chat())
    try:
        result = engine.run(dict(plan, portrait=style(q)), ROOT, history)
        view = public(result)
        return dict(opening=view["opening"], line=view["line"], speaker=view["speaker"],
                    goals=[b.goal for b in result["arc"].chapters], stats=telemetry(engine.trace))
    finally:
        logger.info("A7 T3 %s", telemetry(engine.trace))


@lru_cache(maxsize=32)
def initial(q):
    ctx = context(q)
    req = ctx.state.snapshot.request.model_copy(deep=True)
    req.base.planVersion = req.base.stateVersion = 0
    start = time.perf_counter()
    sk = resolve(req, PlanSource(ROOT, "fixture_lake"), "SYNTHETIC")
    ms = round((time.perf_counter()-start)*1000)
    if sk.proposal.remainingRoute != ctx.state.snapshot.route:
        raise HTTPException(409, "CHECKPOINT_INCOMPATIBLE")
    plan = route_agent(sk)
    return dict(source="SYNTHETIC", run=q.run, route=sk.proposal.remainingRoute.model_dump(),
                minutes=sk.proposal.preview.totalMinutes, solverMs=ms,
                names={x["placeId"]: x["displayName"] for x in json.loads((ROOT/"places.json").read_bytes())},
                base=ctx.state.snapshot.request.base.model_dump(), before=render(q, plan, History()))


def preview(q, story=None):
    ctx = context(q, story)
    token = _demo_context.set(ctx)
    try:
        return adjust(Adjustment(text=TEXT, base=ctx.state.snapshot.request.base),
                      PlanSource(ROOT, "fixture_lake"), intent_parser, None)
    finally:
        _demo_context.reset(token)


class Snapshot(Input):
    plan: Literal[2, 3]
    state: int
    completed: tuple[str, ...] | list[str] = Field(max_length=5)
    believed: bool
    proposal: str = Field(default="", max_length=80)
    # Only synthetic IDs. Never receive photos, user free text or private notes.
    actions: list[list[str]] = Field(default_factory=list, max_length=3)


def branch(q):
    ctx = context(q)
    snap = ctx.state.snapshot
    if not q.believed or q.plan != 3 or not q.proposal.startswith("repair_"):
        raise HTTPException(409, "UNCONFIRMED")
    old_rows = [(t.taskInstanceId, t.taskId, t.eventId) for s in snap.route.stops for t in s.tasks]
    if q.state != 8 or list(q.completed) != list(snap.completedTaskInstanceIds):
        raise HTTPException(409, "STALE_VERSION")
    issued = proposals.get((q.run, q.proposal))
    if not issued or issued[0] != (q.role, q.theme, q.minutes, q.focus):
        raise HTTPException(409, "PROPOSAL_EXPIRED")
    stops = issued[1]
    rows = [dict(id=p["stopId"], place=p["placeId"], minutes=None, constraints={},
                 actions=[(t["taskInstanceId"], t["taskId"], t["eventId"]) for t in p["tasks"]])
            for p in stops]
    actions = [a for r in rows for a in r["actions"]]
    if [list(a) for a in actions] != q.actions:
        raise HTTPException(409, "STALE_BINDINGS")

    def frame(p, v, remaining):
        return Confirmed(q.run, p, v, frozenset(snap.acquiredFactIds),
                         ((q.completed[1], "believe"),), frozenset(q.completed), tuple(remaining))
    history, changed = project(frame(3, 8, actions), frame(2, 7, old_rows[2:]),
        approved={"believe":"相信了同行人的讲述，未曾亲见。", "seen":"已在水岸取景。",
                  "trusted":"选择相信。"}, grants={}, revoked=set())
    affected = [r for r in rows if any(t[0] in changed for t in r["actions"])]
    # The fixture rebinds the first pending instance. All subsequent beats depend on it.
    if affected != rows:
        raise HTTPException(409, "UNSUPPORTED_DEPENDENCY")
    return dict(rows=affected, source="SYNTHETIC", role="role0", story="story0",
                theme="theme0", budget=30), history, dict(
        reason="skip+30", versions=[[2,7],[3,8]], kept=len(q.completed),
        dropped=[t[2] for t in old_rows[2:] if t not in actions],
        changed=changed, chapters=len(affected), facts=history.facts)


proposals = {}


@router.post("/adjust")
def propose(q: Input):
    result = preview(q)
    if isinstance(result, dict) and result.get("requiresConfirmation"):
        candidate = result["candidate"]
        with locks[-1]:
            if len(proposals) >= 256:
                proposals.pop(next(iter(proposals)))
            proposals[q.run, candidate["proposalId"]] = (
                (q.role, q.theme, q.minutes, q.focus), candidate["remainingRoute"]["stops"])
    return result


@lru_cache(maxsize=64)
def scene(encoded):
    q = Snapshot.model_validate_json(encoded)
    plan, history, changes = branch(q)
    return dict(**render(q, plan, history), changes=changes)


@lru_cache(maxsize=64)
def closing(encoded):
    q = Snapshot.model_validate_json(encoded)
    if not q.believed or len(set(q.completed)) != 5 or list(q.completed[:2]) != ["item_0","item_1"]:
        raise HTTPException(409, "NO_RECEIPTS")
    if q.plan == 3:
        branch(q.model_copy(update=dict(state=8, completed=q.completed[:2])))
        if q.state != 13 or set(q.completed[2:]) != {t[0] for t in q.actions}:
            raise HTTPException(409, "STALE_VERSION")
    elif q.state != 12 or set(q.completed) != {f"item_{i}" for i in range(5)}:
        raise HTTPException(409, "STALE_VERSION")
    boundary = "只听同行者讲述，未亲见，不写亲见或到访石桥。" if q.plan==3 else "按原定行程完成。"
    msg, stats = Chat().call(json.dumps(style(q), ensure_ascii=False)+boundary,
        system="为合成旅程写给旧友的信。用一句自然、具体的近况回应信任，不要堆砌比喻或意象，不列行动，不提地点、天气、人名或收信结果，70字内。只返回 JSON，title 和 short 两个字符串。",
        response_format={"type":"json_object"})
    result = json.loads(msg["content"])
    line = result["short"]
    if not all(isinstance(result[k],str) and 0<len(result[k])<=n for k,n in [("title",20),("short",110)]) or any(
            w in result["title"]+line for w in ("石桥","亲眼","亲见","送达","收到","抵达","到访","雷峰塔")):
        raise HTTPException(422,"REVIEW")
    logger.info("A7 card %s",telemetry([dict(stats,node="card")]))
    return dict(title=result["title"], short=line, stats=telemetry([dict(stats,node="card")]))


def guarded(q, action):
    with locks[int(q.run[:4],16)%31]:
        try:
            return action()
        except HTTPException:
            raise
        except Exception as exc:
            logger.warning("A7 unavailable %s", type(exc).__name__)
            raise HTTPException(503, "MODEL_OR_PLAN_UNAVAILABLE") from None


@router.post("/start")
def start(q: Input):
    return guarded(q, lambda: initial(q))


@router.post("/repair")
def repair(q: Snapshot):
    return guarded(q, lambda: scene(q.model_dump_json()))


@router.post("/card")
def card(q: Snapshot):
    return guarded(q, lambda: closing(q.model_dump_json()))


@lru_cache(maxsize=64)
def respond(q):
    msg, stats = Chat().call(f"游客身份为{q.role}，故事主题为{q.theme}，构图选了「{q.focus}」。",
        system="你是虚构的取景人。用纯中文自然地说话。只用一句话回应这项选择，再示范一个可做的动作。说游客能懂的日常话，不要堆砌比喻或意象，不要替游客决定。不要提实际环境、用户完成、收信、天气或未公开信息。只返回包含 line 的 JSON。",
        response_format={"type":"json_object"})
    line=json.loads(msg["content"])["line"]
    if not isinstance(line,str) or not 1<=len(line)<=130 or any(w in line for w in ("送达","已经","拍好","刚才拍","亲眼","focus","approach","persona")):
        raise HTTPException(422,"REVIEW")
    metrics=telemetry([dict(stats,node="feedback")])
    logger.info("A7 feedback %s",metrics)
    return dict(line=line,stats=metrics)


@router.post("/feedback")
def feedback(q: Input):
    return guarded(q, lambda: respond(q))

"""Local, single-process candidate leases. No TripService writes or client-supplied plans."""
from .closing import now
from .continuity import Journal
from .a47c import Menu, Practice, available, proposal
from dataclasses import dataclass, field
from hashlib import sha256
from secrets import token_hex, compare_digest
from threading import Lock
from time import monotonic
from typing import Annotated, Literal

from fastapi import APIRouter, Depends, Header, HTTPException
from pydantic import Field

from backend.agents.narrative_types import Shape
from backend.agents.t1 import Selection, Skeleton, permitted, solve_selection
from backend.agents.t3 import Production, StopGeneration, public
from backend.agents.t3_context import editorial, retrieve
from backend.api.plan import PlanSource, plan_source
from backend.content.reader import DEFAULT_ROOT
from backend.planner.checker import RouteChecker
from backend.services.llm.chat import Chat

router = APIRouter()
Session = Annotated[str, Header(alias="X-A4-Session", pattern="^[a-f0-9]{32}$")]
Source = Annotated[PlanSource, Depends(plan_source)]


class Ticket(Shape):
    tripId: str = Field(pattern="^[a-f0-9]{32}$")
    candidateRef: str = Field(pattern="^[a-f0-9]{48}$")


class Trial(Shape):
    role: Literal["scholar", "painter", "messenger"]


def fingerprint(source):
    digest = sha256()
    for path in sorted(source.root.glob("*.json")):
        digest.update(path.name.encode())
        digest.update(sha256(path.read_bytes()).digest())
    return digest.digest()


def stale():
    raise HTTPException(409, "预览已过期或已被新路线替代，请回首页重新规划。")


@dataclass
class Candidate:
    trip: str
    ref: str
    source: PlanSource
    pack: bytes
    proposal: Skeleton | dict
    expires: float
    lock: Lock = field(default_factory=Lock)
    result: dict | None = None
    started: str = field(default_factory=now)
    journal: Journal = field(default_factory=Journal)
    cursor: int = 0
    revision: int = 0
    receipts: dict = field(default_factory=dict)
    last: dict | None = None
    traces: list = field(default_factory=list)


class Leases:
    def __init__(self, ttl=900):
        self.ttl = ttl
        self.entries = {}
        self.lock = Lock()

    def issue(self, session, source, proposal, pack):
        test = isinstance(proposal, dict)
        trip = token_hex(16) if test else proposal.request.base.tripId
        entry = Candidate(trip, token_hex(24), source, pack, proposal, monotonic() + self.ttl)
        if pack != fingerprint(source):
            stale()
        with self.lock:
            self.entries = {k: v for k, v in self.entries.items() if v.expires > monotonic()}
            if len(self.entries) >= 128 and session not in self.entries:
                raise HTTPException(503, "预览空间已满，请稍后重试。")
            self.entries[session] = entry
        view = (dict(source="NARRATIVE_TEST", placeIdsInOrder=[r["place"] for r in proposal["rows"]])
                if test else proposal.public())
        return dict(**view, candidateRef=entry.ref, tripId=entry.trip)

    def revoke(self, session):
        with self.lock:
            self.entries.pop(session, None)

    def lookup(self, session, ticket, source):
        with self.lock:
            item = self.entries.get(session)
            if not item or item.expires <= monotonic():
                self.entries.pop(session, None)
                stale()
            if (not compare_digest(ticket.candidateRef, item.ref) or ticket.tripId != item.trip
                    or item.source != source):
                stale()
        if item.pack != fingerprint(source):
            stale()
        return item


leases = Leases()


@router.post("/a4/v2/preview")
def preview(data: Selection, session: Session, source: Source):
    pack = fingerprint(source)
    result = solve_selection(data, source)
    if isinstance(result, Skeleton):
        return leases.issue(session, source, result, pack)
    return result


@router.post("/a4/test-preview")
def test_preview(data: Trial, session: Session):
    # Editorial-only experiment. Never promoted to a valid T1 proposal.
    source = PlanSource(root=DEFAULT_ROOT)
    return leases.issue(session, source, editorial(data.role), fingerprint(source))


@router.post("/a4/practice/menu")
def practice_menu(data: Menu, session: Session):
    return {"choices": list(available(data).values())}


@router.post("/a4/practice/start")
def practice_start(data: Practice, session: Session):
    source = PlanSource(root=DEFAULT_ROOT)
    pack = fingerprint(source)
    plan = proposal(data)
    ctx = retrieve(plan)
    view = leases.issue(session, source, plan, pack)
    entry = leases.lookup(session, Ticket(tripId=view["tripId"], candidateRef=view["candidateRef"]), source)
    with entry.lock:
        entry.result = dict(context=ctx, practice=True, online=data.online)
    return dict(**view, practice=True)


def recheck(item):
    s = item.proposal
    if isinstance(s, dict):
        if "practice" in s:
            return  # Server-created, immutable, pack fingerprint checked at lookup.
        if s != editorial(s["role"]):
            stale()
        return
    base = s.request.base
    if (base.tripId != item.trip or base.scenePackId != item.source.pack_id
            or base.scenePackVersion != item.source.version or base.planVersion or base.stateVersion
            or not permitted(RouteChecker(s.request, item.source.root), s.proposal)):
        stale()


@router.post("/a4/outline")
def outline(data: Ticket, session: Session, source: Source):
    def guard():
        return leases.lookup(session, data, source)

    item = guard()
    with item.lock:
        guard()
        recheck(item)
        if item.result is not None:
            if item.result.get("practice"):
                raise HTTPException(409, "练习不生成正式大纲")
            return public(item.result)
        try:
            chat = Chat()
            chat.retries = 0
        except ValueError as exc:
            raise HTTPException(503, "未配置叙事模型，请检查服务端配置。") from exc
        engine = Production(chat, guard)
        try:
            result = engine.run(item.proposal, source.root)
        except StopGeneration as exc:
            reason = str(exc)
            if reason.startswith("CONSTRAINT:"):
                raise HTTPException(502, "剧情校验未通过，已停止修正：" + reason.split(":")[1]) from exc
            raise HTTPException(503, "模型超时，请重试。" if reason == "TIMEOUT"
                                else "模型服务不可用，请检查网络与模型配置后重试。") from exc
        except (KeyError, ValueError, IndexError) as exc:
            raise HTTPException(503, "缺少与方案匹配的叙事资料，请核对素材版本。") from exc
        finally:
            item.traces = (item.traces + [engine.trace])[-3:]
        recheck(item)
        guard()
        item.result = result
        return public(result)


from .a47 import Attempt, handle


class Exercise(Ticket):
    attempt: Attempt | None = None


@router.post("/a4/test-task")
def exercise(data: Exercise, session: Session, source: Source):
    def guard():
        return leases.lookup(session, data, source)
    item = guard()
    with item.lock:
        guard()
        recheck(item)
        return handle(item, data.attempt, guard)

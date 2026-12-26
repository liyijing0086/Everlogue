"""Local A3 API. Run on loopback and reach it through adb reverse."""
import base64
import binascii
from pathlib import Path
from secrets import randbits, token_hex
from tempfile import TemporaryDirectory
from threading import RLock
from typing import Annotated, Literal

from fastapi import FastAPI, HTTPException
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import Field, StringConstraints

from backend.agents.android_flow import AndroidFlow, LABELS, task_style
from backend.agents.journey import DONE
from backend.agents.journey_plan import request_kind
from backend.agents.journey_types import Outline, Replan, TaskInput
from backend.agents.narrative import GenerationError, Journey, Setup, Shape, save
from backend.services.knowledge.catalogue import Catalogue
from backend.services.llm.chat import Chat

SessionId = Annotated[str, StringConstraints(pattern=r"^[0-9a-f]{32}$")]
MAX_MEDIA = 8 * 1024 * 1024


class Start(Shape):
    theme: str = Field(max_length=60)
    role: str = Field(max_length=60)
    start: str = Field(max_length=60)
    minutes: int = Field(ge=12, le=240)


class Command(Shape):
    rev: int = Field(ge=0)
    action: Literal["confirm", "arrive", "chat", "accept", "reject", "replace", "submit",
                    "close", "finish", "adjust", "apply", "share", "cancel_adjust"]
    text: str = Field(default="", max_length=1200)
    channel: Literal["text", "photo", "audio"] = "text"
    encoded: str = Field(default="", max_length=((MAX_MEDIA + 2) // 3) * 4)
    omit: bool = False


class Session(Shape):
    schemaVersion: Literal[1] = 1
    token: SessionId
    seed: int
    revision: int = 0
    setup: Setup
    outline: Outline
    journey: Journey | None = None
    pending: Replan | None = None


def media_bytes(encoded):
    try:
        data = base64.b64decode(encoded, validate=True)
    except (ValueError, binascii.Error):
        raise ValueError("媒体编码有误，请重新选择。") from None
    if not data or len(data) > MAX_MEDIA:
        raise ValueError("媒体不能为空或超过 8 MiB。")
    return data


def build_app(chat_factory=Chat, session_root=None, *, joint=False):
    app = FastAPI(title="Everlogue A3 开发体验")
    catalogue = Catalogue()
    root = Path(session_root) if session_root is not None else Path.home() / ".everlogue" / "a3"
    lock = RLock()  # Single loopback server process. Mutations and atomic saves are serialized.

    @app.exception_handler(RequestValidationError)
    async def malformed(_, __):
        return JSONResponse(status_code=422, content={"detail": "请求格式有误，请检查输入。"})

    @app.exception_handler(GenerationError)
    async def generation_failed(_, exc):
        return JSONResponse(status_code=502, content={"detail": str(exc)})

    @app.get("/a3/catalog")
    def catalog():
        return {
            **({"t1Available": True, "outlineAvailable": True} if joint else {}),
            "themes": [{k: t[k] for k in ("themeId", "displayName", "playableCharacterIds")}
                       for t in catalogue.themes()],
            "roles": [{"id": r["characterId"], "name": r["displayName"], "description": r["personality"]}
                      for r in catalogue.db["characters"].values() if r["isPlayable"]],
            "places": [{"id": x["placeId"], "name": x["displayName"]}
                       for x in catalogue.db["stations"].values()],
            "availability": {t["themeId"]: {r["characterId"]: [place for place in catalogue.db["stations"]
                              if catalogue.events(place, t["themeId"], r["characterId"])]
                              for r in catalogue.players(t["themeId"])} for t in catalogue.themes()},
        }

    def get_session(token):
        path = root / f"{token}.json"
        if not path.is_file():
            raise HTTPException(404, "找不到这段旅程，请重新连接原服务。")
        return Session.model_validate_json(path.read_text(encoding="utf8"))

    def engine(session, online=False):
        try:
            return AndroidFlow(chat_factory() if online else None, catalogue, seed=session.seed)
        except ValueError:
            raise HTTPException(503, "服务端模型配置不可用。") from None

    def view(session, flow):
        j = session.journey
        active = j.scenes[-1] if j and j.scenes and not j.scenes[-1].closed else None
        itinerary = j.itinerary if j else session.outline.stops
        pending = session.pending
        guide = flow.guide(j) if active else None
        if guide and active:
            record = active.tasks.get(guide["taskId"])
            if record and record.assessment:
                guide["assessment"] = record.assessment.model_dump()
                guide["submittedAs"] = record.submittedAs
        return {
            "token": session.token, "rev": session.revision,
            "setup": session.setup.model_dump(), "title": session.outline.premise.title,
            "teaser": session.outline.premise.reason, "mood": session.outline.premise.emotion,
            "route": [flow.stop_display(p) | {"id": p.place, "style": LABELS[task_style(
                      catalogue.tasks_by_id[p.task])]} for p in itinerary],
            "visited": [s.place for s in j.scenes] if j else [], "hasNext": not j or len(j.scenes) < len(itinerary),
            "prologue": j.prologue if j else None,
            "opening": active.opening.model_dump() if active else None,
            "turns": [t.model_dump() for t in active.turns[-15:]] if active else [],
            "guide": guide, "progress": flow.summary(j, active) if active else None,
            "recap": j.recap.model_dump() if j and j.recap else None,
            "publicMoments": j.publicMoments if j else [],
            "pending": {"reason": pending.reason, "route": [flow.stop_display(p) for p in pending.remaining]}
            if pending is not None else None,
            "source": "DEMO",
        }

    @app.post("/a3/preview")
    def preview(data: Start):
        role = catalogue.db["characters"].get(data.role)
        if role is None:
            raise HTTPException(422, "此身份不可用。")
        setup = Setup(**data.model_dump(), nick=role["displayName"] if role["characterType"] != "ORIGINAL"
                      else "西湖旅人")
        seed = randbits(32)
        try:
            flow = AndroidFlow(chat_factory(), catalogue, seed=seed)
            outline = flow.preview(setup)
        except (KeyError, ValueError) as exc:
            raise HTTPException(422, "该主题、身份、起点组合不可用，请更换选择。") from exc
        session = Session(token=token_hex(16), seed=seed, setup=setup, outline=outline)
        save(session, root / f"{session.token}.json")
        return view(session, flow)

    @app.get("/a3/session/{token}")
    def read(token: SessionId):
        session = get_session(token)
        return view(session, engine(session))

    def apply(flow, session, cmd):
        j = session.journey
        if cmd.action == "confirm":
            if j is not None:
                raise ValueError("这趟旅程已确认。")
            session.journey = flow.start_confirmed(session.setup, session.outline)
            return
        if j is None or j.recap:
            raise ValueError("当前旅程尚未确认或已经结束。")
        if cmd.action == "arrive":
            if len(j.scenes) >= len(j.itinerary):
                raise ValueError("没有下一站。")
            flow.arrive(j, j.itinerary[len(j.scenes)].place)
        elif cmd.action == "chat":
            guide = flow.guide(j)
            if guide["status"] == "ACCEPTED" and guide["type"] == "DIALOGUE":
                try:
                    flow.submit(j, TaskInput(content=cmd.text))
                except ValueError:
                    flow.speak(j, cmd.text)
            else:
                flow.speak(j, cmd.text)
        elif cmd.action in {"accept", "reject"}:
            flow.decide(j, flow.guide(j)["taskId"], "ACCEPTED" if cmd.action == "accept" else "REFUSED")
        elif cmd.action == "replace":
            flow.switch_task(j)
        elif cmd.action == "submit":
            if cmd.channel == "text":
                flow.submit(j, TaskInput(content=cmd.text))
            else:
                guide = flow.guide(j)
                if guide["status"] != "ACCEPTED" or cmd.channel not in guide["media"]:
                    raise ValueError("本任务不能接收该媒体，或尚未接受。")
                data = media_bytes(cmd.encoded)
                with TemporaryDirectory(prefix="everlogue-a3-") as temporary:
                    path = Path(temporary) / "user-media"
                    path.write_bytes(data)
                    flow.submit(j, TaskInput(channel=cmd.channel, content=str(path)))
        elif cmd.action == "close":
            flow.close_station(j, omit=cmd.omit)
        elif cmd.action == "finish":
            flow.finish(j)
        elif cmd.action == "share":
            flow.share(j, cmd.text)
        elif cmd.action == "adjust":
            request = request_kind(cmd.text)
            if not request or request[0] == "chat":
                raise ValueError("请填写剩余分钟数、跳过下一站，或选择文字互动。")
            session.pending = flow.revision(j, *request)
        elif cmd.action == "apply":
            if not session.pending:
                raise ValueError("没有待确认的调整。")
            flow.apply_revision(j, session.pending)
            session.pending = None
        elif cmd.action == "cancel_adjust":
            session.pending = None

    @app.post("/a3/session/{token}")
    def change(token: SessionId, command: Command):
        with lock:
            session = get_session(token)
            if session.revision != command.rev:
                raise HTTPException(409, "旅程已变化，请先恢复最新进度。")
            if session.pending and command.action not in {"apply", "cancel_adjust"}:
                raise HTTPException(409, "请先确认或取消当前调整。")
            flow = engine(session, command.action in {"confirm", "arrive", "chat", "submit", "finish"})
            try:
                apply(flow, session, command)
            except ValueError as exc:
                raise HTTPException(422, str(exc)[:180]) from None
            session.revision += 1
            save(session, root / f"{token}.json")
            return view(session, flow)

    return app


app = build_app()

import httpx
import pytest
from fastapi import FastAPI

from backend.api.team_access import team_gate


def make_app():
    app = FastAPI()
    app.middleware("http")(team_gate)

    @app.get("/a4/tour/menu")
    def menu():
        return {"ok": True}

    @app.get("/health")
    def health():
        return {"status": "ok"}

    @app.post("/plan")
    def plan():
        return {"ok": True}

    return app


@pytest.mark.anyio
async def test_team_code_only_guards_tour_endpoints(monkeypatch):
    code = "team-access-code-" + "x" * 24
    monkeypatch.setenv("EVERLOGUE_TEAM_CODE", code)
    async with httpx.AsyncClient(transport=httpx.ASGITransport(app=make_app()),
                                 base_url="http://test") as client:
        assert (await client.get("/a4/tour/menu")).status_code == 401
        assert (await client.get("/a4/tour/menu",
                                 headers={"Authorization": "Bearer wrong"})).status_code == 401
        assert (await client.get("/a4/tour/menu",
                                 headers={"Authorization": "Bearer " + code})).status_code == 200
        assert (await client.post("/plan")).status_code == 401
        assert (await client.get("/health")).status_code == 200


@pytest.mark.anyio
async def test_local_mode_has_no_gate(monkeypatch):
    monkeypatch.delenv("EVERLOGUE_TEAM_CODE", raising=False)
    async with httpx.AsyncClient(transport=httpx.ASGITransport(app=make_app()),
                                 base_url="http://test") as client:
        assert (await client.get("/a4/tour/menu")).status_code == 200

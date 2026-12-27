"""Opt-in Android loopback check using the P3.4 solver fixture."""
import logging
import os
import socket
import subprocess
import threading
import time

from fastapi.testclient import TestClient
import pytest
import uvicorn

from backend import joint_api
from backend.api.correlation import correlate
from backend.api.plan import PlanSource, plan_source
from backend.tests.test_replan_api import context, state, root, data, scenario, story, write


def test_trace_and_errors(caplog):
    caplog.set_level(logging.INFO, logger="uvicorn.error.p51")
    with TestClient(joint_api.app) as client:
        for key, code in [("private_input", 400), ("a" * 32, 400)]:
            response = client.post("/plan", json={"roleId": "hidden_text"}, headers={"X-Request-ID": key})
            assert response.status_code == code
            received = response.headers["X-Request-ID"]
            assert len(received) == 32 and received in caplog.text
            assert (received == key) == (key == "a" * 32)
        client.get("/a3/session/private_token")
        client.post("/a4/v2/adjust", json={"tokenSecret": "private_input"})
    assert "body.base/missing" in caplog.text
    for value in ("private_input", "hidden_text", "private_token", "tokenSecret"):
        assert value not in caplog.text


@pytest.fixture
def pack(context, state, root, data, monkeypatch):
    # Only the isolated test app gets the synthetic catalog and committed observation.
    from fastapi import FastAPI
    app = FastAPI()
    source = PlanSource(root, "fixture_lake")
    monkeypatch.setitem(joint_api.app.dependency_overrides, plan_source, lambda: source)
    monkeypatch.delenv("EVERLOGUE_ADJUST_ONLINE", raising=False)
    before = context.read_bytes()
    snap = state.snapshot
    plan = snap.request.model_dump(mode="json")
    plan["base"].update(planVersion=0, stateVersion=0)
    repair = dict(snapshot=snap.model_dump(mode="json"), currentPlaceId=state.currentPlaceId,
                  currentTime=state.currentTime.isoformat(), remainingMinutes=30,
                  skipStopIds=["s2"], refusedTaskInstanceIds=[])

    @app.get("/fixture")
    def fixture():
        return dict(tour=os.getenv("EVERLOGUE_A8") == "1", plan=plan, repair=repair, pack=dict(
            scenePackId=source.pack_id, scenePackVersion=source.version,
            roles=[c["characterId"] for c in data["characters"] if c["isPlayable"]],
            themes=[t["themeId"] for t in data["themes"]],
            places=[p["placeId"] for p in data["places"]]))

    @app.middleware("http")
    async def fixture_trace(req, next_call):
        if req.url.path == "/fixture":
            return await correlate(req, next_call)
        return await next_call(req)

    app.mount("/", joint_api.app)
    yield app
    assert context.read_bytes() == before


def test_protocol(pack):
    with TestClient(pack) as client:
        inputs = client.get("/fixture").json()
        initial = client.post("/plan", json=inputs["plan"])
        assert initial.status_code == 200, initial.text
        assert initial.json()["candidate"]["base"] == inputs["plan"]["base"]
        assert client.post("/replan", json=inputs["repair"]).status_code == 200
        assert client.get("/fixture").json() == inputs
        assert "/fixture" not in joint_api.app.openapi()["paths"]


@pytest.mark.skipif(not os.getenv("P51_SERIAL"), reason="requires selected Android test target")
def test_device(pack, caplog):
    serial = os.environ["P51_SERIAL"]
    if serial.startswith("-") or not serial.strip():
        pytest.fail("Please select one authorized Android device")

    def adb(*args):
        return subprocess.check_output([os.environ.get("P51_ADB", "adb"), "-s", serial, *args],
                                       timeout=100, encoding="utf8", errors="replace")

    caplog.set_level(logging.INFO, logger="uvicorn.error.p51")
    server = uvicorn.Server(uvicorn.Config(pack, log_config=None, access_log=False, lifespan="off"))
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
        worker = threading.Thread(target=server.run, kwargs={"sockets": [sock]}, daemon=True)
        worker.start()
        try:
            for _ in range(100):
                if server.started:
                    break
                time.sleep(0.05)
            assert server.started
            target = "tcp:8001"
            adb("reverse", "--no-rebind", target, f"tcp:{port}")
            try:
                # An OS-assigned loopback port is bound but never listens.
                with socket.socket() as closed:
                    closed.bind(("127.0.0.1", 0))
                    bad = adb("reverse", "tcp:0", f"tcp:{closed.getsockname()[1]}").strip()
                    assert bad.isdecimal()
                    try:
                        output = adb("shell", "am", "instrument", "-w", "-e", "stage", "protocol", "-e", "badPort", bad,
                                     "com.everlogue.app.test/com.everlogue.app.trip.DynamicRoomAcceptance")
                    finally:
                        adb("reverse", "--remove", "tcp:" + bad)
                print(output)
                assert "PASS protocol" in output, output
                trace = output.split("trace=")[1][:32]
                rows = [r.getMessage() for r in caplog.records if f"request={trace} " in r.getMessage()]
                print(*rows, sep="\n")
                if os.getenv("EVERLOGUE_A8") == "1":
                    assert sum("route=/a4/tour/action status=200" in r for r in rows) == 2
                    assert len(rows) == 12
                else:
                    assert len(rows) == 9
                assert any("base.schemaVersion/literal_error" in row for row in rows)
                assert any("budgetMinutes/int_type" in row for row in rows)
                assert any("budgetMinutes/missing" in row for row in rows)
            finally:
                adb("reverse", "--remove", target)
        finally:
            server.should_exit = True
            worker.join(timeout=8)
            assert not worker.is_alive()

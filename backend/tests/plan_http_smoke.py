"""Optional localhost smoke. Run explicitly with pytest -s, outside the offline suite."""

from contextlib import contextmanager
import json
from pathlib import Path
import socket
from threading import Thread
from time import monotonic, sleep

import httpx
import uvicorn

from backend.agents.adapters.planning import check, tool_request
from backend.api.plan import PlanSource, plan_source
from backend.main import app
from backend.models.planning import CandidateResult
from backend.planner.checker import RouteChecker
from backend.tests.test_joint import data, plan, root, small


@contextmanager
def localhost():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        server = uvicorn.Server(uvicorn.Config(
            app, log_level="error", ws="none", lifespan="off", loop="asyncio"))
        thread = Thread(target=server.run, kwargs={"sockets": [sock]}, daemon=True)
        thread.start()
        try:
            deadline = monotonic() + 10
            while not server.started:
                assert thread.is_alive() and monotonic() < deadline
                sleep(0.01)
            with httpx.Client(base_url=f"http://127.0.0.1:{sock.getsockname()[1]}",
                              trust_env=False, timeout=15) as client:
                yield client
        finally:
            server.should_exit = True
            thread.join(10)
            assert not thread.is_alive()


def test_live_exchange(root, small, plan, monkeypatch):
    with localhost() as client:
        payload = json.loads((Path(__file__).parent / "fixtures/p24/request.json").read_text("utf8"))
        for change in ({}, {"budgetMinutes": 30}, {"roleId": "scholar"}, {"budgetMinutes": 1}):
            actual = client.post("/plan", json=payload | change)
            print("content:", change, actual.status_code, actual.json().get("status", "exchange"))
            assert actual.status_code in (200, 409, 422, 503, 504)
            if actual.status_code == 503:
                assert actual.json()["status"] == "DATA_NOT_READY"

        source = PlanSource(root, plan.base.scenePackId, plan.base.scenePackVersion)
        monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: source)
        tool = tool_request(plan)
        request = tool.arguments.model_dump(mode="json")
        response = client.post("/plan", json=request)
        assert response.status_code == 200
        checker = RouteChecker(plan, root)
        exchange = check(tool, response.text, plan.base,
                         lambda t, p: t == tool and checker.check_proposal(p)["valid"])
        assert isinstance(exchange.result, CandidateResult)
        assert exchange.preview.preview.totalMinutes == 27
        print("exchange:", json.dumps(dict(request=request, response=response.json(),
                                           agentPreview=exchange.preview.model_dump())))

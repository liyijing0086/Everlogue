"""A8.5 HTTP cross-check with the existing offline narrative double."""
from uuid import uuid4

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from backend.agents import a8
from backend.tests.test_a8 import offline, step


@pytest.mark.parametrize("skip", [False, True])
def test_tour_http(skip, monkeypatch):
    app = FastAPI()
    app.include_router(a8.router)
    monkeypatch.setattr(a8, "generate", offline)
    monkeypatch.setattr(a8, "sessions", {})
    trip = uuid4().hex
    with TestClient(app) as client:
        version = 0

        def send(op, **kw):
            nonlocal version
            body = dict(trip=trip, command=kw.pop("command", uuid4().hex), version=version, op=op, **kw)
            response = client.post("/a4/tour/action", json=body)
            assert response.status_code == 200, response.text
            data = response.json()
            assert data["trip"] == trip
            version = data["version"]
            return data

        preview = send("plan", setup=dict(theme="romance", role="scholar", start="duanqiao",
                                          end="leifeng_pagoda", minutes=90, hour=9, preference="故事"))
        assert preview["phase"] == "preview" and len(preview["route"]) == 4
        current = send("start")
        adjusted = False
        for _ in range(20):
            if current["phase"] == "end":
                break
            result = step(send)
            if skip and result["canAdjust"] and not adjusted:
                pending = send("adjust")
                assert pending["adjustment"]
                declined = send("decline")
                assert declined["version"] > pending["version"] > result["version"]
                expected = dict(result, version=declined["version"])
                expected["card"] = dict(expected["card"], binding=dict(expected["card"]["binding"], stateVersion=declined["version"]))
                assert declined == expected
                send("adjust")
                current = send("accept")
                assert current["progress"] == 2 and current["cursor"] == 2
                adjusted = True
            else:
                current = step(send, "NEXT")
        assert adjusted == skip and current["phase"] == "end" and send("resume") == current
        stations = current["card"]["summary"]["stations"]
        expected = [p for i, p in enumerate(preview["route"]) if not skip or i != 2]
        assert current["route"] == expected
        assert all((place in stations) == (place in expected) for place in preview["route"])
        print("P64", preview["route"], expected, stations)

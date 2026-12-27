"""P7.2 isolated loopback benchmark. Run as a fresh Python process only."""
from time import perf_counter

START = perf_counter()
import gc
import json
import math
import os
import socket
import sys
import threading
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from time import sleep
from uuid import uuid4

import httpx
import uvicorn


def audit():
    from backend.content.matrix import build_matrix
    from backend.content.reader import load_content
    from backend.content.task_check import check_tasks

    review = Path("docs/P35-A-review/02-substitution-review.json")
    rows = json.loads(review.read_bytes())["rows"]
    report = check_tasks(mode="release")
    fields = ("taskId", "substituteTaskId", "factIds", "condition", "extraMinutes", "requiresAny")

    def rules(items):
        return Counter(json.dumps([r.get(k, []) for k in fields], ensure_ascii=False)
                       for r in items)

    old, current = rules(rows), rules(report["substitutions"])
    keys = ("entrance", "latitude", "longitude", "coordinateSystem", "triggerRadiusMeters",
            "openingHours", "openingWindows", "visitMinutes")
    return dict(releasePassed=report["passed"], issues=len(report["issues"]),
                missing={r.key: [k for k in keys if not getattr(r.data, k, None)]
                         for r in load_content().rows["places"]},
                walks=build_matrix()["coverage"],
                substitutions=Counter(r["state"] for r in report["substitutions"]),
                removed=list((old-current).elements()), added=list((current-old).elements()))


def stats(samples):
    ordered = sorted(samples)
    return dict(n=len(samples), p50=ordered[math.ceil(len(samples)*.5)-1],
                p95=ordered[math.ceil(len(samples)*.95)-1], maximum=ordered[-1])


def run(client, api, a7, a8):
    from backend.api.plan import PlanSource, plan_source

    samples, failures, resources = {}, Counter(), {}
    lock = threading.Lock()

    def snapshot(label):
        gc.collect()
        resources[label] = dict(blocks=sys.getallocatedblocks(), threads=threading.active_count(),
                                sessions=len(a8.sessions))

    def post(label, path, body, check, expected=200):
        start = perf_counter()
        error = None
        result = None
        try:
            response = client.post(path, json=body)
            elapsed = round((perf_counter()-start)*1000, 2)
            if response.status_code != expected:
                error = str(response.status_code)
            elif not check(response.json()):
                error = "unexpected_payload"
            else:
                result = response.json()
        except (httpx.HTTPError, ValueError, KeyError, TypeError) as exc:
            error = type(exc).__name__
        with lock:
            if error:
                failures[label + "/" + error] += 1
            else:
                samples.setdefault(label, []).append(elapsed)
        return result

    def source():
        return PlanSource(a7.ROOT, "fixture_lake", seconds=seconds)

    api.dependency_overrides[plan_source] = source
    q = a7.Input(run="a"*32, role="书生", theme="友情", minutes=90)
    body = a7.context(q).state.snapshot.request.model_dump(mode="json")
    body["base"].update(planVersion=0, stateVersion=0)

    def valid(data):
        return data["candidate"]["base"] == body["base"]

    seconds = 5.0
    post("first", "/plan", body, valid)
    snapshot("first")
    for batch in range(3):
        for _ in range(10):
            post("serial", "/plan", body, valid)
        snapshot(f"serial{10*(batch+1)}")
    seconds = 1e-9
    post("timeout", "/plan", body, lambda d: d["error"]["code"] == "TIMEOUT"
         and d["error"]["retryable"], 504)
    seconds = 5.0
    post("retry", "/plan", body, valid)

    path = "/a4/tour/action"

    def create(i):
        trip = uuid4().hex
        setup = dict(theme="romance", role="scholar", start="duanqiao", end="leifeng_pagoda",
                     hour=9, preference="故事", minutes=36 if i % 2 else 90)
        data = post("create", path, dict(trip=trip, command=uuid4().hex, op="plan", setup=setup),
                    lambda d: d["trip"] == trip and d["phase"] == "preview"
                    and len(d["route"]) == (3 if i % 2 else 4) and d["minutes"] <= setup["minutes"])
        return trip, data

    def resume(pair):
        trip, data = pair
        post("resume", path, dict(trip=trip, command=uuid4().hex, op="resume"),
             lambda d: d == data)

    with ThreadPoolExecutor(4) as pool:
        trips = list(pool.map(create, range(16)))
        snapshot("created")
        for i in range(3):
            list(pool.map(resume, reversed(trips)))
            snapshot(f"resume{16*(i+1)}")
    snapshot("poolClosed")
    # Advance only the private test sessions to the expiry boundary.
    with a8.gate:
        for item in a8.sessions.values():
            item.expires = 0
    post("expired", path, dict(trip=trips[0][0], command=uuid4().hex, op="resume"),
         lambda d: True, 409)
    snapshot("expired")
    if resources["poolClosed"]["sessions"] != 16 or resources["expired"]["sessions"]:
        failures["session_count"] += 1
    return dict(ms={k: stats(v) for k, v in samples.items()}, failures=failures, resources=resources)


def main():
    os.environ["EVERLOGUE_A8"] = "1"
    from backend.joint_api import app
    from backend.agents import a7, a8

    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        server = uvicorn.Server(uvicorn.Config(app, log_level="error", access_log=False))
        worker = threading.Thread(target=server.run, args=([sock],), daemon=True)
        worker.start()
        try:
            while not server.started:
                if not worker.is_alive() or perf_counter()-START > 60:
                    raise RuntimeError("startup failed")
                sleep(.005)
            cold = round((perf_counter()-START)*1000, 2)
            with httpx.Client(base_url="http://127.0.0.1:%d" % sock.getsockname()[1],
                              trust_env=False, timeout=15) as client:
                result = run(client, app, a7, a8)
        finally:
            server.should_exit = True
            worker.join(10)
    result.update(startupMs=cold, audit=audit())
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return int(bool(result["failures"]) or worker.is_alive())


if __name__ == "__main__":
    sys.exit(main())

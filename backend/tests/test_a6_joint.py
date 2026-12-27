"""Run explicitly with A6_RECORD=1 for a synthetic, model-backed Android replay."""
import json
import os
from pathlib import Path
from fastapi.testclient import TestClient
from backend.joint_api import app
from backend.api.plan import PlanSource, plan_source
from backend.api.replan import RepairContext
from backend.tests.test_repair_solver import scenario, root, data, story, state, write
from backend.tests.test_adjustment import TEXT
from backend.agents.t1 import resolve
from backend.agents.t3 import Production, public
from backend.agents.t3_context import History, route_agent
from backend.agents.a6_history import Confirmed, project
from backend.services.llm.chat import Chat


def narrate(plan, root, history):
    graph = Production(Chat())
    result = graph.run(plan, root, history)
    view = public(result)
    return dict(opening=view["opening"], line=view["line"],
                chapters=len(result["arc"].chapters),
                trace=[{k: v for k, v in row.items() if k in
                        ("node", "index", "round", "usage", "ms", "status", "accepted")}
                       for row in graph.trace])


def test_combined(tmp_path, monkeypatch, scenario, root, data, story, state):
    # Connect the two B fixtures with an explicit dependency on the preserved choice.
    r, d, s = story, data, state
    for row, name in zip(d["places"], ["水岸","柳湾","石桥","湖亭","渡口"]):
        row["displayName"] = name
    for task in d["tasks"]:
        task["action"] = "拍摄湖面倒影" if task["taskId"] == "photo" else "为听来的讲述拍一幅湖景配图"
    for i, groups in [(1,[["seen"]]), (2,[["trusted"]]), (3,[["trusted"]])]:
        r["events"][i]["requiresAny"] = groups
    r["events"][2]["producesFactIds"] = ["link"]
    r["events"][4]["producesFactIds"] = ["answer"]
    r["events"][5].update(requiresAny=[["answer"]], producesFactIds=[])
    r["events"][-1]["excludesEventIds"] = ["event_3"]
    r["events"][3]["excludesEventIds"] = ["testimony"]
    r["endingRules"][0]["requiresAny"] = [["answer","link"]]
    write(root, d)
    source = PlanSource(root, "fixture_lake")
    initial = s.snapshot.request.model_copy(deep=True)
    initial.base.planVersion = initial.base.stateVersion = 0
    sk = resolve(initial, source, "SYNTHETIC")
    route = sk.proposal.remainingRoute
    assert [t.eventId for p in route.stops for t in p.tasks] == [f"event_{i}" for i in range(5)]
    record = os.getenv("A6_RECORD") == "1"
    plan = route_agent(sk)
    before = narrate(plan, root, History()) if record else None
    snap = s.snapshot
    snap.route = route
    snap.visitedStopIds = [p.stopId for p in route.stops[:2]]
    snap.currentStopId = route.stops[1].stopId
    snap.completedTaskInstanceIds = [p.tasks[0].taskInstanceId for p in route.stops[:2]]
    for i, receipt in enumerate(s.results):
        receipt.stopId = snap.visitedStopIds[i]
        receipt.taskInstanceId = snap.completedTaskInstanceIds[i]
    path = tmp_path / "context.json"
    path.write_text(RepairContext(state=s, endingId="end", consequenceRules={
        "preserve_trust": [["trusted","link"]]}).model_dump_json(), "utf8")
    if os.getenv("A6_EXPORT") == "1":
        dest = Path("backend/tests/fixtures/a6")
        dest.mkdir(exist_ok=True)
        write(dest, d)
        (dest.parent / "a6-state.json").write_bytes(path.read_bytes())
    monkeypatch.setenv("EVERLOGUE_REPAIR_CONTEXT", str(path))
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: source)
    with TestClient(app) as client:
        res = client.post("/a4/v2/adjust", json=dict(text=TEXT, base=snap.request.base.model_dump()))
    assert res.status_code == 200, res.text
    output = res.json()
    assert output["requiresConfirmation"] and "SUBSTITUTE" in output["trace"]["changes"]
    candidate = output["candidate"]
    stops = candidate["remainingRoute"]["stops"]
    assert [p["placeId"] for p in stops] == ["p1","p3"]
    assert snap.acquiredFactIds == ["seen","trusted"]
    rows = [dict(id=p["stopId"], place=p["placeId"], minutes=None, constraints={},
                 actions=[(t["taskInstanceId"], t["taskId"], t["eventId"]) for t in p["tasks"]])
            for p in stops]
    def projection(version, revision, remaining):
        return Confirmed(initial.base.tripId, version, revision, frozenset(snap.acquiredFactIds),
                         tuple(zip(snap.completedTaskInstanceIds[-1:], snap.selectedChoiceIds, strict=True)),
                         frozenset(snap.completedTaskInstanceIds), tuple(remaining))

    # Hypothetical accepted branch for recording, never committed to the HTTP context.
    old = projection(2, 7, [t for row in plan["rows"] for t in row["actions"]
                            if t[0] not in snap.completedTaskInstanceIds])
    new = projection(3, 8, [t for row in rows for t in row["actions"]])
    history, changed = project(new, old, approved={
        "believe": "相信了同行人的讲述，尚未亲见。", "seen": "已在水岸取景。",
        "trusted": "选择相信。"}, grants={}, revoked=set())
    assert set(changed) == {t[0] for t in new.remaining}
    assert "heard" not in history.facts and "witness" not in history.facts
    assert history.choices == ("believe",) and not history.disclosed
    assert "event_3" not in [t[2] for t in new.remaining]
    if record:
        after = narrate(dict(plan, rows=rows, budget=30), root, history)
        artifact = dict(source="SYNTHETIC", route=route.model_dump(), before=before, after=after,
                        candidate=candidate, trace=output["trace"], minutes=sk.proposal.preview.totalMinutes,
                        names={p["placeId"]:p["displayName"] for p in d["places"]})
        target = Path("app/src/debug/assets/a6.json")
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps(artifact, ensure_ascii=False, indent=2), "utf8")



def test_rehearsal_context_isolation(monkeypatch):
    from backend.api.replan import read_context, _demo_context, RepairContext
    monkeypatch.delenv("EVERLOGUE_REPAIR_CONTEXT", raising=False)
    row = RepairContext.model_validate_json(Path("backend/tests/fixtures/a6-state.json").read_bytes())
    token = _demo_context.set(row)
    try:
        first = read_context()
        first.state.snapshot.acquiredFactIds.clear()
        assert read_context() == row
    finally:
        _demo_context.reset(token)
    assert read_context() is None

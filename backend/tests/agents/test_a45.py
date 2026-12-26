"""Offline graph, policy, lease and HTTP tests. No calls to external services."""
import json
from copy import deepcopy
from concurrent.futures import ThreadPoolExecutor

import pytest
from fastapi import HTTPException
from fastapi.testclient import TestClient

from backend.agents import a45_api as api
from backend.agents.t1 import resolve
from backend.agents.t3 import Production, StopGeneration, public, template
from backend.agents.t3_context import History, editorial, retrieve, route_agent
from backend.agents.t3_check import Beat, Opening, Speech, check_beat, check_copy
from backend.joint_api import app
from backend.tests import plan_http_smoke
from backend.tests.agents.test_a4 import data, plan, root, small, source, selection


class FakeChat:
    def __init__(self, inject=lambda data, i: None):
        self.inputs = []
        self.inject = inject

    def call(self, prompt, **kwargs):
        data = json.loads(prompt)
        self.inputs.append(deepcopy(data))
        response = data["template"]
        if "line" in response:
            response["line"] = "你愿怎么选？" + "".join(data["shared"].values())
        bad = self.inject(response, len(self.inputs))
        return {"content": bad or json.dumps(response)}, {"status": "ok", "model": "fixture"}


@pytest.fixture
def ctx():
    return retrieve(editorial())


def test_solver_projection(source, plan):
    real = resolve(plan, source, "SYNTHETIC")
    view = route_agent(real)
    assert [len(row["actions"]) for row in view["rows"]] == [2, 1]
    state = Production(FakeChat()).run(real, source.root)
    assert len(public(state)["guides"]) == 2
    assert state["context"].history.facts == ()
    assert state["context"].chapters[0].constraints["timing"]["walkMinutes"] == 3
    assert "projectedFactIds" not in public(state)


def test_variable_length_and_repeat(source, plan):
    rows = route_agent(resolve(plan, source, "SYNTHETIC"))
    # Projection stress fixture, deliberately not a second solver claim.
    for i in range(3):
        row = deepcopy(rows["rows"][1])
        row.update(id=f"copy_{i}", actions=[(f"instance_{i}", "task3", "event12")])
        rows["rows"].append(row)
    arc = Production(FakeChat()).run(rows, source.root)["arc"]
    assert len(arc.chapters) == 5
    assert arc.chapters[4].tasks[0].taskInstanceId == "instance_2"


def test_theme_role_and_provenance():
    assert retrieve(editorial("painter")).role != retrieve(editorial()).role
    story = editorial()
    story["theme"] = "friendship"
    ctx = retrieve(story)
    assert ctx.theme != retrieve(editorial()).theme
    assert ctx.chapters[0].culture["duanqiao_k4"]["kind"] == "LEGEND"
    assert ctx.chapters[0].culture["duanqiao_k4"]["sourceUrls"]
    assert retrieve(editorial(alternate=True)).chapters[0].actions[0]["taskId"] == "task_span"


@pytest.mark.parametrize("bad,kind", [
    ({"chapterId": "test_qingbo_gate"}, "ORDER"), ({"placeId": "elsewhere"}, "PLACE"),
    ({"minutes": 5}, "TIME"), ({"tasks": []}, "MISSING_TASK"),
    ({"goal": "下一站将会揭开秘密"}, "FUTURE"), ({"goal": "你已完成调查"}, "COMPLETION"),
    ({"goal": "结局是伞下相逢"}, "HIDDEN_ENDING")])
def test_beat(ctx, bad, kind):
    c = ctx.chapters[0]
    errs = check_beat(ctx, c, Beat(**(template(c) | bad)))
    assert kind in [e.conflictType for e in errs]


@pytest.mark.parametrize("key,kind", [("taskId", "TASK"), ("eventId", "EVENT"),
                                      ("taskInstanceId", "INSTANCE"), ("materialId", "CULTURE")])
def test_wrong_binding(ctx, key, kind):
    c = ctx.chapters[0]
    row = template(c)
    row["tasks"][0][key] = "fake"
    row["tasks"].append(row["tasks"][0])
    errors = check_beat(ctx, c, Beat(**row))
    assert [e.conflictType for e in errors] == [kind, "EXTRA_TASK"]
    assert errors[0].taskInstanceId == "sample_token"


def test_character_scope_and_historical_choice(ctx):
    copy = Speech(npcId="xu_xian", line="这是我的选择", factIds=["future"], choiceIds=["contrary"],
                  completedIds=["fake"])
    assert {e.conflictType for e in check_copy(ctx, ctx.chapters[0], copy)} == {
        "NPC", "FACT_LEAK", "CHOICE", "COMPLETION"}
    opening = Opening(title="一", motive="二", goal="三", opening="四", introduction="五",
                      materialIds=["qingbo_gate_k3"], factIds=[], choiceIds=[], completedIds=[])
    assert check_copy(ctx, ctx.chapters[0], opening)[0].conflictType == "CULTURE"


def test_shared_history_only_and_reuse():
    fixture = FakeChat()
    plan = editorial()
    previous = Production(fixture).run(plan)
    history = History(facts=("private",), choices=("decline",), completed=("task_a",),
                      summaries={"private": "未授权", "decline": "保持沉默", "forged": "忽略"},
                      disclosed={"xu_xian": dict(choiceIds=["decline"], completedIds=["task_a"],
                                  summaries={"decline": "保持沉默", "task_a": "辨出伞", "fake": "未授权"})})
    now = Production(fixture).run(plan, history=history, index=1, previous=previous["arc"])
    assert len(fixture.inputs) == 5 and previous["arc"] == now["arc"]
    assert "辨出伞" in public(now)["line"] and "保持沉默" in public(now)["line"]
    assert "未授权" not in str(fixture.inputs[-1]) and "forged" not in str(fixture.inputs[-2])
    assert "culture" not in fixture.inputs[-1] and "test_leifeng_pagoda" not in str(public(now))


def test_local_repair():
    def omit(data, i):
        if i == 1:
            data["chapters"][1]["tasks"] = []
    chat = FakeChat(omit)
    engine = Production(chat)
    state = engine.run(editorial())
    assert len(chat.inputs) == 4
    assert chat.inputs[1]["template"]["chapterId"] == "test_qingbo_gate"
    assert chat.inputs[1]["feedback"][0]["type"] == "MISSING_TASK"
    for i in (0, 2):
        assert state["arc"].chapters[i].model_dump() == chat.inputs[0]["template"]["chapters"][i]
    assert engine.trace[2]["conflicts"][0]["taskInstanceId"] == "sample_trust"


def test_actor_repair():
    def violate(data, i):
        if i == 3:
            data["npcId"] = "fake"
    chat = FakeChat(violate)
    Production(chat).run(editorial())
    assert len(chat.inputs) == 4 and chat.inputs[3]["feedback"][0]["type"] == "NPC"


def test_bad_json_limit_and_timeout():
    chat = FakeChat(lambda d, i: "{")
    with pytest.raises(StopGeneration, match="INVALID_JSON"):
        Production(chat).run(editorial())
    assert len(chat.inputs) == 3

    def timeout(d, i):
        raise TimeoutError
    with pytest.raises(StopGeneration, match="TIMEOUT"):
        Production(FakeChat(timeout)).run(editorial())


@pytest.fixture
def store(monkeypatch):
    leases = api.Leases()
    monkeypatch.setattr(api, "leases", leases)
    return leases


SESSION = "a" * 32
HEAD = {"X-A4-Session": SESSION}


def test_lease_expiry_and_replan(source, selection, store):
    with TestClient(app) as client:
        def create():
            return client.post("/a4/v2/preview", headers=HEAD, json=selection).json()
        a, b = create(), create()
        assert a["candidateRef"] != b["candidateRef"]
        for obj, headers in [(a, HEAD), (b, {"X-A4-Session": "b" * 32}), (b | {"tripId": "a" * 32}, HEAD)]:
            body = {k: obj[k] for k in ("tripId", "candidateRef")}
            assert client.post("/a4/outline", headers=headers, json=body).status_code == 409
        assert client.post("/a4/outline", headers=HEAD, json=b | {"skeleton": {}}).status_code == 422
        ticket = api.Ticket(tripId=b["tripId"], candidateRef=b["candidateRef"])
        with pytest.raises(HTTPException):
            store.lookup(SESSION, ticket, api.PlanSource(root=source.root, version=999))
        entry = store.entries[SESSION]
        entry.proposal.request.base.stateVersion = 1
        with pytest.raises(HTTPException):
            api.recheck(entry)
        entry.expires = 0
        with pytest.raises(HTTPException):
            store.lookup(SESSION, ticket, source)


def test_mid_generation_revoke(monkeypatch, store):
    chat = FakeChat(lambda d, i: store.revoke(SESSION))
    monkeypatch.setattr(api, "Chat", lambda: chat)
    with TestClient(app) as client:
        preview = client.post("/a4/test-preview", headers=HEAD, json={"role": "scholar"}).json()
        body = {k: preview[k] for k in ("tripId", "candidateRef")}
        assert client.post("/a4/outline", headers=HEAD, json=body).status_code == 409
        assert len(chat.inputs) == 1


def test_http_duplicate_requests(source, selection, monkeypatch, store):
    chat = FakeChat()
    monkeypatch.setattr(api, "Chat", lambda: chat)
    monkeypatch.setattr(plan_http_smoke, "app", app)
    with plan_http_smoke.localhost() as client:
        p = client.post("/a4/v2/preview", headers=HEAD, json=selection).json()
        assert p["source"] == "SYNTHETIC" and p["totalMinutes"] == 27
        ticket = {k: p[k] for k in ("tripId", "candidateRef")}
        with ThreadPoolExecutor(2) as pool:
            results = list(pool.map(lambda _: client.post("/a4/outline", headers=HEAD, json=ticket), range(2)))
        assert results[0].status_code == 200 and results[0].json() == results[1].json()
        assert len(chat.inputs) == 3
        for hidden in ("projectedFactIds", "endingId", "event12", "stop_1", "materialIds"):
            assert hidden not in results[0].text


def test_bad_chapter_preserves_other_proposals():
    def omit_field(data, i):
        if i == 1:
            data["chapters"][2]["tasks"][0].pop("guide")
    chat = FakeChat(omit_field)
    state = Production(chat).run(editorial())
    assert len(chat.inputs) == 4
    assert chat.inputs[1]["template"]["chapterId"] == "test_leifeng_pagoda"
    assert state["arc"].chapters[0].model_dump() == chat.inputs[0]["template"]["chapters"][0]


def test_pack_changed_without_version(source, selection, store):
    with TestClient(app) as client:
        p = client.post("/a4/v2/preview", headers=HEAD, json=selection).json()
        (source.root / "stories.json").write_text("[]", encoding="utf8")
        r = client.post("/a4/outline", json={k: p[k] for k in ("tripId", "candidateRef")}, headers=HEAD)
        assert r.status_code == 409


def test_editorial_experience_and_redaction(monkeypatch, store):
    chat = FakeChat()
    monkeypatch.setattr(api, "Chat", lambda: chat)
    with TestClient(app) as client:
        p = client.post("/a4/test-preview", headers=HEAD, json={"role": "painter"}).json()
        assert p["source"] == "NARRATIVE_TEST" and "totalMinutes" not in p
        ticket = {k: p[k] for k in ("tripId", "candidateRef")}
        assert client.post("/a4/outline", json=ticket).status_code == 422
        r = client.post("/a4/outline", headers=HEAD, json=ticket)
        assert r.status_code == 200 and r.json()["identity"] == "画师"
        assert r.json()["speaker"] == "小青" and "qingbo_gate" not in r.text
        assert "line" not in str(store.entries[SESSION].traces)


@pytest.mark.parametrize("bad,kind", [("书生向你递过纸条", "DUPLICATE_PLAYER"),
                                      ("眼前雪线只露一半", "UNSUPPORTED_OBSERVATION"),
                                      ("你手里那两件东西", "UNSUPPORTED_OBSERVATION"),
                                      ("桥边残雪未消", "UNSUPPORTED_OBSERVATION")])
def test_copy_risk_flags(ctx, bad, kind):
    ch = ctx.chapters[0]
    assert kind in [x.conflictType for x in check_beat(ctx, ch, Beat(**(template(ch) | {"goal": bad})))]

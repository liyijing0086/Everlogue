"""Real repair solver, frozen synthetic state, no model or persistence calls."""

from copy import deepcopy
import json
from pathlib import Path

import httpx
import pytest

from backend.agents.adapters.planning import check, tool_request
from backend.api.plan import PlanSource, plan_source
from backend.api.replan import RepairContext
from backend.main import app
from backend.models.planning import CandidateResult, Failure
from backend.planner.checker import RouteChecker
from backend.repair.simulation import Disturbance, simulate
from backend.tests.test_repair_inputs import SAMPLE
from backend.tests.test_repair_solver import change, data, root, scenario, state, story, write

RULES = {"preserve_trust": [["trusted", "link"]]}
CASES = [Disturbance(**{k: v for k, v in row.items() if k != "expectedStops"})
         for row in SAMPLE["cases"]]
FIXTURES = Path(__file__).parent / "fixtures/p34"


@pytest.fixture
def context(tmp_path, state, scenario, root, data, monkeypatch):
    write(root, data)
    path = tmp_path / "context.json"
    path.write_text(RepairContext(state=state, endingId="end", consequenceRules=RULES).model_dump_json(),
                    encoding="utf8")
    monkeypatch.setenv("EVERLOGUE_REPAIR_CONTEXT", str(path))
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: PlanSource(root, "fixture_lake"))
    return path


@pytest.fixture
async def client(anyio_backend):
    async with httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="http://test") as c:
        yield c


@pytest.mark.anyio
async def test_preview_and_discard(client, context, state, root):
    before = context.read_bytes()
    request = change(state, skip=["s2"])
    checker = RouteChecker(request, root)
    for _ in range(2):
        response = await client.post("/replan", json=request.model_dump(mode="json"))
        assert response.status_code == 200, response.text
        exchange = check(tool_request(request), response.text, state.snapshot.request.base,
                         lambda t, p: checker.check_proposal(p)["valid"])
        assert isinstance(exchange.result, CandidateResult)
        p = exchange.result.candidate
        assert p.base == state.snapshot.request.base and p.operation == "REPLAN"
        assert exchange.preview.requiresConfirmation and exchange.preview.preview.totalMinutes == 27
        assert "heard" not in exchange.preview.model_dump_json()
        assert p.repair.deltaMinutes == -5
        assert p.repair.preservedConsequences["choice:believe:preserve_trust"] == ["trusted", "link"]
        assert [s.stopId for s in p.repair.before] == ["s1", "s2", "s3"]
        assert "heard" in p.projectedFactIds
        assert context.read_bytes() == before
        # Visitor declines by discarding the preview; there is no accept/reject write.
        del exchange
    assert context.read_bytes() == before
    print("EXCHANGE", json.dumps(dict(request=request.model_dump(mode="json"), response=response.json())))


@pytest.mark.anyio
async def test_failures(client, context, state, root, monkeypatch):
    before = context.read_bytes()
    body = change(state, minutes=19, skip=["s2"]).model_dump(mode="json")
    response = await client.post("/replan", json=body)
    assert response.status_code == 409
    error = Failure.model_validate_json(response.content).error
    assert error.code == "CAUSAL_GAP" and not error.retryable
    stale = deepcopy(body)
    stale["snapshot"]["request"]["base"]["stateVersion"] += 1
    assert (await client.post("/replan", json=stale)).json()["error"]["code"] == "STALE_VERSION"
    forged = deepcopy(body)
    forged["snapshot"]["acquiredFactIds"].append("heard")
    assert (await client.post("/replan", json=forged)).status_code == 422
    assert (await client.post("/replan", json=body | {"remainingMinutes": 0})).status_code == 400
    monkeypatch.setitem(app.dependency_overrides, plan_source,
                        lambda: PlanSource(root, "fixture_lake", seconds=1e-9))
    timeout = await client.post("/replan", json=body)
    assert timeout.status_code == 504 and timeout.json()["error"]["retryable"]
    assert context.read_bytes() == before
    monkeypatch.delenv("EVERLOGUE_REPAIR_CONTEXT")
    assert (await client.post("/replan", json=body)).status_code == 503


@pytest.mark.anyio
async def test_terminal_only(client, context, state, root):
    state.snapshot.acquiredFactIds.extend(["link", "answer"])
    state.currentPlaceId = "p4"
    context.write_text(RepairContext(state=state, endingId="end", consequenceRules=RULES).model_dump_json(),
                       encoding="utf8")
    request = change(state, skip=["s2", "s3"], refused=["item_2"])
    response = await client.post("/replan", json=request.model_dump(mode="json"))
    proposal = CandidateResult.model_validate_json(response.content).candidate
    assert proposal.repair.terminalOnly and proposal.preview.totalMinutes == 0
    assert RouteChecker(request, root).check_proposal(proposal)["valid"]


def test_paired_scenarios(state, scenario, story, root, data):
    alternate = deepcopy(data["tasks"][0])
    alternate.update(taskId="inspect", substitutions=[])
    data["tasks"].append(alternate)
    story["events"][3]["taskIds"].append("inspect")
    write(root, data)
    other = state.model_copy(deep=True)
    other.snapshot.route.stops[2].tasks[0].taskId = "inspect"
    candidates = {"photo": state, "inspect": other}
    result = simulate(candidates, CASES, "end", root=root, consequence_rules=RULES)
    print("RECORD", json.dumps(result))
    assert result == json.loads((FIXTURES / "simulation.json").read_text("utf8"))
    assert result["candidates"]["photo"]["rate"] == 1
    assert result["candidates"]["inspect"]["rate"] == 0.25
    assert [r["case"] for r in result["candidates"]["inspect"]["runs"] if r["recovered"]] == ["shorten"]
    timed = simulate(candidates, CASES, "end", root=root, consequence_rules=RULES, seconds=1e-9)
    assert all(c["timeouts"] == c["total"] == 4 and c["rate"] == 0
               for c in timed["candidates"].values())


@pytest.mark.anyio
async def test_saved_exchange_and_four_requests(client, context, state, root):
    saved = json.loads((FIXTURES / "exchange.json").read_text("utf8"))
    request = change(state, skip=["s2"])
    assert saved["request"] == request.model_dump(mode="json")
    assert RouteChecker(request, root).check_proposal(
        CandidateResult.model_validate(saved["response"]).candidate)["valid"]
    for case in CASES:
        body = change(state, case.remainingMinutes, case.skipStopIds, case.refusedTaskInstanceIds)
        response = await client.post("/replan", json=body.model_dump(mode="json"))
        assert response.status_code == 200
        p = CandidateResult.model_validate_json(response.content).candidate
        assert RouteChecker(body, root).check_proposal(p)["valid"]

"""Real ASGI requests, CP-SAT, independent replay and A's wire adapter."""

from dataclasses import replace
import json
from pathlib import Path

import httpx
import pytest
from pydantic import ValidationError

from backend.agents.adapters.planning import check, tool_request
from backend.api.plan import PlanSource, plan_source
from backend.main import app
from backend.models.planning import CandidateResult, Failure
from backend.planner.checker import RouteChecker
from backend.tests.test_joint import data, plan, root, small, write

pytestmark = pytest.mark.anyio


@pytest.fixture
async def client(anyio_backend):
    async with httpx.AsyncClient(transport=httpx.ASGITransport(app=app),
                                 base_url="http://local") as session:
        yield session


@pytest.fixture
def source(root, small, plan, monkeypatch):
    pack = PlanSource(root, plan.base.scenePackId, plan.base.scenePackVersion)
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: pack)
    return pack


async def test_agent_exchange(client, source, plan):
    request = tool_request(plan)
    payload = request.arguments.model_dump(mode="json")
    response = await client.post("/plan", json=payload)
    assert response.status_code == 200, response.text
    checker = RouteChecker(plan, source.root)

    def permitted(tool, proposal):
        return tool == request and checker.check_proposal(proposal)["valid"]

    exchange = check(request, response.text, plan.base, permitted)
    assert isinstance(exchange.result, CandidateResult)
    candidate = exchange.result.candidate
    assert candidate.base == plan.base and candidate.operation == "PLAN"
    assert candidate.details.status == "OPTIMAL"
    assert candidate.preview.totalMinutes == 27
    assert candidate.details.endPlaceId == plan.endPlaceId
    assert candidate.details.endWalkMinutes == 3
    assert candidate.details.evidence[-1].requires == ["fact6"]
    assert candidate.details.endingRequires == ["fact12"]
    assert set(candidate.projectedFactIds) == {"fact0", "fact6", "fact12"}
    public = exchange.preview.model_dump()
    assert public == {"preview": candidate.preview.model_dump(), "requiresConfirmation": True}
    assert all(key not in str(public) for key in ["fact", "end0", "tripId", "details", "taskId"])
    assert request.arguments.model_dump(mode="json") == payload
    print(json.dumps(dict(request=payload, response=response.json(), agentPreview=public),
                     ensure_ascii=True))

    damaged = response.json()
    damaged["candidate"]["details"]["endWalkMinutes"] = 0
    with pytest.raises(ValidationError):
        CandidateResult.model_validate(damaged)


async def test_shorter_budget_and_restricted_role(client, source, plan):
    payload = plan.model_dump(mode="json")
    for budget, expected in ((35, 33), (27, 27)):
        response = await client.post("/plan", json=payload | {"budgetMinutes": budget})
        assert response.status_code == 200
        assert CandidateResult.model_validate_json(response.content).candidate.preview.totalMinutes == expected
    for patch, code in [({"budgetMinutes": 26}, "BUDGET_EXCEEDED"), ({"roleId": "role3"}, "CAUSAL_GAP")]:
        response = await client.post("/plan", json=payload | patch)
        assert response.status_code == 409
        error = Failure.model_validate_json(response.content).error
        assert error.code == code and not error.retryable


async def test_timeout(client, source, plan, monkeypatch):
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: replace(source, seconds=1e-9))
    response = await client.post("/plan", json=plan.model_dump(mode="json"))
    assert response.status_code == 504
    error = Failure.model_validate_json(response.content).error
    assert error.code == "TIMEOUT" and error.retryable


async def test_identity_restricts_optional_event(client, source, plan, small):
    # The second role may complete the story but cannot acquire the extra fact.
    for event in small["stories"][0]["events"][1:]:
        event["roleIds"].append("role3")
    write(source.root, small)
    payload = plan.model_dump(mode="json") | {"roleId": "role3"}
    response = await client.post("/plan", json=payload)
    assert response.status_code == 200
    candidate = CandidateResult.model_validate_json(response.content).candidate
    assert candidate.projectedFactIds == ["fact12", "fact6"]
    assert candidate.preview.totalMinutes == 27


async def test_saved_exchange_is_still_readable(source, plan):
    path = Path(__file__).parent / "fixtures/p24/exchange.json"
    record = json.loads(path.read_text("utf8"))
    assert record["request"] == plan.model_dump(mode="json")
    checker = RouteChecker(plan, source.root)
    exchange = check(tool_request(plan), json.dumps(record["response"]), plan.base,
                     lambda _, p: checker.check_proposal(p)["valid"])
    assert exchange.preview.model_dump() == record["agentPreview"]


async def test_validation_and_version(client, source, plan):
    body = plan.model_dump(mode="json")
    for invalid in [{"budgetMinutes": "27"}, {"budgetMinutes": True}, {"projectedFactIds": []},
                    {"startTime": "2026-12-21T10:00:00"}, {"startTime": 123}, {"root": "SECRET"}]:
        response = await client.post("/plan", json=body | invalid)
        assert response.status_code == 400 and "SECRET" not in response.text
        assert Failure.model_validate_json(response.content).error.code == "INVALID_REFERENCE"
    broken = await client.post("/plan", content="{", headers={"content-type": "application/json"})
    assert broken.status_code == 400
    for field in ("scenePackVersion", "planVersion", "stateVersion"):
        response = await client.post("/plan", json=body | {"base": body["base"] | {field: 2}})
        assert response.status_code == 409
        assert Failure.model_validate_json(response.content).error.code == "STALE_VERSION"
    for field in ("themeId", "roleId", "startPlaceId", "endPlaceId"):
        response = await client.post("/plan", json=body | {field: "missing"})
        assert response.status_code == 422
        assert Failure.model_validate_json(response.content).error.field == field


async def test_data_and_model_errors(client, source, plan, monkeypatch):
    payload = plan.model_dump(mode="json")
    monkeypatch.setattr("backend.api.plan.solve_loaded", lambda *args: {"status": "MODEL_INVALID"})
    response = await client.post("/plan", json=payload)
    assert response.status_code == 500 and response.json()["status"] == "MODEL_INVALID"
    (source.root / "stories.json").write_text("[]", encoding="utf8")
    response = await client.post("/plan", json=payload)
    assert response.status_code == 503 and response.json()["status"] == "DATA_NOT_READY"
    (source.root / "stories.json").write_text("{", encoding="utf8")
    response = await client.post("/plan", json=payload)
    assert response.status_code == 503 and response.json()["status"] == "DATA_ERROR"
    assert str(source.root) not in response.text


async def test_openapi(client):
    schema = (await client.get("/openapi.json")).json()
    operation = schema["paths"]["/plan"]["post"]
    assert set(operation["responses"]) == {"200", "400", "409", "422", "500", "503", "504"}
    assert "post" in schema["paths"]["/replan"]

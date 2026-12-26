import asyncio

import httpx
from fastapi.testclient import TestClient

from backend.content.ab3 import probe_pair

from backend.api.plan import PlanSource, plan_source
from backend.joint_api import app
from backend.models.planning import CandidateResult
from backend.tests.test_joint import data, plan, root, small


def test_shared_server_keeps_validation_and_state_separate(root, small, plan, monkeypatch):
    source = PlanSource(root, plan.base.scenePackId, plan.base.scenePackVersion)
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: source)
    with TestClient(app) as client:
        assert client.get("/health").json()["status"] == "ok"
        catalog = client.get("/a3/catalog").json()
        assert catalog["places"] and catalog["themes"]
        assert client.post("/a3/preview", json={}).status_code == 422
        assert client.post("/plan", json={}).status_code == 400
        assert client.post("/replan", json={}).status_code == 400
        assert client.post("/a4/v2/preview", json={}).status_code == 422
        response = client.post("/plan", json=plan.model_dump(mode="json"))
        assert response.status_code == 200
        assert CandidateResult.model_validate_json(response.content).candidate.preview.totalMinutes == 27
        assert client.get("/a3/catalog").json() == catalog


def test_ab3_joint_preview(root, small, plan, monkeypatch):
    source = PlanSource(root, plan.base.scenePackId, plan.base.scenePackVersion)
    monkeypatch.setitem(app.dependency_overrides, plan_source, lambda: source)

    async def run():
        async with httpx.AsyncClient(transport=httpx.ASGITransport(app=app),
                                     base_url="http://local") as client:
            return await probe_pair(client, plan.model_dump(mode="json"))

    result = asyncio.run(run())
    assert result["http"] == result["previewHttp"] == 200
    assert result["consistent"]
    assert "candidateRef" not in result


def test_editorial_check_accepts_typed_story_rules():
    import pytest
    from backend.services.knowledge.check_content import check, load

    data = load()
    story = data["stories"][0]
    story.update(facts=[], initialFactIds=[], events=[], endingRules=[])
    check(data)
    story["events"].append({"eventId": "incomplete"})
    with pytest.raises(ValueError):
        check(data)

from fastapi.testclient import TestClient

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
        response = client.post("/plan", json=plan.model_dump(mode="json"))
        assert response.status_code == 200
        assert CandidateResult.model_validate_json(response.content).candidate.preview.totalMinutes == 27
        assert client.get("/a3/catalog").json() == catalog

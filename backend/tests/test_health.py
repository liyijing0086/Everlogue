import httpx
import pytest

from backend.main import app


@pytest.fixture
async def client(anyio_backend):
    transport = httpx.ASGITransport(app=app)
    async with httpx.AsyncClient(transport=transport, base_url="http://test") as session:
        yield session


@pytest.mark.anyio
async def test_health_reports_service_and_model_separately(client):
    response = await client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "model_available": False}


@pytest.mark.anyio
async def test_openapi_documents_health_response(client):
    response = await client.get("/openapi.json")
    assert response.status_code == 200
    schema = response.json()
    success = schema["paths"]["/health"]["get"]["responses"]["200"]
    assert success["content"]["application/json"]["schema"]["$ref"] == (
        "#/components/schemas/HealthResponse"
    )
    model = schema["components"]["schemas"]["HealthResponse"]
    assert set(model["required"]) == {"status", "model_available"}

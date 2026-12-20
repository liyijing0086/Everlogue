from fastapi import APIRouter

from backend.models.health import HealthResponse

router = APIRouter()


@router.get("/health", tags=["health"])
def health() -> HealthResponse:
    # No model adapter is registered yet, even if a key exists locally.
    return HealthResponse(status="ok", model_available=False)

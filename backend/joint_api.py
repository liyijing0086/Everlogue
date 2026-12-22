"""Loopback integration entry point. A3 owns sessions, B only previews plans."""

from fastapi.exceptions import RequestValidationError

from backend.a3_api import build_app
from backend.api.health import router as health_router
from backend.api.plan import invalid_request, router as plan_router

app = build_app()
app.title = "Everlogue A3 + T1"
app.include_router(health_router)
app.include_router(plan_router)
_a3_invalid = app.exception_handlers[RequestValidationError]


@app.exception_handler(RequestValidationError)
async def invalid(request, exc):
    if request.url.path == "/plan":
        return await invalid_request(request, exc)
    return await _a3_invalid(request, exc)

"""Loopback integration entry point. A3 owns sessions, B only previews plans."""

from fastapi.responses import JSONResponse
from fastapi.exceptions import RequestValidationError

from backend.api.correlation import correlate, validation_issue
from backend.api.adjustment import router as adjustment_router
from backend.a3_api import build_app
from backend.api.health import router as health_router
from backend.agents.a45_api import router as narrative_router
from backend.agents.t1 import router as t1_router
from backend.api.plan import invalid_request, router as plan_router
from backend.api.replan import router as replan_router

app = build_app(joint=True)
app.middleware("http")(correlate)
app.include_router(t1_router)
app.include_router(adjustment_router)
app.include_router(narrative_router)
app.title = "Everlogue A3 + T1"
app.include_router(health_router)
app.include_router(plan_router)
app.include_router(replan_router)
_a3_invalid = app.exception_handlers[RequestValidationError]


@app.exception_handler(RequestValidationError)
async def invalid(request, exc):
    request.state.issue = validation_issue(exc)
    if request.url.path.startswith("/a4/"):
        return JSONResponse({"code": "INVALID_REFERENCE", "detail": "请检查地点、时间和输入格式。"},
                            status_code=422)
    if request.url.path in ("/plan", "/replan"):
        return await invalid_request(request, exc)
    return await _a3_invalid(request, exc)

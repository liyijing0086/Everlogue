"""Loopback integration entry point. A3 owns sessions, B only previews plans."""

from fastapi.responses import JSONResponse
from fastapi.exceptions import RequestValidationError

from backend.api.correlation import correlate, validation_issue
from backend.api.team_access import team_gate
from backend.api.adjustment import router as adjustment_router
from backend.agents.bag import router as bag_router
from backend.a3_api import build_app
from backend.api.health import router as health_router
from backend.agents.a45_api import router as narrative_router
from backend.agents.t1 import router as t1_router
from backend.api.plan import invalid_request, router as plan_router
from backend.api.replan import router as replan_router

app = build_app(joint=True)
app.middleware("http")(correlate)
app.middleware("http")(team_gate)
app.include_router(bag_router)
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


# Explicit opt-in, fixed synthetic context only. Never override the production plan source.
import os
if os.getenv("EVERLOGUE_A6_DEMO") == "1":
    from pathlib import Path
    from backend.api.adjustment import Adjustment, adjust, intent_parser
    from backend.api.plan import PlanSource
    from backend.api.replan import RepairContext, _demo_context

    @app.post("/a4/a6/adjust")
    def rehearse(body: Adjustment):
        fixtures = Path(__file__).parent / "tests" / "fixtures"
        sample = RepairContext.model_validate_json((fixtures / "a6-state.json").read_bytes())
        token = _demo_context.set(sample)
        try:
            return adjust(body, PlanSource(fixtures / "a6", "fixture_lake"), intent_parser, None)
        finally:
            _demo_context.reset(token)

if os.getenv("EVERLOGUE_A7") == "1":
    from backend.agents.a7 import router as live_router
    app.include_router(live_router)

if os.getenv("EVERLOGUE_A8") == "1":
    from backend.agents.a8 import router as tour_router
    app.include_router(tour_router)

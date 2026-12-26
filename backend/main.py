from fastapi import FastAPI
from fastapi.exceptions import RequestValidationError

from backend.api.health import router as health_router
from backend.api.plan import invalid_request, router as plan_router
from backend.api.replan import router as replan_router

app = FastAPI(title="Everlogue API")
app.include_router(health_router)
app.include_router(plan_router)
app.include_router(replan_router)
app.add_exception_handler(RequestValidationError, invalid_request)

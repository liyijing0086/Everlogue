"""Correlate loopback requests without logging payloads, tokens, or client addresses."""
import logging
import re
from time import monotonic
from uuid import uuid4

from fastapi import Request
from fastapi.routing import APIRoute

log = logging.getLogger("uvicorn.error.p51")
ID = re.compile(r"[0-9a-f]{32}")


async def correlate(request: Request, call_next):
    supplied = request.headers.getlist("X-Request-ID")
    trace = supplied[0] if len(supplied) == 1 and ID.fullmatch(supplied[0]) else uuid4().hex
    started = monotonic()
    status = 500
    request.state.issue = "-"
    try:
        response = await call_next(request)
        status = response.status_code
        response.headers["X-Request-ID"] = trace
        return response
    finally:
        route = request.scope.get("route")
        path = route.path if isinstance(route, APIRoute) else "unknown"
        log.info("p51 request=%s route=%s status=%d elapsedMs=%d issue=%s",
                 trace, path, status, (monotonic() - started) * 1000, request.state.issue)


def validation_issue(exc):
    issue = exc.errors()[0]
    location = issue["loc"][:-1] if issue["type"] == "extra_forbidden" else issue["loc"]
    keys = [str(key) for key in location
            if isinstance(key, int) or re.fullmatch(r"[A-Za-z][a-zA-Z0-9_]{0,48}", str(key))]
    return ".".join(keys) + "/" + issue["type"]

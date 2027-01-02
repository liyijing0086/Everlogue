"""Optional team-access gate for the shared A8 tour server.

Local development keeps the existing loopback behavior when
EVERLOGUE_TEAM_CODE is unset. A publicly exposed team deployment must set a
long random code; the Android cloud client already sends it as a bearer token.
"""
import os
import secrets
from pathlib import Path

from dotenv import load_dotenv
from fastapi.responses import JSONResponse

load_dotenv(Path(__file__).resolve().parents[1] / ".env")


async def team_gate(request, call_next):
    code = os.getenv("EVERLOGUE_TEAM_CODE", "")
    public = request.url.path in ("/health", "/openapi.json", "/docs", "/redoc")
    if code and not public:
        header = request.headers.get("authorization", "")
        supplied = header[7:] if header[:7].lower() == "bearer " else ""
        if not supplied or not secrets.compare_digest(supplied, code):
            return JSONResponse({"detail": "需要团队访问码"}, status_code=401)
    return await call_next(request)

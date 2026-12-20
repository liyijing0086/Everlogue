from fastapi import FastAPI

from backend.api.health import router as health_router

app = FastAPI(title="Everlogue API")
app.include_router(health_router)

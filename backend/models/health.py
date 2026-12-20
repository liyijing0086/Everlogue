from typing import Literal

from pydantic import BaseModel, Field


class HealthResponse(BaseModel):
    status: Literal["ok"]
    model_available: bool = Field(description="Whether the backend can serve model requests.")

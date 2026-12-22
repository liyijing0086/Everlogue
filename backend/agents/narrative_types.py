"""Shared request and story premise types."""
from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field, StringConstraints

Short = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=240)]
Line = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=1200)]
Mode = Literal["DIALOGUE", "MEDIATED", "SELF_MEMORY", "PAUSED"]
TaskStatus = Literal["ACCEPTED", "REFUSED", "SIMULATED_DONE", "TEXT_DONE", "MEDIA_REVIEWED"]


class Shape(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)


class Setup(Shape):
    theme: Short
    role: Short
    nick: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=32)]
    start: Short
    minutes: int = Field(ge=1, le=1440)
    preference: Annotated[str, StringConstraints(max_length=240)] = ""
    end: Short | None = None
    interaction: Literal["均衡", "对话", "创作", "拍照", "方言", "纯文字"] = "均衡"


class Premise(Shape):
    title: Short
    background: Short
    reason: Short
    goal: Short
    hook: Short
    emotion: Short
    directions: list[Short] = Field(min_length=1, max_length=3)
    eventId: Short
    storyId: Short

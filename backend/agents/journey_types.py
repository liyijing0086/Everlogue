"""A2 local itinerary, task input and story card structures."""
from typing import Annotated, Literal

from pydantic import Field, StringConstraints

from backend.agents.narrative_types import Line, Premise, Shape, Short

Preference = Literal["均衡", "对话", "创作", "拍照", "方言", "纯文字"]


class StopPlan(Shape):
    place: Short
    event: Short
    story: Short
    npc: Short | None
    mode: Short
    goal: Short
    task: Short
    alternate: Short | None = None
    minutes: int = Field(ge=6, le=30)


class OutlineCopy(Shape):
    premise: Premise
    turns: list[Short] = Field(min_length=1, max_length=3)
    foreshadow: list[Short] = Field(min_length=1, max_length=3)
    endingDirection: Short


class Outline(OutlineCopy):
    stops: list[StopPlan] = Field(min_length=1, max_length=3)
    budget: int = Field(ge=1, le=1440)
    source: Literal["DEMO"] = "DEMO"


class Replan(Shape):
    reason: Short
    baseRevision: int
    visited: list[Short]
    activeTasks: dict[str, str]
    remainingBudget: int = Field(ge=0, le=1440)
    remaining: list[StopPlan]
    textOnly: bool = False


class TaskInput(Shape):
    channel: Literal["text", "photo", "audio"] = "text"
    content: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=1200)]


class Assessment(Shape):
    achieved: bool
    evidence: Short | None
    feedback: Line
    nextBeat: Short


class RecapCopy(Shape):
    story: Annotated[str, StringConstraints(strip_whitespace=True, min_length=100, max_length=2400)]
    cardTitle: Short
    cardText: Short


class Recap(RecapCopy):
    kind: Literal["COMPLETE_DEMO_RECAP", "EARLY_RECAP"]
    visited: list[Short]
    completedTaskIds: list[Short]
    record: list[Line] = Field(default_factory=list)
    formalEndingId: None = None

"""Daily opening windows for one visit. All values are local, whole minutes."""

from dataclasses import dataclass
import re
from typing import Self

from pydantic import Field, model_validator

from backend.models.planning import Contract, Place

CLOCK = r"(?:[01][0-9]|2[0-3]):[0-5][0-9]"


def minute_of_day(clock: str) -> int:
    hours, minutes = map(int, clock.split(":"))
    return hours * 60 + minutes


class OpeningWindow(Contract):
    opensAt: str = Field(pattern=f"^{CLOCK}$")
    closesAt: str = Field(pattern=f"^(?:{CLOCK}|24:00)$")

    @model_validator(mode="after")
    def check_order(self) -> Self:
        if self.opensAt >= self.closesAt:
            raise ValueError("opening must precede closing on the same day")
        return self


@dataclass(frozen=True)
class VisitSlot:
    start_minute: int
    end_minute: int
    wait_minutes: int


class GeographicPlace(Place):
    openingWindows: list[OpeningWindow] = Field(default_factory=list)

    def _simple_hours(self) -> list[OpeningWindow]:
        if self.openingHours == "全天":
            return [OpeningWindow(opensAt="00:00", closesAt="24:00")]
        if self.openingHours and re.fullmatch(r"[0-9]{2}:[0-9]{2}-[0-9]{2}:[0-9]{2}", self.openingHours):
            start, end = self.openingHours.split("-")
            return [OpeningWindow(opensAt=start, closesAt=end)]
        # A textual description alone need not specify an executable timetable.
        return []

    def windows(self) -> list[OpeningWindow]:
        return self.openingWindows or self._simple_hours()

    @model_validator(mode="after")
    def validate_windows(self) -> Self:
        if self.openingWindows and not self.openingHours:
            raise ValueError("openingWindows require a verified openingHours description")
        simple = self._simple_hours()
        if simple and self.openingWindows and simple != self.openingWindows:
            raise ValueError("openingHours and openingWindows disagree")
        windows = self.openingWindows or simple
        for previous, current in zip(windows, windows[1:]):
            if previous.closesAt > current.opensAt:
                raise ValueError("openingWindows must be ordered and non-overlapping")
        return self

    def earliest_visit(self, arrival_minute: int, task_minutes: int = 0) -> VisitSlot | None:
        """Fit the full dwell and task duration in one window, allowing a wait."""
        if type(arrival_minute) is not int or not 0 <= arrival_minute < 1440:
            raise ValueError("arrival_minute must be an integer from 0 to 1439")
        if type(task_minutes) is not int or task_minutes < 0:
            raise ValueError("task_minutes must be a non-negative integer")
        if self.coordinateStatus != "VERIFIED" or not self.entrance:
            return None
        for window in self.windows():
            start = max(arrival_minute, minute_of_day(window.opensAt))
            end = start + self.visitMinutes + task_minutes
            if end <= minute_of_day(window.closesAt):
                return VisitSlot(start, end, start - arrival_minute)
        return None

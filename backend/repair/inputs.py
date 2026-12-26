"""Read-only boundary between committed progress and future repair decisions."""

from dataclasses import dataclass
from typing import Self

from pydantic import AwareDatetime, NonNegativeInt, PositiveInt, model_validator

from backend.content.task_rules import Submission
from backend.models.planning import Contract, Id, Ids, PlanRequest, ReplanRequest, Snapshot, Stop


class CommittedState(Contract):
    """One trusted read. Only already accepted results belong here."""

    snapshot: Snapshot
    results: list[Submission]
    consequencesByChoice: dict[Id, Ids]
    currentPlaceId: Id
    currentTime: AwareDatetime
    remainingMinutes: PositiveInt

    @model_validator(mode="after")
    def check_records(self) -> Self:
        snap = self.snapshot
        if self.currentTime < snap.request.startTime:
            raise ValueError("current time precedes trip")
        if set(self.consequencesByChoice) != set(snap.selectedChoiceIds):
            raise ValueError("expected consequences for each committed choice")
        owners = {t.taskInstanceId: (s.stopId, t.taskId)
                  for s in snap.route.stops for t in s.tasks}
        pending = set(snap.completedTaskInstanceIds)
        for result in self.results:
            key = result.taskInstanceId
            if (result.tripId != snap.request.base.tripId or key not in pending
                    or owners[key] != (result.stopId, result.taskId)):
                raise ValueError("wrong or duplicate committed result")
            pending.remove(key)
        if pending:
            raise ValueError("missing committed result")
        return self


@dataclass(frozen=True)
class FrozenHistory:
    # Store validated bytes, not references to mutable nested lists or results.
    _record: bytes

    def read(self) -> CommittedState:
        return CommittedState.model_validate_json(self._record)

    def matches(self, state: CommittedState) -> bool:
        return self.read() == state


class RemainingInput(Contract):
    request: PlanRequest
    acquiredFactIds: Ids
    selectedChoiceIds: Ids
    consequencesByChoice: dict[Id, Ids]
    pendingAtVisited: list[Stop]
    futureStops: list[Stop]
    skipStopIds: Ids
    refusedTaskInstanceIds: Ids
    shortenedByMinutes: NonNegativeInt


@dataclass(frozen=True)
class RepairInput:
    history: FrozenHistory
    remaining: RemainingInput


def normalize(state: CommittedState, change: ReplanRequest) -> RepairInput:
    """Derive a working copy, retaining the immutable pre-change record."""
    history = FrozenHistory(state.model_dump_json().encode("utf8"))
    current = history.read()
    # Revalidate even when a caller used model_copy or mutated a nested list.
    change = ReplanRequest.model_validate_json(change.model_dump_json())
    snap = current.snapshot
    if snap.request.base != change.snapshot.request.base:
        raise ValueError("STALE_VERSION")
    if snap != change.snapshot:
        raise ValueError("snapshot differs from committed state")
    if current.currentPlaceId != change.currentPlaceId or current.currentTime != change.currentTime:
        raise ValueError("position or time differs from current observation")
    reduction = current.remainingMinutes - change.remainingMinutes
    if reduction < 0:
        raise ValueError("cannot extend remaining budget")

    visited = set(snap.visitedStopIds)
    skipped = set(change.skipStopIds)
    blocked = set(snap.completedTaskInstanceIds) | set(change.refusedTaskInstanceIds)
    pending, future = [], []
    for stop in snap.route.stops:
        if stop.stopId in skipped:
            continue
        tasks = [task for task in stop.tasks if task.taskInstanceId not in blocked]
        if not tasks and (stop.tasks or stop.stopId in visited):
            continue
        target = pending if stop.stopId in visited else future
        target.append(stop.model_copy(update={"tasks": tasks}))

    request = snap.request.model_copy(update=dict(
        startPlaceId=current.currentPlaceId, startTime=current.currentTime,
        budgetMinutes=change.remainingMinutes))
    remaining = RemainingInput(
        request=request, acquiredFactIds=snap.acquiredFactIds,
        selectedChoiceIds=snap.selectedChoiceIds, consequencesByChoice=current.consequencesByChoice,
        pendingAtVisited=pending, futureStops=future, skipStopIds=change.skipStopIds,
        refusedTaskInstanceIds=change.refusedTaskInstanceIds, shortenedByMinutes=reduction)
    return RepairInput(history, remaining)

"""P0.4 draft. Planning projections, not replacements for the content files."""

from typing import Annotated, Literal, Self

from pydantic import (
    AfterValidator, AwareDatetime, BaseModel, ConfigDict, Field, NonNegativeInt, PositiveInt,
    StringConstraints, model_validator,
)


class Contract(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True, str_strip_whitespace=True)


Id = Annotated[str, StringConstraints(pattern=r"^[a-z][a-z0-9_]*$")]
Text = Annotated[str, StringConstraints(min_length=1)]


def unique(values: list[str]) -> list[str]:
    if len(set(values)) != len(values):
        raise ValueError("duplicate ID")
    return values


Ids = Annotated[list[Id], AfterValidator(unique)]
RequiredIds = Annotated[Ids, Field(min_length=1)]


class Place(Contract):
    placeId: Id
    displayName: Text
    entrance: Text | None
    coordinateStatus: Literal["PENDING", "VERIFIED"]
    latitude: Annotated[float, Field(ge=-90, le=90)] | None
    longitude: Annotated[float, Field(ge=-180, le=180)] | None
    coordinateSystem: Literal["GCJ02", "WGS84"] | None
    triggerRadiusMeters: PositiveInt | None
    openingHours: Text | None
    visitMinutes: PositiveInt | None
    sourceUrls: list[Text]

    @model_validator(mode="after")
    def check_coordinates(self) -> Self:
        fields = self.latitude, self.longitude, self.coordinateSystem, self.triggerRadiusMeters
        if self.coordinateStatus == "PENDING":
            if any(value is not None for value in fields):
                raise ValueError("pending coordinates must be null")
        elif self.visitMinutes is None or None in fields or not self.entrance or not self.sourceUrls:
            raise ValueError("verified coordinates require entrance, values and sources")
        return self


class WalkEdge(Contract):
    fromPlaceId: Id
    toPlaceId: Id
    minutes: PositiveInt | None
    source: Literal["MEASURED", "APPROVED", "ESTIMATED", "PENDING", "UNREACHABLE"]
    evidence: Text | None

    @model_validator(mode="after")
    def check_edge(self) -> Self:
        if self.fromPlaceId == self.toPlaceId:
            raise ValueError("expected two different places")
        if self.source in ("PENDING", "UNREACHABLE"):
            if self.minutes is not None:
                raise ValueError("pending or unreachable edge has no travel time")
            if self.source == "UNREACHABLE" and self.evidence is None:
                raise ValueError("unreachable edge requires evidence")
        elif self.minutes is None or self.evidence is None:
            raise ValueError("time and evidence required")
        return self

    @property
    def verified_minutes(self) -> int | None:
        return self.minutes if self.source in ("MEASURED", "APPROVED") else None


class Character(Contract):
    characterId: Id
    displayName: Text
    characterType: Literal["ORIGINAL", "HISTORICAL", "FOLKLORE", "LITERARY"]
    isPlayable: bool
    canBeNpc: bool
    verificationStatus: Literal["PENDING", "VERIFIED"] | None
    sourceUrls: list[Text]

    @model_validator(mode="after")
    def check_role(self) -> Self:
        if not (self.isPlayable or self.canBeNpc):
            raise ValueError("character has no role")
        if self.characterType != "ORIGINAL" and self.verificationStatus is None:
            raise ValueError("verification status missing")
        if self.verificationStatus == "VERIFIED" and not self.sourceUrls:
            raise ValueError("sources missing")
        return self


class Fact(Contract):
    factId: Id
    acquisition: Literal["WITNESSED", "HEARD", "CHOICE"]
    description: Text


class EventChoice(Contract):
    """One player-selectable branch of an event; all choices are exclusive."""
    choiceId: Id
    label: Text
    producesFactIds: Ids


class Event(Contract):
    eventId: Id
    placeIds: RequiredIds
    taskIds: RequiredIds
    roleIds: Ids
    requiresAny: list[RequiredIds]
    producesFactIds: Ids
    excludesEventIds: Ids
    # Empty means the legacy deterministic event. When present, exactly one
    # branch may be selected; T1/T2 branch-aware planning must respect that.
    choices: list[EventChoice] = Field(default_factory=list, exclude_if=lambda v: not v)


class Ending(Contract):
    endingId: Id
    storyId: Id
    requiresAny: list[RequiredIds]
    # AND-requirements used by the story graph; legacy endings leave it empty.
    requiredFactIds: Ids = Field(default_factory=list, exclude_if=lambda v: not v)


class TaskTemplate(Contract):
    taskId: Id
    placeIds: RequiredIds
    taskType: Literal["PHOTO", "DIALECT", "OBSERVE", "CHOICE", "CLUE", "DIALOGUE",
                      "DIALECT_TEXT", "WRITE", "READ", "LISTEN"]
    completion: Text
    resultType: str
    estimatedMinutes: PositiveInt
    allowedTagIds: Ids
    allowedPhraseIds: Ids
    tagLabels: dict[Id, Text] = Field(default_factory=dict)

    @model_validator(mode="after")
    def check_result(self) -> Self:
        photo = self.taskType == "PHOTO"
        dialect = self.taskType == "DIALECT"
        if photo:
            if self.resultType != "PhotoResult":
                raise ValueError("result type mismatch")
        elif dialect:
            if self.resultType != "DialectResult":
                raise ValueError("result type mismatch")
        elif self.resultType != self.taskType + "_EVIDENCE":
            raise ValueError("result type mismatch")
        if photo != bool(self.allowedTagIds) or dialect != bool(self.allowedPhraseIds):
            raise ValueError("invalid task options")
        if not (photo or dialect) and (self.allowedTagIds or self.allowedPhraseIds):
            raise ValueError("story task type cannot have photo/dialect options")
        if set(self.tagLabels) != set(self.allowedTagIds):
            raise ValueError("label keys must match allowed tags")
        return self


class TaskInstance(Contract):
    taskInstanceId: Id
    taskId: Id
    eventId: Id


class Stop(Contract):
    stopId: Id
    placeId: Id
    tasks: list[TaskInstance]


class Route(Contract):
    stops: list[Stop] = Field(min_length=1)

    @model_validator(mode="after")
    def check_instances(self) -> Self:
        unique([s.stopId for s in self.stops])
        unique([t.taskInstanceId for s in self.stops for t in s.tasks])
        return self


class Versions(Contract):
    schemaVersion: Literal["p0.4-draft"]
    scenePackId: Id
    scenePackVersion: PositiveInt
    tripId: Text
    planVersion: NonNegativeInt
    stateVersion: NonNegativeInt


class PlanRequest(Contract):
    base: Versions
    roleId: Id
    themeId: Id
    startPlaceId: Id
    endPlaceId: Id
    # Per-journey AI story graph (options -> facts -> ending). Optional for
    # legacy/file-based plans; T1/T2 validate its ending reachability.
    storyCatalog: dict | None = Field(default=None, exclude_if=lambda v: v is None)
    startTime: AwareDatetime
    budgetMinutes: PositiveInt
    preferences: list[Text]


class Snapshot(Contract):
    request: PlanRequest
    route: Route
    currentStopId: Id
    acquiredFactIds: Ids
    selectedChoiceIds: Ids
    completedTaskInstanceIds: Ids
    visitedStopIds: Ids

    @model_validator(mode="after")
    def check_progress(self) -> Self:
        stops = {s.stopId for s in self.route.stops}
        if not {self.currentStopId, *self.visitedStopIds} <= stops:
            raise ValueError("unknown stop")
        done = {t.taskInstanceId for s in self.route.stops
                if s.stopId in self.visitedStopIds for t in s.tasks}
        if not set(self.completedTaskInstanceIds) <= done:
            raise ValueError("unknown or unvisited task instance")
        return self


class ReplanRequest(Contract):
    snapshot: Snapshot
    currentPlaceId: Id
    currentTime: AwareDatetime
    remainingMinutes: PositiveInt
    skipStopIds: Ids
    refusedTaskInstanceIds: Ids

    @model_validator(mode="after")
    def check_targets(self) -> Self:
        snap = self.snapshot
        stops = {s.stopId for s in snap.route.stops}
        tasks = {t.taskInstanceId for s in snap.route.stops for t in s.tasks}
        if not set(self.skipStopIds) <= stops - set(snap.visitedStopIds):
            raise ValueError("unknown or visited stop")
        if not set(self.refusedTaskInstanceIds) <= tasks - set(snap.completedTaskInstanceIds):
            raise ValueError("unknown or completed task")
        return self


class Preview(Contract):
    summary: Text
    totalMinutes: NonNegativeInt
    placeIdsInOrder: list[Id] = Field(min_length=1)


class StopTiming(Contract):
    stopId: Id
    placeId: Id
    walkMinutes: NonNegativeInt
    waitMinutes: NonNegativeInt
    visitMinutes: PositiveInt
    taskMinutes: NonNegativeInt
    overlapMinutes: NonNegativeInt
    elapsedMinutes: PositiveInt


class EventEvidence(Contract):
    eventId: Id
    requires: Ids
    produces: Ids


class PlanDetails(Contract):
    """Internal explanation, never part of the visitor preview."""
    status: Literal["OPTIMAL", "FEASIBLE"]
    storyId: Id
    stops: list[StopTiming]
    endPlaceId: Id
    endWalkMinutes: NonNegativeInt
    evidence: list[EventEvidence]
    endingRequires: Ids
    score: int
    points: dict[Id, int]


class Binding(TaskInstance):
    stopId: Id
    placeId: Id


class Compensation(Contract):
    substituteTaskId: Id
    factIds: RequiredIds
    condition: Text
    requiresAny: list[RequiredIds]
    extraMinutes: NonNegativeInt


class RepairChange(Contract):
    kind: Literal["REBIND", "RELOCATE", "SUBSTITUTE"]
    source: Binding
    target: Binding
    basis: Compensation | Text


class RepairDetails(Contract):
    status: Literal["OPTIMAL", "FEASIBLE"]
    before: list[Stop]
    originalMinutes: NonNegativeInt | None
    deltaMinutes: int | None
    changes: list[RepairChange]
    droppedTaskInstanceIds: Ids
    preservedConsequences: dict[str, Ids]
    costs: dict[Id | Text, NonNegativeInt]
    stops: list[StopTiming]
    endPlaceId: Id
    endWalkMinutes: NonNegativeInt
    terminalOnly: bool


class Proposal(Contract):
    proposalId: Id
    base: Versions
    operation: Literal["PLAN", "REPLAN"]
    preview: Preview
    remainingRoute: Route
    reason: Text
    projectedFactIds: Ids
    endingId: Id
    details: PlanDetails | None = Field(default=None, exclude_if=lambda value: value is None)
    repair: RepairDetails | None = Field(default=None, exclude_if=lambda value: value is None)

    @model_validator(mode="after")
    def check_preview(self) -> Self:
        if not self.preview.totalMinutes and not (self.repair and self.repair.terminalOnly):
            raise ValueError("zero minutes only for completed travel")
        if self.repair:
            r = self.repair
            if self.operation != "REPLAN" or self.details:
                raise ValueError("invalid repair operation")
            if r.terminalOnly:
                if (len(self.remainingRoute.stops) != 1 or self.remainingRoute.stops[0].tasks
                        or self.remainingRoute.stops[0].placeId != r.endPlaceId or r.stops):
                    raise ValueError("invalid terminal connection")
            elif [s.stopId for s in r.stops] != [s.stopId for s in self.remainingRoute.stops]:
                raise ValueError("invalid repair stop timing")
            elapsed = r.stops[-1].elapsedMinutes if r.stops else 0
            delta = None if r.originalMinutes is None else self.preview.totalMinutes - r.originalMinutes
            if (elapsed + r.endWalkMinutes != self.preview.totalMinutes or r.deltaMinutes != delta
                    or r.costs.get("totalMinutes") != self.preview.totalMinutes):
                raise ValueError("invalid repair time")
        if self.preview.placeIdsInOrder != [s.placeId for s in self.remainingRoute.stops]:
            raise ValueError("preview does not match route")
        if self.details:
            d = self.details
            elapsed = 0
            for stop, timing in zip(self.remainingRoute.stops, d.stops, strict=True):
                if (stop.stopId, stop.placeId) != (timing.stopId, timing.placeId):
                    raise ValueError("timing does not match stop")
                if timing.overlapMinutes > min(timing.taskMinutes, timing.visitMinutes):
                    raise ValueError("invalid overlap")
                elapsed += (timing.walkMinutes + timing.waitMinutes + timing.visitMinutes
                            + timing.taskMinutes - timing.overlapMinutes)
                if timing.elapsedMinutes != elapsed:
                    raise ValueError("inconsistent stop time")
            if elapsed + d.endWalkMinutes != self.preview.totalMinutes:
                raise ValueError("inconsistent trip time")
            events = [t.eventId for s in self.remainingRoute.stops for t in s.tasks]
            if events != [e.eventId for e in d.evidence] or sum(d.points.values()) != d.score:
                raise ValueError("inconsistent plan details")
        return self


class Conflict(Contract):
    """Deterministic no-solution (BUDGET_EXCEEDED, CAUSAL_GAP) must not be
    confused with TIMEOUT, which allows a bounded retry."""
    code: Literal["INVALID_REFERENCE", "BUDGET_EXCEEDED", "CAUSAL_GAP", "TIMEOUT", "STALE_VERSION"]
    field: Text
    message: Text
    retryable: bool


class ToolRequest(Contract):
    tool: Literal["plan", "replan"]
    arguments: PlanRequest | ReplanRequest

    @model_validator(mode="after")
    def check_tool(self) -> Self:
        if (self.tool == "plan") != isinstance(self.arguments, PlanRequest):
            raise ValueError("tool and arguments disagree")
        return self


class ConfirmCommand(Contract):
    commandId: Text
    proposal: Proposal

    def matches_base(self, local: Versions) -> bool:
        """Compare the full proposal context without applying a command."""
        return self.proposal.base == local


class Confirmed(Contract):
    commandId: Text
    committed: Versions


class CandidateResult(Contract):
    candidate: Proposal


class Failure(Contract):
    error: Conflict


class Catalog(Contract):
    places: list[Place]
    edges: list[WalkEdge]
    characters: list[Character]
    facts: list[Fact]
    events: list[Event]
    tasks: list[TaskTemplate]
    endings: list[Ending]
    themeIds: Ids
    storyIds: Ids
    phraseIds: Ids

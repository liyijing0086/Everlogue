"""Static task bindings and read-only checks. Only TripService commits progress."""

from dataclasses import dataclass
from typing import Literal

from backend.models.planning import Contract, Event, Id, Route, Text

from .causality import satisfied_group
from .schema import StoryDraft, Substitution, Task


COMPONENTS = {"PHOTO": "PhotoResult", "DIALECT": "DialectResult"}


def common_roles(*rules):
    restrictions = [set(r.roleIds) for r in rules if r.roleIds]
    return set.intersection(*restrictions) if restrictions else None


def bindings(task: Task, event: Event):
    if task.taskId not in event.taskIds or common_roles(task, event) == set():
        return set()
    return set(task.placeIds).intersection(event.placeIds)


def eligible(task: Task, event: Event, place_id: str, role_id: str, known: set[str]) -> bool:
    roles = common_roles(task, event)
    return (place_id in bindings(task, event)
            and (roles is None or role_id in roles)
            and satisfied_group(event.requiresAny, known) is not None)


class PhotoResult(Contract):
    assetId: Text
    sceneryTagId: Id


class DialectResult(Contract):
    phraseId: Id
    samplePlayed: bool
    recordingAssetId: Text | None = None


class Submission(Contract):
    tripId: Text
    stopId: Id
    taskInstanceId: Id
    taskId: Id
    result: PhotoResult | DialectResult


@dataclass(frozen=True)
class ReadableAsset:
    trip_id: str
    kind: Literal["PHOTO", "RECORDING"]


def check_result(command: Submission, *, trip_id: str, current_stop_id: str, route: Route,
                 task: Task, event: Event, role_id: str, known: set[str],
                 readable: dict[str, ReadableAsset], played_phrase: str | None = None) -> str:
    """Check one submission against trusted current context, not client-provided media flags."""
    if command.tripId != trip_id or command.stopId != current_stop_id:
        return "WRONG_CONTEXT"
    stop = next((s for s in route.stops if s.stopId == current_stop_id), None)
    if stop is None or not any(
        item.taskInstanceId == command.taskInstanceId and item.taskId == command.taskId == task.taskId
        and item.eventId == event.eventId for item in stop.tasks
    ):
        return "WRONG_INSTANCE"
    if not eligible(task, event, stop.placeId, role_id, known):
        return "INELIGIBLE"
    result = command.result
    if isinstance(result, PhotoResult):
        if task.taskType != "PHOTO" or result.sceneryTagId not in task.allowedTagIds:
            return "INVALID_RESULT"
        if readable.get(result.assetId) != ReadableAsset(trip_id, "PHOTO"):
            return "ASSET_UNAVAILABLE"
    else:
        if task.taskType != "DIALECT" or result.phraseId not in task.allowedPhraseIds:
            return "INVALID_RESULT"
        if not result.samplePlayed or played_phrase != result.phraseId:
            return "PLAYBACK_INCOMPLETE"
        if result.recordingAssetId is not None and (
            readable.get(result.recordingAssetId) != ReadableAsset(trip_id, "RECORDING")
        ):
            return "ASSET_UNAVAILABLE"
    return "OK"


def replacement_pairs(story: StoryDraft, original: Task, target: Task, rule: Substitution):
    """Yield event pairs that could produce the promised facts within one story."""
    if (rule not in original.substitutions or rule.substituteTaskId != target.taskId
            or original.taskId == target.taskId):
        return
    local = {fact.factId for fact in story.facts}
    evidence = {fact.factId for fact in story.facts if fact.acquisition != "CHOICE"}
    if not evidence.issuperset(rule.factIds) or any(not local.issuperset(g) for g in rule.requiresAny):
        return
    for before in story.events:
        if not bindings(original, before):
            continue
        for after in story.events:
            if not bindings(target, after) or common_roles(original, before, target, after) == set():
                continue
            if set(rule.factIds).issubset(after.producesFactIds):
                yield before, after


def preview_replacement(story: StoryDraft, original: Task, target: Task, *,
                        original_event_id: str, target_event_id: str, role_id: str, place_id: str,
                        known: set[str], required: list[list[str]], completed_events: set[str],
                        budget_minutes: int) -> dict | None:
    """Local task cost and one downstream condition. No route search or state changes."""
    if satisfied_group(required, known) is not None:
        return None
    for rule in original.substitutions:
        if rule.substituteTaskId != target.taskId:
            continue
        if target.estimatedMinutes is None or target.taskType not in COMPONENTS:
            continue
        cost = target.estimatedMinutes + rule.extraMinutes
        if cost > budget_minutes or satisfied_group(rule.requiresAny, known) is None:
            continue
        for before, after in replacement_pairs(story, original, target, rule):
            if (before.eventId, after.eventId) != (original_event_id, target_event_id):
                continue
            if {before.eventId, after.eventId} & completed_events:
                continue
            if not completed_events.isdisjoint(after.excludesEventIds):
                continue
            if any(e.eventId in completed_events and after.eventId in e.excludesEventIds
                   for e in story.events):
                continue
            roles = common_roles(original, before)
            if roles is not None and role_id not in roles:
                continue
            if not eligible(target, after, place_id, role_id, known):
                continue
            # Only explicitly declared evidence may repair this gap. No relabelling.
            if satisfied_group(required, known | set(rule.factIds)) is not None:
                return dict(taskId=target.taskId, eventId=after.eventId, taskMinutes=cost,
                            projectedFactIds=list(rule.factIds), condition=rule.condition)
    return None

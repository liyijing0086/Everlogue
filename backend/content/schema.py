"""Authoring rows for the seven source files. No runtime trip data."""

from typing import Annotated, Literal

from pydantic import Field, HttpUrl, NonNegativeInt

from backend.models.planning import (
    Character, Contract, Ending, Event, Fact, Id, Ids, TaskTemplate,
    Text, WalkEdge,
)
from .geography import GeographicPlace

Status = Literal["PENDING", "VERIFIED"]


class SourceRow(Contract):
    # Unversioned arrays predate the optional source schema marker.
    schemaVersion: Annotated[int, Field(ge=1, le=1)] = 1


class CandidatePlace(SourceRow):
    """Optional research projection. No formal place, character or task IDs."""

    candidatePlaceId: Id
    displayName: Text
    cultureNotes: list["CultureNote"] = Field(default_factory=list)
    observables: list[Text] = Field(default_factory=list)
    relatedCandidateIds: Ids = Field(default_factory=list)


class Theme(SourceRow):
    themeId: Id
    displayName: Text
    intro: Text
    experience: Text
    emotion: Text
    styles: list[Text] = Field(min_length=1)
    playableCharacterIds: Ids
    culture: Text
    directions: list[Text]
    limits: list[Text]
    tags: list[Text]
    assetIds: Ids = Field(default_factory=list)


class Relationship(Contract):
    characterId: Id
    relation: Text


class Person(Character, SourceRow):
    era: Text
    background: Text
    personality: Text
    abilities: list[Text]
    behavior: Text
    speechStyle: Text
    visual: Text
    tags: list[Text]
    relationships: list[Relationship] = Field(default_factory=list)
    placeIds: Ids = Field(default_factory=list)
    culture: Text | None = None
    assetIds: Ids = Field(default_factory=list)
    verificationStatus: Status | None = None
    sourceUrls: list[HttpUrl] = Field(default_factory=list)
    sourceGap: Text | None = None


class CultureNote(Contract):
    kind: Literal["HISTORY", "LEGEND", "POETRY", "LOCAL"]
    text: Text
    verificationStatus: Status
    sourceUrls: list[HttpUrl]
    sourceGap: Text | None = None


class SurveyLocation(GeographicPlace, SourceRow):
    """The standalone geography check also accepts incomplete editorial fields."""

    area: Text | None = None
    intro: Text | None = None
    observables: list[Text] = Field(default_factory=list)
    cultureNotes: list[CultureNote] = Field(default_factory=list)
    meaning: Text | None = None
    restrictions: list[Text]
    tags: list[Text] = Field(default_factory=list)
    sourceUrls: list[HttpUrl]
    sourceGap: Text | None = None
    assetIds: Ids = Field(default_factory=list)
    walkEdges: list[WalkEdge] = Field(default_factory=list)


class Location(SurveyLocation):
    area: Text
    intro: Text
    observables: list[Text]
    cultureNotes: list[CultureNote]
    meaning: Text
    tags: list[Text]


class Substitution(Contract):
    substituteTaskId: Id
    factIds: Ids = Field(min_length=1)
    condition: Text
    requiresAny: list[Annotated[Ids, Field(min_length=1)]] = Field(default_factory=list)
    extraMinutes: NonNegativeInt = 0


class Task(TaskTemplate, SourceRow):
    roleIds: Ids = Field(default_factory=list)
    displayName: Text
    action: Text
    observe: list[Text]
    cultureLink: Text
    meaning: Text
    plotUses: list[Text]
    tags: list[Text]
    restrictions: list[Text]
    assetIds: Ids = Field(default_factory=list)
    substitutions: list[Substitution] = Field(default_factory=list)


class Interaction(SourceRow):
    """Authoring contract only. Does not add a runtime submission capability."""
    taskId: Id
    displayName: Text
    taskType: Literal["OBSERVE", "CHOICE", "CLUE", "DIALOGUE", "DIALECT_TEXT", "WRITE", "READ", "LISTEN"]
    placeIds: Ids = Field(min_length=1)
    roleIds: Ids = Field(min_length=1)
    action: Text
    observe: list[Text]
    cultureLink: Text
    meaning: Text
    plotUses: list[Text]
    tags: list[Text]
    restrictions: list[Text]
    phraseIds: Ids = Field(default_factory=list)
    integration: Literal["CONTENT_ONLY"]
    completion: Text
    estimatedMinutes: Annotated[int, Field(gt=0)] | None
    substitutions: list[Substitution] = Field(default_factory=list)

    @property
    def resultType(self):
        return self.taskType + "_EVIDENCE"


class Dialect(SourceRow):
    phraseId: Id
    displayName: Text
    dialectText: Text | None
    mandarinMeaning: Text
    context: Text
    culture: Text
    placeIds: Ids
    audioAssetId: Id | None
    verificationStatus: Status
    sourceUrls: list[HttpUrl]
    sourceGap: Text | None = None


class ContentEnding(Ending):
    requiredConfirmations: Ids = Field(default_factory=list)


class StoryDraft(SourceRow):
    """Local logic checks can precede the editorial content and shared IDs."""

    storyId: Id
    motif: Text | None = None
    conflict: Text | None = None
    emotion: Text | None = None
    goal: Text | None = None
    turns: list[Text] = Field(default_factory=list)
    endings: list[Text] = Field(default_factory=list)
    culture: Text | None = None
    tags: list[Text] = Field(default_factory=list)
    assetIds: Ids = Field(default_factory=list)
    facts: list[Fact] = Field(default_factory=list)
    initialFactIds: Ids = Field(default_factory=list)
    events: list[Event] = Field(default_factory=list)
    endingRules: list[ContentEnding] = Field(default_factory=list)


class Story(StoryDraft):
    motif: Text
    conflict: Text
    emotion: Text
    goal: Text
    turns: list[Text]
    endings: list[Text]
    culture: Text
    tags: list[Text]


class Asset(SourceRow):
    assetId: Id
    type: Literal[
        "BACKGROUND", "UI", "THEME_COVER", "PORTRAIT", "AVATAR", "NAME_ART",
        "NPC_ART", "PLACE_IMAGE", "TASK_IMAGE", "PROP", "CLUE", "MAP_ICON",
        "DIALECT_AUDIO", "SAMPLE_AUDIO", "AMBIENT", "SOUND_EFFECT", "STORY_CARD",
    ]
    scope: Literal["COMMON", "THEME", "CHARACTER", "PLACE", "TASK"]
    path: Text
    purpose: Text
    usage: Literal["LOCAL", "DEBUG_ONLY", "CLEARED"]
    sourceUrls: list[HttpUrl] = Field(default_factory=list)


TABLES = {
    "themes": ("themeId", Theme),
    "characters": ("characterId", Person),
    "places": ("placeId", Location),
    "tasks": ("taskId", Task),
    "dialects": ("phraseId", Dialect),
    "stories": ("storyId", Story),
    "assets": ("assetId", Asset),
}

"""Contract-level checks only; media and played-phrase state are synthetic."""

import pytest
from pydantic import ValidationError

from backend.content.schema import StoryDraft, Task
from backend.content.task_rules import (
    ReadableAsset, Submission, check_result, preview_replacement,
)
from backend.models.planning import Route


def template(key, photo):
    return Task(
        taskId=key, placeIds=["a", "b"], taskType="PHOTO" if photo else "DIALECT",
        roleIds=["player"], displayName="测试", action="操作", observe=[], cultureLink="测试",
        meaning="测试", plotUses=[], tags=[], restrictions=[], completion="确认", estimatedMinutes=3,
        resultType="PhotoResult" if photo else "DialectResult",
        allowedTagIds=["view"] if photo else [], tagLabels={"view": "景观"} if photo else {},
        allowedPhraseIds=[] if photo else ["phrase"],
        substitutions=[dict(substituteTaskId="listen", condition="已选择且允许听闻",
                            requiresAny=[["choice"]], factIds=["heard"], extraMinutes=2)] if photo else [],
    )


@pytest.fixture
def story():
    return StoryDraft(
        storyId="test",
        facts=[dict(factId=k, description="合成证据", acquisition=v)
               for k, v in [("choice", "CHOICE"), ("seen", "WITNESSED"), ("heard", "HEARD")]],
        initialFactIds=["choice"],
        events=[dict(eventId=key, placeIds=["a", "b"], taskIds=[key], roleIds=[],
                     requiresAny=[["choice"]], producesFactIds=[fact], excludesEventIds=[])
                for key, fact in [("look", "seen"), ("listen", "heard")]],
    )


def submit(story, *, photo=True, stop="first", item="one", result=None, **changes):
    route = Route(stops=[
        dict(stopId="first", placeId="a", tasks=[
            dict(taskId="look", eventId="look", taskInstanceId="one"),
            dict(taskId="listen", eventId="listen", taskInstanceId="two")]),
        dict(stopId="next", placeId="b", tasks=[
            dict(taskId="look", eventId="look", taskInstanceId="three")]),
    ])
    key = "look" if photo else "listen"
    command = Submission(tripId="trip", stopId=stop, taskInstanceId=item, taskId=key,
                         result=result or dict(assetId="pic", sceneryTagId="view"))
    context = dict(trip_id="trip", current_stop_id=stop, route=route, task=template(key, photo),
                   event=story.events[0 if photo else 1], role_id="player", known={"choice"},
                   readable={"pic": ReadableAsset("trip", "PHOTO"),
                             "audio": ReadableAsset("trip", "RECORDING")})
    return check_result(command, **(context | changes))


def test_template_reuse_and_stop_binding(story):
    assert submit(story) == "OK"
    assert submit(story, stop="next", item="three") == "OK"
    assert submit(story, stop="next") == "WRONG_INSTANCE"
    assert submit(story, item="two") == "WRONG_INSTANCE"
    assert submit(story, current_stop_id="next") == "WRONG_CONTEXT"


@pytest.mark.parametrize("changes,code", [
    (dict(role_id="other"), "INELIGIBLE"),
    (dict(known=set()), "INELIGIBLE"),
    (dict(result=dict(assetId="pic", sceneryTagId="bad")), "INVALID_RESULT"),
    (dict(result=dict(phraseId="phrase", samplePlayed=True)), "INVALID_RESULT"),
    (dict(readable={"pic": ReadableAsset("another", "PHOTO")}), "ASSET_UNAVAILABLE"),
    (dict(result=dict(assetId="audio", sceneryTagId="view")), "ASSET_UNAVAILABLE"),
])
def test_invalid_submission(story, changes, code):
    assert submit(story, **changes) == code


@pytest.mark.parametrize("played,confirmed,asset,expected", [
    ("phrase", True, None, "OK"), ("phrase", True, "audio", "OK"),
    ("phrase", False, None, "PLAYBACK_INCOMPLETE"),
    ("another", True, None, "PLAYBACK_INCOMPLETE"),
    (None, True, None, "PLAYBACK_INCOMPLETE"),
    ("phrase", True, "pic", "ASSET_UNAVAILABLE"),
])
def test_dialect_requires_matching_playback_but_not_recording(story, played, confirmed, asset, expected):
    result = dict(phraseId="phrase", samplePlayed=confirmed, recordingAssetId=asset)
    assert submit(story, photo=False, item="two", result=result, played_phrase=played) == expected


def replacement(story, **changes):
    args = dict(original=template("look", True), target=template("listen", False),
                original_event_id="look", target_event_id="listen", role_id="player", place_id="b",
                known={"choice"}, required=[["choice", "seen"], ["choice", "heard"]],
                completed_events=set(), budget_minutes=5)
    return preview_replacement(story, **(args | changes))


def test_preview_never_awards_facts(story):
    known = {"choice"}
    proposal = replacement(story, known=known)
    assert proposal["projectedFactIds"] == ["heard"]
    assert proposal["taskMinutes"] == 5
    assert known == {"choice"}
    assert replacement(story, required=[["choice", "seen"]]) is None


@pytest.mark.parametrize("changes", [
    dict(known=set()), dict(budget_minutes=4), dict(role_id="other"), dict(place_id="unknown"),
    dict(completed_events={"look"}), dict(completed_events={"listen"}),
    dict(original=template("listen", False), target=template("look", True),
         original_event_id="listen", target_event_id="look"),
])
def test_ineligible_replacement(story, changes):
    assert replacement(story, **changes) is None


def test_cannot_assert_unproduced_evidence(story):
    task = template("look", True)
    task.substitutions[0].factIds = ["seen"]
    assert replacement(story, original=task, required=[["seen"]]) is None


def test_conflicting_history(story):
    story.events[1].excludesEventIds = ["prior"]
    assert replacement(story, completed_events={"prior"}) is None


def test_no_replacement_for_a_choice_or_already_fulfilled_goal(story):
    assert replacement(story, known={"choice", "heard"}) is None
    story.facts[2].acquisition = "CHOICE"
    assert replacement(story) is None


def test_no_negative_costs():
    obj = template("look", True).model_dump()
    obj["substitutions"][0]["extraMinutes"] = -1
    with pytest.raises(ValidationError):
        Task.model_validate(obj)

"""AB0 crosswalk guard: the A0 mock payload against the AB0 canonical contract.

The tables below are the executable form of decisions D2/D3/D4 in
docs/AB0-decision.md. They pin today's A0 payload: any key that A adds to
docs/phase-0/interfaces.json must be given a decision here, otherwise this
suite fails instead of letting the two sides drift silently.

Nothing here validates or replaces A's Android code, and no planning request
is executed. It only proves that the agreed field mapping, ID rules, version
mechanism and conflict codes stay consistent with B's public models.
"""

import json
from pathlib import Path
from typing import get_args

from pydantic import TypeAdapter

from backend.models.planning import Conflict, Id, Versions

INTERFACES = Path(__file__).parents[2] / "docs" / "phase-0" / "interfaces.json"

# Envelope keys only exist in A's sample file, never on the wire.
ENVELOPE = {
    "agentTool", "initial", "repair", "request", "success", "failure",
    "failureRequest", "failureRequestPatch", "failureContext",
}

# A field -> canonical AB0 location, or the accepted disposition when the two
# sides deliberately keep the value locally or derive it on the server.
MAPPING = {
    "themeId": "PlanRequest.themeId",
    "roleId": "PlanRequest.roleId",
    "budgetMinutes": "PlanRequest.budgetMinutes",
    "startPoint": "PlanRequest.startPlaceId (renamed)",
    "preferences": "PlanRequest.preferences",
    "candidateId": "Proposal.proposalId (renamed)",
    "estimatedMinutes": "Preview.totalMinutes (renamed)",
    "stops": "Route.stops (renamed)",
    "requiresConfirmation": "dropped: the client always requires confirmation",
    "stopId": "Stop.stopId",
    "placeId": "Stop.placeId",
    "taskId": "TaskInstance.taskId (taskInstanceId and eventId must be added)",
    "violation": "Failure.error (renamed)",
    "code": "Conflict.code (see CODE_MAP)",
    "path": "Conflict.field (renamed)",
    "reason": "Conflict.message (renamed)",
    "plan": "Snapshot + ReplanRequest (expanded)",
    "goal": "dropped: the server derives the goal from the causal graph",
    "missingFacts": "dropped: the server derives the gap and reports Conflict.field",
    "allowTestimony": "dropped: substitutability lives in the catalog, not a request flag",
    "feedback": "dropped: a revised request replaces the feedback loop",
    "snapshot": "Snapshot (expanded)",
    "intent": "ReplanRequest fields (expanded)",
    "excludedStopId": "ReplanRequest.skipStopIds (single value to list)",
    "tripId": "Versions.tripId",
    "planVersion": "Versions.planVersion",
    "stateVersion": "Versions.stateVersion",
    "originalMinutes": "Snapshot.request.budgetMinutes",
    "nextStopId": "Snapshot.currentStopId",
    "nextPlaceId": "derived from Snapshot.route stops",
    "facts": "Snapshot.acquiredFactIds",
    "choices": "Snapshot.selectedChoiceIds",
    "completedTasks": "Snapshot.completedTaskInstanceIds (instance IDs)",
    "remainingMinutes": "ReplanRequest.remainingMinutes",
    "skipNext": "ReplanRequest.skipStopIds (bool to list)",
    "continueStory": "dropped: local narrative continuation intent",
    "replacePlace": "dropped: local request to change place",
    "candidate": "CandidateResult.candidate (renamed)",
    "minutes": "Preview.totalMinutes (no longer per stop)",
    "preservedChoices": "dropped: an unchanged base already preserves choices",
    "pendingFact": "Proposal.projectedFactIds",
    "validationRef": "dropped: the server issues the proposal; mock refs are not submittable",
    "currentStateVersion": "dropped: request and response versions decide staleness",
    "tool": "ToolRequest.tool (see TOOL_ALIAS)",
    "arguments": "ToolRequest.arguments",
}

# D4: A's A0 codes are renamed onto the canonical closed set.
CODE_MAP = {
    "BUDGET": "BUDGET_EXCEEDED",
    "CAUSAL_GAP": "CAUSAL_GAP",
    "STALE_VERSION": "STALE_VERSION",
    "TIMEOUT": "TIMEOUT",
    "INVALID": "INVALID_REFERENCE",
}

# D7: A's A0 tool name is registered as replan.
TOOL_ALIAS = {"repair": "replan", "plan": "plan", "replan": "replan"}

SCHEMA_VERSION = "p0.4-draft"
DEMO_PACK = ("demo_west_lake", 1)


def sample():
    return json.loads(INTERFACES.read_text(encoding="utf-8"))


def pairs(node, key=None, path=""):
    """Yield (path, owning key, scalar value) for every scalar leaf."""
    if isinstance(node, dict):
        for name, value in node.items():
            yield from pairs(value, name, path + "." + name)
    elif isinstance(node, list):
        for item in node:
            yield from pairs(item, key, path + "[]")
    else:
        yield path, key, node


def keys_of(node):
    if isinstance(node, dict):
        for name, value in node.items():
            yield name
            yield from keys_of(value)
    elif isinstance(node, list):
        for item in node:
            yield from keys_of(item)


ID_KEYS = {"themeId", "roleId", "startPoint", "placeId", "taskId", "stopId",
           "pendingFact", "candidateId", "facts", "choices", "missingFacts"}


def test_every_a_field_has_a_decision():
    keys = set(keys_of(sample()))
    undecided = keys - ENVELOPE - set(MAPPING)
    assert not undecided, (
        "undecided A0 fields, extend D2 in docs/AB0-decision.md: "
        f"{sorted(undecided)}"
    )
    unused = set(MAPPING) - keys
    assert not unused, f"stale mapping entries, drop them from D2: {sorted(unused)}"


def test_a_ids_follow_the_canonical_pattern():
    adapter = TypeAdapter(Id)
    checked = 0
    for path, key, value in pairs(sample()):
        if key in ID_KEYS:
            adapter.validate_python(value)
            checked += 1
    assert checked >= 15, f"only {checked} A0 IDs checked"


def test_flat_versions_map_into_base():
    trip = sample()["repair"]["request"]["plan"]["snapshot"]
    base = Versions.model_validate({
        "schemaVersion": SCHEMA_VERSION,
        "scenePackId": DEMO_PACK[0],
        "scenePackVersion": DEMO_PACK[1],
        "tripId": trip["tripId"],
        "planVersion": trip["planVersion"],
        "stateVersion": trip["stateVersion"],
    })
    assert (base.tripId, base.planVersion, base.stateVersion) == ("demo", 2, 5)


def test_versions_start_at_zero_for_a_fresh_preview():
    fresh = Versions.model_validate({
        "schemaVersion": SCHEMA_VERSION,
        "scenePackId": DEMO_PACK[0],
        "scenePackVersion": DEMO_PACK[1],
        "tripId": "demo",
        "planVersion": 0,
        "stateVersion": 0,
    })
    assert (fresh.planVersion, fresh.stateVersion) == (0, 0)


def test_conflict_codes_are_covered_on_both_sides():
    allowed = set(get_args(Conflict.model_fields["code"].annotation))
    assert set(CODE_MAP.values()) <= allowed
    seen = {value for path, key, value in pairs(sample()) if key == "code"}
    assert seen and seen <= set(CODE_MAP)


def test_budget_invariants_hold_for_a_samples():
    initial = sample()["initial"]
    assert initial["success"]["estimatedMinutes"] <= initial["request"]["budgetMinutes"]
    repair = sample()["repair"]
    candidate = repair["success"]["candidate"]
    assert candidate["minutes"] <= repair["request"]["plan"]["intent"]["remainingMinutes"]


def test_tool_name_is_registered():
    tool = sample()["agentTool"]["request"]["tool"]
    assert TOOL_ALIAS[tool] == "replan"


def test_pinned_gaps_that_block_the_t2_adapter():
    """Pinned on purpose. When A closes a gap, delete the line here and update
    the matching R item in docs/AB0-decision.md so the decision stays testable."""
    plan = sample()["repair"]["request"]["plan"]
    assert "route" not in plan, "A now sends the route: build Snapshot in D2 and drop this pin"
    candidate = sample()["repair"]["success"]["candidate"]
    for missing in ("taskInstanceId", "eventId"):
        assert missing not in candidate, f"A now sends {missing}: extend D2 and drop this pin"

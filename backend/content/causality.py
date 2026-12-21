"""Static, story-local proofs. No travel costs, task completion or trip writes."""

from dataclasses import dataclass

import networkx as nx

from backend.models.planning import Ending, Event

from .schema import StoryDraft


def satisfied_group(groups: list[list[str]], known: set[str]) -> list[str] | None:
    """Return the first complete alternative, [] for no prerequisites, None on failure."""
    if not groups:
        return []
    return next((group for group in groups if known.issuperset(group)), None)


@dataclass
class Step:
    event: Event
    required: list[str]
    gained: list[str]


def _forward(story: StoryDraft, banned: frozenset[str]) -> tuple[set[str], list[Step]]:
    """Compute the optimistic closure, recording only first producers in causal order."""
    known = set(story.initialFactIds)
    steps = []
    done = set(banned)
    while True:
        before = len(done)
        for event in story.events:
            if event.eventId in done:
                continue
            group = satisfied_group(event.requiresAny, known)
            if group is None:
                continue
            gained = [key for key in event.producesFactIds if key not in known]
            steps.append(Step(event, group, gained))
            done.add(event.eventId)
            known.update(gained)
        if len(done) == before:
            return known, steps


def _trace(steps: list[Step], target: Event | Ending, group: list[str]) -> list[Step]:
    """Drop unrelated events so independent branches cannot cause false conflicts."""
    path = []
    needed = set(group)
    for step in reversed(steps):
        is_target = isinstance(target, Event) and step.event.eventId == target.eventId
        if is_target or not needed.isdisjoint(step.gained):
            path.append(step)
            needed.difference_update(step.gained)
            needed.update(step.required)
    return path[::-1]


def _conflict(path: list[Step]) -> tuple[str, list[str]] | None:
    ids = {s.event.eventId for s in path}
    allowed_roles = None
    restricted = []
    for step in path:
        event = step.event
        for other in event.excludesEventIds:
            if other in ids:
                return "EXCLUSIVE_EVENTS", [event.eventId, other]
        if event.roleIds:
            restricted.append(event.eventId)
            roles = set(event.roleIds)
            allowed_roles = roles if allowed_roles is None else allowed_roles & roles
            if not allowed_roles:
                return "INCOMPATIBLE_ROLES", restricted
    return None


def _prove(story: StoryDraft, target: Event | Ending, baseline, branch_limit: int) -> dict:
    # If a proposed path conflicts, every legal proof must omit at least one
    # conflicting event. Recompute from the original seeds for each alternative.
    pending = [frozenset()]
    seen = set()
    conflicts = []
    while pending:
        banned = pending.pop()
        if banned in seen:
            continue
        if len(seen) >= branch_limit:
            return {"status": "UNKNOWN", "reason": "SEARCH_LIMIT", "conflicts": conflicts}
        seen.add(banned)
        if isinstance(target, Event) and target.eventId in banned:
            continue
        known, steps = _forward(story, banned) if banned else baseline
        group = satisfied_group(target.requiresAny, known)
        if group is None:
            continue
        if isinstance(target, Event):
            # A later alternative might now also be satisfied. Use the group
            # that was actually available before the event fired.
            group = next(s.required for s in steps if s.event.eventId == target.eventId)
        path = _trace(steps, target, group)
        conflict = _conflict(path)
        if conflict is None:
            return {
                "status": "REACHABLE",
                "matchedFactIds": group,
                "path": [{"eventId": s.event.eventId, "requires": s.required,
                          "produces": s.event.producesFactIds} for s in path],
            }
        reason, ids = conflict
        example = {"reason": reason, "eventIds": ids}
        if example not in conflicts:
            conflicts.append(example)
        for event_id in reversed(ids):
            pending.append(banned | {event_id})

    known, _ = baseline
    return {
        "status": "UNREACHABLE",
        "reason": "CONFLICT" if conflicts else "MISSING_FACTS",
        "missingByGroup": [[key for key in group if key not in known]
                           for group in target.requiresAny],
        "conflicts": conflicts,
    }


def _blocked_cycles(story: StoryDraft, known: set[str], facts: dict) -> list[list[str]]:
    """Show cyclic dependencies only among events lacking an entry path."""
    graph = nx.DiGraph()
    for event in story.events:
        if satisfied_group(event.requiresAny, known) is not None:
            continue
        for group in event.requiresAny:
            for key in set(group) - known:
                for producer in facts[key]["producerEventIds"]:
                    graph.add_edge(event.eventId, producer)
    return sorted(sorted(group) for group in nx.strongly_connected_components(graph)
                  if len(group) > 1 or any(graph.has_edge(k, k) for k in group))


def analyze(story: StoryDraft, *, branch_limit: int = 4096) -> dict:
    """Analyze one ID-checked story. A different path may witness each goal."""
    baseline = _forward(story, frozenset())
    facts = {}
    for fact in story.facts:
        key = fact.factId
        facts[key] = {
            "description": fact.description,
            "acquisition": fact.acquisition,
            "initial": key in story.initialFactIds,
            "producerEventIds": [e.eventId for e in story.events if key in e.producesFactIds],
            "consumerEventIds": [e.eventId for e in story.events
                                 if any(key in g for g in e.requiresAny)],
            "consumerEndingIds": [e.endingId for e in story.endingRules
                                  if any(key in g for g in e.requiresAny)],
        }
    return {
        "storyId": story.storyId,
        "initialFactIds": story.initialFactIds,
        "facts": facts,
        "blockedCycles": _blocked_cycles(story, baseline[0], facts),
        "unavailableFactIds": sorted(set(facts) - baseline[0]),
        "events": {
            e.eventId: {**e.model_dump(exclude={"eventId"}),
                        **_prove(story, e, baseline, branch_limit)}
            for e in story.events
        },
        "endings": {
            end.endingId: {"requiresAny": end.requiresAny,
                           **_prove(story, end, baseline, branch_limit)}
            for end in story.endingRules
        },
    }

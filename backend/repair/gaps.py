"""T2 ordered causal replay. No rescheduling, substitution or state writes."""

from collections import defaultdict
from itertools import chain
from pathlib import Path

import networkx as nx
from pydantic import TypeAdapter

from backend.content.causality import satisfied_group
from backend.content.reader import DEFAULT_ROOT
from backend.models.planning import Id, ReplanRequest, RequiredIds
from backend.planner.graphs import build_graphs
from .inputs import RepairInput, normalize


def _validate_input(repair):
    """The mutable work copy must still represent the recorded disturbance."""
    state = repair.history.read()
    work = repair.remaining
    change = ReplanRequest(snapshot=state.snapshot, currentPlaceId=state.currentPlaceId,
                           currentTime=state.currentTime, remainingMinutes=work.request.budgetMinutes,
                           skipStopIds=work.skipStopIds, refusedTaskInstanceIds=work.refusedTaskInstanceIds)
    if normalize(state, change).remaining != work:
        raise ValueError("remaining input differs from normalized history")
    return state


def _replay(steps, goals, seed, removed):
    known = set(seed)
    providers = defaultdict(list)
    checks = {}

    def evaluate(key, groups):
        group = satisfied_group(groups, known)
        if group is None:
            checks[key] = dict(status="BLOCKED", missingByGroup=[
                [fact for fact in option if fact not in known] for option in groups])
            return False
        checks[key] = dict(status="AVAILABLE", satisfiedBy=list(group),
                           sources={fact: list(providers[fact]) for fact in group})
        return True

    for key, event in steps:
        if key in removed:
            checks[key] = dict(status=removed[key])
        elif evaluate(key, event["requiresAny"]):
            for fact in event["producesFactIds"]:
                providers[fact].append(key)
                known.add(fact)
    for key, groups in goals.items():
        evaluate(key, groups)
    return checks, known


def _explain(steps, goals, before, after, facts, completed_sources):
    """Connect only earlier producers. Shared dependencies stay in a DAG."""
    sources = defaultdict(list)
    links = nx.DiGraph()
    conflicts = []
    events = ((key, event["requiresAny"], event["producesFactIds"]) for key, event in steps)
    targets = ((key, groups, []) for key, groups in goals.items())
    for key, groups, outputs in chain(events, targets):
        check = after[key]
        if check["status"] == "BLOCKED":
            missing = check["missingByGroup"]
            details = []
            for index, group in enumerate(missing):
                for fact in group:
                    providers = sources[fact]
                    original = [p for p in providers if before[p]["status"] == "AVAILABLE"]
                    completed = completed_sources.get(fact, [])
                    details.append(dict(group=index, factId=fact, acquisition=facts[fact]["acquisition"],
                                        originalProviders=original, priorInstances=list(providers),
                                        completedWithoutAward=completed))
                    # Scope a missing fact to its consumer: a later source cannot
                    # become an ancestor of an earlier use of the same fact.
                    use = (fact, key)
                    links.add_edge(use, key)
                    for producer in chain(providers, completed):
                        links.add_edge(producer, use)
            conflicts.append(dict(target=key, newlyBlocked=before[key]["status"] == "AVAILABLE",
                                  requiresAny=groups, missingByGroup=missing, missing=details))
        for fact in outputs:
            sources[fact].append(key)

    # One shortest witness per root and target. All alternatives remain in missing[].
    for conflict in conflicts:
        target = conflict["target"]
        paths = nx.single_target_shortest_path(links, target)
        conflict["paths"] = [
            [node if isinstance(node, str) else "fact:" + node[0] for node in path]
            for root, path in paths.items() if root != target and links.in_degree(root) == 0]
    return conflicts


def analyze_gaps(repair: RepairInput, ending_id: str, *, root: Path = DEFAULT_ROOT,
                 consequence_rules: dict[str, list[list[str]]] | None = None) -> dict:
    """Check the selected ending and committed choice obligations in one story.

    Task keys are instance IDs. Goal keys use ':' outside the ID alphabet.
    Consequence rules come from trusted story metadata, never from the proposal.
    """
    state = _validate_input(repair)
    snap = state.snapshot
    graphs = build_graphs(root, theme=snap.request.themeId, role=snap.request.roleId)
    return analyze_loaded(repair, state, graphs, ending_id, consequence_rules)


def analyze_loaded(repair, state, graphs, ending_id, consequence_rules):
    """For T2 callers that validated the input and loaded the same content once."""
    snap, work = state.snapshot, repair.remaining
    nodes = graphs.causality.nodes
    ending = nodes.get(("ending", ending_id))
    if ending is None or not ending.get("eligible", True):
        raise ValueError(f"unknown or ineligible ending: {ending_id}")
    story = ending["storyId"]
    facts = {key[1]: row for key, row in nodes(data=True)
             if key[0] == "fact" and row["storyId"] == story}
    if not facts.keys() >= set(snap.acquiredFactIds):
        raise ValueError("unknown or cross-story acquired fact")
    initial = {key for key, row in facts.items() if row["initial"]}
    seed = initial | set(snap.acquiredFactIds)
    goals = {"ending:" + ending_id: ending["requiresAny"]}
    rules = TypeAdapter(dict[Id, list[RequiredIds]]).validate_python(consequence_rules or {}, strict=True)
    for choice, consequences in state.consequencesByChoice.items():
        for consequence in consequences:
            groups = rules.get(consequence)
            if not groups or any(not facts.keys() >= set(group) for group in groups):
                raise ValueError(f"missing or invalid consequence rule: {consequence}")
            goals[f"choice:{choice}:{consequence}"] = groups

    steps, instances, removed = [], {}, {}
    completed = set(snap.completedTaskInstanceIds)
    completed_sources = defaultdict(list)
    skipped, refused = set(work.skipStopIds), set(work.refusedTaskInstanceIds)
    events = set()
    for stop in snap.route.stops:
        for task in stop.tasks:
            key = task.taskInstanceId
            event = nodes.get(("event", task.eventId))
            if event is None or event["storyId"] != story:
                raise ValueError(f"unknown or cross-story event: {key}")
            instances[key] = dict(stopId=stop.stopId, placeId=stop.placeId, **task.model_dump())
            events.add(task.eventId)
            if key in completed:
                # A past task result alone is not proof that all planned facts were awarded.
                for fact in event["producesFactIds"]:
                    completed_sources[fact].append(key)
                continue
            if task.taskId not in graphs.by_event[task.eventId].get(stop.placeId, ()):
                raise ValueError(f"invalid original task binding: {key}")
            steps.append((key, event))
            if stop.stopId in skipped:
                removed[key] = "SKIPPED"
            elif key in refused:
                removed[key] = "REFUSED"
    for event_id in sorted(events):
        if events.intersection(nodes["event", event_id]["excludesEventIds"]):
            raise ValueError(f"exclusive events in original route: {event_id}")

    before, original = _replay(steps, goals, seed, {})
    after, remaining = _replay(steps, goals, seed, removed)
    return dict(storyId=story, instances=instances, completedTaskInstanceIds=snap.completedTaskInstanceIds,
                acquiredFactIds=snap.acquiredFactIds, initialFactIds=sorted(initial),
                projectedFactIds=sorted(remaining - seed), lostFactIds=sorted(original - remaining),
                original=before, remaining=after,
                conflicts=_explain(steps, goals, before, after, facts, completed_sources))

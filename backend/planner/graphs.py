"""Read-only planning graphs. Content previews never grant facts or travel edges."""

from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path

import networkx as nx

from backend.content.causality import analyze
from backend.content.matrix import build_matrix
from backend.content.reader import DEFAULT_ROOT, load_content
from backend.content.task_rules import COMPONENTS, bindings, common_roles
from backend.services.knowledge.catalogue import Catalogue, load


@dataclass
class Graphs:
    geography: nx.DiGraph
    causality: nx.DiGraph
    by_event: dict[str, dict[str, list[str]]]
    by_place: dict[str, dict[str, list[str]]]
    diagnostics: dict
    preview: dict


def _geography(root, start):
    matrix = build_matrix(root)
    if matrix["minutes"] is None:
        raise ValueError(matrix["review"])
    graph = nx.DiGraph()
    for place in matrix["places"]:
        graph.add_node(place["placeId"], **place)
    for edge in matrix["walkEdges"]:
        src, dst = edge["fromPlaceId"], edge["toPlaceId"]
        if matrix["minutes"][src][dst] is not None:
            graph.add_edge(src, dst, **edge)
    usable = {p for p, row in graph.nodes(data=True) if row["usable"]}
    if start is not None:
        if start not in usable:
            raise ValueError(f"Unknown or unverified start: {start}")
        usable &= nx.descendants(graph.subgraph(usable), start) | {start}
    return graph, usable


def _story(graph, story, eligible_events):
    facts = {f.factId for f in story.facts}
    events = {e.eventId for e in story.events}
    if not facts.issuperset(story.initialFactIds):
        raise ValueError(f"Unknown initial fact in {story.storyId}")
    for fact in story.facts:
        graph.add_node(("fact", fact.factId), storyId=story.storyId,
                       initial=fact.factId in story.initialFactIds, **fact.model_dump())
    for event in story.events:
        node = ("event", event.eventId)
        graph.add_node(node, storyId=story.storyId, **event.model_dump())
        choice_facts = [f for choice in event.choices for f in choice.producesFactIds]
        if not facts.issuperset([*event.producesFactIds, *choice_facts]) or not events.issuperset(event.excludesEventIds):
            raise ValueError(f"Unknown effect or exclusion: {event.eventId}")
        for key in choice_facts:
            graph.add_edge(node, ("fact", key), relation="produces")
        for key in event.taskIds:
            if ("task", key) not in graph:
                raise ValueError(f"Unknown task: {key}")
            graph.add_edge(("task", key), node, relation="supports")
        for key in event.producesFactIds:
            graph.add_edge(node, ("fact", key), relation="produces")
        for key in event.excludesEventIds:
            graph.add_edge(node, ("event", key), relation="excludes")
    targets = [(("event", e.eventId), e) for e in story.events]
    for ending in story.endingRules:
        node = ("ending", ending.endingId)
        if ending.storyId != story.storyId:
            raise ValueError(f"Wrong story: {ending.endingId}")
        required = list(getattr(ending, "requiredFactIds", []))
        if not facts.issuperset(required):
            raise ValueError(f"Unknown required fact: {ending.endingId}")
        if required:
            groups = [list(group) + required for group in ending.requiresAny] or [required]
            ending = ending.model_copy(update={"requiresAny": groups})
        graph.add_node(node, eligible=not getattr(ending, "requiredConfirmations", []), **ending.model_dump())
        targets.append((node, ending))
    for node, target in targets:
        for i, group in enumerate(target.requiresAny):
            gate = ("all", *node, i)
            graph.add_edge(gate, node, relation="any")
            for key in group:
                if key not in facts:
                    raise ValueError(f"Unknown fact: {key}")
                graph.add_edge(("fact", key), gate, relation="requires")
    # Recompute the optimistic closure after removing unsupported producers.
    subset = [e for e in story.events if e.eventId in eligible_events]
    return analyze(story.model_copy(update={"events": subset}))["unavailableFactIds"]


def _preview(catalogue, theme, role, capabilities):
    """Keep editorial links separate from P1's machine-readable rules."""
    db = catalogue.db
    pairs = [(t, r) for t, row in db["themes"].items()
             for r in row["playableCharacterIds"]
             if theme in (None, t) and role in (None, r)]
    links = defaultdict(lambda: defaultdict(set))
    permissions = defaultdict(set)
    for t, r in pairs:
        for place in db["stations"]:
            for event in catalogue.events(place, t, r):
                key = event["eventId"]
                for task in catalogue.tasks(place, t, r, key):
                    if capabilities is None or task["taskType"] in capabilities:
                        links[key][place].add(task["taskId"])
                        for story in event["storyIds"]:
                            permissions[story, key, place, task["taskId"]].add(r)
    return {
        "counts": {k: len(db[k]) for k in ("stations", "events", "interactions", "endings")},
        "byEvent": {e: {p: sorted(ids) for p, ids in places.items()}
                    for e, places in links.items()},
    }, permissions


def build_graphs(root: Path = DEFAULT_ROOT, *, theme: str | None = None,
                 role: str | None = None, capabilities: set[str] | None = None,
                 start: str | None = None) -> Graphs:
    """Build structural graphs and filtered candidate indexes, without scheduling."""
    content = load_content(root)
    idx = content.index
    errors = [issue for issue in content.issues if issue.severity == "error"]
    if any(issue.field == "$" for issue in errors):
        raise ValueError(errors)
    for table in ("places", "stories", "events", "facts", "endingRules", "tasks", "themes", "characters"):
        if len(content.rows[table]) != len(idx[table]) or any(
                row.data is None for row in content.rows[table]):
            raise ValueError(f"Invalid or duplicate records in {table}")
    geo, places = _geography(root, start)
    for key in geo:
        location = idx["places"][key].data
        geo.nodes[key]["tags"] = location.tags
        geo.nodes[key]["verifiedCulture"] = any(
            note.verificationStatus == "VERIFIED" for note in location.cultureNotes)
    preview = {}
    permissions = None
    if (root / "storyLinks.json").exists():
        catalogue = Catalogue(load(root))
        preview, permissions = _preview(catalogue, theme, role, capabilities)
    roles = {key for key, row in idx["characters"].items()
             if row.data and row.data.isPlayable and role in (None, key)}
    if theme is not None:
        roles &= set(idx["themes"][theme].data.playableCharacterIds) if theme in idx["themes"] else set()

    graph = nx.DiGraph()
    graph.graph["validTheme"] = theme is None or theme in idx["themes"]
    graph.graph["validRole"] = bool(roles)
    for key, row in idx["tasks"].items():
        graph.add_node(("task", key), **row.data.model_dump())
    by_event = {key: {} for key in idx["events"]}
    by_place = {key: {} for key in geo}
    story_ids = {e.eventId: row.key for row in idx["stories"].values() for e in row.data.events}
    for key, row in idx["events"].items():
        event = row.data
        for task_id in event.taskIds:
            task_row = idx["tasks"].get(task_id)
            if not task_row or task_row.state != "usable":
                continue
            task = task_row.data
            allowed = common_roles(task, event)
            matched = roles if allowed is None else roles & allowed
            if not matched:
                continue
            if task.taskType not in (COMPONENTS if capabilities is None else capabilities):
                continue
            for place in sorted(bindings(task, event) & places):
                link = (story_ids[key], key, place, task_id)
                if permissions is not None and matched.isdisjoint(permissions.get(link, ())):
                    continue
                by_event[key].setdefault(place, []).append(task_id)
                by_place[place].setdefault(key, []).append(task_id)

    supported = {key for key, links in by_event.items() if links}
    unavailable = []
    for row in idx["stories"].values():
        unavailable.extend(_story(graph, row.data, supported))
    if permissions is not None and theme is not None and role is not None:
        allowed = {(s["storyId"], k) for s in catalogue.stories(theme, role)
                   for k in s["endingIds"]} if roles else set()
        for key, row in idx["endingRules"].items():
            graph.nodes["ending", key]["eligible"] &= (row.data.storyId, key) in allowed
    diagnostics = {
        "readerErrors": [{"file": i.file, "id": i.recordId, "field": i.field} for i in errors],
        "excludedPlaces": sorted(set(geo) - places),
        "missingProducers": sorted(k for k in idx["facts"]
                                   if not graph.nodes["fact", k]["initial"]
                                   and not graph.in_degree(("fact", k))),
        "unavailableFacts": sorted(unavailable),
    }
    return Graphs(geo, graph, by_event, by_place, diagnostics, preview)

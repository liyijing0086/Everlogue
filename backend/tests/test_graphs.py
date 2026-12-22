"""Exercise the production readers with temporary synthetic content."""

from collections import Counter

import pytest

from backend.content.reader import load_content
from backend.planner.graphs import build_graphs
from backend.tests.test_content import data, root, write


def test_many_to_many_and_filters(root, data):
    data["stories"][0]["events"][0]["placeIds"].append("p1")
    data["tasks"][0]["placeIds"].append("p1")
    write(root, data)
    graphs = build_graphs(root, role="role0", theme="theme0", capabilities={"PHOTO"})
    assert graphs.by_event["event0"] == {"p0": ["task0", "task1"], "p1": ["task0"]}
    assert {"event0", "event6"} <= graphs.by_place["p0"].keys()
    for event, links in graphs.by_event.items():
        for place, tasks in links.items():
            assert graphs.by_place[place][event] == tasks
    idx = load_content(root).index
    assert len(graphs.geography) == len(idx["places"])
    counts = Counter(node[0] for node in graphs.causality)
    for kind, table in zip(("event", "task", "fact", "ending"),
                           ("events", "tasks", "facts", "endingRules")):
        assert counts[kind] == len(idx[table])
    for options in (dict(role="role3"), dict(theme="theme1"), dict(capabilities=set())):
        filtered = build_graphs(root, **options)
        assert not filtered.by_event["event0"]
        assert "fact0" in filtered.diagnostics["unavailableFacts"]
        assert not filtered.diagnostics["missingProducers"]


def test_directed_walk(root, data):
    for place in data["places"]:
        for edge in place["walkEdges"]:
            if edge["toPlaceId"] == "p1":
                edge.update(source="UNREACHABLE", minutes=None)
            elif edge["fromPlaceId"] == "p0" and edge["toPlaceId"] == "p2":
                edge.update(source="ESTIMATED")
    write(root, data)
    graphs = build_graphs(root, start="p0")
    geo = graphs.geography
    assert geo.nodes["p0"]["openingWindows"]
    assert geo["p1"]["p0"]["minutes"] == 3
    assert not geo.has_edge("p0", "p1") and not geo.has_edge("p0", "p2")
    assert graphs.diagnostics["excludedPlaces"] == ["p1"]
    with pytest.raises(ValueError, match="start"):
        build_graphs(root, start="unknown")


def test_groups_initial_and_missing_producers(root, data):
    story = data["stories"][0]
    for key in ("seed", "lost"):
        story["facts"].append(dict(factId=key, acquisition="HEARD", description="test"))
    story["initialFactIds"] = ["seed"]
    story["events"][0]["requiresAny"] = [["seed", "lost"], ["fact6"]]
    story["events"][0]["excludesEventIds"] = ["event12"]
    write(root, data)
    graphs = build_graphs(root)
    graph = graphs.causality
    event = ("event", "event0")
    assert graph["task", "task0"][event]["relation"] == "supports"
    assert graph[event]["event", "event12"]["relation"] == "excludes"
    assert graph[event]["fact", "fact0"]["relation"] == "produces"
    assert set(graph.predecessors(("all", *event, 0))) == {("fact", "seed"), ("fact", "lost")}
    assert graph["all", *event, 1][event]["relation"] == "any"
    assert graph.has_edge(("all", "ending", "end0", 0), ("ending", "end0"))
    assert graphs.diagnostics["missingProducers"] == ["lost"]
    assert graphs.diagnostics["unavailableFacts"] == ["lost"]


def test_catalogue_preview_is_separate():
    graphs = build_graphs()
    assert graphs.preview["byEvent"]
    assert not build_graphs(capabilities=set()).preview["byEvent"]
    assert set(graphs.by_event) == set(load_content().index["events"])
    pick = dict(theme="friendship", role="painter", capabilities={"PHOTO"})
    photos = build_graphs(**pick).preview["byEvent"]
    assert photos["event_lake_frame"] == {"sudi": ["task_lake_frame"]}
    for change in (dict(theme="romance"), dict(role="bai_suzhen"), dict(capabilities={"DIALECT"})):
        assert "event_lake_frame" not in build_graphs(**(pick | change)).preview["byEvent"]


def test_invalid_source_is_not_an_empty_graph(root, data):
    write(root, data)
    (root / "stories.json").write_text("{", encoding="utf8")
    with pytest.raises(ValueError, match="stories.json"):
        build_graphs(root)

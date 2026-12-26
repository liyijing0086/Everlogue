"""Position-indexed CP-SAT model for a single day's initial trip."""

from collections import Counter, defaultdict
from dataclasses import dataclass
from datetime import timedelta, timezone

import networkx as nx
from ortools.sat.python import cp_model

from backend.content.geography import minute_of_day
from .checker import RouteChecker


@dataclass(frozen=True)
class Action:
    event: str
    place: str
    task: str
    duration: int
    included: bool
    features: frozenset[tuple[str, str]]
    grants: tuple[str, ...] | None = None
    extra_minutes: int = 0


def actions_for(checker):
    graph = checker.graphs
    nodes = graph.causality.nodes
    preferences = {s.casefold() for s in checker.plan.preferences}
    # Optimistic lower bounds only. The actual route still needs a verified
    # direct edge per leg, with all intermediate visits charged in full.
    geo = graph.geography.subgraph(checker.places)
    inbound = nx.single_source_dijkstra_path_length(
        geo, checker.plan.startPlaceId, weight="minutes")
    outbound = nx.single_source_dijkstra_path_length(
        geo.reverse(copy=False), checker.plan.endPlaceId, weight="minutes")
    for event, places in sorted(graph.by_event.items()):
        facts = {f for f in nodes["event", event]["producesFactIds"]
                 if not nodes["fact", f]["initial"]}
        for place, tasks in sorted(places.items()):
            if place not in inbound or place not in outbound:
                continue
            site = graph.geography.nodes[place]
            for key in sorted(tasks):
                task = nodes["task", key]
                included = (place, key) in checker.included_tasks
                dwell, duration = site["visitMinutes"], task["estimatedMinutes"]
                minimum = max(dwell, duration) if included else dwell + duration
                if inbound[place] + minimum + outbound[place] > checker.plan.budgetMinutes:
                    continue
                tags = [*task["tags"], *site["tags"], task["taskType"]]
                features = {("plot", f) for f in facts}
                features.update(("preference", t.casefold()) for t in tags
                                if t.casefold() in preferences)
                if site["verifiedCulture"]:
                    features.add(("culture", place))
                yield Action(event, place, key, duration, included, frozenset(features))


def _require(model, selected, groups, first, before):
    """Choose one whole group. A fact at the consumer position is too late."""
    if not groups:
        return
    witnesses = []
    for group in groups:
        witness = model.new_bool_var("witness")
        for fact in group:
            model.add(first[fact] < before).only_enforce_if(witness)
        witnesses.append(witness)
    model.add(sum(witnesses) == selected)


def _causality(model, nodes, positions, selected, endings, absent, producers, acquired):
    first = {}
    for node, row in nodes(data=True):
        if node[0] != "fact":
            continue
        key = node[1]
        if row["initial"] or key in acquired:
            first[key] = 0
        elif producers[key]:
            first[key] = model.new_int_var(1, absent, "first_" + key)
            model.add_min_equality(first[key], producers[key])
        else:
            first[key] = absent

    for key, used in selected.items():
        event = nodes["event", key]
        _require(model, used, event["requiresAny"], first, positions[key])
        for other in event["excludesEventIds"]:
            if other in selected:
                model.add(used + selected[other] <= 1)
        model.add(used <= sum(flag for end, flag in endings.items()
                              if nodes["ending", end]["storyId"] == event["storyId"]))
    for key, flag in endings.items():
        _require(model, flag, nodes["ending", key]["requiresAny"], first, absent)
    return first


def _travel(checker, places):
    # Index 0 is the terminal, even when its physical place is also a stop.
    rows = [(0, 0, 0)]
    geo = checker.graphs.geography
    for src, a in enumerate(places[1:], 1):
        for dst, b in enumerate(places):
            if a == b:
                rows.append((src, dst, 0))
            elif geo.has_edge(a, b):
                rows.append((src, dst, geo[a][b]["minutes"]))
    return rows


def _schedule(model, checker, actions, slots, active):
    plan = checker.plan
    clock = plan.startTime.astimezone(timezone(timedelta(hours=8)))
    # Two ticks per minute: one extra tick represents any fractional minute.
    # All costs and window boundaries are integral minutes.
    origin = 2 * (clock.hour * 60 + clock.minute) + int(bool(clock.second or clock.microsecond))
    deadline = min(2880, origin + 2 * plan.budgetMinutes)
    places = [plan.endPlaceId, *sorted(checker.places)]
    indices = {key: i for i, key in enumerate(places)}
    travel = _travel(checker, places)
    windows = [(0, 0, 2880, 0)]
    for key, location in checker.places.items():
        for window in location.windows():
            windows.append((indices[key], 2 * minute_of_day(window.opensAt),
                            2 * minute_of_day(window.closesAt), location.visitMinutes))

    previous = indices[plan.startPlaceId]
    finish, closing, remaining = origin, 0, 0
    walks, starts = [], []
    for i, choices in enumerate(slots):
        site = model.new_int_var(0, len(places) - 1, "site")
        model.add(site == sum(indices[a.place] * x for a, x in zip(actions, choices)))
        walk = model.new_int_var(0, 1440, "walk")
        model.add_allowed_assignments([previous, site, walk], travel)
        walks.append(walk)
        opening = model.new_int_var(0, 2880, "open")
        close = model.new_int_var(0, 2880, "close")
        dwell = model.new_int_var(0, 1440, "dwell")
        model.add_allowed_assignments([site, opening, close, dwell], windows)

        new = model.new_bool_var("new_stop")
        starts.append(new)
        same = model.new_bool_var("continuation")
        model.add(new + same == active[i])
        if i == 0:
            model.add(new == active[i])
        else:
            model.add(site == previous).only_enforce_if(same)
            model.add(close == closing).only_enforce_if(same)
            # Split adjacent visits to one site only across different windows.
            different = model.new_bool_var("different_place")
            model.add(site != previous).only_enforce_if(different)
            model.add(opening >= closing).only_enforce_if(new, ~different)

        begin = model.new_int_var(origin, deadline, "begin")
        model.add_max_equality(begin, [finish + 2 * walk, opening])
        duration = sum((a.duration + a.extra_minutes) * x for a, x in zip(actions, choices))
        included = sum(a.duration * x for a, x in zip(actions, choices) if a.included)
        credit = model.new_int_var(0, 1440, "credit")
        model.add(credit == remaining).only_enforce_if(same)
        model.add(credit == dwell).only_enforce_if(~same)
        left = model.new_int_var(0, 1440, "left")
        model.add_max_equality(left, [0, credit - included])
        end = model.new_int_var(origin, deadline, "finish")
        model.add(end == begin + 2 * (duration + left)).only_enforce_if(~same)
        model.add(end == begin + 2 * (duration + left - credit)).only_enforce_if(same)
        model.add(end <= close)
        previous, finish, closing, remaining = site, end, close, left

    last = model.new_int_var(0, 1440, "end_walk")
    model.add_allowed_assignments([previous, last], [(a, c) for a, b, c in travel if b == 0])
    model.add(finish + 2 * last <= deadline)
    elapsed = model.new_int_var(0, 1440, "elapsed")
    model.add_division_equality(elapsed, finish + 2 * last - origin + 1, 2)
    return starts, sum(walks) + last, elapsed


# One point must dominate any possible same-day difference in elapsed minutes.
SCALE = 1441


class JointModel:
    def __init__(self, checker: RouteChecker, weights, *, actions=None, acquired=(), allow_empty=False):
        self.model = m = cp_model.CpModel()
        nodes = checker.graphs.causality.nodes
        self.actions = actions = list(actions_for(checker) if actions is None else actions)
        self.endings = {k[1]: m.new_bool_var(k[1]) for k, row in nodes(data=True)
                        if k[0] == "ending" and row.get("eligible", True)}
        m.add_exactly_one(self.endings.values())
        events = sorted({a.event for a in actions})
        counts = Counter(nodes["event", e]["storyId"] for e in events)
        # One occurrence per story event. No fixed number of stops.
        n = max(counts.values(), default=1)
        self.slots = [[m.new_bool_var(f"x_{i}_{j}") for j in range(len(actions))]
                      for i in range(n)]
        active = [m.new_bool_var("active") for _ in range(n)]
        if not allow_empty:
            m.add(active[0] == 1)
        self.signature = []
        for i, row in enumerate(self.slots):
            m.add(sum(row) == active[i])
            if i:
                m.add(active[i] <= active[i-1])
            code = m.new_int_var(0, len(actions), "action")
            m.add(code == sum(j * x for j, x in enumerate(row, 1)))
            self.signature.append(code)

        occurrences = defaultdict(list)
        outputs = defaultdict(list)
        features = defaultdict(list)
        for i, row in enumerate(self.slots, 1):
            for a, x in zip(actions, row):
                occurrences[a.event].append((i, x))
                grants = a.grants if a.grants is not None else nodes["event", a.event]["producesFactIds"]
                for fact in grants:
                    outputs[a.event, fact].append((i, x))
                for feature in sorted(a.features):
                    features[feature].append(x)
        selected, positions = {}, {}
        for event, terms in occurrences.items():
            selected[event] = m.new_bool_var(event)
            m.add(sum(x for _, x in terms) == selected[event])
            positions[event] = m.new_int_var(1, n + 1, "pos_" + event)
            m.add(positions[event] == sum(i*x for i, x in terms) + (n+1)*(1-selected[event]))
        # A substitute can be authorized for only a subset of an event's outputs.
        producers = defaultdict(list)
        for (event, fact), terms in outputs.items():
            position = positions[event]
            if len(terms) != len(occurrences[event]):
                position = m.new_int_var(1, n + 1, "grant_" + fact)
                m.add(position == n + 1 + sum((i - n - 1) * x for i, x in terms))
            producers[fact].append(position)
        self.positions = positions
        self.first = _causality(m, nodes, positions, selected, self.endings, n + 1, producers, acquired)
        self.starts, self.walk, self.elapsed = _schedule(m, checker, actions, self.slots, active)
        # Different partitions of consecutive tasks at the same place are
        # scheduling alternatives, not distinct recommendations.
        self.signature.extend(self.endings.values())

        reward = []
        for (kind, key), flags in features.items():
            covered = m.new_bool_var(kind + "_" + key)
            m.add_max_equality(covered, flags)
            reward.append(weights[kind] * covered)
        self.score = sum(reward) - weights["walk"] * self.walk
        m.maximize(SCALE * self.score - self.elapsed)

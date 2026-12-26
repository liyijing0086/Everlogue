"""Constrained suffix edits on the T1 position model. No progress writes."""

from collections import Counter, defaultdict
from dataclasses import dataclass, replace
from itertools import combinations

from backend.content.schema import Substitution
from backend.planner.joint import JointModel, SCALE, _require, actions_for
from backend.planner.solver import Weights


@dataclass(frozen=True)
class Move:
    source: str
    kind: str
    rule: Substitution | None = None


def options(checker, gaps, work, ending_id, obligations):
    """Every action needs an original instance and a permitted way to change it."""
    nodes = checker.graphs.causality.nodes
    instances = gaps["instances"]
    completed = set(gaps["completedTaskInstanceIds"])
    past = {instances[k]["eventId"] for k in completed}
    skipped = {v["placeId"] for v in instances.values() if v["stopId"] in work.skipStopIds}
    refused = {(instances[k]["eventId"], instances[k]["taskId"])
               for k in work.refusedTaskInstanceIds}
    consumers = [nodes["ending", ending_id]["requiresAny"], *obligations.values()]
    consumers.extend(nodes["event", item["eventId"]]["requiresAny"]
                     for k, item in instances.items() if k not in completed)
    seed = set(gaps["initialFactIds"]) | set(gaps["acquiredFactIds"])
    targets = defaultdict(list)
    for a in actions_for(checker):
        event = nodes["event", a.event]
        if (event["storyId"] != gaps["storyId"] or a.event in past
                or (a.event, a.task) in refused):
            continue
        if past.intersection(event["excludesEventIds"]) or any(
                a.event in nodes["event", key]["excludesEventIds"] for key in past):
            continue
        targets[a.task].append(replace(a, features=frozenset()))

    for key, old in instances.items():
        if key in completed:
            continue
        if key not in work.refusedTaskInstanceIds:
            for action in targets[old["taskId"]]:
                if action.event != old["eventId"]:
                    continue
                if action.place == old["placeId"]:
                    if old["stopId"] not in work.skipStopIds:
                        yield action, Move(key, "KEEP")
                elif action.place not in skipped:
                    yield action, Move(key, "RELOCATE")

        # A shared template can belong to unrelated events. Match the source
        # instance's evidence or an explicit alternative for the same consumer.
        offered = set(nodes["event", old["eventId"]]["producesFactIds"])
        alternatives = offered.copy()
        for groups in consumers:
            for group in groups:
                if offered.intersection(group):
                    for other in groups:
                        if other != group:
                            alternatives.update(other)
        for raw in nodes["task", old["taskId"]]["substitutions"]:
            rule = Substitution.model_validate(raw)
            if (rule.substituteTaskId == old["taskId"]
                    or not (alternatives - seed).intersection(rule.factIds)):
                continue
            for action in targets[rule.substituteTaskId]:
                event = nodes["event", action.event]
                if action.place in skipped or not set(rule.factIds) <= set(event["producesFactIds"]):
                    continue
                if any(nodes["fact", f]["acquisition"] == "CHOICE" for f in rule.factIds):
                    continue
                if any(("fact", f) not in nodes or nodes["fact", f]["storyId"] != gaps["storyId"]
                       for group in rule.requiresAny for f in group):
                    continue
                yield replace(action, grants=tuple(rule.factIds), extra_minutes=rule.extraMinutes), Move(
                    key, "SUBSTITUTE", rule)


class RepairModel:
    def __init__(self, checker, gaps, work, ending_id, obligations):
        pairs = list(options(checker, gaps, work, ending_id, obligations))
        self.moves = [move for _, move in pairs]
        self.joint = joint = JointModel(
            checker, vars(Weights()), actions=[a for a, _ in pairs],
            acquired=set(gaps["acquiredFactIds"]), allow_empty=True)
        m = joint.model
        m.add(joint.endings[ending_id] == 1)
        n = len(joint.slots)
        for groups in obligations.values():
            _require(m, 1, groups, joint.first, n + 1)

        self.original = {key: item for key, item in gaps["instances"].items()
                         if key not in gaps["completedTaskInstanceIds"]}
        self.kept = {k for k, old in self.original.items()
                     if old["stopId"] not in work.skipStopIds and k not in work.refusedTaskInstanceIds}
        self.visits = {v["stopId"]: v["placeId"] for k, v in self.original.items() if k in self.kept}
        occurrences = defaultdict(list)
        arrivals = defaultdict(list)
        edits = []
        for i, row in enumerate(joint.slots, 1):
            sites = defaultdict(list)
            for action, move, flag in zip(joint.actions, self.moves, row):
                occurrences[move.source].append((i, flag))
                sites[action.place].append(flag)
                if move.rule:
                    _require(m, flag, move.rule.requiresAny, joint.first, i)
                if move.kind != "KEEP":
                    edits.append(flag)
            for place, terms in sites.items():
                arrival = m.new_bool_var("arrival")
                m.add_min_equality(arrival, [joint.starts[i-1], sum(terms)])
                arrivals[place].append(arrival)

        # A source can be kept, moved, replaced or dropped, never spent twice.
        positions = {}
        for key in self.original:
            terms = occurrences[key]
            used = m.new_bool_var("used")
            m.add(used == sum(flag for _, flag in terms))
            if key in self.kept:
                edits.append(1 - used)
                positions[key] = (used, sum(i * flag for i, flag in terms))

        inversions = []
        for (u, a), (v, b) in combinations(positions.values(), 2):
            reversed_pair = m.new_bool_var("reversed")
            m.add(reversed_pair <= u)
            m.add(reversed_pair <= v)
            m.add(a > b).only_enforce_if(reversed_pair)
            m.add(a < b).only_enforce_if(u, v, ~reversed_pair)
            inversions.append(reversed_pair)

        # Count added and removed visits with multiplicity, even on a return trip.
        old = Counter(self.visits.values())
        changes = []
        for place in sorted(set(old) | set(arrivals)):
            delta = m.new_int_var(0, max(n, old[place]), "visit_delta")
            m.add_abs_equality(delta, sum(arrivals[place]) - old[place])
            changes.append(delta)
        self.costs = [sum(changes), sum(edits), sum(inversions), joint.elapsed]
        # Mixed radix: one higher-priority edit dominates every possible suffix.
        cost = sum(changes) * (len(self.original) + 1) + sum(edits)
        cost = cost * (len(inversions) + 1) + sum(inversions)
        m.minimize(cost * SCALE + joint.elapsed)

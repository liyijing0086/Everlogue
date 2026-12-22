"""Independent replay of a proposed route. No solver, service or progress writes."""

from datetime import timedelta, timezone
from pathlib import Path

from backend.content.causality import satisfied_group
from backend.content.geography import GeographicPlace, minute_of_day
from backend.content.reader import DEFAULT_ROOT
from backend.models.planning import PlanRequest, Proposal, ReplanRequest, Route
from .graphs import build_graphs


def _failure(code, **details):
    return dict(valid=False, code=code, **details)


def _missing(groups, known):
    return [[key for key in group if key not in known] for group in groups]


class RouteChecker:
    """Reuse one request-specific graph for multiple independent candidate checks."""

    def __init__(self, request: PlanRequest | ReplanRequest, root: Path = DEFAULT_ROOT, *,
                 capabilities: set[str] | None = None,
                 included_tasks: frozenset[tuple[str, str]] = frozenset()):
        self.replan = request if isinstance(request, ReplanRequest) else None
        self.plan = self.replan.snapshot.request if self.replan else request
        self.graphs = build_graphs(root, theme=self.plan.themeId, role=self.plan.roleId,
                                   capabilities=capabilities)
        # Trusted (place, task) pairs whose activity is included in the dwell.
        self.included_tasks = included_tasks
        self.places = {
            key: GeographicPlace.model_validate({k: v for k, v in row.items()
                                                 if k in GeographicPlace.model_fields})
            for key, row in self.graphs.geography.nodes(data=True) if row["usable"]
        }

    def check_proposal(self, proposal: Proposal) -> dict:
        if proposal.base != self.plan.base:
            return _failure("STALE_VERSION")
        if proposal.operation != ("REPLAN" if self.replan else "PLAN"):
            return _failure("WRONG_OPERATION")
        report = self.check(proposal.remainingRoute, proposal.endingId)
        if not report["valid"]:
            return report
        if proposal.preview.totalMinutes != report["totalMinutes"]:
            return _failure("TOTAL_MISMATCH", totalMinutes=report["totalMinutes"],
                            endPlaceId=self.plan.endPlaceId)
        if set(proposal.projectedFactIds) != set(report["projectedFactIds"]):
            return _failure("PROJECTION_MISMATCH", projectedFactIds=report["projectedFactIds"])
        return report

    def check(self, route: Route, ending_id: str) -> dict:
        repair = self.replan
        here = repair.currentPlaceId if repair else self.plan.startPlaceId
        end = self.plan.endPlaceId
        budget = repair.remainingMinutes if repair else self.plan.budgetMinutes
        clock = repair.currentTime if repair else self.plan.startTime
        local = clock.astimezone(timezone(timedelta(hours=8)))
        start = local.hour * 60 + local.minute
        # While the clock has a fractional minute, test closing against the
        # next whole minute. Waiting until an opening realigns the clock.
        fraction = int(bool(local.second or local.microsecond))
        day_limit = 1440 - start - fraction
        for place in (here, end):
            if place not in self.places:
                return _failure("INVALID_PLACE", placeId=place)
        nodes = self.graphs.causality.nodes
        ending = nodes.get(("ending", ending_id))
        if ending is None:
            return _failure("UNKNOWN_ENDING", endingId=ending_id)
        if not ending.get("eligible", True):
            return _failure("INELIGIBLE_ENDING", endingId=ending_id)
        story = ending["storyId"]
        known = {key[1] for key, row in nodes(data=True)
                 if key[0] == "fact" and row["storyId"] == story and row["initial"]}
        done = set()
        blocked_instances = set()
        if repair:
            snapshot = repair.snapshot
            known.update(snapshot.acquiredFactIds)
            blocked_instances.update(snapshot.completedTaskInstanceIds)
            done.update(t.eventId for s in snapshot.route.stops for t in s.tasks
                        if t.taskInstanceId in blocked_instances)
            for key in sorted(done):
                history = nodes.get(("event", key))
                if history is None or history["storyId"] != story:
                    return _failure("INVALID_HISTORY", eventId=key)
            blocked_instances.update(repair.refusedTaskInstanceIds)
        initial = known.copy()
        elapsed = 0
        trace = []
        for stop in route.stops:
            place = stop.placeId
            at = dict(stopId=stop.stopId, placeId=place)
            if repair and stop.stopId in repair.skipStopIds:
                return _failure("SKIPPED_STOP", **at)
            if place not in self.places:
                return _failure("INVALID_PLACE", **at)
            walk = self._walk(here, place)
            if walk is None:
                return _failure("NO_WALK", fromPlaceId=here, **at)
            arrival = start + elapsed + walk + fraction
            minutes = included = 0
            for task in stop.tasks:
                event_id = task.eventId
                where = dict(**at, eventId=event_id, taskInstanceId=task.taskInstanceId)
                if task.taskInstanceId in blocked_instances:
                    return _failure("BLOCKED_INSTANCE", **where)
                allowed = self.graphs.by_event.get(event_id, {}).get(place, ())
                if task.taskId not in allowed:
                    return _failure("INVALID_BINDING", taskId=task.taskId, **where)
                event = nodes["event", event_id]
                if event["storyId"] != story:
                    return _failure("WRONG_STORY", **where)
                conflicts = set(event["excludesEventIds"]) & done
                conflicts.update(key for key in done
                                 if event_id in nodes["event", key]["excludesEventIds"])
                if conflicts:
                    return _failure("EXCLUSIVE_EVENTS", conflicts=sorted(conflicts), **where)
                groups = event["requiresAny"]
                if satisfied_group(groups, known) is None:
                    return _failure("CAUSAL_GAP", missingByGroup=_missing(groups, known), **where)
                duration = nodes["task", task.taskId]["estimatedMinutes"]
                minutes += duration
                if (place, task.taskId) in self.included_tasks:
                    included += duration
                done.add(event_id)
                known.update(event["producesFactIds"])

            location = self.places[place]
            overlap = min(location.visitMinutes, included)
            slot = location.earliest_visit(arrival, minutes - overlap) if arrival < 1440 else None
            if slot is None:
                return _failure("NO_WINDOW", arrivalMinute=arrival,
                                requiredMinutes=location.visitMinutes + minutes - overlap, **at)
            wait = slot.wait_minutes
            if fraction and any(slot.start_minute == minute_of_day(w.opensAt)
                                for w in location.windows()):
                wait += 1
                fraction = 0
                day_limit = 1440 - start
            elapsed = slot.end_minute - start - fraction
            trace.append(dict(**at, walkMinutes=walk, waitMinutes=wait,
                              visitMinutes=location.visitMinutes, taskMinutes=minutes,
                              overlapMinutes=overlap, elapsedMinutes=elapsed))
            here = place

        final = self._walk(here, end)
        if final is None:
            return _failure("NO_END_WALK", fromPlaceId=here, endPlaceId=end)
        total = elapsed + final
        if total > budget or total > day_limit:
            limit = min(budget, day_limit)
            return _failure("BUDGET_EXCEEDED" if limit == budget else "DAY_EXCEEDED",
                            stopId=next((s["stopId"] for s in trace if s["elapsedMinutes"] > limit), None),
                            endPlaceId=end, totalMinutes=total, overMinutes=total - limit)
        groups = ending["requiresAny"]
        if satisfied_group(groups, known) is None:
            return _failure("NO_LEGAL_ENDING", endingId=ending_id,
                            missingByGroup=_missing(groups, known))
        return dict(valid=True, stops=trace, endPlaceId=end, endWalkMinutes=final,
                    totalMinutes=total, projectedFactIds=sorted(known - initial), endingId=ending_id)

    def _walk(self, source, target):
        if source == target:
            return 0
        return self.graphs.geography.get_edge_data(source, target, default={}).get("minutes")

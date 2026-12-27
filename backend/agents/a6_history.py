"""Read-only projections for a trusted TripService bridge. Never deserialize phone HTTP inputs here."""
from dataclasses import dataclass
from .t3_context import History


@dataclass(frozen=True)
class Confirmed:
    trip: str
    plan: int
    state: int
    facts: frozenset[str]
    choices: tuple[tuple[str, str], ...]
    completed: frozenset[str]
    # Ordered remaining bindings. Keep instance identity, not only the task template.
    remaining: tuple[tuple[str, str, str], ...]


def project(current: Confirmed, previous: Confirmed | None, *, approved, grants, revoked):
    """Approved is a trusted map of public-safe short summaries, never the evidence payload."""
    if not 1 <= current.plan <= current.state:
        raise ValueError("STALE_VERSION")
    if previous is not None:
        if (previous.trip != current.trip or current.plan < previous.plan
                or current.state < previous.state or current != previous and current.state == previous.state):
            raise ValueError("STALE_VERSION")
        if not (set(previous.choices) <= set(current.choices) and previous.completed <= current.completed):
            raise ValueError("HISTORY_CONTRADICTION")
    if len(dict(current.choices)) != len(current.choices):
        raise ValueError("COMMAND_CONFLICT")
    allowed = set(approved) - set(revoked)
    groups = dict(factIds=sorted(current.facts & allowed),
                  choiceIds=sorted({v for _, v in current.choices} & allowed),
                  completedIds=sorted(current.completed & allowed))
    summaries = {i: approved[i] for values in groups.values() for i in values}
    disclosed = {actor: {key: [i for i in values if i in ids] for key, values in groups.items()}
                 for actor, ids in grants.items()}
    old = previous.remaining if previous else ()
    # Return affected future instances only. Recheck authorization on every projection.
    changed = [row[0] for n, row in enumerate(current.remaining)
               if old[:n+1] != current.remaining[:n+1] or revoked]
    return History(tuple(groups["factIds"]), tuple(groups["choiceIds"]),
                   tuple(groups["completedIds"]), disclosed, summaries), changed

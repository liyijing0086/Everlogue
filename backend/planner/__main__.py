"""Print graph coverage and optional event evidence as JSON."""

import argparse
from collections import Counter
import json
from pathlib import Path

from backend.content.reader import DEFAULT_ROOT
from .graphs import build_graphs


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    for name in ("theme", "role", "start", "event"):
        parser.add_argument("--" + name)
    parser.add_argument("--capabilities", nargs="*")
    args = parser.parse_args()
    graphs = build_graphs(args.root, theme=args.theme, role=args.role, start=args.start,
                          capabilities=None if args.capabilities is None else set(args.capabilities))
    counts = Counter(node[0] for node in graphs.causality)
    preview = graphs.preview.get("byEvent", {})
    result = {
        "places": len(graphs.geography), "walkEdges": graphs.geography.number_of_edges(),
        "nodes": {k: counts[k] for k in ("task", "event", "fact", "ending", "all")},
        "mappedEvents": sum(map(bool, graphs.by_event.values())),
        "diagnostics": graphs.diagnostics,
        "previewOnly": graphs.preview.get("counts", {}) | {"matchedEvents": len(preview)},
    }
    if args.event:
        result["eventId"] = args.event
        result["taskIdsByPlace"] = graphs.by_event.get(args.event, {})
        result["previewTaskIdsByPlace"] = preview.get(args.event, {})
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()

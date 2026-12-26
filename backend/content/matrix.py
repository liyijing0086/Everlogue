"""Read-only, entry-to-entry directed walking matrix and field review report."""

import argparse
from collections import Counter
from dataclasses import asdict
from itertools import permutations
import json
from pathlib import Path

from backend.models.planning import WalkEdge

from .reader import DEFAULT_ROOT, FORMAL_MAXIMUM, TARGETS, Content, Issue
from .schema import SurveyLocation


def load_geography(root: Path) -> Content:
    """Use the same source validators without requiring unrelated content tables."""
    content = Content(root)
    content.load_table("places", "placeId", SurveyLocation)
    for row in content.rows["places"]:
        if row.data is not None:
            content.check_status("places", row)
    for row in content.rows["walkEdges"]:
        content.check_status("walkEdges", row)
        content.check_links("walkEdges", row)
    content.propagate()
    return content


def build_matrix(root: Path = DEFAULT_ROOT, mode: str = "dev") -> dict:
    if mode not in ("dev", "release"):
        raise ValueError("expected dev or release")
    content = load_geography(root)
    places = content.index["places"]
    edges = content.index["walkEdges"]
    ids = sorted(places)
    issues = list(content.issues)
    n = len(ids)
    total = n * (n - 1)
    if not TARGETS["places"] <= n <= FORMAL_MAXIMUM:
        issues.append(Issue("gap", "places.json", "-", "places", f"已索引 {n} 个地点",
                            "通用库支持 6～10 个地点，经典西湖版另核十站 ID"))

    # Reject malformed inputs as a whole. Never shrink the matrix silently after
    # dropping a bad row, or resolve a duplicate direction by choosing one cost.
    valid = not any(issue.severity == "error" for issue in issues)
    if not valid:
        return dict(mode=mode, passed=False, ready=False, coverage=None, minutes=None,
                    places=[], walkEdges=[], review=[asdict(issue) for issue in issues])

    minutes = {src: {dst: None for dst in ids} for src in ids}
    directions = []
    sources = Counter()
    usable = 0
    for src, dst in permutations(ids, 2):
        key = f"{src}:{dst}"
        row = edges.get(key)
        if row is None:
            # Only the report gets a placeholder. The input is never rewritten.
            edge = WalkEdge(fromPlaceId=src, toPlaceId=dst, minutes=None,
                            source="PENDING", evidence=None)
            issues.append(Issue("gap", "places.json", key, f"{places[src].path}.walkEdges",
                                "缺少该方向记录", "按两个入口单独核实该方向，记录分钟和依据"))
            sources["MISSING"] += 1
        else:
            edge = row.data
            sources[edge.source] += 1
            if row.state == "usable" and edge.verified_minutes is not None:
                minutes[src][dst] = edge.verified_minutes
                usable += 1
        directions.append(edge.model_dump())

    checked = sources["MEASURED"] + sources["APPROVED"] + sources["UNREACHABLE"]
    coverage = dict(
        placeCount=n, expected=total, recorded=total - sources["MISSING"],
        missing=sources["MISSING"], measured=sources["MEASURED"],
        approved=sources["APPROVED"], estimated=sources["ESTIMATED"],
        pending=sources["PENDING"], unreachable=sources["UNREACHABLE"],
        verified=checked, usable=usable,
        verifiedRatio=checked / total if total else None,
    )
    # Each output place carries its own entrance and coordinate reference system.
    locations = []
    for key in ids:
        row = places[key]
        place = row.data
        info = place.model_dump(mode="json", include={
            "placeId", "displayName", "entrance", "coordinateStatus", "latitude", "longitude",
            "coordinateSystem", "triggerRadiusMeters", "openingHours", "visitMinutes",
            "restrictions", "sourceUrls", "sourceGap",
        })
        info["openingWindows"] = [window.model_dump() for window in place.windows()]
        info["usable"] = row.state == "usable"
        locations.append(info)
    ready = not issues and checked == total
    return dict(mode=mode, passed=mode == "dev" or ready, ready=ready, coverage=coverage,
                minutes=minutes, places=locations, walkEdges=directions,
                review=[asdict(issue) for issue in issues])


def main():
    parser = argparse.ArgumentParser(description="生成入口间有向步行矩阵、覆盖报告与复核清单")
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT, help="包含 places.json 的目录")
    parser.add_argument("--mode", choices=["dev", "release"], default="dev")
    args = parser.parse_args()
    report = build_matrix(args.root, args.mode)
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

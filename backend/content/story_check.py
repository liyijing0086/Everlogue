"""Inspect causal rules without requiring the other six authoring files."""

import argparse
from collections import Counter
from dataclasses import asdict
import json
from pathlib import Path

from .reader import DEFAULT_ROOT, TARGETS, Content, Issue
from .schema import StoryDraft


def check_stories(root: Path = DEFAULT_ROOT) -> dict:
    content = Content(root)
    content.load_table("stories", "storyId", StoryDraft)
    content.check_reachability()
    counts = {}
    for table in ("facts", "events", "endingRules"):
        counts[table] = {"target": TARGETS[table], "actual": len(content.rows[table])}
        if len(content.rows[table]) < TARGETS[table]:
            content.issues.append(Issue("gap", "stories.json", "-", table,
                                        "数量未达正式目标", "待内容确认后补充规则"))
    statuses = Counter(goal["status"] for story in content.story_reports.values()
                       for goal in story["endings"].values())
    # A malformed reference prevents analysis of that story. Do not silently
    # omit the affected ending IDs or claim an infeasibility proof.
    skipped = [
        {"storyId": row.key, "endingId": end.endingId, "reason": "INVALID_INPUT"}
        for row in content.rows["stories"]
        if row.data is not None and row.key not in content.story_reports
        for end in row.data.endingRules
    ]
    statuses["UNKNOWN"] += len(skipped)
    unknown = statuses["UNKNOWN"] or any(
        goal["status"] == "UNKNOWN" for story in content.story_reports.values()
        for goal in story["events"].values()
    )
    return {
        "passed": not unknown and not any(i.severity == "error" for i in content.issues),
        "timeFeasibility": "NOT_CHECKED",
        "counts": counts,
        "endingStatus": {s: statuses[s] for s in ("REACHABLE", "UNREACHABLE", "UNKNOWN")},
        "stories": content.story_reports,
        "skippedEndings": skipped,
        "issues": [asdict(issue) for issue in content.issues],
    }


def main():
    parser = argparse.ArgumentParser(description="只读分析故事内的事实、事件、结局和互斥条件")
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT, help="含 stories.json 的目录")
    report = check_stories(parser.parse_args().root)
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

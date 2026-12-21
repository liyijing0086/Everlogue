"""Print the P1.4 task inventory, dependency gaps and component issues as JSON."""

import argparse
from dataclasses import asdict
import json
from pathlib import Path

from .reader import DEFAULT_ROOT, load_content
from .task_rules import COMPONENTS


def check_tasks(root: Path = DEFAULT_ROOT, mode: str = "dev") -> dict:
    content = load_content(root)
    report = content.report(mode)
    report["components"] = COMPONENTS
    report["missingComponents"] = content.missing_components
    report["referenceIssues"] = [asdict(issue) for issue in content.reference_issues]
    report["tasks"] = [
        dict(taskId=row.key, state=row.state, taskType=row.data.taskType,
             resultType=row.data.resultType, estimatedMinutes=row.data.estimatedMinutes,
             placeIds=row.data.placeIds, roleIds=row.data.roleIds,
             completion=row.data.completion,
             events=[dict(eventId=e.key, producesFactIds=e.data.producesFactIds)
                     for e in content.rows["events"] if row.key in e.data.taskIds])
        for row in content.rows["tasks"] if row.data is not None
    ]
    report["substitutions"] = [
        dict(taskId=row.key.split(":")[0], state=row.state, **row.data.model_dump())
        for row in content.rows["substitutions"]
    ]
    return report


def main():
    parser = argparse.ArgumentParser(description="任务、组件、替代关系及全量数据缺口")
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    parser.add_argument("--mode", choices=["dev", "release"], default="dev")
    args = parser.parse_args()
    report = check_tasks(args.root, args.mode)
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

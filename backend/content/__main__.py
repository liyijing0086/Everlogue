"""Run from the repository root with python -m backend.content."""

import argparse
import json
from pathlib import Path

from .reader import DEFAULT_ROOT, check_candidates, load_content


def main():
    parser = argparse.ArgumentParser(description="只读核对西湖内容源")
    inputs = parser.add_mutually_exclusive_group()
    inputs.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    inputs.add_argument("--candidates", type=Path, help="只检查指定调研清单，独立于正式库")
    parser.add_argument("--mode", choices=["dev", "release"], default="dev")
    parser.add_argument("--json", action="store_true", help="输出完整 JSON 报告")
    args = parser.parse_args()
    if args.candidates is not None:
        if args.mode == "release":
            parser.error("候选清单不能用于发布，请对正式七表运行 --mode release")
        report = check_candidates(args.candidates)
    else:
        report = load_content(args.root).report(args.mode)
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        print("类别                目标  实际  可用  待核  无效  缺失")
        for name, row in report["counts"].items():
            nums = " ".join(f"{str(v) if v is not None else '-':>5}" for v in row.values())
            print(f"{name:18} {nums}")
        for issue in report["issues"]:
            print("[{severity}] {file} {recordId} {field} | {reason} | {fix}".format(**issue))
        print(report["mode"], "PASS" if report["passed"] else "FAIL")
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

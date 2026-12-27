"""Print comparable P7.3 fingerprints from the repository root."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess


def fingerprint(*roots):
    names = subprocess.check_output(
        ["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard", "--", *roots]
    ).decode().split("\0")
    digest = hashlib.sha256()
    count = 0
    for name in sorted(set(names)):
        path = Path(name)
        if not path.is_file() or path.suffix not in {
            ".py", ".json", ".txt", ".kt", ".kts", ".xml", ".toml", ".properties"
        }:
            continue
        data = path.read_bytes().replace(b"\r\n", b"\n")
        digest.update(name.encode() + b"\0" + hashlib.sha256(data).digest())
        count += 1
    if not count:
        raise ValueError(roots)
    return dict(files=count, sha256=digest.hexdigest())


def candidate():
    apk = Path("app/build/outputs/apk")
    return dict(
        base=subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip(),
        backend=fingerprint("backend"),
        content=fingerprint("west-lake-content"),
        interface=fingerprint("docs/phase-0/interfaces.json"),
        review=fingerprint("docs/P35-A-review/02-substitution-review.json"),
        android=fingerprint("app/src", "app/build.gradle.kts", "build.gradle.kts", "gradle"),
        packages={name: hashlib.sha256((apk/name).read_bytes()).hexdigest()
                  for name in ("debug/app-debug.apk", "androidTest/debug/app-debug-androidTest.apk")},
    )


def differences(expected, actual):
    # HEAD identifies the source baseline. A later commit containing this
    # manifest necessarily has a different HEAD even with identical inputs.
    return sorted(key for key in (expected.keys() | actual.keys()) - {"base"}
                  if expected.get(key) != actual.get(key))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", type=Path, help="Compare all tracked groups and both APKs")
    args = parser.parse_args()
    try:
        current = candidate()
        if args.check is None:
            print(json.dumps(current, indent=2))
        else:
            reference = json.loads(args.check.read_bytes())
            if not isinstance(reference, dict) or not reference.get("base"):
                parser.error("Missing candidate baseline")
            changed = differences(reference, current)
            print(json.dumps(dict(expectedBase=reference["base"], currentBase=current["base"],
                                  mismatches=changed), indent=2))
            raise SystemExit(int(bool(changed)))
    except (OSError, ValueError, subprocess.CalledProcessError) as exc:
        parser.error(f"Cannot verify candidate: {exc}")

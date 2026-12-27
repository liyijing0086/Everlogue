"""Read-only AB3 preflight. Success still requires human review and formal T2."""
import asyncio
from collections import Counter, defaultdict
import json
import re
from itertools import permutations
from pathlib import Path

import httpx
from pydantic import ValidationError

from backend.api.plan import plan_source
from backend.content.matrix import build_matrix
from backend.content.reader import asset_notice
from backend.content.story_check import check_stories
from backend.content.task_check import check_tasks
from backend.models.planning import WalkEdge
from backend.services.knowledge.catalogue import load
from backend.services.knowledge.check_content import check


def issue_summary(issues):
    groups = defaultdict(Counter)
    notices = 0
    for issue in issues:
        field = re.sub(r"\[\d+\]", "", issue["field"]).lstrip(".")
        groups[issue["severity"]][issue["file"] + ":" + field] += 1
        notices += asset_notice(issue["severity"], issue["file"])
    return dict(planningBlockers=len(issues) - notices, assetNotices=notices, groups=dict(groups))


def missing_geography(data):
    stations = {s["placeId"] for s in data["stations"]}
    places = {p["placeId"] for p in data["places"]}
    edges = set()
    seen = Counter()
    for place in data["places"]:
        for raw in place.get("walkEdges", []):
            if not isinstance(raw, dict) or not isinstance(raw.get("toPlaceId"), str):
                continue
            pair = place["placeId"], raw["toPlaceId"]
            seen[pair] += 1
            try:
                edge = WalkEdge.model_validate(raw)
            except ValidationError:
                continue
            if edge.fromPlaceId == pair[0] and (edge.verified_minutes is not None or edge.source == "UNREACHABLE"):
                edges.add(pair)
    edges = {pair for pair in edges if seen[pair] == 1}
    return sorted(stations ^ places), sorted(set(permutations(stations, 2)) - edges)


def binding_gaps(data, story_reports):
    """Require shared IDs and authorized bindings, not just matching totals."""
    tasks, linked = defaultdict(list), defaultdict(list)
    for task in data["tasks"] + data.get("interactions", []):
        tasks[task["taskId"]].append(task)
    for link in data["taskLinks"]:
        linked[link["taskId"]].append(link)
    gaps = {}
    for key in sorted(tasks.keys() | linked.keys()):
        if len(tasks[key]) > 1:
            gaps[key] = "DUPLICATE_TEMPLATE"
        elif not tasks[key]:
            gaps[key] = "NO_TEMPLATE"
        elif len(linked[key]) != 1:
            gaps[key] = "DUPLICATE_TASK_LINK" if linked[key] else "NO_TASK_LINK"
        else:
            task, link = tasks[key][0], linked[key][0]
            judgment = link.get("adjudication")
            if set(task.get("roleIds", [])) != set(link["roleIds"]):
                gaps[key] = "ROLE_MISMATCH"
            elif task.get("integration") == "CONTENT_ONLY":
                gaps[key] = "COMPONENT_PENDING"
            elif (not isinstance(judgment, str) or not judgment.strip()
                  or judgment.strip() == "AWAITING_B" or judgment != task.get("completion")):
                gaps[key] = "NO_ADJUDICATION"

    authored = {e["eventId"]: e for e in data["events"]}
    allowed = {s["storyId"]: s["endingIds"] for s in data["storyLinks"]}
    bound, reachable = set(), set()
    for sid, story in story_reports.items():
        for key, event in story["events"].items():
            original = authored.get(key)
            if (original and sid in original["storyIds"]
                    and set(event["taskIds"]) <= set(original["taskIds"])
                    and set(event["placeIds"]) <= set(original["placeIds"])
                    and event["status"] == "REACHABLE"):
                bound.add(key)
            else:
                gaps[key] = "INVALID_EVENT_BINDING"
        for key, rule in story["endings"].items():
            if key in allowed.get(sid, []) and rule["status"] == "REACHABLE":
                reachable.add(key)
            else:
                gaps[key] = "INVALID_ENDING_BINDING"
    return dict(bindingErrors=gaps, missingEvents=sorted(authored.keys() - bound),
                missingEndings=sorted({e["endingId"] for e in data["endings"]} - reachable))


async def probe_pair(client, request):
    from uuid import uuid4

    selection = dict(theme=request["themeId"], role=request["roleId"],
                     start=request["startPlaceId"], end=request["endPlaceId"],
                     startTime=request["startTime"], minutes=request["budgetMinutes"],
                     preferences=request.get("preferences", []))
    plan = await client.post("/plan", json=request)
    preview = await client.post("/a4/v2/preview", json=selection,
                                headers={"X-A4-Session": uuid4().hex})
    body, view = plan.json(), preview.json()
    status = body.get("status") or body.get("error", {}).get("code")
    consistent = plan.status_code == preview.status_code
    if plan.status_code == 200:
        route = body["candidate"]["preview"]
        consistent = consistent and bool(view.get("candidateRef")) and all(
            view.get(key) == route[key] for key in ("totalMinutes", "placeIdsInOrder"))
    else:
        consistent = consistent and status is not None and status == view.get("code")
    return dict(theme=selection["theme"], role=selection["role"], http=plan.status_code,
                status=status, previewHttp=preview.status_code, previewCode=view.get("code"),
                consistent=consistent)


async def audit():
    from backend.joint_api import app

    source = plan_source()
    data = load(source.root)
    inventory = check(data)
    mismatch, missing = missing_geography(data)
    tasks = check_tasks(source.root, "release")
    matrix = build_matrix(source.root, "release")
    story = check_stories(source.root)
    links = binding_gaps(data, story["stories"])
    fixture = Path(__file__).resolve().parents[1] / "tests/fixtures/p04/plan.json"
    request = json.loads(fixture.read_bytes())["success"]["request"]
    request["base"].update(scenePackId=source.pack_id, scenePackVersion=source.version)
    request.update(startPlaceId="duanqiao", endPlaceId="qingbo_gate", budgetMinutes=120)
    probes = []
    async with httpx.AsyncClient(transport=httpx.ASGITransport(app=app),
                                 base_url="http://local") as client:
        for theme in data["themes"]:
            for role in theme["playableCharacterIds"]:
                request.update(themeId=theme["themeId"], roleId=role)
                probes.append(await probe_pair(client, request))
    ready = (tasks["passed"] and matrix["ready"] and matrix["passed"] and story["passed"]
             and not any(links.values())
             and len(data["stations"]) == 10 and not mismatch and not missing
             and any(p["http"] == 200 for p in probes)
             and all(p["consistent"] and p["http"] in (200, 409) for p in probes))
    return dict(preflightPassed=ready, inventory=inventory, placeIdMismatch=mismatch,
                missingDirections=missing, matrixReady=matrix["ready"], coverage=matrix["coverage"],
                confirmations={rule["endingId"]: rule["requiredConfirmations"]
                               for s in data["stories"] for rule in s.get("endingRules", [])
                               if rule.get("requiredConfirmations")},
                releaseIssues=len(tasks["issues"]), issueSummary=issue_summary(tasks["issues"]),
                endingStatus=story["endingStatus"],
                probes=probes, **links)


if __name__ == "__main__":
    report = asyncio.run(audit())
    print(json.dumps(report, ensure_ascii=False, indent=2))
    raise SystemExit(0 if report["preflightPassed"] else 1)

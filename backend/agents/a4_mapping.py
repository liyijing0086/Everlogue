"""Repeatable A editorial / B executable-content crosswalk. Never writes the pack."""
from collections import Counter
import json

from backend.content.reader import DEFAULT_ROOT, load_content
from backend.content.task_rules import COMPONENTS
from backend.models.planning import Event, TaskTemplate
from backend.services.knowledge.catalogue import KEYS, load


def audit(root=DEFAULT_ROOT):
    raw = load(root)
    issues, db, external = [], {}, []
    for table, rows in raw.items():
        db[table] = {}
        for row in rows:
            key = row[KEYS[table]]
            if key in db[table]:
                issues.append(f"{table}.json {key} duplicate")
            db[table][key] = row
    tasks = db["tasks"] | db["interactions"]
    for key in db["tasks"].keys() & db["interactions"].keys():
        issues.append(f"tasks.json + interactions.json {key} duplicate")
    for group, link in [(tasks, "taskLinks"), (db["characters"], "profiles"), (db["stories"], "storyLinks")]:
        for key in group.keys() ^ db[link].keys():
            issues.append(f"{link}.json {key} unmatched")
    refs = dict(roleIds="characters", playableCharacterIds="characters", characterIds="characters",
                npcId="characters", themeId="themes", themeIds="themes", storyIds="stories",
                placeIds="stations", materialIds="culture", sourceUrls="sources", endingIds="endings",
                endings="endings", phraseIds="dialects", allowedPhraseIds="dialects", audioAssetId="assets",
                taskIds="allTasks")
    for table, rows in db.items():
        for key, row in rows.items():
            for field, target in refs.items():
                value = row.get(field)
                if not value:
                    continue
                for ref in value if isinstance(value, list) else [value]:
                    if ref not in (tasks if target == "allTasks" else db[target]):
                        if table == "dialects" and field == "sourceUrls":
                            external.append(dict(phrase=key, url=ref))
                        else:
                            issues.append(f"{table}.json {key}.{field} -> {target}/{ref}")
            if table == "culture" and row["placeId"] not in db["stations"]:
                issues.append(f"culture.json {key}.placeId -> {row['placeId']}")
    b = load_content(root)
    release = b.report("release")

    def state(table, key):
        return b.index[table][key].state if key in b.index[table] else "MISSING"

    stations = {}
    used = Counter(x["npcId"] for x in db["stations"].values())
    for key, row in db["stations"].items():
        npc = row["npcId"]
        if used[npc] != 1 or not db["characters"].get(npc, {}).get("canBeNpc"):
            issues.append(f"stations.json {key}.npcId -> {npc} invalid")
        stations[key] = dict(npc=npc, formal=state("places", key), coordinate=row["coordinateStatus"])
    for npc, row in db["characters"].items():
        if row["canBeNpc"] and not used[npc]:
            issues.append(f"characters.json {npc} no station")

    links = db["storyLinks"]
    for sid, link in links.items():
        for eid in link["endingIds"]:
            if db["endings"].get(eid, {}).get("themeId") not in link["themeIds"]:
                issues.append(f"storyLinks.json {sid}.endingIds -> {eid} theme mismatch")
        if set(link["endingIds"]) != set(db["stories"].get(sid, {}).get("endings", [])):
            issues.append(f"storyLinks.json {sid}.endingIds mismatch")
    events, used_tasks = {}, set()
    for place in db["places"].keys() - stations.keys():
        issues.append(f"places.json {place} no station")
    for key, row in db["culture"].items():
        if not row.get("sourceUrls"):
            issues.append(f"culture.json {key} no source")
    for key, row in db["events"].items():
        for sid in row["storyIds"]:
            link = links.get(sid, {})
            if not set(row["themeIds"]).intersection(link.get("themeIds", [])):
                issues.append(f"events.json {key} -> {sid} no shared theme")
    for tid, row in db["taskLinks"].items():
        for role in row["roleIds"]:
            if not db["characters"].get(role, {}).get("isPlayable"):
                issues.append(f"taskLinks.json {tid} invalid role {role}")
    for key, row in db["events"].items():
        routes = []
        for sid in row["storyIds"]:
            link = links.get(sid, {})
            for theme in row["themeIds"]:
                if theme not in link.get("themeIds", []):
                    continue
                for place in row["placeIds"]:
                    npc = stations.get(place, {}).get("npc")
                    if (place not in link["placeIds"] or npc not in row["characterIds"]
                            or npc not in link["characterIds"]):
                        continue
                    for tid in row["taskIds"]:
                        if place not in tasks.get(tid, {}).get("placeIds", []):
                            continue
                        roles = sorted(set(link["roleIds"]) &
                                       set(db["taskLinks"].get(tid, {}).get("roleIds", [])) &
                                       set(db["themes"].get(theme, {}).get("playableCharacterIds", [])))
                        if roles:
                            routes.append(dict(theme=theme, story=sid, place=place, task=tid, roles=roles))
                            used_tasks.add(tid)
        for field, name in [("themeIds", "theme"), ("storyIds", "story"), ("taskIds", "task"), ("placeIds", "place")]:
            for ref in set(row[field]) - {r[name] for r in routes}:
                issues.append(f"events.json {key}.{field} -> {ref} unreachable")
        machines = [(sid, e) for sid, story in db["stories"].items()
                    for e in story.get("events", []) if e["eventId"] == key]
        if machines and not any(sid in row["storyIds"] for sid, _ in machines):
            issues.append(f"stories.json {key} story mismatch")
        machine = machines[0][1] if machines else {}
        events[key] = dict(logicStatus=row["logicStatus"], formal=state("events", key),
                           missing=sorted(set(Event.model_fields) - machine.keys()), paths=routes,
                           **{k: row[k] for k in ("storyIds", "themeIds", "placeIds", "characterIds", "taskIds")})
    task_rows = {}
    for key, row in tasks.items():
        if key not in used_tasks:
            issues.append(f"taskLinks.json {key} unreachable")
        kind = row["taskType"]
        formal = state("tasks", key)
        task_rows[key] = dict(file="tasks.json" if key in db["tasks"] else "interactions.json",
                              kind=kind, integration=row.get("integration", "PUBLIC_TEMPLATE"),
                              adjudication=db["taskLinks"].get(key, {}).get("adjudication"),
                              places=row["placeIds"], formal=formal, component=COMPONENTS.get(kind),
                              missing=[f for f, v in TaskTemplate.model_fields.items() if v.is_required() and f not in row],
                              executable=formal == "usable" and kind in COMPONENTS and any(
                                  key in e["taskIds"] and e["formal"] == "usable" for e in events.values()))
    endings = {k: dict(theme=e["themeId"], formal=state("endingRules", k),
                       stories=[s for s, link in links.items() if k in link["endingIds"]])
               for k, e in db["endings"].items()}
    for k, e in endings.items():
        if not e["stories"]:
            issues.append(f"endings.json {k} unreachable")
    bridge = []
    for place, npc, name in [("duanqiao", "xiao_qing", "token"), ("qingbo_gate", "xu_xian", "trust"),
                             ("leifeng_pagoda", "bai_suzhen", "wish")]:
        eid, tid = "event_" + name, "task_" + name
        linked = stations.get(place, {}).get("npc") == npc and any(
            p["theme"] == "romance" and p["story"] == "bridge_meeting" and p["place"] == place
            and "scholar" in p["roles"] and p["task"] == tid for p in events.get(eid, {}).get("paths", []))
        bridge.append(dict(place=place, npc=npc, event=eid, task=tid, linked=linked))
    return dict(bridgeAudit=bridge, externalDialectSources=external, counts={k: len(v) for k, v in raw.items()}, issues=sorted(issues), stations=stations,
                tasks=task_rows, events=events, endings=endings, release=release,
                cultureSources={k: v["sourceUrls"] for k, v in db["culture"].items()},
                noSource=[k for t in ("culture", "dialects") for k, v in db[t].items() if not v["sourceUrls"]])


def render(report):
    lines = ["# A4 内容映射逐项审查", "",
             "由 python -m backend.agents.a4_mapping 生成。MISSING 表示 B 表没有对应记录。角色来自主题、故事和任务的交集。完整路径及 B 校验原文见同名 JSON。",
             "", "## A 侧引用与可达性异常", *["- " + s for s in report["issues"] or ["未发现异常"]],
             "", "缺少来源链接的条目 " + (", ".join(report["noSource"]) or "无")]

    def table(title, headings, rows):
        lines.extend(["", "## " + title, "", headings, "|".join(["---"] * len(headings.split("|")))])
        lines.extend("|".join(map(str, row)) for row in rows)

    join = ", ".join
    table("方言自带来源，未收录在 sources.json（现有规则允许）", "方言|链接",
          [(r["phrase"], r["url"]) for r in report["externalDialectSources"]])
    table("候选验收 · romance / scholar / bridge_meeting（仅查引用）", "地点|NPC|事件|任务|内容匹配",
          [list(x.values()) for x in report["bridgeAudit"]])
    table("stations.json → places.json", "驻点|NPC|坐标|B 状态",
          [(k, v["npc"], v["coordinate"], v["formal"]) for k, v in report["stations"].items()])
    table("任务与 taskLinks.json", "任务|文件|类型|内容状态|判定|B 状态|可执行|缺少模板字段",
          [(k, t["file"], t["kind"], t["integration"], t["adjudication"], t["formal"],
            t["executable"], join(t["missing"])) for k, t in report["tasks"].items()])
    table("events.json → stories.json.events", "事件|故事|地点|任务|可用身份并集|内容状态|B 状态|缺失机器字段",
          [(k, join(e["storyIds"]), join(e["placeIds"]), join(e["taskIds"]),
            join(sorted({r for p in e["paths"] for r in p["roles"]})), e["logicStatus"],
            e["formal"], join(e["missing"])) for k, e in report["events"].items()])
    table("endings.json → stories.json.endingRules", "结局|主题|故事|B 状态",
          [(k, e["theme"], join(e["stories"]), e["formal"]) for k, e in report["endings"].items()])
    lines.extend(["", "## 发布检查与交接", "", "A 核对内容、来源及任务语义，B 补正式地点、任务组件、事实与结局条件。详见 A4-integration.md。"])
    lines.extend(f"- {i['file']} {i['recordId']} {i['field']} {i['reason']}，{i['fix']}"
                 for i in report["release"]["issues"])
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    report = audit()
    target = DEFAULT_ROOT.parent / "docs" / "A4-content-mapping"
    target.with_suffix(".json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf8")
    target.with_suffix(".md").write_text(render(report), encoding="utf8")
    print(report["counts"], "issues", len(report["issues"]), "release", report["release"]["passed"])

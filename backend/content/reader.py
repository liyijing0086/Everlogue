"""Read-only content loading, source diagnostics and readiness counts."""

import json
from collections import defaultdict
from dataclasses import asdict, dataclass, field
from pathlib import Path, PureWindowsPath

from pydantic import ValidationError

from .causality import analyze
from .task_rules import COMPONENTS, common_roles, replacement_pairs
from .schema import TABLES, CandidatePlace, Interaction

DEFAULT_ROOT = Path(__file__).resolve().parents[2] / "west-lake-content"
RESEARCH_MINIMUM = 20
FORMAL_MAXIMUM = 10
TARGETS = {
    "themes": 3, "playable": 6, "npcs": 6, "places": 6, "cultureNotes": 60,
    "stories": 6, "endingTexts": 12, "dialects": 8, "tasks": 40,
    "facts": 30, "events": 40, "substitutions": 15, "endingRules": 12,
}
CHILDREN = {
    "places": ("cultureNotes", "walkEdges"),
    "stories": ("facts", "events", "endingRules"),
    "tasks": ("substitutions",),
}


def asset_notice(severity: str, file: str) -> bool:
    """Rights review stays mandatory for publication, independent of planning."""
    return severity == "pending" and file == "assets.json"


@dataclass
class Issue:
    severity: str
    file: str
    recordId: str
    field: str
    reason: str
    fix: str


@dataclass(eq=False)
class Row:
    file: str
    key: str
    path: str
    data: object
    state: str = "usable"
    dependencies: list[tuple[str, "Row"]] = field(default_factory=list)


def read_array(path):
    def no_repeated_keys(pairs):
        obj = {}
        for key, value in pairs:
            if key in obj:
                raise ValueError(f"重复 JSON 字段 {key}")
            obj[key] = value
        return obj

    def reject_constant(value):
        raise ValueError(f"非法数值 {value}")

    rows = json.loads(path.read_text(encoding="utf-8-sig"),
                      object_pairs_hook=no_repeated_keys, parse_constant=reject_constant)
    if not isinstance(rows, list):
        raise ValueError("顶层必须为对象数组")
    return rows


class Content:
    def __init__(self, root: Path):
        self.root = root
        self.rows = defaultdict(list)
        self.index = defaultdict(dict)
        self.issues = []
        self.research_file: str | None = None
        self.story_reports = {}
        self.missing_components = []
        self.reference_issues = []

    def issue(self, row, name, reason, fix, state="invalid"):
        if row.state != "invalid":
            row.state = state
        self.issues.append(Issue(
            "error" if state == "invalid" else "pending", row.file, row.key,
            f"{row.path}.{name}" if name else row.path, reason, fix,
        ))

    def register(self, table, row):
        self.rows[table].append(row)
        previous = self.index[table].get(row.key)
        if previous is not None:
            name = TABLES[table][0] if table in TABLES else ""
            self.issue(row, name, f"重复 ID 或关系，首次位于 {previous.path}", "去重并同步引用")
            self.issue(previous, name, f"与 {row.path} 重复", "保留唯一记录并核对引用")
        else:
            self.index[table][row.key] = row

    def load_table(self, table, key, model, path=None):
        source = path if path is not None else self.root / (table + ".json")
        file = source.name
        try:
            records = read_array(source)
        except (ValueError, OSError) as exc:
            self.issue(Row(file, "-", "$", None), "", str(exc), "检查文件路径、UTF-8 和 JSON 数组")
            return
        for i, record in enumerate(records):
            raw_id = record.get(key) if isinstance(record, dict) else None
            row = Row(file, str(raw_id or f"#{i}"), f"[{i}]", None)
            if table == "tasks" and isinstance(record, dict):
                kind = record.get("taskType")
                if not isinstance(kind, str) or kind not in COMPONENTS:
                    self.missing_components.append(dict(taskId=row.key, taskType=kind))
            try:
                row.data = model.model_validate(record)
            except ValidationError as exc:
                self.rows[table].append(row)
                for error in exc.errors(include_input=False):
                    name = ".".join(map(str, error["loc"]))
                    if name == "schemaVersion":
                        self.issue(row, name, "未知源格式版本", "检查数据来源，仅支持整数 1")
                    else:
                        self.issue(row, name, error["msg"], "按填写手册核对字段、类型、枚举和条件")
                continue
            row.key = getattr(row.data, key)
            self.register(table, row)
            if table == "candidates":
                continue
            if row.key.startswith("ex_"):
                self.issue(row, key, "手册示例 ID", "替换成已确认的正式 ID", "pending")
            if table == "characters":
                if row.data.isPlayable:
                    self.rows["playable"].append(row)
                if row.data.canBeNpc:
                    self.rows["npcs"].append(row)
            if table == "stories":
                self.rows["endingTexts"].extend([row] * len(row.data.endings))
            for group in CHILDREN.get(table, ()):
                for j, item in enumerate(getattr(row.data, group)):
                    child_id = {
                        "events": "eventId", "facts": "factId", "endingRules": "endingId",
                        "walkEdges": "toPlaceId", "substitutions": "substituteTaskId",
                    }.get(group)
                    child_key = getattr(item, child_id) if child_id else str(j)
                    if group in ("walkEdges", "substitutions", "cultureNotes"):
                        child_key = f"{row.key}:{child_key}"
                    child = Row(file, child_key, f"{row.path}.{group}[{j}]", item)
                    self.register(group, child)
                    if group != "cultureNotes":
                        child.dependencies.append(("owner", row))
                    if group == "walkEdges" and item.fromPlaceId != row.key:
                        self.issue(child, "fromPlaceId", "起点与所属地点不符", "移到起点的 walkEdges")
                    if group == "substitutions" and item.substituteTaskId == row.key:
                        self.issue(child, "substituteTaskId", "任务不能替代自身", "指定其他任务")
                    if group == "endingRules" and item.storyId != row.key:
                        self.issue(child, "storyId", "结局与所属故事不符", "核对 storyId")

    def ref(self, row, name, table, key, *, required=True):
        target = self.index[table].get(key)
        if target is None or target.state == "invalid":
            self.issue(row, name, f"{table} 引用不存在或无效：{key}", "修正 ID 或补齐目标记录")
            self.reference_issues.append(self.issues[-1])
            return None
        if required:
            row.dependencies.append((name, target))
        return target.data

    def check_links(self, table, row):
        obj = row.data
        for attr, target in (
            ("placeIds", "places"), ("assetIds", "assets"), ("allowedPhraseIds", "dialects"),
            ("playableCharacterIds", "characters"), ("roleIds", "characters"),
            ("initialFactIds", "facts"), ("taskIds", "tasks"), ("factIds", "facts"),
            ("producesFactIds", "facts"), ("excludesEventIds", "events"),
        ):
            for key in getattr(obj, attr, []):
                other = self.ref(row, attr, target, key, required=attr != "excludesEventIds")
                if not other:
                    continue
                if target == "characters" and not other.isPlayable:
                    self.issue(row, attr, f"{key} 不是可选人物", "选择 isPlayable=true 的人物")
                if attr == "taskIds" and not set(obj.placeIds).intersection(other.placeIds):
                    self.issue(row, attr, f"{key} 无适用地点", "核对事件和任务的 placeIds")
                if attr == "taskIds" and common_roles(obj, other) == set():
                    self.issue(row, attr, f"{key} 无共同身份", "核对任务和事件的 roleIds")
                if attr == "allowedPhraseIds":
                    if other.placeIds and set(obj.placeIds).isdisjoint(other.placeIds):
                        self.issue(row, attr, f"{key} 与任务地点不符", "核对短句适用地点")
                    if not other.audioAssetId:
                        self.issue(row, attr, f"{key} 缺可播放录音", "关联已授权的方言音频", "pending")
        for j, group in enumerate(getattr(obj, "requiresAny", [])):
            for key in group:
                self.ref(row, f"requiresAny[{j}]", "facts", key)
        if table == "characters":
            for j, link in enumerate(obj.relationships):
                self.ref(row, f"relationships[{j}].characterId", "characters", link.characterId,
                         required=False)
        if isinstance(obj, Interaction):
            self.issue(row, "integration", "扩展组件尚未开放正式提交", "核定成本并接入实例判定", "pending")
            for phrase in obj.phraseIds:
                self.ref(row, "phraseIds", "dialects", phrase)
            if (obj.taskType == "DIALECT_TEXT") != bool(obj.phraseIds):
                self.issue(row, "phraseIds", "文字方言需绑定短句", "核对任务类型与短句")
        if table == "walkEdges":
            self.ref(row, "toPlaceId", "places", obj.toPlaceId)
        if table == "substitutions":
            self.ref(row, "substituteTaskId", "tasks", obj.substituteTaskId)
        if table == "dialects" and obj.audioAssetId:
            audio = self.ref(row, "audioAssetId", "assets", obj.audioAssetId)
            if audio and audio.type != "DIALECT_AUDIO":
                self.issue(row, "audioAssetId", "引用的不是方言音频", "选择 DIALECT_AUDIO 资源")

    def check_assets(self):
        repo = self.root.resolve().parent
        paths = {}
        for row in self.rows["assets"]:
            if not row.data:
                continue
            name = row.data.path
            path = Path(name)
            if "\\" in name or PureWindowsPath(name).anchor or ".." in path.parts:
                self.issue(row, "path", "资源路径越界或格式错误", "使用仓库内正斜线相对路径")
                continue
            try:
                resolved = (repo / path).resolve()
                if not resolved.is_relative_to(repo) or not resolved.is_file():
                    raise ValueError
            except (OSError, ValueError, RuntimeError):
                self.issue(row, "path", "找不到仓库内资源文件", "核对路径和文件名")
                continue
            if resolved in paths:
                self.issue(row, "path", f"与 {paths[resolved].key} 重复登记", "共用原 assetId")
                paths[resolved].state = "invalid"
            paths[resolved] = row
            if row.data.usage != "CLEARED":
                self.issue(row, "usage", row.data.usage, "发布使用前核权，调试素材不得发布", "pending")

    def check_status(self, table, row):
        obj = row.data
        status = getattr(obj, "verificationStatus", None)
        if status == "VERIFIED" and not obj.sourceUrls:
            self.issue(row, "sourceUrls", "已核验但无来源", "补充可追溯 URL 或改为待核")
        if status == "PENDING":
            if not obj.sourceGap:
                self.issue(row, "sourceGap", "未说明缺口", "填写待核实内容")
            else:
                self.issue(row, "verificationStatus", obj.sourceGap, "核验后补来源", "pending")
        if table == "dialects" and status == "VERIFIED" and not obj.dialectText:
            self.issue(row, "dialectText", "缺少已核实原文", "补充方言原文")
        if table == "themes" and not obj.playableCharacterIds:
            self.issue(row, "playableCharacterIds", "无可选人物", "关联可选角色", "pending")
        if table == "places":
            if obj.coordinateStatus == "PENDING":
                self.issue(row, "coordinateStatus", "坐标待核", "核验入口、坐标及半径", "pending")
            if not obj.entrance:
                self.issue(row, "entrance", "入口未知", "核实实际步行起止入口", "pending")
            if not obj.windows():
                self.issue(row, "openingHours", "没有可计算的时段", "核实后补充开放窗口", "pending")
            elif obj.coordinateStatus == "VERIFIED" and obj.earliest_visit(0) is None:
                self.issue(row, "visitMinutes", "驻留时间超过每个开放窗口", "核对时段和驻留时间")
        if table == "endingRules" and obj.requiredConfirmations:
            self.issue(row, "requiredConfirmations", "待核对可信回执：" + ", ".join(obj.requiredConfirmations),
                       "接入对应历史校验前不得授予结局", "pending")
        if table == "walkEdges" and obj.source in ("ESTIMATED", "PENDING"):
            self.issue(row, "source", "方向时间待核", "补充实测或获准的步行成本及依据", "pending")

    def propagate(self):
        # Pending inputs can be indexed during authoring but cannot qualify a dependent row.
        changed = True
        while changed:
            changed = False
            for table in self.rows.values():
                for row in table:
                    for name, target in row.dependencies:
                        if target.state == "invalid" and row.state != "invalid":
                            self.issue(row, name, f"依赖 {target.key} 无效", "修正目标记录")
                            changed = True
                        elif target.state == "pending" and row.state == "usable":
                            self.issue(row, name, f"依赖 {target.key} 待核", "先核验目标记录", "pending")
                            changed = True

    def check_story_scope(self, row):
        """Nested rules can only use definitions within their own story."""
        story = row.data
        facts = {item.factId for item in story.facts}
        events = {item.eventId for item in story.events}
        if not facts.issuperset(story.initialFactIds):
            self.issue(row, "initialFactIds", "初始事实未在本故事声明", "核对本故事的 facts")
        children = []
        for event in story.events:
            child = self.index["events"][event.eventId]
            children.append(child)
            if event.eventId in event.excludesEventIds or not events.issuperset(event.excludesEventIds):
                self.issue(child, "excludesEventIds", "自我互斥或引用其他故事",
                           "只列出本故事中其他事件的 ID")
            if not facts.issuperset(event.producesFactIds):
                self.issue(child, "producesFactIds", "产出未在本故事声明", "核对本故事的 facts")
        children.extend(self.index["endingRules"][end.endingId] for end in story.endingRules)
        for child in children:
            for j, group in enumerate(child.data.requiresAny):
                missing = sorted(set(group) - facts)
                if missing:
                    self.issue(child, f"requiresAny[{j}]", f"本故事未声明 {missing}",
                               "使用本故事定义的事实 ID")
        return (row.state != "invalid" and all(c.state != "invalid" for c in children)
                and all(self.index["facts"][key].state != "invalid" for key in facts))

    def check_reachability(self):
        for row in self.rows["stories"]:
            if row.state == "invalid" or not self.check_story_scope(row):
                continue
            report = analyze(row.data)
            self.story_reports[row.key] = report
            for group, table in (("events", "events"), ("endings", "endingRules")):
                for key, result in report[group].items():
                    if result["status"] == "REACHABLE":
                        continue
                    child = self.index[table][key]
                    if result["status"] == "UNKNOWN":
                        self.issue(child, "requiresAny", "分支检查未完成", "复核冲突分支", "pending")
                    elif result["conflicts"]:
                        self.issue(child, "requiresAny", f"互斥或身份冲突，逻辑不可达：{result['conflicts'][0]}",
                                   "核对互斥选择和角色范围，或提供合法替代组")
                    else:
                        self.issue(child, "requiresAny", f"逻辑不可达，各组缺少 {result['missingByGroup']}",
                                   "检查初始事实、产出来源和无起点循环")

    def check_substitutions(self):
        for row in self.rows["substitutions"]:
            if row.state == "invalid":
                continue
            source_id, target_id = row.key.split(":")
            source = self.index["tasks"][source_id].data
            target = self.index["tasks"][target_id].data
            for story in self.rows["stories"]:
                if story.key not in self.story_reports:
                    continue
                events = self.story_reports[story.key]["events"]
                if any(events[a.eventId]["status"] == events[b.eventId]["status"] == "REACHABLE"
                       for a, b in replacement_pairs(story.data, source, target, row.data)):
                    break
            else:
                self.issue(row, "factIds", "无同故事、身份相容且能产出所声明证据的事件组合",
                           "核对替代方向、前置来源、事件产出及角色限制")

    def report(self, mode):
        if mode not in ("dev", "release"):
            raise ValueError("expected dev or release")
        research = self.research_file is not None
        if research and mode == "release":
            raise ValueError("调研清单不能用于正式发布检查")
        size = len(self.index["places"])
        n = max(TARGETS["places"], size)
        goals = ({"candidates": RESEARCH_MINIMUM} if research else
                 dict(TARGETS, walkEdges=n * (n - 1), characters=None, assets=None))
        counts = {}
        issues = list(self.issues)
        if size > FORMAL_MAXIMUM:
            issues.append(Issue("gap", "places.json", "-", "places",
                                f"正式景点 {size} 个，超过 {FORMAL_MAXIMUM} 个",
                                "候选清单单独检查，双方筛选后再填写正式库"))
        for group, target in goals.items():
            rows = self.rows[group]
            actual = len(rows)
            usable = sum(r.state == "usable" for r in rows)
            pending = sum(r.state == "pending" for r in rows)
            missing = max(0, (target or 0) - actual)
            counts[group] = dict(target=target, actual=actual, usable=usable, pending=pending,
                                 invalid=actual - usable - pending, missing=missing)
            progress = usable + pending if research else usable
            if target and progress < target:
                owner = {"playable": "characters", "npcs": "characters", "endingTexts": "stories",
                         "walkEdges": "places", "cultureNotes": "places",
                         "substitutions": "tasks"}.get(group, group if group in TABLES else "stories")
                file = self.research_file if research else owner + ".json"
                issues.append(Issue("gap", file, "-", group,
                                    f"目标 {target}，{'已收集' if research else '可用'} {progress}",
                                    f"补齐或核验 {target - progress} 项"))
        blocked = any(i.severity == "error" or (mode == "release" and not asset_notice(i.severity, i.file))
                      for i in issues)
        return dict(mode="research" if research else mode, passed=not blocked,
                    counts=counts, issues=[asdict(i) for i in issues])


def check_candidates(path: Path) -> dict:
    """Read only the explicit research export, with an isolated ID namespace."""
    content = Content(path.parent)
    content.research_file = path.name
    content.load_table("candidates", "candidatePlaceId", CandidatePlace, path)
    for row in content.rows["candidates"]:
        if row.data is None:
            continue
        for key in row.data.relatedCandidateIds:
            if key == row.key:
                content.issue(row, "relatedCandidateIds", "不能关联自身", "移除自身 ID")
            else:
                content.ref(row, "relatedCandidateIds", "candidates", key, required=False)
        for j, note in enumerate(row.data.cultureNotes):
            child = Row(row.file, row.key, f"{row.path}.cultureNotes[{j}]", note)
            content.check_status("cultureNotes", child)
            if row.state != "invalid" and child.state != "usable":
                row.state = child.state
    return content.report("dev")


def load_content(root: Path = DEFAULT_ROOT) -> Content:
    content = Content(root)
    for table, (key, model) in TABLES.items():
        content.load_table(table, key, model)
    extensions = root / "interactions.json"
    if extensions.exists() and (root / "taskLinks.json").exists():
        content.load_table("tasks", "taskId", Interaction, extensions)
    content.check_assets()
    for table in (*TABLES, "walkEdges", "cultureNotes", "facts", "events", "endingRules", "substitutions"):
        for row in content.rows[table]:
            if row.data is not None:
                content.check_status(table, row)
                content.check_links(table, row)
    content.propagate()
    content.check_reachability()
    content.propagate()
    content.check_substitutions()
    content.propagate()
    return content

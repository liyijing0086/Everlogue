"""Read-only indexes for the classic West Lake pack. No network or trip writes."""
from copy import deepcopy
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
CONTENT = ROOT / "west-lake-content"
KEYS = dict(themes="themeId", characters="characterId", profiles="characterId",
            places="placeId", stations="placeId", tasks="taskId", interactions="taskId",
            taskLinks="taskId", stories="storyId", storyLinks="storyId", events="eventId",
            endings="endingId", culture="materialId", sources="url", assets="assetId",
            dialects="phraseId")


def obj(pairs):
    result = dict(pairs)
    if len(result) != len(pairs):
        raise ValueError("duplicate JSON key")
    return result


def invalid(token):
    raise ValueError(token)


def load(directory=CONTENT):
    return {k: json.loads((directory / (k + ".json")).read_text(encoding="utf8"),
                          object_pairs_hook=obj, parse_constant=invalid) for k in KEYS}


def pick(row, *keys):
    return {k: deepcopy(row[k]) for k in keys}


class Catalogue:
    def __init__(self, data=None):
        raw = load() if data is None else data
        self.db = {}
        for name, key in KEYS.items():
            rows = raw[name]
            table = {r[key]: r for r in rows}
            if len(table) != len(rows):
                raise ValueError("duplicate " + name)
            self.db[name] = table
        self.tasks_by_id = self.db["tasks"] | self.db["interactions"]

    def themes(self):
        return deepcopy(list(self.db["themes"].values()))

    def players(self, theme):
        return [self.person(k) for k in self.db["themes"][theme]["playableCharacterIds"]]

    def person(self, key):
        person = deepcopy(self.db["characters"][key] | self.db["profiles"][key])
        sites = [p for p, s in self.db["stations"].items() if s["npcId"] == key]
        person["stationIds"] = sites
        person["playableStoryIds"] = [k for k, s in self.db["storyLinks"].items()
                                      if key in s["roleIds"]]
        person["npcStoryIds"] = [k for k, s in self.db["storyLinks"].items()
                                 if key in s["characterIds"]]
        person["taskTypes"] = sorted({self.tasks_by_id[k]["taskType"]
                                      for k, r in self.db["taskLinks"].items()
                                      if key in r["roleIds"]})
        person["stationTaskIds"] = [k for k, t in self.tasks_by_id.items()
                                    if set(t["placeIds"]).intersection(sites)]
        return person

    def npc(self, place, role=None):
        key = self.db["stations"][place]["npcId"]
        return None if role == key else self.person(key)

    def stories(self, theme, role):
        if role not in self.db["themes"][theme]["playableCharacterIds"]:
            raise ValueError("role unavailable in theme")
        rows = [deepcopy(self.db["stories"][k] | link)
                for k, link in self.db["storyLinks"].items()
                if role in link["roleIds"] and theme in link["themeIds"]]

        for row in rows:
            ids = [k for k in row["endingIds"] if self.db["endings"][k]["themeId"] == theme]
            row.update(endingIds=ids, endings=ids.copy())
        return rows

    def endings(self, theme, role, story):
        for row in self.stories(theme, role):
            if row["storyId"] == story:
                return [deepcopy(self.db["endings"][k]) for k in row["endingIds"]]
        raise ValueError("story unavailable")

    def events(self, place, theme, role):
        self.db["stations"][place]
        allowed = {s["storyId"] for s in self.stories(theme, role)}
        rows = []
        for ev in self.db["events"].values():
            selected = [x for x in ev["storyIds"] if x in allowed]
            if place in ev["placeIds"] and theme in ev["themeIds"] and selected:
                rows.append(deepcopy(ev) | {"storyIds": selected, "themeIds": [theme]})
        return rows

    def knowledge(self, place, story=None, event=None):
        self.db["stations"][place]
        refs = None
        if story:
            refs = set(self.db["storyLinks"][story]["materialIds"])
        if event:
            ev = self.db["events"][event]
            if story and story not in ev["storyIds"]:
                raise ValueError("story not in event")
            refs = set(ev["materialIds"])
        return [deepcopy(n) for k, n in self.db["culture"].items()
                if n["placeId"] == place and n["verificationStatus"] == "VERIFIED"
                and (refs is None or k in refs)]

    def tasks(self, place, theme, role, event=None, *, allowed=None, refused=()):
        """Candidate content by default. allowed is an explicit trip allow-list."""
        events = self.events(place, theme, role)
        if event and not any(e["eventId"] == event for e in events):
            raise ValueError("event unavailable")
        result = {}
        for ev in events:
            if event and event != ev["eventId"]:
                continue
            for key in ev["taskIds"]:
                task = self.tasks_by_id[key]
                meta = self.db["taskLinks"][key]
                if (key in refused or (allowed is not None and key not in allowed)
                        or role not in meta["roleIds"] or place not in task["placeIds"]):
                    continue
                r = deepcopy(task | meta)
                if task["taskType"] == "DIALECT_TEXT":
                    r["phrases"] = [pick(d, "phraseId", "dialectText", "mandarinMeaning")
                                    for x in task["phraseIds"] if
                                    (d := self.db["dialects"][x])["verificationStatus"] == "VERIFIED"]
                    if not r["phrases"]:
                        continue
                r["roleApproach"] = self.db["profiles"][role]["approach"]
                r["action"] = r["action"] + "。角色切入：" + r["roleApproach"]
                r["tripApproved"] = allowed is not None
                result[key] = r
        return list(result.values())

    def context(self, place, theme, role, event, story, *, facts=(), disclosed=(),
                allowed=None, refused=(), choices=(), version=None, turns=()):
        """Inputs must come from a trusted snapshot. Nothing here awards facts."""
        ev = next((x for x in self.events(place, theme, role) if x["eventId"] == event), None)
        if not ev or story not in ev["storyIds"]:
            raise ValueError("invalid context combination")
        site = self.db["stations"][place]
        link = self.db["storyLinks"][story]
        player = self.person(role)
        resident = self.npc(place, role)
        if resident is None:
            mode = "SELF_MEMORY"
        elif link["category"] == "原创串联" or (
                player["characterType"] == "HISTORICAL" and player["era"] != resident["era"]):
            mode = "MEDIATED"
        else:
            mode = "DIALOGUE"
        tasks = self.tasks(place, theme, role, event, allowed=allowed, refused=refused)
        steps = [pick(t, "taskId", "displayName", "taskType", "action", "observe",
                      "roleApproach", "decline", "tripApproved",
                      *(["phrases"] if "phrases" in t else [])) for t in tasks]
        # Cultural notes are narrator-only. Do not send unknown facts or full biographies.
        narrator = self.knowledge(place, story, event)[:4]
        voice = None
        if mode == "DIALOGUE" and steps:
            voice = pick(resident, "characterId", "displayName", "era", "outer", "inner",
                         "speechStyle", "initialKnowledge", "disclose", "unknown",
                         "motive", "guidance", "layer", "values", "behavior", "abilities")
            voice["knownFactIds"] = sorted(set(facts) & set(disclosed))
            voice["relation"] = next((r["relation"] for r in resident.get("relationships", [])
                                      if r["characterId"] == role), "初次接触，不预设熟识")
        return dict(mode=mode if steps else "PAUSED", theme=pick(self.db["themes"][theme], "displayName", "emotion",
                                         "culture", "limits", "directions"),
                    role=pick(player, "displayName", "characterId", "era", "abilities",
                              "initialKnowledge", "approach", "guidance", "speechStyle",
                              "unknown", "disclose", "behavior"),
                    place=pick(site, "displayName", "placeId", "restrictions", "intro"),
                    story=pick(link, "category", "freedom", "intervention") | pick(
                               self.db["stories"][story], "storyId", "motif", "conflict",
                               "emotion", "culture"),
                    event=pick(ev, "eventId", "name", "goal", "motive", "needs"),
                    narratorOnly=narrator, npc=voice, taskOptions=steps,
                    executableTaskIds=[t["taskId"] for t in steps if t["tripApproved"]],
                    acquiredFactIds=list(facts), choiceIds=list(choices), version=deepcopy(version),
                    recentDialogue=list(turns)[-4:],
                    direction=ev["effect"] if steps else "尊重拒绝或暂停，不生成任务成果",
                    instruction={
                        "PAUSED": "当前无任务，停止推进该事件，不生成对话和结果。",
                        "SELF_MEMORY": "仅本人回忆或内心独白，身后材料由旁白说明，禁生成另一位本人。",
                        "MEDIATED": "仅经作品、遗迹、题跋和当代旁白联系，不安排本人面谈或传令。",
                        "DIALOGUE": "只用人物所知和获准事实作答，允许追问、拒答和沉默。"
                    }[mode if steps else "PAUSED"] + "按实景写动作与环境，旁白资料不可用作人物已知信息或提前揭示后事。版本不混同，演绎不冒充原话。"
                    "后续方向只作可能性，不授予事实，不改行程，不提前结局。")

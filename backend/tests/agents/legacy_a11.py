"""Historical A1.1 fixture only. Never validate a new catalogue against this roster."""
import json
import re
from pathlib import Path

from backend.models.planning import Character

ROOT = Path(__file__).resolve().parents[3]
CONTENT = DOCS = ROOT / "backend/tests/fixtures/legacy_a11"
THEME = set("themeId displayName intro experience emotion styles playableCharacterIds "
            "culture directions limits tags".split())
PERSON = set("characterId displayName characterType isPlayable canBeNpc era background "
             "personality abilities behavior speechStyle visual tags".split())
OPTIONAL = set("relationships placeIds culture assetIds verificationStatus sourceUrls sourceGap".split())
ARRAYS = set("styles directions limits tags abilities sourceUrls".split())


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def string(value):
    return isinstance(value, str) and bool(value.strip())


def unique(values, key):
    require(isinstance(values, list) and all(map(string, values))
            and len(set(values)) == len(values), key)
    return values


def index(rows, key):
    require(isinstance(rows, list), key)
    result = {}
    for row in rows:
        require(isinstance(row, dict), key)
        name = row.get(key)
        require(string(name) and re.fullmatch("[a-z][a-z0-9_]*", name)
                and not name.startswith("ex_") and name not in result, (key, name))
        result[name] = row
    return result


def fields(row, required, optional):
    require(required <= row.keys() <= required | optional, row.keys() ^ required)
    for key, value in row.items():
        if key.endswith("Ids") or key in ARRAYS:
            unique(value, key)
            require(value or key not in required, key)
        elif key in ("isPlayable", "canBeNpc"):
            require(type(value) is bool, key)
        elif key != "relationships":
            require(string(value), key)


def load():
    data = {name: json.loads((CONTENT / f"{name}.json").read_text(encoding="utf8"))
            for name in ("themes", "characters", "assets", "places")}
    registry = (DOCS / "03-id-registry.md").read_text(encoding="utf8")
    data["candidates"] = re.findall(r"^\| `([^`]+)` \|", registry, re.M)
    matrix = (DOCS / "04-combination-matrix.md").read_text(encoding="utf8")
    section = matrix.split("## 游客 × NPC\n")[1].split("## 人物 ×")[0]
    data["grid"] = [[v.strip() for v in line.strip("|").split("|")]
                    for line in section.splitlines() if line.startswith("|")]
    return data


def pairings(grid, people, themes):
    """Read the reviewed matrix. Tags alone never grant permission."""
    names = {p["displayName"]: key for key, p in people.items()}
    players = {k for k, p in people.items() if p["isPlayable"]}
    npcs = {k for k, p in people.items() if p["canBeNpc"]}
    columns = unique(grid[0][1:], "NPC columns")
    rows = unique([row[0] for row in grid[2:]], "player rows")
    require({names.get(x) for x in columns} == npcs, columns)
    require({names.get(x) for x in rows} == players, rows)
    labels = {"爱": "draft_romance", "知": "friendship", "红": "heritage"}
    pairs = set()
    for row in grid[2:]:
        player = names[row[0]]
        person = people[player]
        links = {r["characterId"]: r["relation"] for r in person["relationships"]}
        for title, cell in zip(columns, row[1:], strict=True):
            npc = names[title]
            if player == npc or person["era"] != people[npc]["era"] or npc not in links:
                blocked = "本人" if player == npc else (
                    "异时空" if person["era"] != people[npc]["era"] else "无关系")
                require(cell == blocked, (player, npc, cell))
                continue
            flags, _, reason = cell.partition("·")
            require(flags and reason == links[npc] and set(flags) <= labels.keys(), cell)
            for flag in flags:
                theme = labels[flag]
                require(player in themes[theme]["playableCharacterIds"], cell)
                pairs.add((theme, player, npc))
    require({n for _, _, n in pairs} == npcs, "unreachable NPC")
    require({(t, p) for t, p, _ in pairs} ==
            {(t, p) for t, row in themes.items() for p in row["playableCharacterIds"]},
            "missing partner")
    return pairs


def check(data):
    themes = index(data["themes"], "themeId")
    people = index(data["characters"], "characterId")
    assets = index(data["assets"], "assetId")
    places = index(data["places"], "placeId")
    candidates = index([{"placeId": v} for v in data["candidates"]], "placeId")
    require(6 <= len(candidates) <= 8 and
            {"draft_duanqiao", "draft_baidi", "sudi"} <= candidates.keys(), "places")
    require(set(themes) == {"draft_romance", "friendship", "heritage"}, "themes")
    used = set()

    def art(row, scope, types):
        refs = row.get("assetIds", [])
        require(len(refs) == len(types), row["displayName"])
        for ref in refs:
            asset = assets.get(ref)
            require(asset and asset["scope"] == scope and ref not in used, ref)
            path = (ROOT / asset["path"]).resolve()
            require(path.is_relative_to(ROOT) and path.is_file(), ref)
            used.add(ref)
        require({assets[x]["type"] for x in refs} == types, refs)

    for field in ("displayName", "behavior", "background"):
        unique([p.get(field) for p in people.values()], field)
    for key, p in people.items():
        fields(p, PERSON, OPTIONAL)
        Character.model_validate({f: p.get(f, [] if f == "sourceUrls" else None)
                                  for f in Character.model_fields})
        if p.get("verificationStatus") == "PENDING":
            require(p.get("sourceGap"), key)
        if p["characterType"] != "ORIGINAL":
            require(p.get("sourceUrls") and all(re.match(r"https?://[^/]+", url)
                                                for url in p["sourceUrls"]), key)
        require(set(p.get("placeIds", [])) <= places.keys(), key)
        links = p.get("relationships")
        require(isinstance(links, list) and links, key)
        for r in links:
            require(isinstance(r, dict) and r.keys() == {"characterId", "relation"}
                    and string(r["relation"]), key)
        for other in unique([r["characterId"] for r in links], key):
            require(key != other and other in people and p["era"] == people[other]["era"],
                    (key, other))
        types = {"PORTRAIT", "AVATAR", "NAME_ART"} if (
            p["isPlayable"] or key == "draft_qing" or p.get("assetIds")) else set()
        art(p, "CHARACTER", types)
    players = {k for k, p in people.items() if p["isPlayable"]}
    npcs = {k for k, p in people.items() if p["canBeNpc"]}
    require(len(players) == 6 and 6 <= len(npcs) <= 8, "cast")
    assigned = set()
    for t in themes.values():
        fields(t, THEME, {"assetIds"})
        assigned.update(t["playableCharacterIds"])
        art(t, "THEME", {"THEME_COVER", "NAME_ART"})
    require(assigned == players, "playableCharacterIds")
    pairs = pairings(data["grid"], people, themes)
    for npc in ("draft_bai", "draft_qing"):
        require(("draft_romance", "draft_xu", npc) in pairs, npc)
    return dict(themes=len(themes), players=len(players), npcs=len(npcs), people=len(people),
                places=len(candidates), assets=len(used), combinations=len(pairs))


if __name__ == "__main__":
    print(check(load()))

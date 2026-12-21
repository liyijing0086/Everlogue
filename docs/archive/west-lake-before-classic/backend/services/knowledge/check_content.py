"""West Lake V1 catalogue checks. Never create geography or executable triggers."""
import argparse
import hashlib
import json
import re
from copy import deepcopy
from pathlib import Path
from urllib.parse import urlsplit

from backend.models.planning import Character, Place

ROOT = Path(__file__).resolve().parents[3]
CONTENT = ROOT / "west-lake-content"
PACK = ROOT / "docs/west-lake-v1/ab-content.json"
KEYS = dict(themes="themeId", characters="characterId", places="placeId",
            stories="storyId", dialects="phraseId", tasks="taskId", assets="assetId")
KINDS = dict(HISTORY="HISTORY", ART="POETRY", LEGEND="LEGEND", NATURE="LOCAL", LOCAL="LOCAL")


def need(test, detail):
    if not test:
        raise ValueError(str(detail))


def obj(pairs):
    d = dict(pairs)
    need(len(d) == len(pairs), "duplicate JSON key")
    return d


def read(path):
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=obj,
                      parse_constant=lambda x: need(False, x))


def load():
    return {**{k: read(CONTENT / (k + ".json")) for k in KEYS}, "pack": read(PACK)}


def uid(s):
    need(isinstance(s, str) and re.fullmatch("[a-z][a-z0-9_]*", s)
         and not s.startswith("ex_"), ("id", s))
    return s


def string(s):
    return isinstance(s, str) and s.strip()


def index(rows, key):
    need(type(rows) is list, key)
    d = {}
    for r in rows:
        need(isinstance(r, dict), key)
        value = uid(r.get(key))
        need(value not in d, ("duplicate", key, value))
        d[value] = r
    return d


def seq(values, key, allowed=None, empty=False):
    need(isinstance(values, list) and (empty or values) and all(map(string, values))
         and len(set(values)) == len(values), key)
    if allowed is not None:
        need(set(values) <= set(allowed), (key, set(values) - set(allowed)))
    return values


def fields(r, text="", arrays="", optional=None):
    for key in text.split():
        need(string(r.get(key)), (key, r.get(key)))
    for key in arrays.split():
        seq(r.get(key), key)
    if optional is not None:
        need(set(r) <= set((text + " " + arrays + " " + optional).split()), list(r))


def sources(r, registry=None):
    status = r.get("verificationStatus")
    need(status in ("PENDING", "VERIFIED"), status)
    if status == "PENDING":
        fields(r, "sourceGap")
    for url in seq(r.get("sourceUrls"), "sourceUrls", registry, status == "PENDING"):
        u = urlsplit(url)
        need(u.scheme in ("https", "http") and u.hostname and not u.username, url)


def note(r, registry=None):
    fields(r, "kind text verificationStatus", optional="sourceUrls sourceGap")
    need(r["kind"] in KINDS.values(), r["kind"])
    sources(r, registry)


def projection(model, row):
    return model.model_validate({k: row.get(k, [] if k == "sourceUrls" else None)
                                 for k in model.model_fields})


def merge_places(base, patches):
    """Explicit offline projection. Never write to B's source or replace conflicting text."""
    out = deepcopy(base)
    lookup = index(out, "placeId")
    for key, patch in index(patches, "placeId").items():
        need(key in lookup, ("B placeId required", key))
        row = lookup[key]
        projection(Place, row)
        need(row["displayName"] == patch["displayName"], ("check name", key))
        for field in ("intro", "meaning"):
            need(not row.get(field) or row[field] == patch[field], ("conflict", key, field))
            row[field] = patch[field]
        for field in ("observables", "tags", "sourceUrls", "restrictions", "cultureNotes"):
            existing = row.setdefault(field, [])
            need(type(existing) is list, field)
            for value in patch[field]:
                if value not in existing:
                    if field == "cultureNotes":
                        need(not any(x["text"] == value["text"] for x in existing), "source conflict")
                    existing.append(deepcopy(value))
        projection(Place, row)
    return out


def material_rows(pack):
    """Resolve the one-off handoff index, without publishing candidate places."""
    patches = index(pack["placePatches"], "placeId")
    for item in pack["materialIndex"]:
        n = patches[item["placeId"]]["cultureNotes"][item["noteIndex"]]
        text = n["text"]
        need(hashlib.sha256(text.encode()).hexdigest() == item["noteDigest"],
             ("note moved or changed", item["materialId"]))
        core, _, guide = text.partition(" ")
        need(core and guide, item["materialId"])
        yield {**item, **n, "core": core, "guide": guide,
               "sourceNames": [pack["sources"][url] for url in n["sourceUrls"]]}


def check(data, v1=True):
    db = {k: index(data[k], key) for k, key in KEYS.items()}
    a, t, c, d, s, p = (db[k] for k in ("assets", "themes", "characters", "dialects",
                                         "stories", "places"))
    pack = data["pack"]
    need(pack["purpose"] == "MERGE_ONLY" and pack["version"] == "1.0", "handoff")
    g = index(pack["placePatches"], "placeId")
    m = index(pack["materialIndex"], "materialId")
    b = index(pack["storyBindings"], "storyId")
    e = index(pack["endingContent"], "endingId")
    profiles = index(pack["characterNotes"], "characterId")
    rights = index(pack["dialectRights"], "phraseId")
    reg = pack["sources"]
    need(all(map(string, reg.values())), "source names")
    need(b.keys() == s.keys() and profiles.keys() == c.keys() and rights.keys() == d.keys(),
         "handoff coverage")
    paths = set()
    for asset in a.values():
        fields(asset, "type scope path purpose usage")
        path = (ROOT / asset["path"]).resolve()
        need(path.is_relative_to(ROOT) and path.is_file() and path not in paths, path)
        paths.add(path)
        need(asset["usage"] in ("LOCAL", "DEBUG_ONLY", "CLEARED"), asset["usage"])
    for table, rows in db.items():
        for r in rows.values():
            for ref in seq(r.get("assetIds", []), "assetIds", a, True):
                need(a[ref]["scope"] in (table[:-1].upper(), "COMMON"), ref)
            if table in ("characters", "dialects", "tasks"):
                seq(r.get("placeIds", []), "placeIds", p, table != "tasks")
    for place in p.values():
        projection(Place, place)
        fields(place, "displayName area intro meaning", "observables restrictions tags")
        need(isinstance(place["cultureNotes"], list), "notes")
        for n in place["cultureNotes"]:
            note(n)
    players, npcs = set(), set()
    for key, person in c.items():
        fields(person, "characterId displayName characterType era background personality behavior "
               "speechStyle visual", "abilities tags", "isPlayable canBeNpc relationships placeIds "
               "assetIds culture verificationStatus sourceUrls sourceGap")
        projected = projection(Character, person)
        if projected.isPlayable:
            players.add(key)
        if projected.canBeNpc:
            npcs.add(key)
        if projected.characterType != "ORIGINAL" or "verificationStatus" in person:
            sources(person)
        contacts = index(person.get("relationships", []), "characterId")
        need(contacts.keys() <= c.keys() and key not in contacts, key)
        for rel in contacts.values():
            fields(rel, "relation")
            other = rel["characterId"]
            if (person["isPlayable"], person["canBeNpc"]) == (
                    c[other]["isPlayable"], c[other]["canBeNpc"]):
                need(key in index(c[other]["relationships"], "characterId"), ("one-way", key))
    eligible = set()
    for tid, theme in t.items():
        fields(theme, "themeId displayName intro experience emotion culture",
               "styles playableCharacterIds directions limits tags", "assetIds")
        need(set(theme["playableCharacterIds"]) <= players, tid)
        eligible.update((tid, k) for k in theme["playableCharacterIds"])
    need({k for _, k in eligible} == players, "unreachable role")
    for key, item in d.items():
        fields(item, "phraseId displayName mandarinMeaning context culture verificationStatus",
               optional="dialectText placeIds audioAssetId sourceUrls sourceGap")
        sources(item, reg)
        need("placeIds" in item and "dialectText" in item, key)
        if item["verificationStatus"] == "VERIFIED":
            fields(item, "dialectText")
        audio = item["audioAssetId"]
        right = rights[key]
        if item["verificationStatus"] == "PENDING":
            need(audio is None, key)
        if audio is None:
            fields(item, "sourceGap")
            need((right["usage"], right["audioStatus"], right["licenseStatus"]) ==
                 ("TEXT_ONLY", "NOT_RECORDED", "NOT_OBTAINED"), key)
        else:
            need(audio in a and a[audio]["type"] == "DIALECT_AUDIO"
                 and a[audio]["usage"] == "CLEARED" and right["licenseStatus"] == "CLEARED", key)
    for task in db["tasks"].values():
        fields(task, "taskId displayName taskType action cultureLink meaning completion resultType",
               "observe plotUses tags restrictions")
        need(type(task["estimatedMinutes"]) is int and task["estimatedMinutes"] > 0, "duration")
        vocal = task["taskType"] == "DIALECT"
        need((task["taskType"], task["resultType"]) in
             (("DIALECT", "DialectResult"), ("PHOTO", "PhotoResult")), "component")
        for tag in seq(task["allowedTagIds"], "tags", empty=vocal):
            uid(tag)
        for pid in seq(task["allowedPhraseIds"], "phrases", d, not vocal):
            need(d[pid]["audioAssetId"] and d[pid]["verificationStatus"] == "VERIFIED", pid)
    positions = set()
    for key, patch in g.items():
        fields(patch, "displayName area intro meaning", "tags observables restrictions sourceUrls")
        need(patch["geoStatus"] == "AWAITING_B" and set(patch["tags"]) <= t.keys(), key)
        need(isinstance(patch["cultureNotes"], list) and patch["cultureNotes"], key)
        for n in patch["cultureNotes"]:
            note(n, reg)
        need({u for n in patch["cultureNotes"] for u in n["sourceUrls"]} ==
             set(patch["sourceUrls"]), key)
    texts = set()
    for key, item in m.items():
        fields(item, "title category observable plotHook restriction", "themeIds")
        pid, offset = item["placeId"], item["noteIndex"]
        need(pid in g and type(offset) is int and 0 <= offset < len(g[pid]["cultureNotes"]), key)
        need((pid, offset) not in positions, key)
        positions.add((pid, offset))
        n = g[pid]["cultureNotes"][offset]
        need(n["kind"] == KINDS.get(item["category"]) and n["text"] not in texts, key)
        texts.add(n["text"])
        need(item["observable"] == g[pid]["observables"][offset]
             and set(item["themeIds"]) <= set(g[pid]["tags"]), key)
        if item["category"] == "LEGEND":
            need(any(w in n["text"] for w in ("传说", "传闻", "流传")), key)
    need(len(m) == sum(len(x["cultureNotes"]) for x in g.values()), "orphan note")
    for row in material_rows(pack):
        refs = seq(row["storyIds"], "storyIds", b)
        need({b[k]["themeId"] for k in refs} == set(row["themeIds"]), row["materialId"])
        need(all(row["materialId"] in b[k]["materialIds"] for k in refs), row["materialId"])
        if len(row["themeIds"]) > 1:
            fields(row, "contrast")
    reached, used, covered, finals = set(), set(), set(), set()
    for sid, binding in b.items():
        story = s[sid]
        fields(story, "storyId motif conflict emotion goal culture", "tags turns endings", "assetIds")
        fields(binding, "themeId npcId motive clues alternative irreducible emotion",
               "roleIds candidatePlaceIds endingIds materialIds")
        tid, npc = binding["themeId"], binding["npcId"]
        need(tid in t and sid in t[tid]["tags"] and tid in story["tags"], sid)
        need(npc in npcs and npc not in binding["roleIds"], npc)
        used.add(npc)
        for role in binding["roleIds"]:
            need((tid, role) in eligible and c[role]["era"] == c[npc]["era"], role)
            need(npc in index(c[role]["relationships"], "characterId"), role)
            need(role in index(c[npc]["relationships"], "characterId"), npc)
            reached.add((tid, role))
        geo = set(binding["candidatePlaceIds"])
        need(geo <= g.keys() and geo == {m[ref]["placeId"] for ref in binding["materialIds"]
                                         if ref in m}, sid)
        for ref in binding["materialIds"]:
            need(ref in m and sid in m[ref]["storyIds"] and m[ref]["placeId"] in geo and tid in m[ref]["themeIds"], ref)
            item = m[ref]
            n = g[item["placeId"]]["cultureNotes"][item["noteIndex"]]
            need(n["verificationStatus"] == "VERIFIED", ref)
            covered.add(ref)
        need(story["emotion"] == binding["emotion"] and binding["motive"] in story["turns"], sid)
        ids = binding["endingIds"]
        need(set(ids) <= e.keys() and [e[k]["name"] for k in ids] == story["endings"], sid)
        finals.update(ids)
        for eid in ids:
            end = e[eid]
            fields(end, "name conditionMeaning consequence body reply cardTitle cardText")
            need(all(end[k] == binding[k] for k in ("themeId", "storyId", "npcId",
                                                    "roleIds", "emotion")), eid)
            need(end["triggerStatus"] == "AWAITING_B" and "requiresAny" not in end, eid)
    need(reached == eligible and used == npcs and covered == m.keys() and finals == e.keys(),
         "unreachable content")
    for key, profile in profiles.items():
        fields(profile, "identity boundary", "themeIds storyIds")
        links = [r for r in b.values() if r["npcId"] == key or key in r["roleIds"]]
        actions = index(profile["actions"], "storyId")
        need({r["storyId"] for r in links} == set(profile["storyIds"]) == actions.keys()
             and {r["themeId"] for r in links} == set(profile["themeIds"])
             and set(profile["storyIds"] + profile["themeIds"]) <= set(c[key]["tags"]), key)
        for action in actions.values():
            fields(action, "action")
    if v1:
        need([len(x) for x in (t, players, m, d, b, e)] == [3, 6, 60, 8, 6, 12]
             and 6 <= len(npcs) <= 8 and 6 <= len(g) <= 8, "V1 scale")
    return dict(textVerified=sum(row["verificationStatus"] == "VERIFIED"
                                 for row in material_rows(pack)),
                spokenReady=sum(bool(x["audioAssetId"]) for x in d.values()),
                themes=len(t), players=len(players), npcs=len(npcs), combinations=len(eligible),
                places=len(p), awaitingPlaces=sorted(g.keys() - p.keys()), notes=len(m),
                phrases=len(d), noAudio=sum(x["audioAssetId"] is None for x in d.values()),
                stories=len(b), endings=len(e), missingArt=[k for k, v in (t | c).items()
                                                          if not v.get("assetIds")])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--merge-preview", type=Path, help="Existing B place array, emit to stdout")
    parser.add_argument("--inspect-material", help="Inspect a single culture record")
    args = parser.parse_args()
    data = load()
    result = check(data)
    if args.inspect_material:
        result = index(list(material_rows(data["pack"])), "materialId")[args.inspect_material]
    elif args.merge_preview:
        result = merge_places(read(args.merge_preview), data["pack"]["placePatches"])
    print(json.dumps(result, ensure_ascii=False, indent=2))

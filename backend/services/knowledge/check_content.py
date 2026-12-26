"""Classic content checks."""
import argparse
import hashlib
import json
import re
from copy import deepcopy
from pathlib import Path
from urllib.parse import urlsplit
from backend.models.planning import Character, Place, TaskTemplate
from backend.content.schema import Story
from backend.services.knowledge.catalogue import ROOT, KEYS, load, obj

KINDS = dict(HISTORY="HISTORY", ART="POETRY", LEGEND="LEGEND", NATURE="LOCAL", LOCAL="LOCAL")


def need(test, detail):
    if not test:
        raise ValueError(str(detail))


def read(path):
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=obj,
                      parse_constant=lambda x: need(False, x))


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


def check(data, v1=True):
    reg = {row["url"]: row["title"] for row in data["sources"]}
    need(len(reg) == len(data["sources"]) and all(map(string, reg.values())), "source index")
    db = {k: index(data[k], key) for k, key in KEYS.items() if k != "sources"}
    t, c, p, g, a, d, s, b, m, e, ev = (db[k] for k in (
        "themes", "characters", "places", "stations", "assets", "dialects", "stories",
        "storyLinks", "culture", "endings", "events"))
    tasks = db["tasks"] | db["interactions"]
    need(not db["tasks"].keys() & db["interactions"].keys(), "duplicate task")
    need(db["taskLinks"].keys() == tasks.keys() and db["profiles"].keys() == c.keys()
         and b.keys() == s.keys(), "extension coverage")
    flat = [key for table in (t, c, g, a, d, s, m, e, ev, tasks) for key in table]
    need(len(flat) == len(set(flat)), "business id collision")
    players, npcs, pairs = set(), set(), set()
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
            if "placeIds" in r:
                seq(r["placeIds"], table, g, table in ("characters", "dialects"))
    for pid, row in p.items():
        need(pid in g and row["displayName"] == g[pid]["displayName"], pid)
        projection(Place, row)
        fields(row, "displayName area intro meaning", "observables restrictions tags")
        for item in row["cultureNotes"]:
            note(item)
    for key, row in c.items():
        fields(row, "characterId displayName characterType era background personality behavior "
               "speechStyle visual", "abilities tags", "isPlayable canBeNpc relationships placeIds "
               "assetIds culture verificationStatus sourceUrls sourceGap")
        role = projection(Character, row)
        if role.isPlayable:
            players.add(key)
        if role.canBeNpc:
            npcs.add(key)
        if role.characterType != "ORIGINAL" or "verificationStatus" in row:
            sources(row, reg)
            need(row["verificationStatus"] == "VERIFIED", key)
        contacts = index(row.get("relationships", []), "characterId")
        need(contacts.keys() <= c.keys() and key not in contacts, key)
        for other, r in contacts.items():
            fields(r, "relation")
            need(any(x["characterId"] == key for x in c[other].get("relationships", [])),
                 ("unpaired", key, other))
            if c[other]["era"] != row["era"]:
                need(any(x in r["relation"] for x in ("后人", "非相识", "并非同时代")), r)
        fields(db["profiles"][key], "outer inner motive values initialKnowledge unknown "
               "disclose guidance approach layer")
    for key, r in g.items():
        fields(r, "displayName area intro npcId", "restrictions")
        need(r["coordinateStatus"] == "PENDING", key)
    need(set(seq([r["npcId"] for r in g.values()], "residents", npcs)) == npcs, "resident map")
    for key, r in t.items():
        fields(r, "themeId displayName intro experience emotion culture",
               "styles playableCharacterIds directions limits tags", "assetIds")
        seq(r["playableCharacterIds"], key, players)
        pairs.update((key, role) for role in r["playableCharacterIds"])
    need({role for _, role in pairs} == players, "orphan player")
    for key, r in d.items():
        fields(r, "phraseId displayName mandarinMeaning context culture verificationStatus",
               optional="dialectText placeIds audioAssetId sourceUrls sourceGap")
        sources(r)
        need("placeIds" in r, key)
        if r["verificationStatus"] == "VERIFIED":
            fields(r, "dialectText")
        audio = r["audioAssetId"]
        if audio is None:
            fields(r, "sourceGap")
        else:
            need(audio in a and a[audio]["type"] == "DIALECT_AUDIO"
                 and a[audio]["usage"] == "CLEARED" and r["verificationStatus"] == "VERIFIED", key)
    seq([r["text"] for r in m.values()], "unique culture")
    for key, r in m.items():
        fields(r, "title kind text observable")
        need(r["placeId"] in g and r["kind"] in KINDS, key)
        sources(r, reg)
        need(r["verificationStatus"] == "VERIFIED", key)
        reviewed = json.dumps([r["text"], r["sourceUrls"]], ensure_ascii=False)
        need(hashlib.sha256(reviewed.encode()).hexdigest() == r["noteDigest"], key)
    for key, r in e.items():
        fields(r, "displayName emotion conditionMeaning preserve forbid guidance")
        need(r["themeId"] in t, key)
    seq([x["code"] for x in b.values()], "story codes")
    used_ends, supported = set(), set()
    for key, r in b.items():
        story = s[key]
        Story.model_validate(story)
        fields(story, "storyId motif conflict emotion goal culture", "turns endings tags")
        fields(r, "category background intervention freedom", "placeIds")
        seq(r["roleIds"], key, players)
        seq(r["themeIds"], key, t)
        seq(r["characterIds"], key, npcs)
        seq(r["materialIds"], key, m)
        need(all(m[i]["placeId"] in r["placeIds"] for i in r["materialIds"]), key)
        need(set(r["themeIds"]) <= set(story["tags"]), key)
        need({g[i]["npcId"] for i in r["placeIds"]} == set(r["characterIds"]), key)
        if len({c[x]["era"] for x in r["characterIds"]}) > 1:
            need(r["category"] == "原创串联", key)
        seq(story["endings"], key, e)
        need(set(story["endings"]) == set(r["endingIds"]), key)
        need({e[z]["themeId"] for z in story["endings"]} == set(r["themeIds"]), key)
        used_ends.update(story["endings"])
        supported.update((i, j) for i in r["themeIds"] for j in r["roleIds"] if (i, j) in pairs)
    need(used_ends == e.keys() and supported == pairs, "unreachable ending or player")
    need(any(len(x["themeIds"]) > 1 for x in b.values()), "no shared story")
    for theme in t:
        need(sum(theme in x["themeIds"] for x in b.values()) > 1, theme)
    for key, task in tasks.items():
        fields(task, "displayName taskType action cultureLink meaning",
               "observe plotUses tags restrictions placeIds")
        link = db["taskLinks"][key]
        fields(link, "result decline adjudication")
        seq(link["roleIds"], key, players)
        seq(link["materialIds"], key, m)
        need(all(m[x]["placeId"] in task["placeIds"] for x in link["materialIds"]), key)
        if key in db["tasks"]:
            for field in TaskTemplate.model_fields:
                need(field in task, field)
            projection(TaskTemplate, task)
            for tag in task["allowedTagIds"]:
                uid(tag)
            for phrase in task["allowedPhraseIds"]:
                need(phrase in d and d[phrase]["audioAssetId"], phrase)
        else:
            need(task["taskType"] in {"CLUE", "CHOICE", "OBSERVE", "WRITE", "LISTEN",
                                      "DIALOGUE", "DIALECT_TEXT", "READ"}, key)
            need(task["integration"] == "CONTENT_ONLY", key)
            if task["taskType"] == "DIALECT_TEXT":
                for phrase in seq(task["phraseIds"], key, d):
                    need(d[phrase]["verificationStatus"] == "VERIFIED", phrase)
    event_tasks, story_sites = set(), set()
    for key, r in ev.items():
        fields(r, "name background motive goal effect logicStatus", "needs possibleResults placeIds")
        seq(r["storyIds"], key, b)
        seq(r["themeIds"], key, t)
        seq(r["materialIds"], key, m)
        seq(r["taskIds"], key, tasks)
        need({g[x]["npcId"] for x in r["placeIds"]} == set(r["characterIds"]), key)
        need({i for j in r["storyIds"] for i in b[j]["themeIds"]} == set(r["themeIds"]), key)
        need({i for j in r["taskIds"] for i in db["taskLinks"][j]["materialIds"]}
             == set(r["materialIds"]), key)
        for story in r["storyIds"]:
            need(set(r["placeIds"]) <= set(b[story]["placeIds"]), key)
            story_sites.update((story, place) for place in r["placeIds"])
            for task in r["taskIds"]:
                need(set(r["placeIds"]) <= set(tasks[task]["placeIds"]), key)
                need(set(b[story]["roleIds"]) <= set(db["taskLinks"][task]["roleIds"]), key)
                event_tasks.add(task)
    need({x for row in [*ev.values(), *b.values()] for x in row["materialIds"]}
         == m.keys(), "orphan material")
    need(event_tasks == tasks.keys(), "unused task")
    need(story_sites == {(k, p) for k, r in b.items() for p in r["placeIds"]}, "story site")
    for site in g:
        need(sum(site in x["placeIds"] for x in tasks.values()) == 4, site)
        need(sum(site in x["placeIds"] for x in ev.values()) >= 2, site)
    result = dict(themes=len(t), players=len(players), npcs=len(npcs), shared=len(players & npcs),
                  people=len(c), stations=len(g), stories=len(s), events=len(ev), tasks=len(tasks),
                  culture=len(m), phrases=len(d), endings=len(e))
    if v1:
        need(list(result.values()) == [3, 6, 10, 3, 13, 10, 15, 45, 40, 60, 8, 12], result)
    return dict(**result, combinations=len(pairs), geoRows=len(p), publicTasks=len(db["tasks"]),
                extendedTasks=len(db["interactions"]), noAudio=sum(not x["audioAssetId"] for x in d.values()),
                unboundArt=sum(not r.get("assetIds") for r in [*t.values(), *c.values()]))


def patches(data):
    for station in data["stations"]:
        pid = station["placeId"]
        items = [r for r in data["culture"] if r["placeId"] == pid]
        notes = [dict(kind=KINDS[r["kind"]], text=r["text"], sourceUrls=r["sourceUrls"],
                      verificationStatus=r["verificationStatus"]) for r in items]
        yield dict(placeId=pid, displayName=station["displayName"], intro=station["intro"],
                   meaning=station["intro"], restrictions=station["restrictions"],
                   tags=[pid], observables=list(dict.fromkeys(x["observable"] for x in items)),
                   cultureNotes=notes, sourceUrls=list(dict.fromkeys(
                       url for r in items for url in r["sourceUrls"])))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--merge-preview", type=Path)
    parser.add_argument("--inspect-material")
    args = parser.parse_args()
    data = load()
    result = check(data)
    if args.merge_preview:
        result = merge_places(read(args.merge_preview), list(patches(data)))
    if args.inspect_material:
        result = index(data["culture"], "materialId")[args.inspect_material]
    print(json.dumps(result, ensure_ascii=False, indent=2))
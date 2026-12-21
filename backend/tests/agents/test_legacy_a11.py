import json
import unittest

from backend.tests.agents.legacy_a11 import CONTENT, check, load, index, pairings


class LegacyA11Tests(unittest.TestCase):
    def setUp(self):
        self.data = load()

    def test_catalogue(self):
        result = check(self.data)
        self.assertEqual([result[k] for k in ("themes", "players", "npcs", "people",
                                             "places", "assets")], [3, 6, 8, 12, 8, 27])

    def test_demo_anchors(self):
        demo = json.loads((CONTENT / "demo.json").read_text(encoding="utf8"))
        snapshot = demo["snapshot"]
        request = snapshot["request"]
        theme = next(t for t in self.data["themes"] if t["themeId"] == request["themeId"])
        self.assertIn(request["roleId"], theme["playableCharacterIds"])
        for stop in snapshot["route"]["stops"]:
            self.assertIn(stop["placeId"], self.data["candidates"])
        self.assertEqual(set(snapshot["acquiredFactIds"]), {"met_bai", "trust_bai"})

        candidate = demo["responses"][-1]["candidate"]
        stop, = candidate["remainingRoute"]["stops"]
        self.assertEqual((stop["stopId"], stop["placeId"]), ("s4", "sudi"))
        self.assertEqual(stop["tasks"], [{"eventId": "qing_testimony", "taskId": "ask_qing",
                                         "taskInstanceId": "item_4"}])
        self.assertEqual(candidate["projectedFactIds"], ["heard_doubt"])
        self.assertEqual(candidate["endingId"], "shouxin_zaihui")

    def test_theme_matrix(self):
        people = index(self.data["characters"], "characterId")
        themes = index(self.data["themes"], "themeId")
        pairs = pairings(self.data["grid"], people, themes)
        for theme, players, npcs in (
            ("draft_romance", "draft_xu draft_bai painter embroiderer florist",
             "draft_xu draft_bai draft_qing shen liu gui du"),
            ("friendship", "painter embroiderer traveler florist", "shen liu gui du wen"),
            ("heritage", "traveler painter", "shen wen"),
        ):
            self.assertEqual({p for t, p, _ in pairs if t == theme}, set(players.split()))
            self.assertEqual({n for t, _, n in pairs if t == theme}, set(npcs.split()))
        self.assertEqual(len(pairs), 31)
        self.assertTrue(all(p != n and people[p]["era"] == people[n]["era"]
                            for _, p, n in pairs))

    def test_bad_names(self):
        for key in ("ex_su", "Sudi", "sudi", "bad-id"):
            with self.subTest(key=key), self.assertRaises(ValueError):
                data = load()
                data["candidates"][-1] = key
                check(data)

    def test_self_or_time_travel(self):
        grid = self.data["grid"]
        row = next(r for r in grid if r[0] == "许仙")
        for label in ("许仙", "桂嫂"):
            col = grid[0].index(label)
            old = row[col]
            row[col] = "爱·同行"
            with self.assertRaises(ValueError):
                check(self.data)
            row[col] = old

    def test_references_and_fields(self):
        for key, value in (("assetIds", ["missing", "avatar_xu", "name_xu"]),
                           ("placeIds", ["phantom"]), ("knowledge", "spoiler"),
                           ("relationships", [{"characterId": "draft_xu", "relation": "本人"}]),
                           ("sourceUrls", [])):
            data = load()
            xu = next(p for p in data["characters"] if p["characterId"] == "draft_xu")
            xu[key] = value
            with self.assertRaises(ValueError):
                check(data)

    def test_unplayable(self):
        for roles in ([], ["draft_qing"], ["ghost"]):
            data = load()
            data["themes"][0]["playableCharacterIds"] = roles
            with self.assertRaises(ValueError):
                check(data)

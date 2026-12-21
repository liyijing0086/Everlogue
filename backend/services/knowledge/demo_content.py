"""五组离线检索。--full 输出供生成端使用的局部上下文。"""
import argparse
import json

from .catalogue import Catalogue

CASES = [
    ("duanqiao", "romance", "scholar", "event_token", "bridge_meeting"),
    ("qingbo_gate", "romance", "messenger", "event_rumor", "between_worlds"),
    ("duanqiao", "friendship", "bai_suzhen", "event_escort", "green_white"),
    ("crane_pavilion", "friendship", "su_shi", "event_scroll", "across_scroll"),
    ("yue_temple", "patriotism", "yue_fei", "event_wall", "loyalty"),
]


def examples(full=False):
    cat = Catalogue()
    for case in CASES:
        ctx = cat.context(*case)
        events = cat.events(*case[:3])
        stories = dict.fromkeys(k for ev in events for k in ev["storyIds"])
        yield dict(player=ctx["role"]["displayName"], site=ctx["place"]["displayName"],
                   resident=cat.npc(case[0])["displayName"],
                   stories=[cat.db["stories"][s]["motif"] for s in stories],
                   events=[ev["name"] for ev in events],
                   tasks=[t["displayName"] for t in cat.tasks(*case[:3])],
                   context=ctx if full else [ctx["mode"], ctx["story"]["motif"],
                                             ctx["event"]["name"],
                                             [n["title"] for n in ctx["narratorOnly"]],
                                             [x["displayName"] for x in ctx["taskOptions"]],
                                             ctx["role"]["approach"]])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--full", action="store_true")
    for example in examples(parser.parse_args().full):
        print(json.dumps(example, ensure_ascii=False))

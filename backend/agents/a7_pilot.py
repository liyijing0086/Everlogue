"""Opt-in small real-model pilot and isolated correction controls."""
import json
from pathlib import Path
from backend.tests.agents.test_a47b import case
from backend.agents.continuity import compose
from backend.services.llm.chat import Chat


def trial(mode, client):
    item, chapter = case("A")
    page = compose(item,item.cursor,chapter,chapter.actions[0],client,lambda:None,mode)
    trace = [x for x in item.journal.audit if "node" in x]
    return dict(mode=mode,calls=len(trace),fallback=page.get("fallback",False),
                tokens=sum((x.get("usage") or {}).get("total_tokens",0) for x in trace),
                ms=sum(x.get("ms") or 0 for x in trace),
                nodes=[{k:x.get(k) for k in ("node","attempt","errors","basis")} for x in trace])


class Fault:
    synthetic_fault = True
    def __init__(self):
        self.failed = False
        self.turn = 0

    def call(self,prompt,**kw):
        actor = "line" in json.loads(prompt)["template"]
        if actor and not self.failed:
            self.failed = True
            return {"content":"{}"}, {}
        self.turn += 1
        sample = {"line":"把话留在纸边吧。"} if actor else {"opening":"你可以再想一想。" if self.turn==1 else "金钗二字，先留在纸上。","guide":"请听对方说完。"}
        return {"content":json.dumps(dict(sample,refs=[]))}, {}


def controls():
    local = trial("ours",Fault())
    no_feedback = trial("no_feedback",Fault())
    whole = Fault()
    first = trial("no_feedback",whole)
    second = trial("no_feedback",whole) if first["fallback"] else None
    return dict(local=local,no_feedback=no_feedback,whole=[first,second],
                without_sort=trial("no_sort",Fault()),without_cross=trial("no_cross",Fault()))


if __name__ == "__main__":
    chat=Chat()
    chat.retries=0
    data=dict(case="A",source="A4-7B isolated editorial test",simulated=controls(),real=[])
    for arm in ("A","B","ours"):
        data["real"].append(trial(arm,chat))
        Path("docs/A7-t3-pilot.json").write_text(json.dumps(data,ensure_ascii=False,indent=2),"utf8")
        print(arm,data["real"][-1]["calls"],data["real"][-1]["tokens"])

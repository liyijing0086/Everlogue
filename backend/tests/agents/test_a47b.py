"""Offline by default. python -m backend.tests.agents.test_a47b runs metered public examples."""
import json
from pathlib import Path
from dataclasses import replace
from backend.agents.continuity import Journal, Record, compose, inspect_output
from backend.agents.a47 import Chat
from backend.tests.agents.test_a47 import trial, submit, clue


def case(code):
    item=trial("painter" if code=="H" else "scholar")
    item.journal=Journal()
    chapters=item.result["context"].chapters
    e=clue("伞" if code=="B" else "金钗")
    e["explanation"]="借还与重逢" if code=="B" else "初次相识"
    a=submit(item,"REFUSED") if code=="F" else submit(item,e=e)
    item.journal.add(item,chapters[0],chapters[0].actions[0],a)
    item.journal.records[0]=replace(item.journal.records[0],id="m1")
    item.cursor=item.revision=1
    if code in "CDEG":
        c=chapters[1]
        a=submit(item,e=dict(kind="DIALECT_TEXT",option="只剩一点路",response="暂不转达" if code=="C" else "转达"))
        item.journal.add(item,c,c.actions[0],a)
        item.journal.records[1]=replace(item.journal.records[1],id="m2")
        item.cursor=item.revision=2
        if code=="E":
            item.journal.records.append(Record("m3",item.trip,2,1,"receipt","test","test_delivery",
                "测试已送达：路近是一句安慰",True,(chapters[2].voice["characterId"],)))
        if code=="G":
            a=submit(item,e=dict(kind="WRITE",length=4,origin="USER"),allow=False)
            item.journal.add(item,chapters[2],chapters[2].actions[0],a)
            item.revision+=1
    return item,chapters[item.cursor]


def test_projections():
    for code in "ABCDEFGH":
        i,c=case(code)
        j=i.journal
        def read(actor=False):
            return j.select(i.trip,i.revision,i.cursor,c,actor)[0]
        assert bool(read(True))==(code=="E")
        assert ("拒绝" if code=="F" else "伞" if code=="B" else "金钗") in read()["m1"]
        if code=="G":
            assert not j.records[-1].ai and len(j.select(i.trip,4,3,c,False)[0])==2
        assert not j.select("other",10,5,c,False)[0]
        assert not j.select(i.trip,0,5,c,False)[0]
        j.revoked.add("m1")
        assert "m1" not in read()
        j.invalid.add("m2")
        assert "m2" not in read()


def test_repair():
    i,c=case("F")
    class Stub:
        def call(self,prompt,**kw):
            d=json.loads(prompt)
            if "speaker" in d:
                assert not d["memory"]
                result=dict(line="你怎么看？",refs=[])
            else:
                result=dict(opening="暂留疑问" if "repair" in d else "你选择了金钗",guide="读一读",refs=["m1"])
            return dict(content=json.dumps(result)),{}
    page=compose(i,1,c,c.actions[0],Stub(),lambda:None)
    assert page["opening"]=="暂留疑问"
    assert [x["node"] for x in i.journal.audit if "node" in x]==["opening","opening","line"]
    assert "UNKNOWN_FACT" in inspect_output(i.result["context"],c,"已收到消息",[],{}, {},True)


def experiment():
    out=[]
    chat=Chat()
    chat.retries=0
    for code in "ABHCDEF":
        for mode in (["A","B","ours"] if code in "AB" else ["ours"]):
            i,c=case(code)
            page=compose(i,i.cursor,c,c.actions[0],chat,lambda:None,mode,True)
            out.append(dict(case=code,mode=mode,page=page,trace=i.journal.audit))
            Path("docs/A4-7B-live.json").write_text(json.dumps(out,ensure_ascii=False,indent=2),encoding="utf8")
            print(code,mode,page.get("fallback",False),flush=True)


if __name__=="__main__":
    experiment()


def test_before_operation():
    i,c=case("A")
    for phrase in ("你方才选读", "你既辨过"):
        assert "ACTION_FABRICATION" in inspect_output(i.result["context"],c,phrase,[],{},{},True)

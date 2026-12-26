from uuid import uuid4
from types import SimpleNamespace
import json
import pytest
from fastapi import HTTPException
from backend.agents import a47
from backend.tests.agents.test_a45 import FakeChat, Production, editorial


def trial(role="scholar"):
    state=Production(FakeChat()).run(editorial(role))
    return SimpleNamespace(result=state,proposal={},cursor=0,revision=0,last=None,receipts={},pack=b"test",trip="test")


def submit(item,status="SUBMITTED",e=None,allow=True):
    card=a47.handle(item,None,lambda:None)
    return a47.Attempt(binding=card["binding"],status=status,submissionId=uuid4().hex,
        evidence=e,consent=dict(ai=allow,npc=allow))


def clue(option="伞"):
    return dict(kind="CLUE",option=option,explanation="我想核对相遇时的信物")


def test_flow(monkeypatch):
    assert len(a47.inventory())==40
    item=trial()
    calls=[]
    class Mock:
        def call(self,data,**kwargs):
            calls.append(data)
            line=["已获得事实","下一站","你想怎样解释？"][min(len(calls)-1,2)]
            return {"content":json.dumps(dict(line=line))},{}
    monkeypatch.setattr(a47,"Chat",Mock)
    def run(a):
        return a47.handle(item,a,lambda:None)
    a=submit(item,e=clue())
    stale=submit(item,e=clue())
    wrong=submit(item,e=clue())
    wrong.binding["taskInstanceId"]="fake"
    with pytest.raises(HTTPException):
        run(wrong)
    assert run(a)==run(a)
    assert len(calls)==3
    with pytest.raises(HTTPException):
        run(stale)
    run(submit(item,"CANCELLED"))
    run(submit(item,"REFUSED"))
    run(submit(item,"NEXT"))
    run(submit(item,e=dict(kind="DIALECT_TEXT",option="只剩一点路",response="转达")))
    run(submit(item,"NEXT"))
    before=len(calls)
    wish=dict(kind="WRITE",length=2,origin="USER")
    with pytest.raises(HTTPException):
        run(submit(item,e=dict(wish,text="私密"),allow=False))
    assert run(submit(item,e=wish,allow=False))["receipt"]["formal"]=="未判定"
    assert len(calls)==before
    assert run(submit(item,"NEXT"))["end"]


if __name__=="__main__":
    from pathlib import Path
    results=[]
    for role,index,e in [("scholar",0,clue()),("painter",0,clue()),("scholar",0,clue("金钗")),
                         ("scholar",1,dict(kind="DIALECT_TEXT",option="只剩一点路",response="暂不转达")),
                         ("scholar",2,dict(kind="WRITE",text="愿故人平安",length=5,origin="USER"))]:
        item=trial(role)
        item.cursor=index
        receipt=a47.handle(item,submit(item,e=e),lambda:None)["receipt"]
        results.append(dict(role=role,index=index,line=receipt["line"],usage=receipt["usage"]))
        Path("docs/A4-7-live.json").write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding="utf8")


def test_multiple_instances():
    item=trial()
    chapter=item.result["context"].chapters[0]
    chapter.actions.append(dict(chapter.actions[0],taskInstanceId="other"))
    def step(a):
        return a47.handle(item,a,lambda:None)
    step(submit(item,"REFUSED",allow=False))
    next_card=step(submit(item,"NEXT"))
    assert next_card["binding"]["taskInstanceId"]=="other"
    assert next_card["binding"]["placeId"]=="duanqiao"
    with pytest.raises(HTTPException):
        step(submit(item,e=clue("非法选项"),allow=False))
    step(submit(item,e=clue(),allow=False))


def test_reuse():
    rows=a47.inventory()
    clues=[r for r in rows.values() if r["taskType"]=="CLUE"]
    assert len({c["placeId"] for c in clues})>1
    for card in clues:
        assert card["options"]
        a47.Choice(kind="CLUE",option=card["options"][0],explanation="异文")

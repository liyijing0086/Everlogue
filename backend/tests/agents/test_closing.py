import json
from pathlib import Path
from backend.tests.agents.test_a47b import case
from backend.agents.closing import finish, project, valid
from backend.agents.a47c import Practice, proposal, available
from backend.agents.t3_context import retrieve
from backend.tests.agents.test_a47 import submit
from backend.agents.continuity import Journal


class Offline:
    def call(self,*args,**kw):
        raise TimeoutError()


def test_summary():
    i,c=case("D")
    i.early=True
    r=finish(i,lambda:None,Offline())
    assert r["summary"]["fallback"] and "雷峰塔" not in r["summary"]["stations"]
    assert finish(i,lambda:None,Offline()) is r
    i.journal.revoked.add("m1")
    assert "金钗" not in str(finish(i,lambda:None,Offline()))
    assert not valid(i.result["context"],"你已经到访雷峰塔",{},False)
    assert not valid(i.result["context"],"你选了金钗",{},True)
    assert len(project(case("G")[0])["memory"])==2


def test_invalid_reference():
    i,c=case("A")
    class Inject:
        def call(self,prompt,**kw):
            d=json.loads(prompt)
            return dict(content=json.dumps({k:dict(text="虚构",refs=["fake"]) for k in d["template"]})),{}
    result=finish(i,lambda:None,Inject())
    assert "虚构" not in str(result) and result["summary"]["fallback"]


def sample(code):
    i,c=case({"A":"C","B":"D","C":"H","D":"F","E":"A"}.get(code,"A"))
    if code in ("友情","家国"):
        data=Practice(theme="friendship" if code=="友情" else "patriotism",role="scholar",story="",task="")
        data.story,data.task=next(iter(available(data)))
        ctx=retrieve(proposal(data))
        i.result=dict(context=ctx)
        i.cursor=0
        i.journal=Journal()
        c=ctx.chapters[0]
        i.journal.add(i,c,c.actions[0],submit(i,"REFUSED"))
        i.revision+=1
        return i
    if code=="B":
        from dataclasses import replace
        i.journal.records[0]=replace(i.journal.records[0],summary="选择伞；关注重逢")
    if code=="E":
        i.early=True
        return i
    if i.cursor==1:
        i.journal.add(i,c,c.actions[0],submit(i,e=dict(kind="DIALECT_TEXT",option="只剩一点路",response="暂不转达")))
        i.cursor=i.revision=2
    c=i.result["context"].chapters[2]
    i.journal.add(i,c,c.actions[0],submit(i,e=dict(kind="WRITE",length=4,origin="USER"),allow=False))
    i.cursor=i.revision=3
    return i


def test_variants():
    for code in ["A","B","C","D","E","友情","家国"]:
        i=sample(code)
        r=finish(i,lambda:None,Offline())
        assert r["recap"] and not i.projection["ending"]


if __name__=="__main__":
    rows={}
    for code in ["A","B","C","D","E","友情","家国"]:
        i=sample(code)
        result=finish(i,lambda:None)
        rows[code]=dict(result=result,trace=i.summary_trace,hit=finish(i,lambda:None) is result)
        Path("docs/A4-9A-live.json").write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding="utf8")
        print(code,result["summary"]["title"],flush=True)


def test_no_private_content_or_other_hero():
    i=sample("B")
    r=finish(i,lambda:None,Offline())
    assert "个人互动" in str(r) and len(i.projection["memory"])==2
    assert not valid(i.result["context"],"你是画师",{},False)
    assert not valid(i.result["context"],"初雪",{},False)
    assert not valid(i.result["context"],"你已完成了任务",{},False)


def test_photo_binding():
    from backend.agents.a47 import Photograph, Attempt
    import pytest
    from pydantic import ValidationError
    with pytest.raises(ValidationError):
        Photograph(kind="PHOTO",option="天空",tagId="sky",localRef="0"*32,jpeg="not-image")


def test_photo_requires_separate_permission():
    from backend.agents.a47 import handle, inventory
    from fastapi import HTTPException
    import pytest
    i=sample("A")
    data=Practice(theme="friendship",role="scholar",story="",task="")
    data.story,data.task=next(k for k,v in available(data).items() if v["kind"]=="PHOTO")
    i.result=dict(context=retrieve(proposal(data)),practice=True,online=False)
    i.cursor=0
    i.journal=Journal()
    task=inventory()[data.task]
    e=dict(kind="PHOTO",localRef="1"*32,option=task["options"][0],tagId=next(iter(task["tags"])),jpeg="/9j/AA==")
    import backend.tests.agents.test_a47 as fixtures
    with pytest.raises(HTTPException):
        handle(i,fixtures.submit(i,e=e,allow=False),lambda:None)
    e.pop("jpeg")
    result=handle(i,fixtures.submit(i,e=e),lambda:None)
    assert "localRef" not in str(result["receipt"])
    assert "未核验" in str(project(i)["memory"])

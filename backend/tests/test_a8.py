"""Real T1/T2, no network. A4 editorial engine in its offline test mode."""
from uuid import uuid4
import pytest
from fastapi import HTTPException
from backend.agents import a8
from backend.agents.a47c import Practice, proposal


def uid():
    return uuid4().hex


def test_active_session_snapshot_survives_restart(tmp_path, monkeypatch):
    monkeypatch.setattr(a8, "SESSION_DIR", tmp_path)
    q = a8.Setup(theme="romance", role="scholar", start="duanqiao",
                 end="leifeng_pagoda", minutes=90, hour=9, preference="故事")
    item = a8.make(q, uid())
    item.result = {"story_flags": ["f1"], "story_catalog": {"tasks": []}}
    item.commands = {"cmd": b"digest"}
    a8._save_session(item)
    a8.sessions.pop(item.trip, None)
    restored = a8._load_session(item.trip)
    assert restored.trip == item.trip
    assert restored.result["story_flags"] == ["f1"]
    assert restored.commands["cmd"] == b"digest"
    assert restored.proposal["rows"] == item.proposal["rows"]
    assert restored.lock.acquire(timeout=1)
    restored.lock.release()


def offline(item):
    item.result=dict(context=a8.retrieve(item.proposal),practice=True,online=False)
    item.pending_generation=False


def begin(monkeypatch,minutes=90):
    monkeypatch.setattr(a8,"generate",offline)
    q=a8.Setup(theme="romance",role="scholar",start="duanqiao",end="leifeng_pagoda",
               minutes=minutes,hour=9,preference="故事")
    ticket=uid()
    def send(op, version=None, **kw):
        entry=a8.sessions.get(ticket)
        if version is None:
            version=entry.revision if entry else 0
        return a8.action(a8.Action(trip=ticket,command=kw.pop("command",uid()),op=op,version=version,**kw))
    assert send("plan",setup=q)["phase"]=="preview"
    assert send("start")["phase"]=="play"
    return send


def evidence(card):
    b=card["binding"]
    kind=b["taskType"]
    if kind=="WRITE":
        return dict(kind=kind,origin="USER",length=3)
    option=card["options"][0]
    if kind=="PHOTO":
        return dict(kind=kind,option=option,tagId=next(iter(card["tags"])),localRef=uid())
    if kind=="DIALECT_TEXT":
        return dict(kind=kind,option=option,response="暂不转达")
    return dict(kind=kind,option=option,explanation="从记忆与出处来理解")


def step(send, status="SUBMITTED"):
    card=send("resume")["card"]
    cmd=uid()
    attempt=dict(binding=card["binding"],submissionId=cmd,status=status,consent=dict(ai=False,npc=False))
    if status=="SUBMITTED":
        attempt["evidence"]=evidence(card)
    return send("task",command=cmd,attempt=attempt)


def test_tour_adjust_and_finish(monkeypatch):
    send=begin(monkeypatch)
    step(send)
    step(send,"NEXT")
    old=step(send)
    assert old["canAdjust"]
    pending=send("adjust")
    assert pending["adjustment"]
    declined = send("decline")
    assert declined["version"] > pending["version"] > old["version"]
    expected = dict(old, version=declined["version"])
    expected["card"] = dict(expected["card"], binding=dict(expected["card"]["binding"], stateVersion=declined["version"]))
    assert declined == expected
    send("adjust")
    changed=send("accept")
    assert changed["cursor"]==2 and changed["progress"]==2
    assert len(changed["route"])==3
    with pytest.raises(HTTPException):
        send("chat",old["version"],text="旧任务")
    while changed["phase"]=="play":
        step(send)
        changed=step(send,"NEXT")
    assert changed==send("resume")
    assert old["route"][2] not in changed["card"]["summary"]["stations"]


def test_dialogue_is_read_only(monkeypatch):
    send=begin(monkeypatch,36)
    first=send("resume")
    assert len(first["route"])==3
    for n in range(4):
        x=send("chat",text=str(n))
        assert x["version"]==first["version"] and x["card"]["receipt"] is None
    assert len(x["dialogue"])==3
    assert not send("forget")["dialogue"]
    assert send("finish")["card"]["summary"]["stations"]=="尚未互动"


def test_repair_failure_keeps_choice(monkeypatch):
    send=begin(monkeypatch)
    step(send)
    step(send,"NEXT")
    step(send)
    send("adjust")
    monkeypatch.setattr(a8,"generate",lambda _:1/0)
    failed=send("accept")
    assert failed["phase"]=="repair" and failed["progress"]==2
    monkeypatch.setattr(a8,"generate",offline)
    assert send("retry")["cursor"]==2


def test_all_types(monkeypatch):
    from fastapi import FastAPI
    from fastapi.testclient import TestClient
    from time import monotonic
    app=FastAPI()
    app.include_router(a8.router)
    client=TestClient(app)
    monkeypatch.setattr(a8,"sessions",{})
    seen={}
    for theme in a8.menu()["themes"]:
        for role in theme["roles"]:
            for x in a8.choices(theme["id"],role["id"]):
                seen.setdefault(x["task"],(theme["id"],role["id"],x))
    assert len(seen)==40
    kinds=set()
    for task,(theme,role,x) in seen.items():
        plan=proposal(Practice(theme=theme,role=role,task=task,story=x["story"]))
        i=a8.Candidate(uid(),uid(),a8.PlanSource(),b"test",plan,1)
        offline(i)
        card=a8.handle(i,None,a8.guard)
        kinds.add(card["binding"]["taskType"])
        attempt=a8.Attempt(binding=card["binding"],submissionId=uid(),status="SUBMITTED",
                          consent=dict(ai=False,npc=False),evidence=evidence(card))
        i.epoch=1
        i.pending_generation=False
        i.total=36
        i.dialog=[]
        i.commands={}
        i.bindings={}
        i.adjustment=None
        i.expires=monotonic()+120
        for j,row in enumerate(i.proposal["rows"]):
            row.update(slot=str(j),taskName=x["name"],name=x["station"])
        a8.sessions[i.trip]=i
        payload=attempt.model_dump()
        payload["binding"]=a8.view(i)["card"]["binding"]
        body=dict(op="task",trip=i.trip,version=i.revision,command=attempt.submissionId,attempt=payload)
        res=client.post("/a4/tour/action",json=body)
        assert res.status_code==200,res.text
        assert res.json()["card"]["receipt"]["formal"]=="未判定"
        assert client.post("/a4/tour/action",json=body).json()==res.json()
        assert i.revision==body["version"]+1
    assert len(kinds)==9


def test_chat_online_guard_and_scope(monkeypatch):
    from backend.agents import a47
    import json
    requests=[]
    class Client:
        def call(self, payload, **options):
            requests.append(json.loads(payload))
            return {"content":'{"line":"纸上的两个说法，且留着并读。"}'},{}
    monkeypatch.setattr(a47,"Chat",Client)
    send=begin(monkeypatch)
    item=a8.sessions[send("resume")["trip"]]
    item.result["online"]=True
    send("chat",text="这段故事呢")
    send("chat",text="再讲一点")
    assert len(requests[-1]["此前答复"])==1 and not item.journal.records
    send("forget")
    send("chat",text="给我提示")
    assert requests[-1]["此前答复"]==[]


def test_dialect_invalid_reply_is_only_a_gloss(monkeypatch):
    from backend.agents import a47
    from backend.agents.t3_check import risks
    class BadChat:
        def call(self, *args, **kwargs):
            return {"content":'{"line":"taskInstanceId 你已经获得金钗"}'}, {}
    monkeypatch.setattr(a47, "Chat", BadChat)
    send=begin(monkeypatch)
    step(send)
    step(send,"NEXT")
    step(send)
    step(send,"NEXT")
    view=send("resume")
    item=a8.sessions[view["trip"]]
    ctx=item.result["context"]
    assert risks(ctx,ctx.chapters[item.cursor],"taskInstanceId")
    card=view["card"]
    assert card["binding"]["taskType"]=="DIALECT_TEXT"
    cmd=uid()
    item.result["online"]=True
    result=send("task",command=cmd,attempt=dict(binding=card["binding"],submissionId=cmd,
        status="SUBMITTED",consent=dict(ai=True,npc=True),evidence=evidence(card)))
    receipt=result["card"]["receipt"]
    assert receipt["line"].startswith("文字释义提示") and receipt["formal"]=="未判定"
    assert len(receipt["usage"])==3


def test_bad_speaker_fallback_only_in_rehearsal(monkeypatch):
    from backend.agents.t3_check import Speech, check_copy
    send=begin(monkeypatch)
    ctx=a8.sessions[send("resume")["trip"]].result["context"]
    model=a8.Production(None)
    model.trace.append({})
    s=dict(context=ctx,index=0,stage="character",attempts=2,
           draft=Speech(npcId="wrong",line="错误发言",factIds=[],choiceIds=[],completedIds=[]))
    assert model.review(s)["errors"][0].conflictType=="NPC"
    result=model.review(dict(s,plan={"tour":True}))
    assert result["stage"]=="done" and not check_copy(ctx,ctx.chapters[0],result["speech"])
    assert result["speech"].line!="错误发言"


def test_variant_changes_task_kinds():
    def kinds(variant):
        q=a8.Setup(theme="romance",role="bai_suzhen",start="qingbo_gate",end="leifeng_pagoda",
                   minutes=36,hour=9,preference="故事",variant=variant)
        item=a8.make(q,uid())
        return sorted({x["kind"] for x in item.bindings.values()})
    assert kinds("a") != kinds("b")
    assert len(kinds("a")) >= 4 and len(kinds("b")) >= 4


def test_opening_fallback_after_failed_checks(monkeypatch):
    from backend.agents.t3_check import Opening, check_copy
    send=begin(monkeypatch)
    ctx=a8.sessions[send("resume")["trip"]].result["context"]
    model=a8.Production(None)
    model.trace.append({})
    bad=Opening(title="断桥旧事",motive="你想听清这段旧话",goal="弄明白这件事",
                introduction="先听清，再决定下一步",opening="清波门 许仙 刚才走过这里。",
                factIds=[],choiceIds=[],completedIds=[],materialIds=list(ctx.chapters[0].culture)[:1])
    result=model.review(dict(context=ctx,index=0,stage="opening",attempts=2,
                             plan={"tour":True},draft=bad))
    assert result["stage"]=="character"
    assert not check_copy(ctx,ctx.chapters[0],result["opening"])
    assert "眼前旧事" in result["opening"].title


def test_repair_uses_bound_tasks_after_failed_model_correction(monkeypatch):
    from backend.agents.t3_check import check_beat
    send=begin(monkeypatch)
    ctx=a8.sessions[send("resume")["trip"]].result["context"]
    model=a8.Production(None)
    for idx,c in enumerate(ctx.chapters):
        result=model.direct(dict(context=ctx,index=idx,stage="repair",attempts=2,plan={"tour":True}))
        assert not check_beat(ctx,c,result["draft"])

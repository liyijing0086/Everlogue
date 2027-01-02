"""Read-only editorial recap. Raw text, photos and model dialogue stay out of the projection."""
from datetime import datetime, timezone, timedelta
import json
import re
from backend.services.llm.chat import Chat


def now():
    return datetime.now(timezone(timedelta(hours=8))).isoformat(timespec="minutes")


def project(item):
    ctx=item.result["context"]
    queue=[(c,a) for c in ctx.chapters for a in c.actions]
    j=item.journal
    events={}
    reasons={}
    ranked=[]
    seen=set()
    for r in reversed(j.records):
        if (r.trip!=item.trip or r.id in j.invalid or r.id in j.revoked or r.version>item.revision
                or r.source!="visitor" or not 0<=r.index<len(queue)):
            reasons[r.id]="invalid or revoked"
            continue
        c,a=queue[r.index]
        if (r.instance,r.event)!=(a["taskInstanceId"],a["eventId"]):
            reasons[r.id]="binding"
            continue
        if r.hint:
            reasons[r.id]="hint only"
            continue
        if not r.ai:
            reasons[r.id]="private"
            events.setdefault(r.index,(c,"个人互动，内容不展示"))
            continue
        events.setdefault(r.index,(c,r.summary))
        if r.summary in seen:
            reasons[r.id]="duplicate"
            continue
        seen.add(r.summary)
        score=4*r.pending+3*(r.index==0)+2*(r.index+1 in j.shown)+2*("选择" in r.summary)+int(r.index==item.cursor-1)
        ranked.append((score,r,c))
    ranked.sort(key=lambda x:(x[0],x[1].version),reverse=True)
    for n,(score,r,c) in enumerate(ranked):
        reasons[r.id]=("selected " if n<5 else "budget ")+str(score)
    focus=sorted(ranked[:5],key=lambda x:x[1].index)
    memory={r.id:c.name+" · "+r.summary[:110] for _,r,c in focus}
    public=[c.name+" · "+s for _,(c,s) in sorted(events.items())]
    return dict(trip=item.trip,version=item.revision,source=ctx.source,theme=ctx.theme,story=ctx.story["motif"],
                role=ctx.role["displayName"],memory=memory,reasons=reasons,recap=public,
                confirmed=list(ctx.history.completed),facts=list(ctx.history.facts),ending=None,
                stations="、".join(dict.fromkeys(c.name for c,_ in events.values().__reversed__())) or "尚未互动",
                sources=list(dict.fromkeys(url for c,_ in events.values() for x in c.culture.values() for url in x["sourceUrls"])),
                npc=list(dict.fromkeys(c.voice["displayName"] for _,r,c in focus if r.readers)),
                pending=[r.id for _,r,c in focus if r.pending],
                refused=[r.id for _,r,c in focus if "拒绝" in r.summary])


def valid(ctx,text,memory,actor=False):
    if not isinstance(text,str) or not 1<=len(text.strip())<=240:
        return False
    basis=" ".join(memory.values())
    if re.search("雪落|雪化|初雪|雪未消|金钗在匣|你方才说|你曾说|已经转达|收到消息",text):
        return False
    if re.search(r"已到|到访|抵达|走过|游遍|任务完成|完成了|通过|成功送达|已送达|收到|解锁|获得|结局|成就|史实|史载|私人|照片|你说[：:‘“]|[a-z]+_|https?://|[0-9a-f]{16}",text):
        return False
    if "拒绝" in basis and re.search("你选了|你拿到|辨认出",text):
        return False
    if "暂不转达" in basis and re.search("愿意转达|你转达了",text):
        return False
    if any(w in text and w not in basis for w in [*ctx.places.values(),"金钗","伞","转达","拒绝"]):
        return False
    if actor and any(w in text for w in ("你曾","你先前","我知道你","你刚才")):
        return False
    return not any("你是"+w in text and w!=ctx.role["displayName"] for w in ("画师","书生","信使"))


def choose_ending(arc, flags):
    if not arc:
        return None, False
    for ending in (getattr(arc, "ending", None), getattr(arc, "fallbackEnding", None)):
        if ending and set(ending.required) <= set(flags):
            return ending, True
    return getattr(arc, "ending", None), False


def finish(item,guard,client=None):
    ctx=item.result["context"]
    j=item.journal
    key=(item.revision,frozenset(j.invalid),frozenset(j.revoked),
         frozenset(item.result.get("story_flags", [])))
    if getattr(item,"summary_key",None)==key:
        return item.summary
    view=project(item)
    mem=view["memory"]
    role=ctx.role
    anchor=next(iter(mem.values()),view["story"])
    result=dict(title=role["displayName"]+"手记 · "+anchor[:18],tagline=ctx.story["conflict"],
                review="以"+role["displayName"]+"的眼光再看《"+view["story"]+"》。"+"；".join(mem.values()),
                epilogue="这一页停在这里。"+role["approach"]+"，也可以留给下一次。",
                short=anchor+"。"+role["behavior"]+"。",farewell="未尽之意，容你下次再问。")
    trace=[]
    online=item.result.get("online",True)
    if client is None and online and mem:
        try:
            client=Chat()
            client.retries=0
        except ValueError:
            pass
    fallback=False
    def generate(fields,data,actor=False):
        nonlocal fallback
        pending=list(fields)
        if not client or not data["memory"]:
            fallback=True
            return
        for n in range(3):
            guard()
            data["template"]={k:{"text":"文字","refs":["实际引用的记忆键"]} for k in pending}
            system=("仅返回template形状的JSON。每字段引用至少一个给定记忆键，键不进入正文。"
                    "仅为测试故事，别把断桥残雪当成真实下雪。勿虚构到访、动作、完成、消息送达、史料和原话。勿提人名地名。"
                    "根据身份观察方式和实际选项创作，传说只作旧事和背景，意愿不等于发生。"
                    +("以角色口吻写一句具体的临别寄语，说人物自己的生活和牵挂，不替游客决定。" if actor else
                      "title十四字内，tagline一句话，review约百字回顾人物选择与关系变化，不强行首尾呼应；epilogue写人物后续的日常生活，不用物件升华；short六十字内适合卡片。只写要求的字段。"))
            stats={}
            try:
                msg,stats=client.call(json.dumps(data,ensure_ascii=False),system=system,
                    response_format={"type":"json_object"},temperature=.55,max_tokens=1100)
                draft=json.loads(msg["content"]) if msg else {}
            except (ValueError,TimeoutError,RuntimeError,OSError,TypeError,KeyError):
                draft={}
            guard()
            failed=[]
            for field in pending:
                obj=draft.get(field) if isinstance(draft,dict) else None
                refs=obj.get("refs") if isinstance(obj,dict) else None
                if (isinstance(refs,list) and refs and all(isinstance(k,str) and k in data["memory"] for k in refs)
                        and valid(ctx,obj.get("text"),{k:data["memory"][k] for k in refs},actor)
                        and len(obj["text"])<={"title":28,"short":80,"farewell":88}.get(field,240)):
                    result[field]=obj["text"]
                else:
                    failed.append(field)
            trace.append(dict(actor=actor,attempt=n,failed=failed,ms=stats.get("ms"),usage=stats.get("usage")))
            if not failed:
                return
            if not draft:
                break
            pending=failed
            data["repair"]="只修复所列字段，仅使用授权记忆，不添加经历。"
        fallback=True
    narrator = dict(memory=mem,theme=ctx.theme,role=role,story=view["story"])
    if item.result.get("direction") and item.result.get("arc"):
        arc = item.result["arc"]
        narrator["戏中起因，不是游客经历"] = arc.thread
        narrator["收束"] = ("提前离开，只收住眼前的问题，后续留白。" if getattr(item,"early",False)
                          else "用首尾两次获准的互动回应开篇矛盾。给人物一个具体的反应，避免罗列足迹或升华说教。")
        narrator["已展开的戏中矛盾"] = [beat.goal for i,beat in enumerate(
            arc.chapters, item.result.get("arc_start",0)) if i in j.shown]
    generate(("title","tagline","review","epilogue","short"),narrator)
    speaker="旅程寄语"
    for c in reversed(ctx.chapters):
        authorized={r.id:mem[r.id] for r in j.records if r.id in mem and c.voice["characterId"] in r.readers}
        if authorized and c.mode=="DIALOGUE":
            speaker=c.voice["displayName"]
            generate(("farewell",),dict(memory=authorized,speaker=speaker,style=c.voice.get("speechStyle"),role=role["displayName"]),True)
            break
    arc=item.result.get("arc")
    ending, met = choose_ending(arc, item.result.get("story_flags", []))
    if ending:
        result.update(endingTitle=ending.title, endingMet=met,
                      endingRequired=list(ending.required),
                      endingActual=list(item.result.get("story_flags", [])))
        if met:
            result["epilogue"]=ending.text
    result.update(farewell=speaker+" · "+result["farewell"],theme=ctx.theme,story=view["story"],role=view["role"],
                  identity=role["behavior"],started=getattr(item,"started",now()),ended=now(),
                  mode="提前结束 · 测试" if getattr(item,"early",False) else "独立测试尾声",
                  stations=view["stations"],sources="、".join(view["sources"][:3]) or "无引用",fallback=fallback)
    guard()
    item.summary=dict(end=True,recap=view["recap"],summary=result)
    item.summary_key=key
    item.summary_trace=trace
    item.projection=view
    return item.summary

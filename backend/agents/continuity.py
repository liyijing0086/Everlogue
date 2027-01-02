"""Bounded projections inside an A4 preview lease. No formal state mutations."""
from dataclasses import dataclass, field
import json
import re

from .t3 import notes, visible
from . import story_direction as fiction
from .t3_check import risks


@dataclass(frozen=True)
class Record:
    id: str
    trip: str
    version: int
    index: int
    event: str
    instance: str
    source: str
    summary: str
    ai: bool = True
    readers: tuple = ()
    pending: bool = False
    hint: bool = False


@dataclass
class Journal:
    records: list = field(default_factory=list)
    invalid: set = field(default_factory=set)
    revoked: set = field(default_factory=set)
    shown: dict = field(default_factory=dict)
    audit: list = field(default_factory=list)

    def add(self, item, c, action, attempt):
        key = action["taskInstanceId"]
        status = attempt.status
        if status != "HINT":
            self.invalid.update(r.id for r in self.records if r.instance == key and r.source=="visitor")
        if status not in ("HINT","REFUSED","SUBMITTED"):
            return
        text = {"HINT":"请求提示","REFUSED":"拒绝，未作辨认","SUBMITTED":"提交过内容，尚未判定"}[status]
        e = attempt.evidence
        if e and e.kind == "CLUE":
            # Never propagate unrestricted prose, even from a public input.
            tags = [x for x in ("初次","相识","缘起","重逢","借还","再见") if x in e.explanation]
            text = "选择"+e.option+"；个人关注"+"、".join(tags) if tags else "选择"+e.option
        if e and e.kind in ("CHOICE","READ","OBSERVE","DIALOGUE","PHOTO","LISTEN"):
            verb = {"CHOICE":"选择", "READ":"摘记来源", "OBSERVE":"自述观察主题",
                    "DIALOGUE":"提问方向", "PHOTO":"自选主景，未核验",
                    "LISTEN":"听景记录主题"}[e.kind]
            text = verb+"："+e.option
        if e and e.kind == "DIALECT_TEXT":
            text = "理解为"+e.option+"；意向："+e.response+"，未确认送达"
        allow = attempt.consent.ai and not (e and e.kind=="WRITE")
        self.records.append(Record(attempt.submissionId,item.trip,item.revision+1,item.cursor,
            action["eventId"],key,"visitor",text,allow,
            (c.voice["characterId"],) if attempt.consent.npc else (),status!="HINT",hint=status=="HINT"))

    def recap(self):
        return [f"{r.index+1} · "+(r.summary if r.ai and r.id not in self.revoked else "个人互动，内容不展示")
                for r in self.records if r.id not in self.invalid]

    def select(self, trip, version, index, c, actor, mode="ours"):
        allowed, reasons = [], {}
        for r in self.records:
            if r.trip!=trip or r.version>version or r.id in self.invalid:
                reason="STALE_MEMORY"
            elif not r.ai or r.id in self.revoked:
                reason="PRIVATE_CONTENT_LEAK"
            elif r.index>=index:
                reason="FUTURE_DISCLOSURE"
            elif actor and c.voice["characterId"] not in r.readers:
                reason="NPC_KNOWLEDGE_LEAK"
            elif mode=="A":
                reason="no history"
            else:
                related=any(a["eventId"]==r.event or r.event in a.get("dependencies",[]) for a in c.actions)
                score=10*related+5*r.pending+8*(r.source=="test_delivery")+max(0,4-index+r.index)
                allowed.append((score,r))
                reason="eligible"
            reasons[r.id]=reason
        if mode in ("ours","no_feedback","no_cross"):
            allowed.sort(key=lambda pair:(pair[0],pair[1].version),reverse=True)
        result={}
        for n,(score,r) in enumerate(allowed):
            keep=mode in ("A","B") or n<4
            reasons[r.id]=f"score={score} "+("selected" if keep else "excluded")
            if keep:
                result[r.id]=r.summary[:100]
        self.audit.append(dict(index=index,actor=actor,reasons=reasons))
        return result,reasons


def inspect_output(ctx,c,text,refs,memory,reasons,actor,*,narrative=False):
    errors=[]
    for ref in refs:
        if ref not in memory:
            reason=reasons.get(ref,"INVALID_CAUSAL_REFERENCE")
            errors.append(reason if reason.isupper() else "INVALID_CAUSAL_REFERENCE")
    if not any("测试已送达" in v for v in memory.values()) and re.search(
            "收到|已[经]?送达|传到了|带到了|捎来了|转达了|告诉我了|听说你",text):
        errors.append("UNKNOWN_FACT")
    if actor and any("测试已送达" in v for v in memory.values()) and not any(
            k in text for k in ("收到","来信","口信","传话","消息","安慰","捎来")):
        errors.append("HISTORY_CONTRADICTION")
    if actor and re.search("你.{0,6}(选了|选择|先前|刚才|曾经|之前|拒绝|答应)|金钗|借伞",text) and not memory:
        errors.append("NPC_KNOWLEDGE_LEAK")
    if re.search("已完成|任务通过|已经解锁|获得线索",text):
        errors.append("TASK_STATE_ERROR")
    if re.search("你.{0,4}(拿到|捡到|拾得|交给|已经|应允|带来|获得|许下|递出|亲眼)",text):
        errors.append("ACTION_FABRICATION")
    if re.search("你方才选读|你既辨过|你刚才读过|金钗在袖|柴担的气味|柴担的旧尘|你提笔写下|你已写下",text):
        errors.append("ACTION_FABRICATION")
    if re.search("(书生|画师|信使)(翻开|说|指着|道|提笔|拿起|在旁)",text):
        errors.append("ROLE_INCONSISTENCY")
    if not actor:
        for value in memory.values():
            if not narrative and value.startswith("选择") and value.split("；")[0][2:] not in text:
                errors.append("HISTORY_CONTRADICTION")
            if not narrative and "拒绝" in value and not any(w in text for w in ("拒绝","暂不","未作","暂留","搁下","不愿","放下","搁置")):
                errors.append("HISTORY_CONTRADICTION")
    if "下一站" in text:
        errors.append("FUTURE_DISCLOSURE")
    if "私人愿望" in text or "私密原文" in text:
        errors.append("PRIVATE_CONTENT_LEAK")
    if any("拒绝" in s for s in memory.values()) and re.search("辨认出|选了|选择了|认出了",text):
        errors.append("HISTORY_CONTRADICTION")
    if any("暂不转达" in s for s in memory.values()) and "愿意转达" in text:
        errors.append("HISTORY_CONTRADICTION")
    if re.search("你(?:是|作为|身为)(书生|画师|信使)",text) and ctx.role["displayName"] not in text:
        errors.append("ROLE_INCONSISTENCY")
    for risk in risks(ctx,c,text):
        errors.append({"LOCATION":"FUTURE_DISCLOSURE","NPC_SCOPE":"NPC_KNOWLEDGE_LEAK",
                       "DUPLICATE_PLAYER":"ROLE_INCONSISTENCY","COMPLETION":"TASK_STATE_ERROR",
                       "UNSUPPORTED_OBSERVATION":"ACTION_FABRICATION"}.get(risk.conflictType,"UNKNOWN_FACT"))
    return sorted(set(errors))


def compose(item,index,c,action,chat,guard,mode="ours",capture=False):
    ctx=item.result["context"]
    journal=item.journal
    page={}
    for actor in (False,True):
        mem,reasons=journal.select(item.trip,item.revision,index,c,actor,mode)
        fields=["line"] if actor else ["opening","guide"]
        data=dict(role=ctx.role,theme=ctx.theme,place=c.name,action=action["action"],
                  goal=action["goal"],culture=notes(c),known=visible(ctx,c,actor),
                  memory=mem,template={**{k:"文字" for k in fields},"refs":[]})
        if actor:
            data["speaker"]={k:c.voice.get(k) for k in ("displayName","speechStyle","behavior")}
        system=("游客本人就是该身份。禁止出现书生、画师、信使这三个称呼，始终称你。人物、生活和关系优先，不要用一件物品、一句话或一个漂亮意象硬串全篇。"
                "若有选择记录，用对应的人物反应承接而非复述操作，不得假定取得物品。尊重拒绝，不推定后续行为。"
                "只返回template对应JSON，refs是实际引用的memory键数组，没有引用则为空。"
                "只写当前场景，不写其他地点、未来、任务成败、现场断言和未证实行为；详细经历放在对话里，不要只用碎片旁白制造悬念。传说注明版本。"
                "按游客身份改变观察角度，书生校读字义异文，画师借构图光影，信使关注话语出处。"
                "转达意愿不等于送达。")
        brief = fiction.chapter_brief(item.result, index, actor)
        long_scene = bool(brief) and not actor
        if not long_scene:
            system += ("以本站人物独有的口吻给出具体回应或示范；人物有自己今天在忙的事、认识的人和没说出口的顾虑，不要只负责推动任务。少用反问，不重复操作。若有测试已送达回执必须直接回应消息。本站任务尚未操作，只能邀请。不要猜游客过去。"
                 if actor else "第二人称写约80字过渡opening和一句guide。接住上一场人物关系和拒绝，不要为了呼应而硬用某件物品或意象，不强行制造悬念，不替游客决定。")
        if brief:
            data.update(drama=brief, cast=fiction.scene_notes(c))
            if long_scene:
                system = ("只输出template对应JSON，refs列出实际使用的memory键，不能把键写到正文。"
                          "不写其他站点、未来事件和未证实行为。授权意愿不等于送达。拒绝不能写成接受。"
                          "guide仅一句顺势邀请，别提前宣布任务。"
                          "以人物、生活和关系为主，不要把这一章压成单件物品或谜题；详细经历放进对话，不要只用碎片旁白制造悬念。")
                direction = item.result.get("direction") if isinstance(item.result, dict) else None
                if isinstance(direction, dict) and direction.get("story"):
                    system = ("只输出template对应JSON，refs列出实际使用的memory键，不能把键写到正文。"
                              "可按当前故事里的其他人物、地点和时代生活推进；不写结局、未来剧透、未证实行为。"
                              "以人物、生活和关系为主，不要把这一章压成单件物品或谜题；详细经历放进对话。"
                              "授权意愿不等于送达，拒绝不能写成接受。guide只一句顺势邀请，别提前宣布任务。")
                data["speakers"] = fiction.speakers(ctx,c)
                data["开篇身世，仅用于保持一致"] = item.result.get("backstory","")
                data["template"]["title"] = "章名"
                data["sameScene"] = index > 0 and c.place == ctx.chapters[index-1].place
                data["sameSpeaker"] = index > 0 and c.voice["characterId"] == ctx.chapters[index-1].voice["characterId"]
                # Do not replay prose derived from invalidated or withdrawn inputs.
                if not journal.revoked and not journal.invalid:
                    previous = journal.shown.get(index-1, {})
                    data["priorScene"] = dict(opening=previous.get("opening","")[-550:],
                                              line=previous.get("line","")[-160:])
                data["turningPoint"] = next((r.summary for r in reversed(journal.records)
                                              if r.id in mem and r.index == index-1 and not r.hint), "")
            system += fiction.STYLE + (fiction.SCENE if long_scene else fiction.VOICE)
        for n in range(3 if mode in ("ours","no_sort","no_cross") else 1):
            guard()
            raw=""
            stats={}
            try:
                msg,stats=chat.call(json.dumps(data,ensure_ascii=False),system=system,
                    response_format={"type":"json_object"},temperature=0.62 if brief else 0.45,max_tokens=3500 if long_scene else 480)
                raw=msg["content"] if msg else ""
                draft=json.loads(raw)
                refs=draft["refs"]
                if not isinstance(refs,list) or not all(isinstance(x,str) for x in refs) or not all(
                        isinstance(draft[k],str) and 1<=len(draft[k].strip())<=(2400 if long_scene and k=="opening" else 300) for k in fields):
                    raise ValueError()
                if long_scene:
                    draft["opening"] = fiction.normalize(draft["opening"])
                text=" ".join(draft[k] for k in fields)
                if long_scene:
                    draft["title"] = fiction.title(draft.get("title"))
                    text = draft["title"] + " " + text
                check_ctx = fiction.scene_context(ctx,c) if long_scene else ctx
                errors=inspect_output(check_ctx,c,text,refs,mem,reasons,actor,narrative=long_scene)
                if long_scene and not fiction.readable(draft["opening"], data["speakers"], relaxed=n >= 2):
                    errors.append("SCENE_FORMAT")
                if mode=="no_cross" and getattr(chat,"synthetic_fault",False):
                    errors=[e for e in errors if e!="HISTORY_CONTRADICTION"]
            except (KeyError,ValueError,TypeError,TimeoutError,RuntimeError,OSError):
                errors=["INVALID_RESPONSE"]
            guard()
            record=dict(node=fields[0],index=index,attempt=n,errors=errors,basis=list(mem),
                        repair="只重写当前节点",ms=stats.get("ms"),usage=stats.get("usage"))
            if capture:
                record["raw"]=raw
            journal.audit.append(record)
            if not errors:
                if long_scene:
                    page["title"] = draft["title"]
                page.update({k:draft[k] for k in fields})
                break
            if "SCENE_FORMAT" in errors:
                data["formatFix"]="先连续叙事至少45字，再有至少三句不同人物对白，含【我】，按speakers分行，全文至少450字。"
            data["repair"]="只使用许可的称谓和角色，尊重已授权的选择。仅改当前输出，删除越权或未证实表达，仅引用许可键："+",".join(errors)
        else:
            if long_scene:
                beat = item.result["arc"].chapters[index-item.result.get("arc_start",0)]
                page.update(opening=fiction.short_scene(brief["scene"], brief["turn"]),
                            guide=beat.tasks[0].guide)
            elif actor:
                page.update(line="你愿意先说说自己的想法吗？")
            else:
                page.update(opening="前一段经历暂且记下，新的疑问留待你判断。",guide=action["action"])
            page["fallback"]=True
    prior,_=journal.select(item.trip,item.revision,index,c,False,mode)
    page["previous"]="。".join(list(prior.values())[:2]) or "从这里继续"
    return page

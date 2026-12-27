"""Generate A-side review views. Editorial decisions live in separate source files."""
import hashlib
import json
from pathlib import Path
from collections import Counter
from backend.content.causality import analyze, satisfied_group
from backend.content.schema import StoryDraft
from backend.agents.a47 import inventory

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'docs/P35-A-review'
DATA = ROOT / 'west-lake-content'
STATUS = dict(A="APPROVE", C="APPROVE_WITH_CONDITIONS", R="REVISE")
FIELDS = dict(PHOTO="assetId,sceneryTagId", WRITE="origin,length,本人确认,授权对象",
              CHOICE="option,reason,来源", CLUE="materialId,option,摘记",
              READ="materialId,摘记,理解", OBSERVE="现场依据,观察说明",
              DIALOGUE="问题,真实答复,披露范围", DIALECT_TEXT="phraseId,释义,意向",
              LISTEN="本站听感或无法分辨")
EVIDENCE = dict(PHOTO="localRef,option,tagId,jpeg?", WRITE="origin,length,text?",
                DIALECT_TEXT="option,response")


def lines(name):
    return (OUT / (name+'.txt')).read_text('utf8').splitlines()


def index(rows, key):
    result = {r[key]: r for r in rows}
    assert len(rows) == len(result) and all(result)
    return result


def qualified(rule, known, confirmations, veto=False):
    return (not veto and satisfied_group(rule['requiresAny'], known) is not None
            and set(rule['requiredConfirmations']) <= confirmations)


def review():
    files = sorted(DATA.glob('*.json'))
    d = {p.stem: json.loads(p.read_bytes()) for p in files}
    hashes = {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
    meta = dict(baseline='c8f9a74b9ad12f069a4a81cbb77cacd7bd364ea7', candidate='P3.5 V1.0',
                published=False, source='west-lake-content', sha256=hashes,
                manifestMismatch=[n for n,h in hashes.items() if h not in (ROOT/'docs/B-P35-candidate.md').read_text('utf8')])
    meta["lfSha256"]={p.name:hashlib.sha256(p.read_bytes().replace(b"\r\n",b"\n")).hexdigest() for p in files}
    meta["contentReview"]="A方建议，未代签。原始哈希差异需与 B 清单及换行方式对照。"
    source = index(d['sources'],'url')
    culture = index(d['culture'],'materialId')
    assert all(set(n['sourceUrls']) <= source.keys() for n in culture.values())
    tasks = index(d['tasks']+d['interactions'],'taskId')
    links = index(d['taskLinks'],'taskId')
    events = index(d['events'],'eventId')
    themes = index(d['themes'],'themeId')
    stations = index(d['stations'],'placeId')
    people = index(d['characters'],'characterId')
    endings = index(d['endings'],'endingId')
    stories = index(d['storyLinks'],'storyId')
    graphs = {s['storyId']:analyze(StoryDraft.model_validate(s)) for s in d['stories']}
    machine = {i:(sid,e) for sid,g in graphs.items() for i,e in g['events'].items()}
    assert machine.keys()==events.keys()
    rules = index([r for s in d['stories'] for r in s.get('endingRules',[])],'endingId')
    assert rules.keys()==endings.keys()
    ui = inventory()
    editorial = {'task_'+x.split()[0]:x.split(' ',2)[1:] for x in lines('task-notes')}
    assert tasks.keys()==links.keys()==editorial.keys()==ui.keys()
    assert len(d["themes"])==3 and len(stations)==10 and len(people)==13
    assert len({p["npcId"] for p in stations.values()})==10
    assert len({r for t in themes.values() for r in t["playableCharacterIds"]})==6
    assert len(events)==45 and len(culture)==60 and len(d['dialects'])==8 and len(stories)==15
    assert all(t["completion"]==links[t["taskId"]]["adjudication"] for t in tasks.values())
    assert all(sid in events[i]["storyIds"] for i,(sid,e) in machine.items())
    rows, subs, finals, facts = [],[],[],[]
    for tid,l in links.items():
        t=tasks[tid]
        kind=t['taskType']
        pid=t['placeIds'][0]
        npc=stations[pid]['npcId']
        assert npc in people and set(t['roleIds'])==set(l['roleIds'])<=people.keys()
        ev=[i for i,e in events.items() if tid in e['taskIds']]
        assert ev and all(tid in machine[i][1]['taskIds'] and pid in machine[i][1]['placeIds'] for i in ev)
        status,note=editorial[tid]
        minimum,reject=note.split('|')
        public=kind=='PHOTO'
        rows.append(dict(taskId=tid,name=t['displayName'],taskType=kind,placeId=pid,npcId=npc,
            eventIds=ev,storyIds=sorted({machine[i][0] for i in ev}),roleIds=l['roleIds'],
            materials=[culture[m] for m in l['materialIds']],goal=t['action'],candidate=l['adjudication'],
            componentReady=public,formalType='PhotoResult' if public else None,
            currentRuleSource='taskLinks.adjudication / '+('tasks' if public else 'interactions')+'.completion',
            interaction=ui[tid]['component'],options=ui[tid]['options'],
            evidence=EVIDENCE.get(kind,'option,explanation'),targetFields=FIELDS[kind],
            gap='需登记本趟媒体，tagId映射sceneryTagId，视觉与到访另验' if public else
                '仅A侧建议字段，缺正式TaskResult；'+('文字不转音频' if kind=='DIALECT_TEXT' else '不可用练习回执晋级'),
            minimum=minimum,invalid=reject,decline=l['decline']+'；保留拒绝，不发原事实',
            skip='保留跳过，不记到访，依赖项重算',compensation=[tid+'->'+r['substituteTaskId'] for r in t.get('substitutions',[])],
            compensationPolicy='无强制补做；仅同站另行核读' if t.get('substitutions') else '无定向替代，按依赖重算或保留未决',
            roleByEvent={i:machine[i][1]['roleIds'] for i in ev},
            conditionalEffects={i:dict(requires=machine[i][1]['requiresAny'],onlyAfterReceipt=machine[i][1]['producesFactIds']) for i in ev},
            forbidden='不得越事件授予；'+reject,ai='可选反馈，不作裁决',privacy='本机、AI、NPC、卡片、分享逐项授权',
            review=STATUS[status],reason=reject,revision=minimum))
    by=index(rows,'taskId')
    directions=dict(x.split(' ',1) for x in lines('direction-notes'))
    for tid,t in tasks.items():
        for rule in t.get('substitutions',[]):
            target=rule['substituteTaskId']
            a,b=by[tid],by[target]
            shared=set(rule['factIds'])
            assert a['placeId']==b['placeId'] and all(f.startswith('read_') for f in shared)
            def producers(r):
                return {i:machine[i][1]['producesFactIds'] for i in r['eventIds']
                        if shared <= set(machine[i][1]['producesFactIds'])}
            x,y=producers(a),producers(b)
            assert x and y
            sid=machine[next(iter(x))][0]
            assert all(machine[i][0]==sid for i in y)
            ref=rule['factIds'][0][5:]
            assert all(ref in links[i]['materialIds'] for i in [tid,target])
            subs.append(dict(ruleId=tid+'->'+target,taskId=tid,**rule,fromPlace=a['placeId'],toPlace=b['placeId'],
                fromEvents=x,toEvents=y,storyId=sid,material=culture[ref],themes=stories[sid]['themeIds'],
                roles=sorted(set(a['roleIds'])&set(b['roleIds'])&set(stories[sid]['roleIds'])),
                trigger='原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用',
                scope='部分替代',editorial=directions[tid+'->'+target],downgrade='原证据不可转用，只核共享资料',source='改记目标任务核读；只保留资料级，不升为亲见、选择或许可',
                causal='仅延续'+str(graphs[sid]['facts'][rule['factIds'][0]]['consumerEventIds'])+'的共享前提',
                consequence='保留原拒绝和不可逆选择；重新核对'+str(list(graphs[sid]['endings']))+'，不补原任务',
                review='APPROVE_WITH_CONDITIONS',revision='对白仅称读过《'+culture[ref]['title']+'》。另验'+b['minimum']+'；不能声称'+links[tid]['result']))
    assert len(index(subs,'ruleId'))==15 and set(directions)=={r['ruleId'] for r in subs}
    comments=dict(x.split(' ',1) for x in lines('ending-notes'))
    for eid,rule in rules.items():
        sid=rule['storyId']
        proto=endings[eid]
        proof=graphs[sid]['endings'][eid]
        known=set(proof['matchedFactIds'])
        checks=set(rule['requiredConfirmations'])
        conflict,fix=comments[eid].split('|')
        tests=dict(positive=qualified(rule,known,checks),
                   missing=qualified(rule,known-{min(known)},checks),
                   missingReceipt=qualified(rule,known,checks-{min(checks)}),
                   contraryWithOldFlags=qualified(rule,known,checks),
                   contraryAfterVeto=qualified(rule,known,checks,True),
                   substitutionOnly=qualified(rule,{f for f in graphs[sid]['facts'] if f.startswith('read_')},checks))
        assert proof['status']=='REACHABLE'
        assert list(tests.values())==[True,False,False,True,False,False]
        roles=set(themes[proto['themeId']]['playableCharacterIds']) & set(stories[sid]['roleIds'])
        for step in proof['path']:
            roles &= set(machine[step['eventId']][1]['roleIds'])
        finals.append(dict(**proto,rule=rule,roleIds=sorted(roles),proof=proof,tests=tests,
            syntheticPositive=dict(facts=sorted(known),confirmations=sorted(checks)),missingFact=min(known),missingFlag=min(checks),
            veto=conflict,personal=proto['preserve'],substitution='共享阅读仅可作前置，不直发结局',
            allowedStoryIds=[i for i,v in stories.items() if eid in v['endingIds']],
            overlap=[i for i in graphs[sid]['endings'] if i!=eid],priority='先主题、否决和有效回执，同主题并存交游客选择',
            skipped='缺任一必要条件则排除，提前结束仅个人回顾',recap='A4-9A只引用授权经历，不反推结局',
            geography='BLOCKED',review='APPROVE_WITH_CONDITIONS',revision=fix))
    for sid,g in graphs.items():
        for fid,f in g['facts'].items():
            ids=sorted({t for i in f['producerEventIds'] for t in machine[i][1]['taskIds']})
            read=fid.startswith('read_')
            kinds={tasks[t]['taskType'] for t in ids}
            heard=f['acquisition']=='HEARD' and fid not in {'fact_escort','fact_peer','fact_rumor','fact_say_it'}
            seen=f['acquisition']=='WITNESSED'
            sensitive=(bool(kinds & {'PHOTO','WRITE','DIALOGUE'}) or fid in ('fact_guard','fact_trust')) and not read
            direct=not read
            permissions=[k for k,b in zip('ABCDE',[heard,seen,direct,True,sensitive]) if b]
            facts.append(dict(factId=fid,storyId=sid,**f,taskIds=ids,dimensions=permissions,
                npcBackground=heard,cultureBackground=heard,requiresWitness=seen,requiresAction=direct,
                receipt=True,characterPermission='仅获准角色可读个人记录，转述另核，撤权立即屏蔽',
                evidence='核读指定材料并取得回执' if read else [by[t]['minimum'] for t in ids],
                substitute=[r['ruleId'] for r in subs if fid in r['factIds']],
                recap='同旅程已确认且未撤回才摘要',card='默认关闭，逐次展示与公开分开同意',
                review='REVISE' if f['acquisition']=='HEARD' and not heard else 'APPROVE_WITH_CONDITIONS',
                revision='改验实际回应和许可，不能以听闻代替' if f['acquisition']=='HEARD' and not heard else
                    '仅背景可转述，核读须独立记录' if heard else '现场与媒体分验，拒绝自选标签代证' if seen else '只认本人记录，禁止由NPC补选'))
    assert len(index(facts,'factId'))==53
    scenarios=bridge(by,machine,rules,subs)
    assert list(map(len,[rows,subs,finals,facts,scenarios]))==[40,15,12,53,18]
    meta['reviewInputs']={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(OUT.glob('*-notes.txt'))}
    meta.update(noMachineEnding=[s for s,g in graphs.items() if not g['endings']],
                blockedEvents=[i for i,(_,e) in machine.items() if e['status']!='REACHABLE'])
    return meta,[rows,subs,finals,facts,scenarios]


def bridge(by,machine,rules,subs):
    result=[]
    for key,place,npc,kind in [('token','duanqiao','xiao_qing','CLUE'),('trust','qingbo_gate','xu_xian','DIALECT_TEXT'),('wish','leifeng_pagoda','bai_suzhen','WRITE')]:
        r=by['task_'+key]
        assert (r['placeId'],r['npcId'],r['taskType'])==(place,npc,kind)
    for num,line in enumerate(lines('scene-notes'),1):
        sid=f'S{num:02}'
        action,sequence,expected=line.split('|')
        role='painter' if num==16 else 'scholar'
        known=set()
        steps=[]
        for key in sequence.split():
            task=by['task_'+key]
            event='event_'+key
            story,e=machine[event]
            assert story=='bridge_meeting' and role in e['roleIds'] and task['taskId'] in e['taskIds']
            ok=satisfied_group(e['requiresAny'],known) is not None
            effects=set(e['producesFactIds']) if ok else set()
            if num==3 and key=='token':
                effects.discard('read_duanqiao_k4')
            steps.append(dict(input=sorted(known),eventId=event,taskId=task['taskId'],taskInstanceId=sid+'-fixture-'+key,
                nextDependencies=[i for i,(st,event_rule) in machine.items() if st==story and
                                  any(effects.intersection(group) for group in event_rule['requiresAny'])],
                possibleEndings=[i for i,rule in rules.items() if rule['storyId']==story and
                                 any(effects.intersection(group) for group in rule['requiresAny'])],
                evidence=task['minimum'],npcId=task['npcId'],receipt='模拟满足' if ok else '前置不足',
                added=sorted(effects),forbidden=task['invalid'],requires=e['requiresAny']))
            known.update(effects)
        confirmations={8:{'relay_authorized','delivery_receipt'},7:{'relay_authorized'},
                       18:{'relay_authorized','delivery_receipt'}}.get(num,set())
        choices={2:'金钗',3:'伞，不含k4',6:'暂不转达',7:'愿转',8:'已许可并送达',13:'愿望私密',18:'暂缓不可逆'}
        invalid=num in (6,18)
        raw=[k for k in ('umbrella','lake_message') if qualified(rules[k],known,confirmations)]
        eligible=[] if invalid else raw
        assert eligible==(['lake_message'] if num==8 else [])
        if num in (3,5,9,10):
            assert not known.intersection({'fact_trust','fact_wish'})
        if num in (11,12,14,15):
            assert 'fact_wish' not in known
        skipped={4:'token',5:'token',9:'trust',10:'trust',11:'wish',12:'wish',14:'wish',15:'wish',17:'trust'}.get(num)
        affected=skipped or {2:'token',3:'token',6:'trust',7:'trust',8:'trust',13:'wish',18:'trust'}.get(num,'token')
        result.append(dict(scenarioId=sid,precondition=['romance',role,'bridge_meeting','空事实，合成实例'],
            action=action,original=[sid+'-fixture-'+k for k in ['token','trust','wish']],steps=steps,
            affectedEventIds=['event_'+key for key in dict.fromkeys([affected]+sequence.split())],affectedFacts=machine['event_'+affected][1]['producesFactIds'],
            rules=[r['ruleId'] for r in subs if r['taskId']=='task_'+affected],
            appliedSubstitution=[] if num!=4 else ['task_token->task_escort'],
            available=sorted(known),syntheticConfirmations=sorted(confirmations),preserve=choices.get(num,action),
            blockedTasks=[s['taskId'] for s in steps if not s['added']],
            remainingAfterOperation={1:['trust','wish'],2:['trust','wish'],3:['核读k4','trust','wish'],4:['escort','trust','wish'],
                5:['重算'],6:['wish'],7:['wish'],8:['wish'],9:['重算'],10:['重算'],11:[],12:[],13:[],14:['重算'],15:[],
                16:['token','trust','wish'],17:['新实例待确认'],18:['重算保留暂缓']}[num],prohibited='不得补到访、代写、代选或推断收信',
            wishReaders=[],wishPublic=False,
            npc='愿望不向任何角色披露' if num==13 else '仅本站授权，跨站不得读取未授权私话',
            candidate=raw,eligible=eligible,exclude=sorted({'umbrella','lake_message'}-set(eligible)),
            expected=expected,review='REVISE' if raw!=eligible else 'BLOCKED' if num==8 else 'APPROVE_WITH_CONDITIONS',
            result='静态前置与合成确认检查通过',gap='另见Kotlin旧版本夹具' if num==17 else
            '旧确认须撤销或增加否决门' if num==18 else '缺正式扩展证据、地理与回执，未实跑路线'))
    for r in result:
        r['remainingAfterOperation']=['task_'+k if k in ('token','trust','wish','escort') else k for k in r['remainingAfterOperation']]
    return result


def main():
    meta,groups=review()
    print('manifest differences',meta['manifestMismatch'],'blocked',meta['blockedEvents'])
    for name,rows in zip(['01-task-review','02-substitution-review','03-ending-review','04-fact-permissions','05-bridge-meeting'],groups):
        print(name,len(rows),Counter(r['review'] for r in rows))
        (OUT/(name+'.json')).write_text(json.dumps(dict(meta=meta,rows=rows),ensure_ascii=False,indent=2)+'\n','utf8')
        md=['# '+name,'','P3.5 V1.0 · c8f9a74 · A 侧建议，未联合签收。原始规则与校验值见[结构化结果]('+name+'.json)。','']
        for r in rows:
            md+=['## '+str(next(iter(r.values()))),'']
            for k,v in r.items():
                if k=='materials':
                    v='、'.join(m['materialId']+' '+m['title'] for m in v)
                if not isinstance(v,str):
                    v=json.dumps(v,ensure_ascii=False)
                md.append('- **'+k+'**　'+v)
            md.append('')
        (OUT/(name+'.md')).write_text('\n'.join(md),'utf8')
    print(Counter(c for r in groups[3] for c in r['dimensions']))


if __name__=='__main__':
    main()

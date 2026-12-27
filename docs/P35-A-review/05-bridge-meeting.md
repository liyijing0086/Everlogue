# 05-bridge-meeting

P3.5 V1.0 · c8f9a74 · A 侧建议，未联合签收。原始规则与校验值见[结构化结果](05-bridge-meeting.json)。

## S01

- **scenarioId**　S01
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　正常三站
- **original**　["S01-fixture-token", "S01-fixture-trust", "S01-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S01-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S01-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_token", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S01-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_token", "event_trust", "event_wish"]
- **affectedFacts**　["fact_token", "read_duanqiao_k4"]
- **rules**　["task_token->task_escort"]
- **appliedSubstitution**　[]
- **available**　["fact_token", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　正常三站
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_trust", "task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　缺许可和送达，保留个人回顾
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S02

- **scenarioId**　S02
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　选择金钗
- **original**　["S02-fixture-token", "S02-fixture-trust", "S02-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S02-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S02-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_token", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S02-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_token", "event_trust", "event_wish"]
- **affectedFacts**　["fact_token", "read_duanqiao_k4"]
- **rules**　["task_token->task_escort"]
- **appliedSubstitution**　[]
- **available**　["fact_token", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　金钗
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_trust", "task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　k4相识，不得称有伞
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S03

- **scenarioId**　S03
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　选择雨伞
- **original**　["S03-fixture-token", "S03-fixture-trust", "S03-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S03-fixture-token", "nextDependencies": ["event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S03-fixture-trust", "nextDependencies": [], "possibleEndings": [], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "前置不足", "added": [], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_token"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S03-fixture-wish", "nextDependencies": [], "possibleEndings": [], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "前置不足", "added": [], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_token", "event_trust", "event_wish"]
- **affectedFacts**　["fact_token", "read_duanqiao_k4"]
- **rules**　["task_token->task_escort"]
- **appliedSubstitution**　[]
- **available**　["fact_token"]
- **syntheticConfirmations**　[]
- **preserve**　伞，不含k4
- **blockedTasks**　["task_trust", "task_wish"]
- **remainingAfterOperation**　["核读k4", "task_trust", "task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　仅k5不产k4，须单独核读
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S04

- **scenarioId**　S04
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　拒绝辨认
- **original**　["S04-fixture-token", "S04-fixture-trust", "S04-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S04-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S04-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_escort", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S04-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_token", "event_escort", "event_trust", "event_wish"]
- **affectedFacts**　["fact_token", "read_duanqiao_k4"]
- **rules**　["task_token->task_escort"]
- **appliedSubstitution**　["task_token->task_escort"]
- **available**　["fact_escort", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　拒绝辨认
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_escort", "task_trust", "task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　仅另行同意核读，不能补辨认
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S05

- **scenarioId**　S05
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　跳过断桥
- **original**　["S05-fixture-token", "S05-fixture-trust", "S05-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S05-fixture-trust", "nextDependencies": [], "possibleEndings": [], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "前置不足", "added": [], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": [], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S05-fixture-wish", "nextDependencies": [], "possibleEndings": [], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "前置不足", "added": [], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_token", "event_trust", "event_wish"]
- **affectedFacts**　["fact_token", "read_duanqiao_k4"]
- **rules**　["task_token->task_escort"]
- **appliedSubstitution**　[]
- **available**　[]
- **syntheticConfirmations**　[]
- **preserve**　跳过断桥
- **blockedTasks**　["task_trust", "task_wish"]
- **remainingAfterOperation**　["重算"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　无k4，暂停依赖链
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S06

- **scenarioId**　S06
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　暂不转达
- **original**　["S06-fixture-token", "S06-fixture-trust", "S06-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S06-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S06-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_escort", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S06-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_trust", "event_escort", "event_wish"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_escort", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　暂不转达
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　锁定不转达，禁止收信回复
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S07

- **scenarioId**　S07
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　愿转未送
- **original**　["S07-fixture-token", "S07-fixture-trust", "S07-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S07-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S07-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_escort", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S07-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_trust", "event_escort", "event_wish"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_escort", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　["relay_authorized"]
- **preserve**　愿转
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　缺送达，保留意向
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S08

- **scenarioId**　S08
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　已获正式送达回执
- **original**　["S08-fixture-token", "S08-fixture-trust", "S08-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S08-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S08-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_escort", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S08-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_trust", "event_escort", "event_wish"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_escort", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　["delivery_receipt", "relay_authorized"]
- **preserve**　已许可并送达
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　["lake_message"]
- **eligible**　["lake_message"]
- **exclude**　["umbrella"]
- **expected**　仅合成许可与送达同时存在可达
- **review**　BLOCKED
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S09

- **scenarioId**　S09
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　拒绝清波门任务
- **original**　["S09-fixture-token", "S09-fixture-trust", "S09-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S09-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S09-fixture-wish", "nextDependencies": [], "possibleEndings": [], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "前置不足", "added": [], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_trust", "event_token", "event_wish"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_token", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　拒绝清波门任务
- **blockedTasks**　["task_wish"]
- **remainingAfterOperation**　["重算"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　无释义和转达选择
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S10

- **scenarioId**　S10
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　跳过清波门
- **original**　["S10-fixture-token", "S10-fixture-trust", "S10-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S10-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S10-fixture-wish", "nextDependencies": [], "possibleEndings": [], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "前置不足", "added": [], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_trust", "event_token", "event_wish"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_token", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　跳过清波门
- **blockedTasks**　["task_wish"]
- **remainingAfterOperation**　["重算"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　只可另述背景，不见许仙，愿望可另存拾遗
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S11

- **scenarioId**　S11
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　跳过雷峰塔
- **original**　["S11-fixture-token", "S11-fixture-trust", "S11-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S11-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S11-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}]
- **affectedEventIds**　["event_wish", "event_escort", "event_trust"]
- **affectedFacts**　["fact_wish"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_escort", "fact_trust", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　跳过雷峰塔
- **blockedTasks**　[]
- **remainingAfterOperation**　[]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　无愿望，不推已创作
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S12

- **scenarioId**　S12
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　拒绝愿望
- **original**　["S12-fixture-token", "S12-fixture-trust", "S12-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S12-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S12-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}]
- **affectedEventIds**　["event_wish", "event_escort", "event_trust"]
- **affectedFacts**　["fact_wish"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_escort", "fact_trust", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　拒绝愿望
- **blockedTasks**　[]
- **remainingAfterOperation**　[]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　不得默认愿意承担
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S13

- **scenarioId**　S13
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　愿望不披露
- **original**　["S13-fixture-token", "S13-fixture-trust", "S13-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S13-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S13-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_token", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S13-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_wish", "event_token", "event_trust"]
- **affectedFacts**　["fact_wish"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_token", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　愿望私密
- **blockedTasks**　[]
- **remainingAfterOperation**　[]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　愿望不向任何角色披露
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　保留本人提交，任何NPC不得读取
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S14

- **scenarioId**　S14
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　缩时去末站
- **original**　["S14-fixture-token", "S14-fixture-trust", "S14-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S14-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S14-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}]
- **affectedEventIds**　["event_wish", "event_token", "event_trust"]
- **affectedFacts**　["fact_wish"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_token", "fact_trust", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　缩时去末站
- **blockedTasks**　[]
- **remainingAfterOperation**　["重算"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　待T2确认，只测删站后果
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S15

- **scenarioId**　S15
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　第二站提前结束
- **original**　["S15-fixture-token", "S15-fixture-trust", "S15-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S15-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S15-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}]
- **affectedEventIds**　["event_wish", "event_token", "event_trust"]
- **affectedFacts**　["fact_wish"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_token", "fact_trust", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　第二站提前结束
- **blockedTasks**　[]
- **remainingAfterOperation**　[]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　只生成已有回顾
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S16

- **scenarioId**　S16
- **precondition**　["romance", "painter", "bridge_meeting", "空事实，合成实例"]
- **action**　改画师
- **original**　["S16-fixture-token", "S16-fixture-trust", "S16-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S16-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}, {"input": ["fact_token", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S16-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_token", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S16-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_token", "event_trust", "event_wish"]
- **affectedFacts**　["fact_token", "read_duanqiao_k4"]
- **rules**　["task_token->task_escort"]
- **appliedSubstitution**　[]
- **available**　["fact_token", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　改画师
- **blockedTasks**　[]
- **remainingAfterOperation**　["task_token", "task_trust", "task_wish"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　沿用身份交集，重绑实例
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　缺正式扩展证据、地理与回执，未实跑路线

## S17

- **scenarioId**　S17
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　旧实例回传
- **original**　["S17-fixture-token", "S17-fixture-trust", "S17-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_token", "taskId": "task_token", "taskInstanceId": "S17-fixture-token", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": [], "evidence": "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_token", "read_duanqiao_k4"], "forbidden": "单选伞不能证明读过金钗，更非现场相助", "requires": []}]
- **affectedEventIds**　["event_trust", "event_token"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_token", "read_duanqiao_k4"]
- **syntheticConfirmations**　[]
- **preserve**　旧实例回传
- **blockedTasks**　[]
- **remainingAfterOperation**　["新实例待确认"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　[]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　拒绝旧版本，不新增信任
- **review**　APPROVE_WITH_CONDITIONS
- **result**　静态前置与合成确认检查通过
- **gap**　另见Kotlin旧版本夹具

## S18

- **scenarioId**　S18
- **precondition**　["romance", "scholar", "bridge_meeting", "空事实，合成实例"]
- **action**　不可逆暂缓后重排
- **original**　["S18-fixture-token", "S18-fixture-trust", "S18-fixture-wish"]
- **steps**　[{"input": [], "eventId": "event_escort", "taskId": "task_escort", "taskInstanceId": "S18-fixture-escort", "nextDependencies": ["event_trust", "event_bridge"], "possibleEndings": ["lake_message"], "evidence": "记录被询问者答复、对象、可转内容和有效期", "npcId": "xiao_qing", "receipt": "模拟满足", "added": ["fact_escort", "read_duanqiao_k4"], "forbidden": "听闻或追问不等于已获授权", "requires": []}, {"input": ["fact_escort", "read_duanqiao_k4"], "eventId": "event_trust", "taskId": "task_trust", "taskInstanceId": "S18-fixture-trust", "nextDependencies": ["event_wish"], "possibleEndings": ["lake_message"], "evidence": "验hz_close释义只剩一点路，再独立存转达意向", "npcId": "xu_xian", "receipt": "模拟满足", "added": ["fact_trust"], "forbidden": "“一里”错误，意向绝非送达，免录音", "requires": [["read_duanqiao_k4"]]}, {"input": ["fact_escort", "fact_trust", "read_duanqiao_k4"], "eventId": "event_wish", "taskId": "task_wish", "taskInstanceId": "S18-fixture-wish", "nextDependencies": [], "possibleEndings": ["lake_message"], "evidence": "本人本地确认愿望已写并单独选择披露对象，允许全关", "npcId": "bai_suzhen", "receipt": "模拟满足", "added": ["fact_wish"], "forbidden": "字数非意愿，不得强传或当履约", "requires": [["fact_trust"]]}]
- **affectedEventIds**　["event_trust", "event_escort", "event_wish"]
- **affectedFacts**　["fact_trust"]
- **rules**　[]
- **appliedSubstitution**　[]
- **available**　["fact_escort", "fact_trust", "fact_wish", "read_duanqiao_k4"]
- **syntheticConfirmations**　["delivery_receipt", "relay_authorized"]
- **preserve**　暂缓不可逆
- **blockedTasks**　[]
- **remainingAfterOperation**　["重算保留暂缓"]
- **prohibited**　不得补到访、代写、代选或推断收信
- **wishReaders**　[]
- **wishPublic**　false
- **npc**　仅本站授权，跨站不得读取未授权私话
- **candidate**　["lake_message"]
- **eligible**　[]
- **exclude**　["lake_message", "umbrella"]
- **expected**　保留暂缓，即使旧回执仍在也禁止送达结局
- **review**　REVISE
- **result**　静态前置与合成确认检查通过
- **gap**　旧确认须撤销或增加否决门

# P3.5 A 方验收记录 · 2026-12-27

范围为本地 A 端审查，未取得 B 方签字。参与记录为 A 方开发工作区自动检查与语义审查建议。PR #23 后主线 c8f9a74，B e3ad8a5。保留 A5 工作区与原有 stash。未修改候选包或正式契约。

## 证据与判定

- 40 项完成判定中认可 task_trust、task_wish、task_visit、task_inherit。25 项附条件，11 项建议修订。认可仅表示任务意图和证据边界合理。37 项扩展类型均待正式判定，3 项 PHOTO 有公共结果格式，不能用本地文件引用或标签证明到访。
- 15 条关系仅保留共同 read_*，完整替代 0，部分 15，纯叙事 0，禁止整条关系 0。把任意一条用于整项代做均不允许。双向 7 对，另有 task_lime → task_hand，方向见 02。拒绝后不要自动推荐同一行为，不发原奖励。跳过该站不适用同站核读。
- 53 条事实中可讲背景 20、现场 8、本人 45、正式确认 53、敏感 22，标签交叠。8 条 read_* 可另行核读，必须取得相应记录。现场为 fact_span、fact_silhouette、fact_inscription、fact_reflection、fact_lake_frame、fact_channel、fact_listen、fact_branch。照片仅有自选标签时降为观察草稿，听感不可由转述替代。fact_escort、fact_peer、fact_rumor、fact_say_it 的 HEARD 需细分实际对话和可披露范围。
- 45 个机器事件均有静态路径，12 个结局静态可达，合成额外确认后 12 个正例可满足。缺必要事实、缺确认、违背选择及仅共享阅读均需阻止。实际服务会排除所有带非空 requiredConfirmations 的结局；正式地点与时间约束下可达数量未知。umbrella/lake_message 和 resonance/meet_again 同主题存在并存可能，先剔除否决结果再让游客选取。part_friends/brief_love 同故事但跨主题。held_letter 在 green_white，不得用作 bridge_meeting 的自动兜底。
- [AB3 原始输出](ab3.json) 14 组主题身份，断桥至清波门，120 分钟，ASGI 本地接口，均为 503 DATA_NOT_READY，含 A 的 T1 预览。不是实际景区求解。[发布检查](release.json) 299 条问题，10 处地点待核、90 个方向缺失、37 项绑定待接入。正式发布未通过。
- 与 B 清单有九份原始摘要差异，分别为 characters、culture、dialects、endings、profiles、sources、stations、storyLinks、themes。转 CRLF 后摘要对应，反序列化与 origin/B 相同。交付保留原文件。

## 主案例与断点

romance / scholar / bridge_meeting 的三个候选驻点和任务 ID 均匹配。以下仅为验证顺序，不指定规划路线。

1. duanqiao / xiao_qing / event_token / task_token。k4 为金钗引识，k5 为借伞再会。只有核读 k4 才有 read_duanqiao_k4。B 的 event_token 同时产出 fact_token 和共享读证。S03 专门按 A 建议测试只读 k5 的情形，当前 B 规则下不能直接接受这次提交。
2. qingbo_gate / xu_xian / event_trust / task_trust。仅需共享核读，hz_close 释义为只剩一点路；选择暂不转达也能记录理解，不能视为送达。qingbo_gate_k3 讲柴担，不能代替方言原始记录。建议明确以 dialects.hz_close 为释义依据。
3. leifeng_pagoda / bai_suzhen / event_wish / task_wish。需要 fact_trust，创作仅本人确认也可继续，未授权不送角色、不进卡片。建议不要把私人表达设为送达的硬门槛。
4. 三项只产生 fact_token、read_duanqiao_k4、fact_trust、fact_wish。lake_message 还需 fact_escort、relay_authorized、delivery_receipt。event_escort 只能在本人明确授权并绑定消息时作为依据。umbrella 还需 fact_span、fact_bridge，后者需 fact_token 与 fact_escort；另需 umbrella_present、helped_in_person、both_stay。选伞不等于现场有伞。
5. 跳断桥没有核读入口。仍在断桥但拒绝辨认时，另行自愿征询与核读才可走 S04，不补 fact_token。跳清波门不能见许仙、转达或获 fact_trust，愿望可改存私人拾遗，不能给 fact_wish。跳雷峰塔保留先前决定及真实送达，不补愿望。三种跳站均优先请求重新规划，不能硬续原路线。
6. S01–S18 的步骤、输入、实例、缺口见 [05](05-bridge-meeting.md)。S08 仅合成回执，S14 只模拟去末站，S17 另用 P0.4 夹具测旧版本。S18 用故意冲突的旧确认，原正向条件仍会满足，A 建议否决。无正式西湖现场签收。

## 复查命令

- python -B -m backend.agents.p35_review
- python -B -m backend.content.ab3
- python -B -m backend.content --mode release --json
- python -B -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -p no:cacheprovider
- Gradle 8.7 离线 :app:assembleDebug :app:testDebugUnitTest，68 项通过，含 A5 7 项、FormalTripTest 2 项。未重新进行模拟器完整旅程、真实模型、真机定位或 Room 重启验收。


最终 Python 429 项和 10 个子测试通过。首次 S13 断言依赖中文措辞，改为验证三位 NPC 可见事实集合后全量重跑通过。

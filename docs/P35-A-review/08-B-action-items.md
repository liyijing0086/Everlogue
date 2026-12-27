# B 待办 · 建议优先顺序

|级别 / ID|位置与现状|A 支持与建议|验收及负责方|
|---|---|---|---|
|P0 十站，优先 duanqiao、qingbo_gate、leifeng_pagoda|places.json、content/matrix.py，十站待核，缺 90 个方向|A 可传起终点与时间，B 补入口坐标系、半径、开放、停留和有来源的有向分钟或不可达标记|B 地理负责人，重跑 AB3 与 release，记录真实预算|
|P0 task_token、task_escort、task_trust、task_wish|interactions.json integration 仍为 CONTENT_ONLY，Contracts.kt 无对应结果|A 有选项、说明、授权和本地创作，B 先落实 01 的 CLUE、DIALOGUE、DIALECT_TEXT、WRITE 结果及拒绝回执|B 契约、A 接入，拒绝后不发原事实，文字免音频，私密免上传|
|P0 lake_message、umbrella 及其他十个 endingId|stories.json endingRules 与 DynamicTripService.kt 末站，非空 requiredConfirmations 均无法授予|A 展示真实 endingId，B 增加确认来源、对象、撤回和否决校验，不能删掉门槛|B 状态，按 03 的正反例及 S06–08、S18 验证|
|P0 bridge_meeting、event_escort、event_trust|stories.json，正常三项缺 fact_escort；HEARD 不代表许可|A 可问答，B 单独绑定同一消息的许可、意愿与接收回执。无许可/未送达可只回顾|AB 确定是否加征询步骤，S01 不得误授湖上传书|
|P0 event_token、event_trust、event_wish|TripRevision.kt 的 RepairVerifier 默认拒绝，动态快照仅内存|A 有版本采集、预览和确认；B 提供受信 resolver、媒体登记、权限、预算、原提案复核及重启恢复|B 状态，A 页面，过期、撤权、同 ID 变载荷均拒绝|
|P1 fact_escort、fact_peer、fact_rumor、fact_say_it|stories.json 现为 HEARD|A 只展示获准信息，需核对实际回应、回应人和许可对象，拒答不等于证实|B 数据，A 复核四条无回复反例|
|P1 task_token、read_duanqiao_k4|taskLinks.json 统一核读 k4，伞依据 k5|A 已分别展示，伞核 k5，独立核 k4 才给共享记录|AB，S03 未读 k4 不通行|
|P1 task_brick、task_version、task_attribution、task_friend|taskLinks.json 只验摘记或有效选项|A 可提交说明，补顺序、出处、版本或时代比对|B 证据，A 交互，错序和选错来源必须失败|
|P1 task_butterfly、task_poem、task_scroll、task_reader|taskLinks.json 泛化创作条件|A 支持原文私密，另设读者、意向、作者归属和事实/感想分栏|AB，未许可不转交，赠诗不等于待回信|
|P1 15 条有向规则，含 task_lime→task_hand|interactions.json 共享 read_*，核读后不能代替原行为|A 可另选练习，正式流程只交目标结果，拒绝与跳站分开，不自动补反向|B 规则，02 逐行核对不增原行为或奖励|
|P1 event_bridge、event_school、event_medicine、event_memory、event_shore|stories.json 复用任务，event_shore 仅需 fact_channel|A 按实例绑定，B 明确复用是否重做，不能用照片或诗替代民生抉择|B 状态，重放不重复奖励，public_good 缺选择不触发|
|P2 witness_hills 等|stories.json 有文学故事无机器结局，witness_hills 无机器事件|A 保留文化阅读，B 限制可规划范围，禁止跨代直谈|AB，按 01–03 的故事交集回归|
|P2 characters.json 等九文件|B-P35-candidate.md 原字节受 CRLF 影响|A 已记录原始与 LF 摘要，B 补统一换行策略|AB 对照 Git blob 与发布包原字节，禁止借此跳过签收|

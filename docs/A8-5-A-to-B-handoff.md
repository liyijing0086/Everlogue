# UI 开发前 A → B 正式交接

本次冻结功能代码，正式内容尚未签收。复核基线为 A 194cc65、主线 cc0133f、B 991d0d6。旧文档中“动态存储仅内存”的结论已被 Room 恢复验收取代。请以本页和现行代码为准。

## 入口与职责

- 入景：主题、身份、起终点、出发时间、预算、偏好 → 预览确认 → 序章、NPC、实景任务 → 调整或提前结束 → 回顾。
- 行囊：听景、识景、拾遗。独立入口无需创建行程，剧情调用携带地点和任务绑定，返回先核对实例。工具结果不发放事实。旧版地图搜索只跳转外部应用。
- 行迹：本机归档、筛选、详情、卡片预览、隐私选项、PNG 导出与系统分享。测试卡没有正式结局效力。

|模式|调用链|数据与写入|
|---|---|---|
|正式景区|A3ViewModel → /a4/preview → agents.t1.resolve → B 规划和候选复核|正式包不合格即停止，不把演示结果当作正式候选。FormalPanel 的 /a4/v2/adjust 需已注入正式服务|
|实时体验|tools/start-a8.cmd → backend.joint_api → /a4/tour/menu、/a4/tour/action → agents/a8.py|T1 用 A6 合成图与真实求解器，时间和预算参与求解。身份、主题、首尾与偏好在求解后绑定西湖目录，不提供真实步行时间|
|实时调整与叙事|a7.propose → P4.5 T2 调度与独立复核 → 用户确认 → T3 Production|符合条件的四站线第二项提交后，可跳下一站并缩至 30 分钟。合成检查点与游客证据隔离。拒绝不改路线，接受保留前两项，修复余章。受限重试后仍执行同一约束检查|
|Debug|旧 A3.5、A4 练习、A6 Lab、A7 实时联调|独立票据、夹具和调试库。A6 已调用 PersistedDynamicTrips 与 /a4/a6/adjust。A8 活跃测试会话仅在服务进程内有效，归档在本机|

B 已实现且 A 已使用规划、调整、复核、脱敏请求追踪、Android 协议及调试 Room 路径。B 已有动态事务、事件重放、恢复与故障验收，普通测试旅程未使用这些正式写入能力。P6 对照及 90 条实验用于评测，不在游客端运行。A7 [100 条索引](A7-paired.json)是合成预实验，含重复条件。

## 逐 ID 审核与本轮复核

[目录与命令](P35-A-review/README.md) · [01 任务](P35-A-review/01-task-review.md) · [02 替代](P35-A-review/02-substitution-review.md) · [03 结局](P35-A-review/03-ending-review.md) · [04 权限](P35-A-review/04-fact-permissions.md) · [05 白蛇传](P35-A-review/05-bridge-meeting.md)。同名 JSON 是机器结果。backend/agents/p35_review.py 重新生成的十份内容均与仓库一致。

- 40 任务中 4 认可、25 附条件、11 修订。15 条有向替代全部只允许部分核读。12 结局全部附条件。53 事实中 49 附条件、4 修订。18 个案例中 16 附条件、1 阻断、1 修订，重点复验 S08、S18。B 清单九项原始摘要差异仍在，换行差异见[原记录](P35-A-review/07-joint-acceptance.md)。
- python -m backend.content --mode dev --json 允许开发，release 失败。299 项分布为 places.json 122、assets.json 61、stories.json 59、interactions.json 52、tasks.json 5。开发通过不构成签收。
- python -m backend.content.ab3 预检失败，缺 90 个方向。14 组均为 503 DATA_NOT_READY。现行候选来自 west-lake-content，独立 research.json 未随库提供，历史 storyBindings 不能用作现行候选。研究清单隔离由 test_content.py 回归。

## 按顺序交付的缺口

以下数据文件均相对 west-lake-content。P0 阻断对应正式链路，P1 在扩展发布前完成。

|级别及责任|稳定 ID 与位置|现状、动作与验收|阻断|
|---|---|---|---|
|P0 B 地理，AB 核范围|places.json、backend/content/matrix.py，duanqiao、qingbo_gate、leifeng_pagoda|10 站中入口、纬度、开放时段、停留时间均 0 个已填。先核三站坐标系、半径、开放窗口和驻留来源，补齐发布集合所有方向的实测分钟或有据不可达。当前 0/90 可用。核准发布数量，矩阵和时间检查通过|正式 T1|
|P0 B 契约，A 适配|tasks.json、interactions.json、taskLinks.json、Contracts.kt|正式可用 0/40。3 PHOTO 已有结果类型。37 扩展含 WRITE 8、CHOICE 7、CLUE 6、READ 6、OBSERVE 4、DIALOGUE 4、DIALECT_TEXT 1、LISTEN 1。补逐实例有效性、错误和拒绝判定。按 01 正反例验证，文字方言不要求录音|正式任务|
|P0 B 数据、AB 语义|stories.json、interactions.json，event_token、event_escort、event_trust、event_wish|53/53 事实定义可读，非已授予。事件 0/45、替代 0/15 可发布。补证据来源、许可与依赖。核读不能代做，跳站不补亲见|事实与补偿|
|P0 B 可信服务，A 注入|TripRevision.kt、PersistedDynamicTrips.kt、FormalTrip.kt、A3ViewModel.kt|需生产确认包及授权实例解析，提供正式 RepairVerifier 和与 MediaAssetReader 相同的媒体登记。默认拒绝器不能签发修复。A 接 bindConfirmed 与最新快照。撤权、错包、旧版本、跨旅程媒体须拒绝|确认、重排、照片|
|P0 B 状态，AB 联验|stories.json、DynamicTripService.kt，umbrella、lake_message|0/12 正式规则可用，12 条都有非空 requiredConfirmations。现有代码排除非空确认。补对象、来源、授权、撤回与否决验证，缺证不授予，满足时仅一次|正式结局|
|P1 AB|assets.json、read_duanqiao_k4、fact_escort、fact_peer、fact_rumor、fact_say_it|61 项资源待核权。共享核读与实际对话分离，来源不明只作听闻。按 02、04 复核，无许可不公开|相关内容发布|
|P1 A|Tour、ExercisePane、Bag、Shelf、JourneyResult|视觉替换、长文与权限状态、真机相机和音频、旧档展示。保留失败重试和来源标签|不阻塞设计|

## 接口与状态

1. 生产写入沿用 app/src/main/kotlin/everlogue 下的 contracts/Contracts.kt 和 trip/。PackIdentity 绑定 scenePackId、scenePackVersion。InstanceCommand 传 tripId、stopId、taskInstanceId、taskId、result。CommandToken 传 commandId 与 expected(planVersion,stateVersion)。现有 PhotoResult 使用 assetId、sceneryTagId，DialectResult 使用 phraseId、samplePlayed、可空 recordingAssetId。音频结果不能充当方言文字结果。
2. 现有测试 Attempt 含 binding、submissionId、status、consent.ai/npc、evidence。回执含 submissionId、submittedAt、status、consent、脱敏 evidence、line、formal、usage。私密写作只传字数和来源。游客愿意转达、角色许可、实际送达、本人亲见、AI 使用、NPC 知晓和卡片公开分别判断。正式扩展结果与拒绝回执待 AB 定稿，需可关联实例、命令、处理结果、失败原因、已提交双版本及实际事实变化。不得从对白或 projectedFactIds 写事实。
3. 事务外取得提案，比对 tripId、包、双版本，再 previewRepair。拒绝只丢弃候选。确认经 confirm 后观察 observeTrip，恢复用 resumeTrip。重试沿用命令与载荷，旧回执不覆盖新快照。新路线按有效 stopId 和 taskInstanceId 刷新，移除失效草稿和媒体绑定，已完成回执不重复发放。过期或同号异载荷拒绝。只有正式快照确认 endingId 后才接正式故事卡，撤权和提前结束仅回顾可披露经历。

## 联合验收顺序

先核 romance / scholar / bridge_meeting 的正式包与预算，再跑断桥 duanqiao → event_token / task_token，清波门 qingbo_gate → event_trust / task_trust，雷峰塔 leifeng_pagoda → event_wish / task_wish。核对 task_escort 与 event_escort 的实际征询。task_token 和 task_escort 两个方向只共享同站 read_duanqiao_k4，选伞不能自动核读 k4。选择金钗不等于持有。三项主任务不能自动补 fact_escort。

随后测试跳站拒绝、确认、旧提交、断线重放、重启恢复和权限撤回。lake_message 需要 relay_authorized 与 delivery_receipt，umbrella 需要 umbrella_present、helped_in_person、both_stay。无证据只生成回顾。最后重跑 18 案例、14 组合、正式发布检查和真机验收。

A 在 feat/a10-ui-design 以 Compose、展示状态和素材为主。B 维护内容、判定、规划器、可信验证与正式状态。共享契约改动先约定版本和兼容样例。

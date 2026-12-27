# AB 接口对照 · c8f9a74

> 历史基线。PR #24 已包含 Room 动态持久化，最新接入及验收见 [A6 联调记录](../A6-integration-status.md)。

|入口与来源|B 实际行为|A 消费与限制|
|---|---|---|
|backend/api/plan.py、planner/checker.py|只读规划与独立 RouteChecker，依赖正式包|原 T1 预览保留，缺数据不发正式开始指令|
|backend/api/replan.py、repair/search.py|T2 只读候选，不能提交状态|FormalTrip.inspect 接收已取出的 candidate JSON；缺正式快照构造及可信验证器，未接实时 HTTP|
|DynamicTripService.kt · DynamicPlan.fromRoute|仅解析 stops，实例、模板、事件须由可信 resolve 对齐|依赖 B 的确认包和解析器，A 不从 projectedFactIds 生成效果|
|TripService.startDynamic|按已确认计划、媒体读取器和 verifier 建内存服务|测试调用真实工厂。AppGraph 仍为旧演示，需注入同旅程唯一服务和已登记照片接口|
|observeTrip|Flow 提供 route、当前站与实例、choices、facts、taskResults、changes、endingId|FormalTrip.snapshot 驱动 Compose 与行迹即时摘要，不以命令返回替换观察值|
|reportArrival|ArrivalCommand 加采集当时 TripRevision|arrive 校验旅程及站点，定位未接正式坐标|
|selectChoice|预置 choiceId 才可写入|choose 需先由 B 提供合法映射，不把练习自由文本当 choiceId|
|submitTaskResult|InstanceCommand + CommandToken，按媒体登记和模板核验|PHOTO 的 assetId、sceneryTagId 可接。localRef、JPEG、自选标签不能自行生成可信资产|
|DialectResult|phraseId、samplePlayed、可选 recordingAssetId|与 hz_close 文字理解不等价；禁填假播放|
|其余组件|无通用结果类型|见 01 的 targetFields，均为 A 建议，未成为公共类型|
|previewRepair / confirm|两次调用 RepairVerifier，默认拒绝，确认后双版本递增|展示可信预览摘要、地点序列，用户确认才调用 accept，拒绝只弃候选|
|结局|DynamicTripService.kt 末站分支要求 requiredConfirmations.isEmpty()|观察 endingId，不从 recap 倒推，12 项均缺确认写入|
|T3|History 由可信调用构造，不接受客户端授权自报|a6_history.project 过滤撤回、未批准信息，返回需要局部更新的实例。未建立跨进程可信传输|

状态解释：已提交与等待为本地请求状态。成功需以快照中该实例的 taskResults 为据。Failure 表示命令未通过，不能自动等于剧情失败。STALE_VERSION 重取快照，COMMAND_CONFLICT 排查同编号异载荷。拒绝、待补偿、被替代的逐实例正式状态和授权回执尚无等价字段，不能拿 A4 的 REFUSED 或 SUBMITTED 代填。

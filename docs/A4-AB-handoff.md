# A4 联合交接 · 2026-12-26

## UI 前冻结交接

请先读 [A8.5 最新 A → B 交接](A8-5-A-to-B-handoff.md)。以下保留早期基线。Room 动态恢复已实现并接入 A6 调试路径，A8 实时测试会话与正式持久化仍隔离。发布检查 299 项未清，不能签收正式西湖业务。

## 2026-12-27 补充 · P3.5 联审

基于 PR #23 的 c8f9a74。请先读 [逐 ID 审核](P35-A-review/README.md)、[B 修改清单](P35-A-review/08-B-action-items.md) 和 [A6 适配](A6-formal-integration.md)。主案例三站任务不足以自动触发正式结局，禁止把共享阅读升级为许可、到访或成功送达。A5 开发存档不迁入动态旅程，正式状态由 B 独占。当前为 A 侧建议，未冻结。

PR #20、#21 已将 A4-1～5 和 A4-7A、7B 合入主线。本次交付 A4-7C 与 A4-9A。A 维护 Android、叙事、采集和证据适配。B 维护正式求解、状态、授权及判定。以下快照和写入约定待双方确认。

## 从候选到章节

运行 `tools/start-a4.cmd` 启动联合服务。A3.5 仍用 `tools/start-a35.cmd`。Android 通过 `POST /a4/v2/preview` 提交选角、时间、起终点和偏好，沿用 T1 求解和 RouteChecker 复核。旧 `/a4/preview` 保留。服务端只从可信 Skeleton.chapters() 读取顺序、时长、事件依赖和任务实例，客户端不得传回自行修改的骨架。

`POST /a4/outline` 以 X-A4-Session、tripId 和 candidateRef 关联候选。中心节点调度，行程节点保留约束，文化工具按站点和许可检索，导演生成大纲与当章，角色单独生成对白。检查失败只修正相应节点或章节，最多重试两次。预览不提交旅程。

## 测试任务和证据

`/a4/test-preview` 与 `/a4/test-task` 仅用于 NARRATIVE_TEST。湖上有情选书生或画师，生成开场后进入互动。断桥 task_token 记录选项和解释，清波门 task_trust 记录释义和转达意愿，雷峰塔 task_wish 记录来源与字数，原文仅双授权才上传。回执不回显原始解释或创作字段。模型回复可能引用经授权的文字。

[清单](A4-7-task-inventory.md) 共 40 项，WRITE 8、CHOICE 7、CLUE 6、READ 6、OBSERVE 4、DIALOGUE 4、PHOTO 3、DIALECT_TEXT 1、LISTEN 1。上述三项构成连续体验，独立练习已覆盖全部九类。文字理解不能作为语音 DIALECT 证据。

测试请求用 binding、submissionId、status、consent、evidence，服务端回执提供 submittedAt。正式接口请对齐[字段建议](A4-5-task-evidence.md)。需返回 schemaVersion、scenePackId、scenePackVersion、tripId、planVersion、stateVersion、stopId、placeId、taskInstanceId、taskId、eventId、taskType、激活状态、已完成实例、已确认事实与可见范围。由 B 按版本校验、幂等写入并返回通过、拒绝或待定及新快照。提交不等于成功。

## 记忆、送达和 T2

[记忆投影](A4-7B-memory.md) 先过滤权限再排序。导演可见受控选择摘要，NPC 只读获准披露的记录。请 B 返回来源事件、送达回执 ID、接收者、授权摘要、撤回状态和版本。意愿不能代替送达。测试回顾不写 TripService。

T2 确认后请提供新版本、剩余骨架、保留及撤销的任务实例、失效事实与补偿事件。A 据此废弃旧候选、拒绝旧提交、过滤失效历史，仅重建受影响的后续章节，保留已播放记录。

## 联合验收

本次 release 地点 0/6，NPC 10 对目标 6，需共同确认发布子集。请 B 补正式坐标、开放时间、有向步行矩阵、机器事件、事实与结局条件。先以 bridge_meeting 验证真实 T1 求解、复核、生成和确认，再测拒绝、重复提交、授权送达、缩时跳站、旧任务拒收和补偿后结局可达性。测试候选不能替代正式验收。

## A4-7C 任务练习

Debug 入口见[任务引擎](A4-7C-task-engine.md)与[验收](A4-7C-acceptance.md)。POST /a4/practice/menu 以 theme、role 查可用组合，POST /a4/practice/start 以 story、task、series、online 启动单任务或同故事多站测试。40 项都经过接口验证，设备按类型抽验。站序仅供练习。

POST /a4/test-task 使用同一会话的 tripId、candidateRef。每次提交传 attempt，含最新 binding、submissionId、status、consent 和分类型 evidence。CLUE、CHOICE、READ、OBSERVE、DIALOGUE、LISTEN 传 option、explanation。DIALECT_TEXT 分开传 option、response。WRITE 默认仅 length 和 origin，AI 和人物双授权才传 text。PHOTO 的 tagId、option 是游客自选，localRef 仅本地关联，显式在线授权才传压缩 jpeg。图像识别仅辅助反馈，不证明到访或通过，不存作正式事实。多轮问答仅在当前任务内使用最近三轮，跨站需要已授权摘要和接收者权限。

建议 B 的正式判定回执关联 submissionId、tripId、stopId、taskInstanceId、planVersion、stateVersion，返回判定状态、原因、确认事实 ID、披露对象、补偿和新快照。重复提交返回同一结果。T2 必须明确替换实例、撤销证据、补偿事件和版本切换点。

## A4-9A 总结和故事卡

[回顾](A4-9A-recap.md) 按有效互动及授权筛选，NEXT 走完或 FINISH 提前结束，不授予正式结局。请 B 在 TripService 快照中区分计划与实际到访、提交与确认、转达意愿与送达、事实权限与撤回版本。正式结局回执需提供旅程和版本、endingId、判定依据及可展示内容。T2 或授权变更必须重建投影并使旧缓存失效。

[故事卡](A4-9A-story-card.md) 的公开经历、照片与创作各自默认关闭，不继承 AI 或 NPC 授权。已导出副本无法自动撤回。[评测](A4-9A-evaluation.md) 区分真实生成、测试记忆与自动化替身。建议联调顺序为真实规划确认、授权提交、重复回执、缩时失效、补偿、正式结局回执和导出。

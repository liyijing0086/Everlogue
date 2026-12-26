# A4 联合交接 · 2026-12-26

PR #20 已将 A4-1～4 合入主线。本次交付 A4-5、A4-7A、A4-7B。A 维护 Android、叙事、采集和证据适配。B 维护正式求解、状态、授权及判定。以下快照和写入约定待双方确认。

## 从候选到章节

运行 `tools/start-a4.cmd` 启动联合服务。A3.5 仍用 `tools/start-a35.cmd`。Android 通过 `POST /a4/v2/preview` 提交选角、时间、起终点和偏好，沿用 T1 求解和 RouteChecker 复核。旧 `/a4/preview` 保留。服务端只从可信 Skeleton.chapters() 读取顺序、时长、事件依赖和任务实例，客户端不得传回自行修改的骨架。

`POST /a4/outline` 以 X-A4-Session、tripId 和 candidateRef 关联候选。中心节点调度，行程节点保留约束，文化工具按站点和许可检索，导演生成大纲与当章，角色单独生成对白。检查失败只修正相应节点或章节，最多重试两次。预览不提交旅程。

## 测试任务和证据

`/a4/test-preview` 与 `/a4/test-task` 仅用于 NARRATIVE_TEST。湖上有情选书生或画师，生成开场后进入互动。断桥 task_token 记录选项和解释，清波门 task_trust 记录释义和转达意愿，雷峰塔 task_wish 记录来源与字数，原文仅双授权才上传。回执不回显原始解释或创作字段。模型回复可能引用经授权的文字。

[清单](A4-7-task-inventory.md) 共 40 项，WRITE 8、CHOICE 7、CLUE 6、READ 6、OBSERVE 4、DIALOGUE 4、PHOTO 3、DIALECT_TEXT 1、LISTEN 1。仅上述三项开放。文字理解不能作为语音 DIALECT 证据。

测试请求用 binding、submissionId、status、consent、evidence，服务端回执提供 submittedAt。正式接口请对齐[字段建议](A4-5-task-evidence.md)。需返回 schemaVersion、scenePackId、scenePackVersion、tripId、planVersion、stateVersion、stopId、placeId、taskInstanceId、taskId、eventId、taskType、激活状态、已完成实例、已确认事实与可见范围。由 B 按版本校验、幂等写入并返回通过、拒绝或待定及新快照。提交不等于成功。

## 记忆、送达和 T2

[记忆投影](A4-7B-memory.md) 先过滤权限再排序。导演可见受控选择摘要，NPC 只读获准披露的记录。请 B 返回来源事件、送达回执 ID、接收者、授权摘要、撤回状态和版本。意愿不能代替送达。测试回顾不写 TripService。

T2 确认后请提供新版本、剩余骨架、保留及撤销的任务实例、失效事实与补偿事件。A 据此废弃旧候选、拒绝旧提交、过滤失效历史，仅重建受影响的后续章节，保留已播放记录。

## 联合验收

本次 release 地点 0/6，NPC 10 对目标 6，需共同确认发布子集。请 B 补正式坐标、开放时间、有向步行矩阵、机器事件、事实与结局条件。先以 bridge_meeting 验证真实 T1 求解、复核、生成和确认，再测拒绝、重复提交、授权送达、缩时跳站、旧任务拒收和补偿后结局可达性。测试候选不能替代正式验收。

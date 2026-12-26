# A4-6 / A4-7 任务证据建议（A → B，待共同确认）

本文仅供对接讨论。现有公共模型与 B 的 check_result 仍以 PHOTO、DIALECT 为准。以下字段不代表已上线的请求，禁止将文字任务冒充摄影或录音。

## 共享信封

- A 在展示任务时从已确认的 TripService 快照读取 schemaVersion、scenePackId、scenePackVersion、tripId、planVersion、stateVersion、stopId、placeId、taskInstanceId、taskId、eventId。B 按正式快照逐一比对，不信任客户端传回的模板或角色权限。candidateRef 只用于预览，不能替代实例 ID。
- 每次主动提交生成 submissionId。相同 ID 和相同内容重放应返回同一回执，不重复发放事实。相同 ID 不同内容拒绝。跨站、过期版本、未激活、已完成、被 T2 移除的实例拒绝或刷新。
- 区分 DRAFT（未提交）、CANCELLED（退出本次输入）、REFUSED（主动拒绝委托）、SUBMITTED（明确提交）。未完成、拒绝或取消均无成功事实。拒绝可申请替代方案，批准前保持原快照。错误允许重试，不能将超时认定为失败选择。
- 默认 PRIVATE。选择向某人转述时单独确认 recipientNpcIds、明确授权的 summary、授权版本及撤回范围。仅在用户同意时向 AI 传输必要内容。日志不存原文、坐标、凭据或媒体。原始证据与模型反馈分开，AI 无写入权。

## 三类待定契约

|类型与实例来源|游客明确提交|A 可以辅助|B 必须判定|
|---|---|---|---|
|CLUE · task_token / event_token / duanqiao|依据获准摘记选择 sourceId、clueIds、optionId，可附自己的解释。区分金钗与伞的叙述版本|指出解读分歧，邀请核对原文，不能自动选择|来源与线索在本站该版本白名单，选项合法且满足匹配表。阅读传说仅代表读到该说法，不能授予亲见、物主或爱情决定|
|DIALECT_TEXT · task_trust / event_trust / qingbo_gate|phraseId 为 hz_close，提交 meaningOptionId 和独立的 relayChoiceId，可附释义|解释口语语境并提示歧义，允许选择不传话|校验短语、理解和转达选项所属实例。理解、愿意转述、实际传达分开。不提交录音也可完成文字理解，不生成发音分数、到达时间或已传达事实|
|WRITE · task_wish / event_wish / leifeng_pagoda|提交本人确认的文本或受控本地证据引用、choiceId、是否采用 AI 草稿、共享对象|提供措辞建议，不替游客承诺。私人草稿未经许可不传给其他 NPC|校验非空、长度、来源、主动确认、授权范围与可用证据。完成写作仅代表作出表达，不推断已履约、被接受或被他人获知。无权限时不接收原文|

## 建议回执和验收

B 输出实例级状态、错误码、可重试性、获准的明确事实与可披露摘要。TripService 原子写入后发布新快照，T3 只读快照。任务事实、选择与未完成投影分表处理。A4-5 的 History 是服务端测试边界，当前没有客户端上传历史或写回接口。

AB 联测采用同模板不同实例、跨站重放、重复点击、拒绝后换任务、授权撤回、过期版本和离线恢复。尤其检查私人愿望从未出现在许仙上下文，理解方言不会自动产生转述事实。缺失必需证据时由 B 按正式有向补偿规则判定，禁止 AI 自行补证。

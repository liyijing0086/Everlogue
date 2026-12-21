# 内部模型与样例边界

**历史 A0 记录**　以下为 958a357 时点的设计、样例或实测。当前契约、复签结论及复现命令请看 [A0.5 复签](../AB0-A-review.md)、[新报文](interfaces.json) 和 [新轨迹](demo.json)。历史模型日志不代表新输入实测。

仅用于 A0 演练。以 [Pydantic 定义](../../backend/agents/demo.py)、[完整轨迹](demo.json) 和 [三组报文](interfaces.json) 为准。后续由 B 维护公共 DTO 和适配器，不覆盖 Kotlin 同名类。示例 JSON 中数组在 Python 内用 tuple 表示。禁止额外字段，未提供候选时不得伪造进度。

|内部类型|关键字段与约束|
|---|---|
|AgentState|原话、snapshot、intent、plan、requests/responses、trace、culture、dialogue、proposal 或 error；每次调用独立，无跨旅程记忆|
|UserIntent（chat.Intent）|remainingMinutes 正整数，skipNext、replacePlace、continueStory 严格布尔；模糊输入先询问|
|TripSnapshot|tripId、planVersion、stateVersion、themeId、roleId、originalMinutes、placeId、nextStopId、nextPlaceId、facts、choices、completedTasks；仅已发生事实|
|PlanningRequest|途中投影 snapshot + intent + excludedStopId。首次规划没有旧快照，另见 initial 样例|
|RepairRequest|plan、goal、missingFacts、allowTestimony、可选 feedback，二次请求附冲突位置|
|ToolResult|旅程和双版本，candidate 与 violation 二选一；验证引用由 B 发放，mock-only 不可提交|
|ConstraintViolation|code、path、reason。CAUSAL_GAP 仅在允许替代的示例中修正一次；BUDGET 提示调整，TIMEOUT 提示未找到，STALE_VERSION 刷新，INVALID 拒收|
|AgentProposal|PREVIEW_REPAIR、旅程与双版本、removedStopId、reason、change、requiresConfirmation=true。change 含站、地点、任务、分钟、保留选择、待得事实和校验引用|
|NPCDialogue|npcId、knownFacts、text。仅暴露已知交集，模型回复不可执行|
|AgentTrace|node、detail；模型另记 case、model、ms、attempts、usage、status、valid、cost。费用按缓存命中、未命中及输出分别计费，未知为 null|

真实服务需由 B 验证候选来源、内容版本、权限、地点 ID、时间、因果与可替代性。A0 仅检查示例范围、回传版本、时间上限、排除站、选择和传闻类型。没有确认写接口。前端不得把缺口、未来剧情和内部 trace 展示给 NPC。示例中的 text 为合成输入；线上日志不保留原话、媒体、轨迹、凭据或模型原始正文。

# P4.4 · 智能体只读规划与冲突修正

2026-12-27，B4-1～3。入口见 [agent_tools.py](../backend/api/agent_tools.py)。以下为进程内调用，适用于现有单旅程适配器。模型仅有 plan 和 replan 预览权限。调用方从已授权用户意图和可信本地数据构建请求，两个工具分别复用 T1、T2 服务。模型只能提交 Suggestion。

```python
from backend.agents.adapters.planning import tool_request
from backend.api.agent_tools import review

# approved 是本次已获准的 PlanRequest 或 ReplanRequest
result = review(raw, request=tool_request(approved), source=source,
                current=read_current_versions, visible=frozenset(disclosed_ids))
feedback_or_preview = result.public()
```

- 签名为 `review(raw: str, *, request: ToolRequest, source: PlanSource, current: Callable[[], Versions], visible: frozenset[str] = frozenset()) -> Review`。每次重提重新装配上下文。source 指定可信内容根、包 ID、版本和求解时限。current 从同一旅程读最新双版本，覆盖内容和旅程标识。replan 使用 P3.4 的 EVERLOGUE_REPAIR_CONTEXT 校验已提交快照、位置、时间及预算。
- A 的调度器持有请求和可信响应。只向模型传当前允许看到的引用、base 和 public()。citedFactIds 必须同时出现在已得事实和当前角色的授权集合。初始规划缺少历史，引用集合为空。提案内的预计产出不得当作已得事实。NPC 文本的逐句审查继续使用 A 的 t3_check。
- route 和 endingId 可一起省略，让程序生成候选。提供时按授予范围校验。T2 重算会新建站和任务实例，历史 ID 必须一致，新 ID 仅允许求解器格式，并逐项核对地点、顺序、事件和模板。只保留本次求解器生成且通过独立重放的 result.candidate。其它合法路线可由用户重新授权调整约束后再求解。
- 候选仅供预览。用户确认时由 TripService 复核。冲突时 result.candidate 为空。A 根据 allowedChanges 调整输入后再调用，用户预算、分支、权限、已完成记录仅经相应可信流程更新。重试次数和模型调度由 A 管理。

## 可复制的修正样例

在 [专项用例](../backend/tests/test_agent_tools.py) 的 small 内容包中，raw 的 base 直接取 plan.base.model_dump()。以下三行依次在同一上下文运行。

```python
import json
base = dict(tool="plan", base=plan.base.model_dump())
p = call().candidate.candidate
bad = base | dict(route={"stops": [p.remainingRoute.model_dump()["stops"][-1]]}, endingId=p.endingId)
print(json.dumps(bad, ensure_ascii=False))
print(call(route=bad["route"], endingId=p.endingId).public())
print(call(route=p.remainingRoute.model_dump(), endingId=p.endingId).public())
```

只保留末站触发 CAUSAL_GAP，路径 route.stops[0].tasks[0].eventId 关联 event12，允许调整 route。补回前置站后返回 preview.totalMinutes=27 和 requiresConfirmation=true。修复样例见 [P3.4](../backend/tests/fixtures/p34/exchange.json)，使用 request 绑定可信参数，raw 为含 tool=replan 和 base=response.candidate.base 的对象。演示环境需按 test_replan_api.context 注入可信记录。

## 错误表

每个 conflict 包含 code、field、relatedIds、reason、allowedChanges、retryable。顶层格式错误或求解前缺少实例时 relatedIds 为空。仅 TIMEOUT 标记可重试。

| code | 原因 | 允许调整 |
|---|---|---|
| FORBIDDEN_OPERATION | 写入、工具越权、附带进度 | 移除字段或使用授权工具 |
| INVALID_REFERENCE | 结构、绑定、地点、结局或快照不符 | 核对引用，刷新可信输入 |
| STALE_VERSION | 内容、行程或计划及状态版本变化 | 重新取快照 |
| EVIDENCE_REQUIRED | 引用未获确认或披露许可 | 移除引用或刷新 |
| CAUSAL_GAP | 前置组缺项、互斥或无法达成结局 | 补来源，复核跳站与任务限制 |
| BUDGET_EXCEEDED、DAY_EXCEEDED | 复算超时长或跨日 | 缩短路线，预算变化须游客授权 |
| NO_WINDOW、NO_WALK、NO_END_WALK | 闭馆或交通不可用 | 修改站序 |
| UNAPPROVED_ROUTE | 与当前获准路线不符 | 重新请求工具生成 |
| TIMEOUT | 求解超时 | 由 A 限次重试 |
| DATA_NOT_READY、DATA_ERROR | 资料缺失或候选复核异常 | 由维护方检查配置和内容 |

[现有版本契约](B-planning-contract.md)和旧两站历史继续适用。P4.5 负责在线调度及端到端确认。

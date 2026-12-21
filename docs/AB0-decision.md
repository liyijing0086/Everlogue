# AB0 联合评审决议：接口、稳定 ID、版本与主展示旅程

> 2026-12-21 更新。D3、D6、R7、R8 涉及的旧名单、演示 ID、路线、预算和情节仅保留为历史测试输入，取消正式选定或冻结建议。稳定 ID 的命名和实例分离规则继续供接口评审。早期调研计划已更新，当前内容以[十站交接](west-lake-v1/03-ab-handoff.md)为准。

**2026-12-20 A0.5 复签增量**　见 [A 端正式意见与复现记录](AB0-A-review.md)。A 接受 D1、D4、D5、D7；D2、D3、D6 的历史实例、活动站语义和证据类型附条件接受。R1–R9 已逐项回复。当前 [Mock 报文](phase-0/interfaces.json) 和 [离线轨迹](phase-0/demo.json) 已切换至 120/30。下文保留 B 原始评审时点，§3 的旧字段指 [A0 归档](phase-0/history-a0/interfaces.json)，§10–11 的环境与测试状态见新报告。

2026-12-20 · B 侧已决议，待 A 复签 · 基线 `origin/main` a5e8cd3（PR #14 合并提交）

本页把 A0（[交接稿](phase-0/06-ab-handoff.md)、[报文样例](phase-0/interfaces.json)、[智能体契约](phase-0/05-agent-contracts.md)、[改造清单](phase-0/02-dynamic-refactor.md)）与 B0（[契约草案](B-planning-contract.md)、[模型](../backend/models/planning.py)、[样例](../backend/tests/fixtures/p04/)）逐项对照后，给出 AB0-3、AB0-4、AB0-5、AB0-6 的决议。默认线上契约以 B 的严格模型为准，A 的 A0 报文按[字段映射](#3-d2-字段映射a0-mock--ab0)转换后使用。凡涉双方语义的条目都列入[复签清单](#9-a-复签清单r1r9)，A 回复前不算共同确认，周表 AB0-1～6 保持未勾选。

## 0 本轮基线与工作区

- `git fetch origin --prune` 后主线为 a5e8cd3；本地 B 分支在 6197591，与 origin/main 无分叉，因此以快进方式并入，未产生合并提交。
- 合并只与本地未提交的 `CHANGELOG.md` 冲突，按"两段记录都保留"解决；`.gitignore`、`docs/week-2026-12-21.md`、`B-to-A-handoff.md` 自动合并，双方改动都在。
- 合并前把未提交成果（含未跟踪的 `backend/`、`docs/B-*.md`、`docs/design/defense-backgrounds/`）整体存入 stash，快进后再恢复：5 张 PNG 哈希不变，`.py`/`.json`/`.md` 仅换行符由 LF 变为 CRLF（`core.autocrlf=true`），内容哈希一致，没有覆盖或丢失。
- 环境沿用 Python 3.12.7 的 `.venv`。A 的 `backend/tests/agents/` 依赖 `requirements-a.txt`（langgraph 等），不在 B 的依赖清单内，因此 B 的回归命令显式 `--ignore=backend/tests/agents`；A 在自己的隔离环境运行 16 项 unittest。双方各自环境都通过，但没有任何一个环境能跑全量测试，这一条记入未验证。

## 1 决议总览

| 编号 | 主题 | 结论 | A 需改 | B 需改 |
|---|---|---|---|---|
| D1 | 契约载体 | 线上只有一套严格模型，A0 报文是适配层输入 | 接受 | 无 |
| D2 | 字段映射 | 按[映射表](#3-d2-字段映射a0-mock--ab0)转换，丢弃项明确列出 | 补齐 5 处 | 无 |
| D3 | 稳定 ID | 形态沿用 B 正则；地点、停靠、任务实例三类分离；演示集 ID 冻结 | 改 1 个地点 ID | 无 |
| D4 | 冲突码 | A 的 5 个码映射到 B 的闭集；B 新增 `CAUSAL_GAP` | 改名 | 已实现 |
| D5 | 版本机制 | 版本内嵌 `base`，从 0 起算，预览不发号 | 改类型、补字段 | 无 |
| D6 | 主展示旅程 | 断桥→（可跳）白堤→苏堤；听闻分支用结局条件表达 | 确认分支 | 无 |
| D7 | 调用顺序 | `/plan`、`/replan`、只读工具；确认仍在本地 TripService | 工具名 `repair`→`replan` | T1/T2 实现 |

## 2 D1 线上契约以 B 的严格模型为准

理由：严格模式拒绝额外字段，能在联调前暴露拼写和不一致；停靠与任务实例唯一性由模型强制，避免跳站后复用历史 ID；版本内嵌在 `base` 里，预览、确认和数据回放都拿同一个对象比对；每个样例都是往返用例，A 端可独立实读。

因此 A 的 `interfaces.json` 定位为 **A0 演练用的 Mock 报文**，保留可读、可用于演示和解说，但线上字段一律取自 B 的 `PlanRequest`、`ReplanRequest`、`CandidateResult`、`Failure`、`ToolRequest`。A 侧 Python 调用方用 `model_validate_json` / `model_dump_json`，Android 侧继续只读 `candidate.preview`，不解析其余字段。

## 3 D2 字段映射（A0 Mock → AB0）

### 初始规划

| A0 字段 | AB0 字段 | 规则 |
|---|---|---|
| `themeId`、`roleId`、`budgetMinutes`、`preferences` | 同名 | 直接透传 |
| `startPoint` | `PlanRequest.startPlaceId` | 改名 |
| 无 | `endPlaceId`、`startTime`、`base` | **A 新增**：终点与规划时刻必填，`base` 见 D5 |
| `candidateId`、`estimatedMinutes`、`stops` | `proposalId`、`preview.totalMinutes`、`remainingRoute.stops` | 改名 |
| `requiresConfirmation` | 无 | 丢弃：客户端固定为"须确认" |
| `stops[].taskId` | `tasks[].taskId` | 另须 `taskInstanceId`、`eventId`，**A 新增** |

### 修复（A 的 repair / B 的 replan）

| A0 字段 | AB0 字段 | 规则 |
|---|---|---|
| `tripId`、`planVersion`、`stateVersion` | `base.*` | 移入版本对象 |
| `snapshot.originalMinutes` | `snapshot.request.budgetMinutes` | 迁移 |
| `snapshot.nextStopId` | `snapshot.currentStopId` | 改名（活动目标站） |
| `snapshot.nextPlaceId` | 无 | 丢弃，可由 `route` 推出 |
| `snapshot.facts`、`choices`、`completedTasks` | `acquiredFactIds`、`selectedChoiceIds`、`completedTaskInstanceIds` | 改名；完成项必须是任务实例 ID |
| 无 | `snapshot.route`、`visitedStopIds` | **A 新增**：缺路线就无法表达剩余行程 |
| `intent.remainingMinutes` | `remainingMinutes` | 直接 |
| `intent.skipNext` + `excludedStopId` | `skipStopIds` | 布尔加单值合并为列表 |
| `intent.continueStory`、`replacePlace` | 无 | 丢弃：本地续篇与换站意图，不构成算法约束 |
| `goal`、`missingFacts` | 无 | 丢弃：B 从因果图推导，缺口通过 `error.field` 回传 |
| `allowTestimony`、`feedback` | 无 | 丢弃：替代合法性由目录判定，重算用新请求 |
| `candidate.stopId/placeId/taskId` | `remainingRoute.stops[]` | 需实例 ID，**A 新增** |
| `candidate.minutes` | `preview.totalMinutes` | 不再是单站字段 |
| `candidate.pendingFact` | `projectedFactIds` | 单值变列表 |
| `candidate.preservedChoices` | 无 | 丢弃：`base` 未变即已保留，A 本地校验 |
| `candidate.validationRef` | 无 | 丢弃：提案由服务端发放，`mock-only` 不可提交 |
| `AgentProposal.removedStopId` | 无 | 由 `remainingRoute` 与 `base.route` 的差集推出 |
| `violation.code/path/reason` | `error.code/field/message` | 改名，另加 `retryable` |

`docs/phase-0/interfaces.json` 的 45 个数据字段已全部登记，新增字段会直接让 `backend/tests/test_ab0_crosswalk.py` 失败，避免两侧静默漂移。

## 4 D3 稳定 ID

形态沿用 B 已实现的正则 `^[a-z][a-z0-9_]*$`。A0 现有 `draft_romance`、`draft_xu`、`draft_duanqiao`、`s1`–`s4`、`meet`/`observe`/`verify`/`ask_qing`、`met_bai`/`trust_bai`/`heard_doubt` 全部合规，已由交叉测试逐条校验。

三类 ID 必须分开，不能互相顶替：

| 类型 | 含义 | 演示集取值 | 生命周期 |
|---|---|---|---|
| `placeId` | 稳定景点 | `draft_duanqiao`、`draft_baidi`、`sudi` | 跨旅程不变，正式库冻结后不改 |
| `stopId` | 本趟停靠实例 | `s1`、`s2`、`s3`、`s4` | 仅本趟有效；被替代的历史站不删除、不复用 |
| `taskInstanceId` | 本趟任务实例 | 待 B 发放（样例用 `item_1`…） | 同上；同一 `placeId` 可多次停靠 |
| `taskId` | 可复用模板 | `meet`、`observe`、`verify`、`ask_qing` | 跨旅程复用 |

决议：

1. 苏堤改用 `sudi`，**不再用 `ex_su`**。A 自己的表格把 `ex_` 前缀标为"手册示例，仅演算"，而它是主展示旅程的终点，必须换成正式候选 ID。其余 `draft_` 前缀保留（A 的代码与样例已使用，正式美术确认后统一改名，不阻塞本周）。
2. 演示集事实冻结为四个：`met_bai`（亲见）、`doubt`（亲见）、`heard_doubt`（听闻）、`trust_bai`（选择）。B 样例里的 `start`、`seen`、`heard`、`trust` 只属于 `fixture_lake` 测试包，不与演示集混用。
3. 结局 ID 冻结为 `shouxin_zaihui`（守信再会）。A1-6 给正式 12 个结局命名时，若改名需同步本页与样例。
4. 跳站后采纳的补偿站是**新实例** `s4`，被替代的 `s3` 保留在历史里但永不到访；`s4` 复用 `s3` 的 ID 是不允许的，同一地点上 `s3`（原 `verify`）与 `s4`（补偿 `ask_qing`）是两个不同实例。
5. `stopId`、`taskInstanceId` 由 B 的 `/plan`、`/replan` 发放，本地确认后写入；A 不自行编号，也不复用。

## 5 D4 冲突码统一

| A 的码 | 统一后的码 | `retryable` | 语义 |
|---|---|---|---|
| `BUDGET` | `BUDGET_EXCEEDED` | false | 时间预算不足，调整输入后重算 |
| `CAUSAL_GAP` | `CAUSAL_GAP` | false | 因果缺口无法在不违规的前提下补齐（含"听闻不能替代必须亲见"） |
| `STALE_VERSION` | `STALE_VERSION` | false | 版本过期，先取新快照 |
| `TIMEOUT` | `TIMEOUT` | true | 求解超时，允许有限次同输入重试；不得推断无解 |
| `INVALID` | `INVALID_REFERENCE` | false | 引用、字段或上下文非法 |

`CAUSAL_GAP` 是 B 侧新增：原枚举只有预算、超时、过期和引用四类，无法把"确定性无解"与"超时"分开，而 AB2-5 要求两者分开验收。已实现于 `backend/models/planning.py` 并补样例 `backend/tests/fixtures/p04/causal_gap.json`（失败码 `CAUSAL_GAP`，`field` 指向缺失事实）。

"听闻替代"不再作为请求开关：A 的 `allowTestimony` 丢弃，能否用听闻补足由目录里的 `Fact.acquisition` 与事件替代关系决定，`/replan` 直接给合法候选或返回 `CAUSAL_GAP`。A 的二次修正仍然保留，但只用于模型输出不合规时的有限重试，不再是协议的一部分。

## 6 D5 版本机制

`base` 固定六字段：`schemaVersion`（固定 `p0.4-draft`，与旧内容包版本隔离）、`scenePackId`、`scenePackVersion`、`tripId`、`planVersion`、`stateVersion`。演示包暂定 `demo_west_lake` / 1，正式内容包冻结后替换。`tripId` 是不透明非空字符串，沿用 Android 现有 `tripId` 格式。

| 事件 | `planVersion` | `stateVersion` |
|---|---|---|
| 首次规划、修复预览（未采纳） | 不变，不发号 | 不变 |
| 游客确认采纳计划 | +1 | +1 |
| 到站、任务完成、选择提交 | 不变 | +1 |
| 拒绝提案 | 不变 | 不变 |

从 0 起算：新旅程首次规划请求为 `0/0`，预览与拒绝都不推进。A 的 `Version` 现用 `PositiveInt`，需改为非负，否则无法表达"尚未采纳任何计划"。过期判定只看 `base` 与本地快照是否完全一致（含旅程身份），不一致即 `STALE_VERSION`，A 不得用同一请求重试，须 `observeTrip` 取新快照后重算。幂等键仍是既有的 `commandId`：同内容重放复用结果，异内容冲突。

## 7 D6 主展示旅程（AB0-6 冻结候选）

| 项 | 取值 |
|---|---|
| 主题 / 身份 | `draft_romance` / `draft_xu`（许仙） |
| 起点 / 终点 | `draft_duanqiao`（断桥）/ `sudi`（苏堤） |
| 预算 | 120 分钟（原预算，A 已定） |
| 扰动输入 | "不想去下一站，只剩半小时"：剩余 30 分钟，跳过 `s2`（`draft_baidi`） |
| 原计划 | `s1` 断桥 `meet`（`met_bai` + 选择 `trust_bai`）→ `s2` 白堤 `observe`（`doubt`）→ `s3` 苏堤 `verify` |
| 补偿计划 | 移除 `s2`、替代 `s3`，新增 `s4` 苏堤 `ask_qing`，产出 `heard_doubt` |
| 结局 | `shouxin_zaihui`，`requiresAny = [[trust_bai, doubt], [trust_bai, heard_doubt]]` |

两个分支必须显式区分：结局条件第一组要求"信任 + 亲见疑点"，第二组允许"信任 + 听闻疑点"。若 A1-6 判定"守信再会"必须亲见，则删掉第二组、补偿分支即失效，`/replan` 应返回 `CAUSAL_GAP`，由 UI 提示回访白堤或加时——这正是 T2 要演示的两种合法结果。

保留项：跳过的 `draft_baidi` 不登记到访、不产生失败事实；`trust_bai` 选择原样保留并在故事卡留痕。

数值口径：预算 120 与剩余 30 是共同输入，可以冻结；A0 里的 `estimatedMinutes=100`、`remainingMinutes=60`、`candidate.minutes=48` 都是**演算占位值**，作废，不再作为验收依据。各站驻足与步行分钟数待 B1-2（步行矩阵）与 A1-2（内容时长）回填；联调期只用一条判据：`preview.totalMinutes ≤ 预算（或剩余分钟）`，且总时长等于分段之和。

前置依赖：`ReplanRequest` 需要 `snapshot.route` 与实例 ID，而 Kotlin 的 `TripSnapshot` 记录计划是 B4-5/B4-7（12/25）的工作。在此之前 T2 只能用 A0 样例的固定 `route` 联调，不能声称"手机端完整修复"已通。

## 8 D7 调用顺序

1. A 组 `PlanRequest` 或 `ReplanRequest`（含 `base`、快照、意图）→ B 返回 `CandidateResult` 或 `Failure`。
2. A 只用 `candidate.preview` 生成游客可读的变更说明，不展示事实、结局、版本、命令和内部错误。
3. 游客确认后，A 交本地 TripService 执行确认（`commandId` 幂等、比对 `base`）；拒绝则丢弃候选，不推进任何版本。
4. A 重新观察快照，按新计划刷新下一站与任务。

端点与状态码（建议，待 T3 定稿）：`POST /plan`、`POST /replan` 成功 200；`INVALID_REFERENCE` 422；`BUDGET_EXCEEDED`、`CAUSAL_GAP`、`STALE_VERSION` 409；`TIMEOUT` 504；报文本身不合法 400。本轮**不注册**任何写接口，A 的 `AgentProposal` 不是可提交对象。

智能体工具沿用 `ToolRequest{tool, arguments}`：`tool` 只接受 `plan` 与 `replan`，`arguments` 与同名请求完全一致。A 的 `repair` 注册名改为 `replan`，`ToolResult` 换成 `CandidateResult | Failure`。

## 9 A 复签清单（R1～R9）

| 编号 | 事项 | 复签方式与预期 |
|---|---|---|
| R1 | 接受 D1：B 的严格模型是唯一线上契约，`interfaces.json` 降为 Mock 样例 | 读 §2、§3 后回复"接受 D1" |
| R2 | `remainingRoute` 与工具输出补 `taskInstanceId`、`eventId` | `interfaces.json` 出现该两字段，交叉测试的 `test_pinned_gaps_that_block_the_t2_adapter` 相应删除 |
| R3 | 初始请求补 `endPlaceId`、`startTime`、`base` 六字段 | 能构造 `PlanRequest` 并通过严格校验 |
| R4 | 快照补 `route`、`visitedStopIds`、实例 ID | 依赖 B4-5/B4-7；补齐前 T2 只用样例路线 |
| R5 | `Version` 改非负，首次规划 `0/0` | A 的 `TripSnapshot` 允许 0；确认后两版本同时 +1 |
| R6 | 冲突码按 §5 表改名；丢弃 `allowTestimony`、`feedback` | A 的 `ConstraintViolation.code` 收敛为 5 个统一值 |
| R7 | 演示数值：预算 120、剩余 30；`100/60/48` 作废 | 不再以 48 分钟作为验收值 |
| R8 | 主展示旅程 ID 冻结：`ex_su`→`sudi`、`shouxin_zaihui`、四个事实 | `interfaces.json` 与 `demo.py` 同步替换 |
| R9 | "听闻替代"不设开关，合法性由目录判定 | A 的 `allowTestimony` 仅留在 UI 层 |

## 10 验证

```powershell
# B 的契约与交叉测试（A 的 agents 需 requirements-a.txt，故排除）
.\.venv\Scripts\python.exe -m pytest backend/tests -q -W error --ignore=backend/tests/agents
# 交叉测试单跑
.\.venv\Scripts\python.exe -m pytest backend/tests/test_ab0_crosswalk.py -q -W error
# 因果缺口样例试读
.\.venv\Scripts\python.exe -X utf8 -c "import json,pathlib; from backend.models.planning import Failure; print(Failure.model_validate(json.loads(pathlib.Path('backend/tests/fixtures/p04/causal_gap.json').read_text(encoding='utf-8'))['failure']['response']).error.code)"
```

预期：31 项通过（含契约专项 16 项与交叉测试 8 项）；交叉测试单跑 8 项通过；最后一条输出 `CAUSAL_GAP`。

## 11 未验证

- A 未在任何环境下读取本页新增的映射与复签项；AB0-1～6 仍未双方勾选。
- 服务仍只有 `/health` 与 `/openapi.json`，没有 `/plan`、`/replan`，未跑真实求解或 HTTP 规划。
- 未验证 Kotlin 快照承载 `route`、实例 ID 与双版本（B4-5/B4-7 交付后再验）。
- 未验证正式数据集的 ID 冻结、步行矩阵、内容时长与结局可达性；`demo_west_lake`、`sudi`、`shouxin_zaihui` 都是待正式库确认的占位值。
- 一个环境跑不了双方全量测试：A 的 agents 依赖不在 B 的清单内，反之亦然。

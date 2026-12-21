# A0.5 · A 端 AB0 复签与交叉验证

2026-12-20，dev-a-android，018b5ec（PR #15，含 A0 958a357、B0 e22a025）。对照 [B 决议](AB0-decision.md)、[字段字典](B-planning-contract.md)、[公共模型](../backend/models/planning.py)、[B 验收](B-acceptance.md)、[B 交接](../B-to-A-handoff.md)、双方实际样例与测试。适用新规划交换，不迁移旧 Android 旅程。

**结论**　接受一套严格线上契约。A0.5 的 Python 适配已完成。目录表达、历史校验及 Android 接入存在前置条件。允许启动 A1 内容整理和候选 ID 联审，不据此发布 V1.0 或宣告手机动态修复完成。

## D1–D7 逐项复签

|决议|A 意见|落地与限制|
|---|---|---|
|D1 公共载体|接受|只从 backend.models.planning 导入。用 model_validate_json 读取时间，model_dump_json 发出工具请求。样例外壳不发送。|
|D2 映射|附条件接受|按 §R2–R4 转换。D2 表中 base.route 实际不存在，应比较 snapshot.route 与 candidate.remainingRoute，并另存历史。currentStopId 只有在其为待到站目标时才可直接映射“下一站”。|
|D3 稳定 ID|附条件接受|接受演示集和 B 发号。Route 只保证单路线内唯一；跨计划旧 ID 防复用需要 B 保留发号历史。|
|D4 错误|接受|五个码封闭。Conflict 对 retryable 未联动校验，A 拒收矛盾组合。建议 B 补同等校验。|
|D5 双版本|接受|首次 0/0。快照中的 request.base 应为当前版本；原始输入另存。A 比六字段，不生成提交命令。|
|D6 演示|附条件接受|认可两种结局条件与跳站拓扑。证词任务类型、选择到事实的映射、实际耗时与可达性尚待闭合。|
|D7 调用|接受顺序|只读 plan/replan。游客只见 preview 或经整理的提示。确认后交 TripService 校验并原子写入，再 observeTrip。HTTP 状态建议待联调，现有 backend/main.py 只挂健康路由。|

## R1–R9 证据索引

以下“适配器”指 [planning.py](../backend/agents/adapters/planning.py)，“图”指 [demo.py](../backend/agents/demo.py)，“替身”指 [mock_planning.py](../backend/agents/mock_planning.py)。用例在 [A 测试](../backend/tests/agents/test_demo.py) 与 [共享交叉测试](../backend/tests/test_ab0_crosswalk.py)。

|项|结论|实现与可复验证据|
|---|---|---|
|R1|接受 D1|适配器 RESPONSE 仅接收 CandidateResult 或 Failure，混合与额外写字段拒收。test_reject_invalid_result、test_b_fixture_consumer|
|R2|接受|[样例](phase-0/interfaces.json) 中 placeId 是地点、stopId 是停靠、taskId 是模板、taskInstanceId 是任务实例、eventId 是剧情事件。test_repeated_visits_and_templates、test_returned_instance_ownership|
|R3|接受|适配器 initial、替身 first_request，带 +08:00 的 startTime 和六字段 base。test_first_plan、B test_invalid_input|
|R4|接受设计，Python 完成|snapshot、replan 保留 request、route、currentStopId、acquiredFactIds、selectedChoiceIds、completedTaskInstanceIds、visitedStopIds。test_references、test_complete_replan_and_positive_instance_crosswalk。Android 待 B4-5/B4-7。|
|R5|接受|check、valid_transition 和图读版本回调。test_stale、test_preflight_and_delayed_version、test_version_receipts。拒绝仅丢预览，采纳双增，到站、选择、任务只增状态。|
|R6|接受|CODE_MAP 把 BUDGET、INVALID 分别映射为 BUDGET_EXCEEDED、INVALID_REFERENCE，其他同名。test_every_conflict、test_permissions、test_conflicting_retry_flag|
|R7|接受|[中文输入](../backend/services/llm/chat.py)、图、样例与 test_saved_example、test_demo_segment_sums 使用 120/30。Mock 分段仅作算术回归。|
|R8|接受演示 ID|替身与 test_complete_replan_and_positive_instance_crosswalk、test_two_catalogs_no_fact_grant 固定 sudi、shouxin_zaihui 及四个事实/选择。正式全量 ID 尚未冻结。|
|R9|接受边界，附目录条件|替身的 FLEXIBLE/WITNESS 是独立的测试上下文；同一请求，不存在替代开关。test_policy_does_not_approve_fake_testimony、test_two_catalogs_no_fact_grant|

## 交换与展示

[历史接口](phase-0/history-a0/interfaces.json)中的 initial.request 仅有身份、主题、预算、startPoint 和偏好。当前增加 endPlaceId、startTime、base，起点改 startPlaceId。旧 repair 的 plan/intent、goal、missingFacts、feedback、allowTestimony 等不进入公用参数。详情对照 [当前样例](phase-0/interfaces.json) 与 [离线轨迹](phase-0/demo.json)。

- 模拟包 demo_west_lake / 1，schemaVersion=p0.4-draft，演示旅程 demo。爱情传说 draft_romance，许仙 draft_xu。首次 0/0，09:00 从断桥到苏堤，原预算 120 分钟。用合成的采纳、到站、完成、选择记录解释 1/4 快照，A 不写版本。
- 原路线 s1 draft_duanqiao / meet → s2 draft_baidi / observe → s3 sudi / verify。游客已到 s1，目标 s2，10:30 表达“我不想去下一站了，现在只剩半小时，还能不能换个地方继续刚才的故事？”。currentPlaceId 是当前位置，currentStopId 是活动目标。拒绝或超时不会改变快照。
- s1 已有 met_bai（亲见白素贞）、trust_bai（主动信任）。测试约定同名选择和 CHOICE 事实各记一次。s2 跳过不产生 doubt（亲眼发现疑点）。s3 保留历史，不记到访。补偿 s4 同在 sudi，item_4 / ask_qing / qing_testimony。heard_doubt 仅为预测，未来通过对应任务判定后方可获得。不得在故事卡上写成去过白堤。
- shouxin_zaihui 允许 [trust_bai, doubt] 或 [trust_bai, heard_doubt] 时，替身返回预览；只有第一组时，同一请求返回 CAUSAL_GAP、field=doubt，无二次放宽。实际版本化目录改变条件时应更新包版本，两个测试上下文不能同时部署为同一生产包。
- initial/replan/agentTool、失败上下文、errors、mockMinutes 是文件分组。初始 90、补偿 25 仅为手填 Mock 分段和，非距离、实测或求解结果；不以其作真实验收阈值。有效预算为 120/30。旧 A0 估时和日志均不用于新验收。

## 交给 B 的待办

1. TaskTemplate 只容许 PHOTO/DIALECT，无法完整表达询问证人与信任选择。建议 B1-5 增加对话/选择证据类型，绑定 NPC、任务结果、事件、取得方式与选择映射。普通试音不构成证词。Event 只有前置、产出和排斥，需另给 B1-6 的替代关系及授权读口。实际事实只由已验证的旅程事件产生。
2. B2/B3 返回服务器发放的 proposalId 与实例，按目录验证角色权限、结局、已选后果和分段时间。Preview 只有总量；建议 B 内部保存成本分解并在求解测试核对。当前 A 只校验示例白名单、版本、引用、操作和预算。若保留未完成原站，允许相同实例不变；替换站必须新发号。明确已到站但仍有待办任务时 remainingRoute 的表示，A 当前保守拒收已访问站。
3. B4-5/B4-7 保留历史实例、权威快照、双版本和 commandId 幂等。若目标为已到站活动站，不能将“下一站”直接解释为该站。明确选择与 CHOICE 事实关系，避免把同名演算约定推广到全部内容。完整 base 相等只能证明上下文一致，不能证明候选真实或选择后果一定保留。B 确认时需核验提案来源及原绑定内容，Android 页面只读 preview，可信服务层保存原提案。A0.5 不提供写入口。

## T3 后续与错误处理

LangGraph 实际执行 Supervisor → Itinerary → Story Director → Supervisor → Culture → Character。规则提取只覆盖演示句型；可选在线解析未复测。导演将需保留的选择与观察缺口记在内部 analysis。文化节点筛选带来源的 VERIFIED 条目，不联网核实；角色按可见选择和事实套用模板。calls 保存解析尝试及可用计量，requests/responses 为内部工具交换和校验后结果，trace 记录分派及冲突。无效原文不进入日志。仅合成请求可归档。

- BUDGET_EXCEEDED 提醒缩减需求；CAUSAL_GAP 解释缺失条件和调整方向，二者不自动重投。STALE_VERSION 停止，调用方刷新后新建请求。TIMEOUT 最多额外一次同输入重试，不判无解。INVALID_REFERENCE 停止工具调用；仅结构错误的模型输出允许一次带纠错提示的解析。网络层配置独立于业务重试。
- B2/B3 接入后用真实工具和可信目录策略替换固定回包和 demo_policy，再做真实分段、引用和约束检验。A4 加入按冲突位置向专业角色分派、用户授权后的新约束请求和多代理对照。当前未实现自主求解、自由语义修复或多模型协商。

## AB0 验收状态与 A1 入口

周表要求两人共同复验。以下为 A 的判断，未代 B 勾选。双方已有 PR 记录与 B 侧决议，尚需 B 在新样例上复验。

|任务|本轮结论|
|---|---|
|AB0-1|仓库和 PR 流程具备，基线 018b5ec，dev-a-android / B 分支，待双方记录同一基线。|
|AB0-2|A 侧联合环境通过。B 文档 3.12.7 与 A 实测 3.14.15 并存，待确认共享运行版本。|
|AB0-3|字段结构、带时区时间、整分钟、米、PENDING/VERIFIED 和 ID 规则可用，证据和替代关系仍需补充。|
|AB0-4|双方样例已在 A 端严格试读，待 B 复跑新正向断言。|
|AB0-5|未达标，六个业务数组仍为空，需双方核对全量地点、人物、NPC 及映射。|
|AB0-6|展示路线、选择后果和两种替代分支已获 A 复签，待双方复验，不要求在本项宣称真实求解通过。|

A1/B1 可先整理主题、人物、NPC 知识边界和文化出处。稳定 ID 按小写字母开头、其余小写字母数字下划线；未核实来源不发布。演示 ID、fixture_lake、旧 v1–v3 与正式库隔离。先对齐角色名单和证词类型再冻结数据。

## 实测与复现

本机仅有 CPython 3.14.15 和 backend/.venv-a，未发现 B 文档的 .venv。原 A 环境未改动。另建仓库外 ab05，按双方 requirements 精确版本安装，pip check 无冲突。旧 backend/README.md 的 22 项是早期口径。改造前 A 16、B 31、联合 47 通过；改造后 A 30、B 范围 32（规划 16、交叉 9、健康与求解器烟测 7）、联合 62 通过，另有 6 个子测试。无失败或跳过。B 侧只调整共享交叉测试，保留 7 项旧映射断言对归档数据的覆盖，负向缺口断言升级为完整报文正向验证，新增冲突闭集检查。未改变 B 公共模型或 p04 数据。

```powershell
$env:PYTHONUTF8 = '1'
$a = '.\backend\.venv-a\Scripts\python.exe'
$j = "$env:LOCALAPPDATA\EverlogueA0\ab05\Scripts\python.exe"
# 仅新环境需要创建和安装
if (!(Test-Path $j)) {
  py -3.14 -m venv "$env:LOCALAPPDATA\EverlogueA0\ab05"
  & $j -m pip install --only-binary=:all: -r backend/requirements.txt -r backend/requirements-a.txt
}
& $j -m pip check
& $a -m unittest discover -s backend/tests/agents
& $j -m pytest backend/tests/test_planning_contract.py -q -W error
& $j -m pytest backend/tests/test_ab0_crosswalk.py -q -W error
& $j -m pytest backend/tests -q -W error --ignore=backend/tests/agents
& $j -m pytest backend/tests -q -W error
& $a -m backend.agents.demo
& $a -m backend.agents.demo --witness
```

在根目录执行。末两条分别看到仅含预览和确认标志的 proposal、一次 CAUSAL_GAP 且无 proposal。没有调用付费模型、真实 /plan 或 /replan，未验证 Android 动态接入、Room 恢复、真实耗时和正式素材可达性。

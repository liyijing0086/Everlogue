# P3.3 只重算剩余旅程

2026-12-22 · B3-5～7 · [动作检索与目标函数](../backend/repair/search.py) · [求解与差异](../backend/repair/solver.py) · [合成对照测试](../backend/tests/test_repair_solver.py)

## 内部入口

```python
from backend.repair.inputs import normalize
from backend.repair.solver import repair_plan
from backend.planner.solver import Settings

repair = normalize(committed_state, change)
report = repair_plan(repair, ending_id, root=content_root,
                     consequence_rules=rules, settings=Settings(top_k=3, seconds=5))
```

输入来自 P3.1 同一次可信读。调用方按快照中的内容版本提供对应目录、原定结局和经核定的选择后果前置组。可传 capabilities 限制组件，included_tasks 指明与驻留重叠的任务。P3.2 验证冻结记录并生成 gaps。内容绑定缺失、后果规则未知或工作副本被改写时抛出输入错误，不能视为已证明无解。未注册 /replan。

## 允许哪些变动

- 只处理原计划未完成的任务实例，包括已到访站还有待办的情形。已经完成的事件不能再执行，也不能选互斥事件。已到访站 ID 不复用，待办重绑到新停靠时标记 REBIND。保留的原停靠及实例沿用 ID，新增实例使用新 ID。
- 允许保留、调整先后或删除非必要工作。原事件与任务共同声明的其他地点可作为 RELOCATE。跳站后不在被跳地点新增补偿，拒绝的事件与模板组合不换 ID 重发。其他事件复用该模板仍可保留。
- SUBSTITUTE 只沿源任务指向目标任务的一跳 substitutions 规则。核对同故事、角色、地点、组件、历史互斥和规则前置。补偿证据必须对应源事件产出或同一消费者的其他前置组。即使目标事件还能产生更多事实，也仅推演规则中明确许可的 factIds。禁止代做 CHOICE。规则 extraMinutes 单独计时，不抵扣驻留。
- 每个原实例最多对应一个动作。一个故事事件最多执行一次。当前未搜索未声明的替代、多跳替代或任意新支线。已有到访记录不提供已驻足分钟数，若安排返回该地工作，按一次完整驻留核算。

## 如何排序

使用 P2 的 CP-SAT 位置、时间窗口、方向边和首次产出模型。出发点为当前位置和观测时刻，任务在取得所需证据后才能执行。结局、每个必要选择后果、到终点的总预算均为硬约束。保留前提下按以下四元组从小到大排序，同分允许并列。

1. changedVisits 为按地点分别统计的停靠次数差的绝对值之和，保留重复到访的次数。比较基准为扣除明确跳站和拒绝后的待办站。位置变化另由顺序指标衡量。
2. taskEdits 为删除、替代和移址次数。强制跳过或拒绝的任务本身不罚，再为它安排补偿计一次。只因历史停靠关闭而重绑 ID 不计替换。
3. inversions 为保留来源实例之间相对次序颠倒的对数。
4. totalMinutes 包含起终点接驳、站间步行、等待、驻留、任务及附加时间，去除明确重叠。相对同一基线，最小总分钟等价于最小有符号时间增量。

以未完成实例数 N、最多逆序对数 I 为界。目标为 `((changedVisits × (N+1) + taskEdits) × (I+1) + inversions) × 1441 + totalMinutes`。每个低优先级项均小于相应进位值，因此缩短耗时不能抵销更高优先级的改动。T1 的偏好奖励不参与此次排序。每得一名后排除已选动作序列再求下一名，共享搜索时限。

## 读结果

- base 和 gaps 标识版本与原缺口。candidates 中的 changes 给出旧实例、新绑定和规则依据，droppedTaskInstanceIds 给出未继续安排的旧实例。sourceOrder 可还原顺序。只剩到终点的接驳时内部 route 为 null，仍须检查最后一段，不构造虚假任务。
- replay 是独立重放结果，projectedFactIds 只表示完成未来任务后可能获得的事实。preservedConsequences 列出每个必要后果成立所用的一组事实。不会写入真实快照。
- originalMinutes 从相同当前位置与时刻重放扰动前的未完成部分，忽略本次缩时但仍受当日窗口约束。deltaMinutes 为候选减原余程，有负数表示省时。原余程自身不能重放时两项为 null。
- OPTIMAL 和 FEASIBLE 分别代表已证最优及仅有可行候选。每一名的状态看 runs。首轮 UNKNOWN 表示限时未找到解，不能报无解。INFEASIBLE 仅说明上述动作范围内无解。suggestions 提供重新核对预算、开放窗口、跳站、任务或申请换支线的方向，未验证放宽后一定可行。系统不自动改条件，不切换结局。MODEL_INVALID 表示内部建模或复核失败。

## 手算例

合成故事在 09:35 从 p1 出发，跳过 p2，保留信任选择及后果，终点 p4。若允许听闻，先处理 p1 待办 7 分钟，步行至 p3 需 3 分钟，在 p3 驻留 5 分钟、取证 3 分钟、附加 2 分钟、后续两项任务 4 分钟，最后步行 3 分钟，共 27 分钟。相对原余程 32 分钟节约 5 分钟。未完成取证前快照没有 heard。

若仅接受亲见，原场景无解。为同一任务与事件明确配置 p3 为另一个适用现场后，改用现场任务共 24 分钟。若 p3 到 p4 无直达边，听闻场景可先去 p3、返回 p1 完成待办再去 p4，恰好 30 分钟，29 分钟无解。关闭全部终点入口同样无解。以上均为合成数据。

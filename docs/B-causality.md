# P1.3 事实字典、事件依赖与结局检查

2026-12-21 · B 侧通用规则。旧名单和演示内容只用于历史回归。当前不绑定正式角色、地点、任务或剧情。正式数据待 AB 按调研结果共同确定。

## 试读与复核

从仓库根目录执行以下命令。第一条读独立的[合成样例](../backend/tests/fixtures/p13/stories.json)，第二条只读正式 stories.json，第三条检查正式七表，最后一条运行[专项测试](../backend/tests/test_causality.py)。

```powershell
.\.venv\Scripts\python.exe -X utf8 -m backend.content.story_check --root backend/tests/fixtures/p13
.\.venv\Scripts\python.exe -X utf8 -m backend.content.story_check
.\.venv\Scripts\python.exe -X utf8 -m backend.content --mode release --json
.\.venv\Scripts\python.exe -m pytest backend/tests/test_causality.py -q -W error
```

示例预期为 3 个 REACHABLE。正式库目前 0 个事实、0 个事件、0 个结局条件，分别报告距离 30、40、12 的缺口。独立检查允许小样本，空库不能通过七表发布检查。独立命令退出码 0 表示已提供的规则未发现逻辑错误，1 表示输入错误、目标不可达或搜索未完成。timeFeasibility 固定 NOT_CHECKED。

## 规则作用域

- 复用 [P0.4 的 Fact、Event、Ending](../backend/models/planning.py)。每个故事自己声明 facts、initialFactIds、events、endingRules。独立检查可先只交这四项和 storyId，文件顶层仍是对象数组。七表检查仍要求手册中的正式叙事字段并校验角色、任务、地点及素材引用。
- 事实、事件和结局 ID 各自在整个文件内唯一。只使用本故事声明的事实、生产者和互斥对象。不同故事即使在同一个文件里也不共享初始事实。跨故事复用若有需要，应由 AB 另定显式映射。
- endings 是 A 的结局文案，endingRules 是按 endingId 标识的独立触发条件。保留原文，不按数组位置推断对应关系。当前检查不验证文案与规则的语义匹配。
- 这是只读分析，不发奖励、不调用模型、不改快照。假设游客完成所列事件时能获得对应产出。运行时只有 TripService 校验真实结果后才能写入事实。当前不涉及新旧存档迁移。

## 事实字典与来源

| 字段 | 含义 |
|---|---|
| factId、description、acquisition | 稳定编号、故事内含义、取得方式。WITNESSED 表示亲见，HEARD 表示听闻，CHOICE 表示选择后果 |
| initialFactIds | 本次分析一开始已经成立的事实。不要把预计发生的后续选择或任务写入初始集合 |
| producerEventIds、initial | 从 producesFactIds 和初始集合反查可获得该事实的来源。此处记录剧情证据来源，文化史实和录音许可仍按素材手册核验 |
| consumerEventIds、consumerEndingIds | 引用该事实的事件和结局。选择如何改变后续分支可按 CHOICE 事实逐项反查 |

亲见和听闻使用不同 ID。要求亲见时只接受对应 ID。若 A 核实两种来源均合法，可把两条路径写成不同的前置组。例如 `[["chosen","seen"],["chosen","heard"]]` 表示保留 chosen 后任一证据均可。禁止按名称、描述相似度或模型台词自动替代。选择的不同结果用互斥事件产生不同 CHOICE 事实；当前没有假设任意两个选择都互斥。

## 如何读一条证明

每个事件的 placeIds、taskIds、roleIds、requiresAny、producesFactIds、excludesEventIds 保留在报告中。地点和任务是可选关联列表，独立检查不核对地点开放或任务组件。roleIds 为空表示不限身份；同一路径内所有受限事件必须至少存在一个共同身份。单向声明排斥即禁止两事件同时出现。

1. 从 initialFactIds 开始。requiresAny 内层全部满足才算一组成立，外层任一组成立即可。空外层无前置，内层空组无效。
2. 先逐步推出可能获得的事实，记录首个生产者。每一步只能使用之前已成立的事实，不能自证。沿目标反查并去掉无关事件。
3. 若路径包含一对互斥事件或缺少共同身份，则任何合法路径至少应移除其中一个冲突事件。依次排除并重新推导，允许改用其他产生同一事实的事件或另一个前置组。每个结局独立验证。
4. REACHABLE 给出一条可重放的 path。每步的 requires 表示实际使用的组，produces 表示该事件的产出。matchedFactIds 是目标实际使用的前置。示例中 end_heard 的路径应为 select_b → listen → respond，不能借用 select_a。
5. UNREACHABLE 时，missingByGroup 与 requiresAny 按顺序对应，列出即使忽略互斥也无法取得的事实。各组均无单独缺项但无法共存时查看 conflicts 的事件 ID 和原因。冲突样例不代表最小冲突集。
6. blockedCycles 给出缺少启动条件的循环依赖分量。unavailableFactIds 只反映忽略冲突时仍无法推出的事实。每个目标最多检查 4096 个不同的事件排除集合，超过时为 UNKNOWN，不能判定无解。引用失效导致整条故事无法分析时，已解析的结局列在 skippedEndings，先修复 issues。

## 与 A 共同确认

- 哪些事实确实在出发前成立，哪些必须经过现场操作或 NPC 证词取得？
- 选择的必要后果、互斥对象及回应事件是什么，后续结局是否保留这些后果？
- 哪些任务必须亲见，哪些允许听闻，谁能提供证词，哪些身份可知情？
- 正式 eventId、taskId、placeId 和 endingId 如何与 A 的内容对应？角色权限及合法地点由双方选点后复核。

本卡只验证逻辑依赖。预算、地理可达性、实际任务证据、跨站复用和替代代价由后续阶段验收。

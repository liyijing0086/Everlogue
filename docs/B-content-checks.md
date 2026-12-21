# P1.1 西湖内容读取与缺口检查

## 调研期间

旧主题、身份、NPC、地点名单和剧情示例均不作为正式要求。A 负责调研。B 不从旧演示、图片文件名或测试样例推导名单。调研完成后双方再按文化价值、空间距离、实际游览时间与算法适配性筛选 6～8 个正式景点。

如需检查 A 的候选清单，可单独导出以下最小格式。它是可选的试读格式，调研笔记不必按正式七表组织。下列占位符仅说明字段。

```json
[
  {"candidatePlaceId":"sample_a","displayName":"候选甲","observables":["现场观察对象"],"relatedCandidateIds":["sample_b"]},
  {"candidatePlaceId":"sample_b","displayName":"候选乙"}
]
```

```powershell
.\.venv\Scripts\python.exe -X utf8 -m backend.content --candidates .\research.json --json
```

将示例路径替换为实际导出的文件。candidatePlaceId 是独立调研编号，displayName 是名称。可选 observables 为观察对象，relatedCandidateIds 只查同一清单，可选 cultureNotes 沿用手册的文化资料结构。无需正式角色、主题、任务、坐标或剧情。没有该文件时可直接运行下方正式库检查。

research 模式按至少 20 处统计首轮进度，结构有效的待核记录也计入调研进度。重复 ID、无效来源、自引用和悬空关系报错。数量不足会提示缺口，PASS 只表示没有结构错误。该模式不读取正式库，不能与 --root 或 --mode release 合用。不会生成地点、步行边、评分或入选名单。候选数不影响正式步行矩阵，正式景点超过 8 个也会阻止发布。

## 正式七表

从仓库根目录运行。使用 [B 的 Python 环境](../backend/README.md)，无需启动服务或配置模型。

```powershell
.\.venv\Scripts\python.exe -X utf8 -m backend.content
.\.venv\Scripts\python.exe -X utf8 -m backend.content --mode release --json
$LASTEXITCODE
```

- 默认 `dev` 用于逐批填库。缺文件、损坏 JSON、重复 ID、字段或引用错误、证据逻辑不可达返回 1。资料待核和数量缺口仍会列出，单独出现时返回 0。
- `release` 同时要求达到周计划的可用下限，且没有待核业务记录。未被使用的本地与调试素材留在资源索引中，不单独阻断发布。引用这些素材的记录会变成待核。通过也仅表示本次静态检查通过。
- `--json` 输出 mode、passed、counts、issues。每个问题保留 severity、file、recordId、field、reason、fix。数组下标从 0 开始。检查过程不补 ID、不下载媒体、不改写输入。
- `--root 路径` 可指定包含七份源文件的目录，资源相对该目录的上一级解析。默认读取 [west-lake-content](../west-lake-content/README.md)。测试使用临时目录，不向正式库注入样例。

## 如何解读数量

| 字段 | 口径 |
|---|---|
| target | [周计划](week-2026-12-21.md)的最小数量。6～8 取 6；步行方向数按 n×(n−1)，n 取已索引的不同景点数与 6 中较大值。人物总数和资源总数未设目标 |
| actual | 实际读到的行数，包含无效行。身份和 NPC 分别按标记统计，可重叠。子项及身份统计只展开通过结构解析的父记录 |
| usable | 通过本轮检查且无待核依赖的数量。模拟值、待核及无效记录不能抵扣发布目标 |
| pending | 结构可读但自身或依赖待核的数量。LOCAL、DEBUG_ONLY 未作为已授权素材，ESTIMATED 未作为实测步行时间。无可计算开放时段的地点暂不参与正式规划 |
| invalid | 无效行数，同一行的多个问题只扣一次。重复主键的两行都无效 |
| missing | 尚未填入的数量，取 max(0, target − actual)。发布还需核验或修正的总差额见 gap 问题，按 target − usable 计算 |

例如首日主题数为 0，需新增 3 条。资源有 61 条，其中 58 条 LOCAL、3 条 DEBUG_ONLY，无已核权条目。地点即使坐标齐全，若开放条件未知仍待核。核验文字和授权录音分别检查，已核实短句允许只读，播音任务还需有效的 DIALECT_AUDIO。

## 字段范围与复用

七份文件维持 UTF-8 对象数组，继承填写手册和 [P0.4 规划模型](../backend/models/planning.py)。源记录可省略 schemaVersion；如提供只接受整数 1。这个标记是读取器的草案约定，独立于在线 p0.4-draft、旧内容包及 Room 版本。

[AB0 决议](AB0-decision.md) 尚未确定全部新增字段的物理位置。下表为 **B 侧可选试读格式，待 A 复签**。缺省为空数组，未把这些字段写入正式 JSON。

| 所属记录 | 可选列表及含义 |
|---|---|
| places | openingWindows 和 walkEdges 见 [P1.2](B-geography.md)。起点必须等于所属 placeId，目标地点必须存在。每对有向边唯一。核实不可达也计入方向记录覆盖，求解只使用非空的已核成本 |
| stories | facts、events、endingRules 复用 Fact、Event、Ending。initialFactIds 引用起始事实。原 endings 文字独立计数，不按数组下标推断稳定 ID |
| tasks | 可选 roleIds 和 substitutions。每条有向替代含 substituteTaskId、factIds、condition，可加 requiresAny、extraMinutes。检查方向、证据产出和身份交集，文化合理性由 A 核实。见 [P1.4](B-task-rules.md) |

程序入口为 `backend.content.reader.load_content()`。先检查返回对象的 `report("dev")` 或 `report("release")`。通过后可按 `index["tasks"][task_id].data` 获取类型化对象，使用前检查对应行的 state。索引保留问题行以便定位，开发模式通过不等于所有行都可发布。

P1.3 已将因果检查改为逐故事验证。事件和结局仅使用本故事的初始事实与产出，检查互斥分支和共同身份，详见[结局证明与缺口报告](B-causality.md)。独立分析不替代七表引用校验、时间求解或现场核验。资源检查核对本地路径、类型、声明的核验状态和引用，不验证音频实际可播、授权文件真实性、链接内容或真实开放时段。

## 回归

```powershell
.\.venv\Scripts\python.exe -m pytest backend/tests/test_content.py -q -W error
```

[测试](../backend/tests/test_content.py) 在临时目录验证七个空数组、完整合成数据、重复 ID、错误引用、枚举、来源、时间、版本、路径、待核传播、无起点循环和 OR 分支。合法样例校验前后按字节比对文件。

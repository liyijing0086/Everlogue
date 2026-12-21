# P1.2 地点与有向步行矩阵

2026-12-21 · B 侧通用工具。A 正在独立调研，正式地点、入口和实测时间均未录入。当前演示使用临时合成数据。工具不读取候选清单、游客轨迹、旧演示包或人物剧情，也不写回素材。

## 在仓库根目录生成报告

```powershell
.\.venv\Scripts\python.exe -X utf8 -m backend.content.matrix
.\.venv\Scripts\python.exe -X utf8 -m backend.content.matrix --mode release
$LASTEXITCODE
```

默认只读 `west-lake-content/places.json`。可加 `--root <目录>` 检查包含同名文件的独立工作目录。需要保存报告时，在启动命令后接 `| Set-Content -Encoding utf8 .\walk-report.json`，请保留原始 places.json。报告中的地理字段只供核对，不能用整份报告覆盖 A 的文化资料。

- 开发模式允许不完整记录并列出 review。缺文件、无效字段、重复方向、起点错配、自环、目标不存在等结构错误返回 1，minutes 与 coverage 均为 null，防止把残缺矩阵当作完整数据。
- 发布模式还要求 6～8 个正式地点、可核验的开放时段、入口与定位信息、所有方向有结论。通过返回 0，未通过返回 1。ready 只表示地理数据核验齐备，具体任务、日期和路线能否执行仍由后续规划判断。
- 空库开发检查可运行，ready=false，verifiedRatio=null。P1.1 的 30 是六地点目标对应的最小方向数。这里仅按实际地点数量展开，空库不会生成虚构方向。

## 地点记录与窗口约定

继承 [素材手册](../west-lake-content/README.md) 和 [P0.4 模型](B-planning-contract.md)。以下记录仅展示通用地理字段，使用占位 ID，未核实数据保留 null。矩阵工具可在 A 的文字未齐时独立试读；[七表检查](B-content-checks.md)仍需完整文化字段。

```json
[
  {
    "placeId": "sample_a",
    "displayName": "占位甲",
    "entrance": null,
    "coordinateStatus": "PENDING",
    "coordinateSystem": null,
    "latitude": null,
    "longitude": null,
    "triggerRadiusMeters": null,
    "openingHours": null,
    "visitMinutes": 10,
    "restrictions": [],
    "sourceUrls": [],
    "sourceGap": "示例，仅演算驻留时长"
  }
]
```

- 一个 placeId 对应一个选定的到站入口。坐标用十进制度数，WGS84 或 GCJ02，半径为正整数米。PENDING 不填定位值。VERIFIED 需有入口、坐标、坐标系、半径和可追溯来源。工具不做坐标换算或直线距离推算。
- openingHours 保留原文字。可直接识别“全天”或严格的 `08:00-17:00`。分段开放用文字说明配合可选 openingWindows，例如 `[{"opensAt":"08:00","closesAt":"12:00"},{"opensAt":"13:30","closesAt":"17:00"}]`。结构化窗口按时间排序，不重叠。明确的单时段与附加窗口不得冲突。仅有模糊文字时保留待核。
- 时间按当地同一自然日计算，结束上限为 24:00。Python 的 `place.earliest_visit(arrival_minute, task_minutes=0)` 接受从午夜起算的整分钟，返回开始、结束和等待分钟或 None。驻留 visitMinutes 加任务时间必须在一个窗口内完成，恰好闭馆可结束。午间休息时等待下一窗口，不能把两段时间拼接。跨日、节假日和临时闭馆未自动推断，需按出行日核定。
- restrictions 保留现场限制文字，不在本卡自动解释。若地点入口或开放时间变更，需重新核对该点进出两个方向的成本。

## 步行方向与下游读取

每条 walkEdges 放在起点记录中，含 fromPlaceId、toPlaceId、minutes、source、evidence。一个方向只允许一条，反向独立录入。下列新增口径供 AB 评审。

| source | minutes | evidence | minutes 矩阵 |
|---|---|---|---|
| MEASURED | 正整数 | 实测日期、入口与方法 | 两端可用时取值 |
| APPROVED | 正整数 | 允许使用的来源、版本或授权依据 | 两端可用时取值 |
| ESTIMATED | 正整数 | 估算方法 | 仅保留在明细 |
| PENDING | null | 可空，可写待核原因 | null |
| UNREACHABLE | null | 不可通行的核验依据 | null，方向已核实 |

完全缺失的方向计入 missing，生成一条 PENDING 待填明细。已显式标为 PENDING 的方向只计入 pending。工具不自动抄反向成本、取平均、用其他地点绕行或补零。

- 读取 `report["minutes"][fromPlaceId][toPlaceId]`，仅非空值可作为后续求解的直接步行成本。对角线为 null，不计入预期方向数。排序按稳定 ID。原始值、估算和依据见 walkEdges，入口及位置状态见 places。
- coverage.expected = n × (n−1)。recorded 为录入方向数。verified 统计实测、获准和确认不可达的方向；verifiedRatio 是其占全部方向的比例。usable 只数实际能进入矩阵的有向成本。不可达和待核的区别见 source。P1.1 的 walkEdges 可用数衡量可接受的记录数，也包括已核实的不可达结论。
- review 给出文件、记录 ID、字段、原因、修正建议。先处理地点，再按 `起点:终点` 核对方向。来源状态是录入声明，工具不能代替现场测量或授权核查。

## 现场复核清单

- [ ] AB 按文化价值、空间距离、实际游览时间和算法适配性选定 6～8 个正式地点，保留 A 的文化与实景交互信息。
- [ ] 核对实际入口、坐标系、触发半径、开放窗口、驻留分钟、现场限制和来源。
- [ ] 逐向记录同一对入口的步行成本和依据；确认不可达时记录原因。6、7、8 个点分别核对 30、42、56 条方向。
- [ ] 复查 review 中的待核项，发布检查通过后与 A 核对时间表版本。后续正式求解另行验证访问顺序、总预算和剧情条件。

## 回归

```powershell
.\.venv\Scripts\python.exe -m pytest backend/tests/test_geography.py -q -W error
```

[独立样例](../backend/tests/test_geography.py) 使用临时文件验证非对称成本、反向缺失、不可达、未知入口、坐标系保留、闭馆边界、等待、冲突时间、重复方向和空库。无正式素材写入。

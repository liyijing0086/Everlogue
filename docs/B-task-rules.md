# P1.4 任务适配、结果判定与有向替代

2026-12-21 · B 侧通用规则。适用 [P1.1 七表](B-content-checks.md)、[P1.2 地点窗口](B-geography.md) 和 [P1.3 事件与结局](B-causality.md)。正式地点与玩法 ID 尚未确定，页面、路由、存档和线上 API 不变。

## 生成全量检查报告

在仓库根目录执行。默认开发模式允许数量缺口，发布模式按七表统一判断。可追加 `--root <目录>` 指向另一套待检七表。

```powershell
.\.venv\Scripts\python.exe -X utf8 -m backend.content.task_check
.\.venv\Scripts\python.exe -X utf8 -m backend.content.task_check --mode release
.\.venv\Scripts\python.exe -m pytest backend/tests/test_task_rules.py backend/tests/test_content.py -q -W error
```

[报告入口](../backend/content/task_check.py) 输出 JSON。counts 为全量目标、实际、可用、待核、无效、缺失数，issues 为全部问题。referenceIssues 列出查找失败的跨表引用；missingComponents 列出未支持的任务类型。模型解析失败的原始行仍保留在 issues 中。tasks 列出通过结构解析的模板、事件产出及适配范围，substitutions 列出替代方向、事实、附加成本和校验状态。读取时检查 state，不能直接执行无效或待核记录。

### 2026-12-21 正式库快照

| 责任与类别 | 目标 | 当前 | 缺口 |
|---|---:|---:|---:|
| A 主题 | 3 | 0 | 3 |
| A 可选身份 | 6 | 0 | 6 |
| A NPC | 6～8 | 0 | 至少 6 |
| A 文化资料 | 60 | 0 | 60 |
| A 母题 | 6 | 0 | 6 |
| A 结局内容 | 12 | 0 | 12 |
| A 方言短句 | 8 | 0 | 8 |
| AB 地点 | 6～8 | 0 | 至少 6 |
| AB 玩法与规则 | 40 | 0 | 40 |
| AB 有向替代 | 15 | 0 | 15 |
| B 事实、事件、结局条件 | 30、40、12 | 均为 0 | 30、40、12 |
| B 步行方向 | 30～56 | 0 | 至少 30 |

开发检查无结构错误，发布检查有 14 类数量缺口。61 项资源均待核。未解析引用清单与未知组件清单均为空，当前没有正式任务可供核对。待双方确认角色、地点、事件和证据条件后再选择 P2 主案例。旧名单和合成 ID 不可作为候选。

## 模板与实例

- 模板沿用 [JSON 手册](../west-lake-content/README.md)。源表新增可选 roleIds，省略或空数组表示无额外身份限制。事件与模板的地点、身份必须同时适配。执行时还须满足事件前置组。地点准入与入场窗口由 P1.2 另行核对。
- 同一 taskId 可在多个停靠点复用。Route 在旅程内约束 taskInstanceId 唯一，提交需匹配当前 tripId、stopId、taskInstanceId、taskId 和实例引用的 eventId。不能按模板复用其他站点结果。
- [check_result](../backend/content/task_rules.py) 仅检查调用方传入的可信上下文。PHOTO 对应 PhotoResult，要求合法标签和同旅程可读照片。DIALECT 对应 DialectResult，要求合法短句、samplePlayed=true 且当前实例已播毕的短句一致。录音可以为空，提供时需为本趟可读录音。媒体登记和播放状态由客户端提供，不能从模型生成。切换实例或短句时清除旧播放凭据。
- OK 仅代表本次检查通过。到站、真实授权、任务激活、重复提交与持久化由 Android TripService 负责。新组件须先确定结果类型、判定规则、回放和客户端实现。当前没有将未实现的玩法视为可执行组件。

## 替代规则草案

以下为一个任务的 substitutions 字段示意，使用合成 ID。声明方向由当前模板指向 listen，反向需另行声明。

```json
{
  "substitutions": [
    {
      "substituteTaskId": "listen",
      "condition": "已作出选择且后续允许听闻证据",
      "requiresAny": [["choice"]],
      "factIds": ["heard"],
      "extraMinutes": 2
    }
  ]
}
```

- condition 是 A、B 审核用说明。机器条件写入 requiresAny，组内 AND、组间 OR，省略表示无额外前置。factIds 至少一项，必须是同一故事目标事件真实声明的产出。不能用补偿任务替游客作选择。extraMinutes 为非负整数，默认 0。
- 七表检查寻找同一故事内各自逻辑可达且身份兼容的原事件和替代事件。通过只代表存在候选组合。现场限制、角色是否有权透露证据及文化含义须经 A 审核。
- preview_replacement 复核当前身份、目标地点、已完成历史、互斥、任务预算和一个下游前置组。目标任务 3 分钟加额外 2 分钟共 5 分钟。预算 4 分钟不能通过。此处未计步行、等待和驻留，整程可行性留待联合规划。
- 允许听闻时可显式配置 `[["choice","seen"],["choice","heard"]]`。必须亲见时只配置第一组。已满足条件不重复补偿。只返回 projectedFactIds，不写入已获得集合。真实获得必须等游客完成对应操作。

[任务测试](../backend/tests/test_task_rules.py) 覆盖结果类型、同站多任务、跨站复用、照片与录音归属、互斥历史检查及代价边界。[七表合成测试](../backend/tests/test_content.py) 验证 40 个临时任务与 15 条替代关系，并主动注入错误引用、未知组件和虚假产出。

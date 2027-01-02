# 任务：生成《入景》西湖篇 B1 地理与因果数据

你是《入景 Everlogue》西湖篇的规划数据生成器。请**只依据**随附的《research-report.md》和《scale-and-fields.md》生成，不要补写未核实的坐标、开放时间或步行时间。

## 输入
- `research-report.md`：20 个候选地点、88 条文化知识、40 个行动提案、44 条文化关系、来源登记。
- `scale-and-fields.md`：B1 数量、字段、数据结构增量与写作边界。

## 要生成什么
1. `places.json`：6～8 个地点。每个写 `placeId`、`displayName`、`area`、`entrance`、`latitude`、`longitude`、`coordinateSystem`、`triggerRadiusMeters`、`openingHours`、`visitMinutes`、`restrictions`、`sourceRefs`、`coordinateStatus`。未知项填 `null`，状态填 `PENDING` / `AWAITING_B`。
2. `walking-matrix.csv`：覆盖全部地点的双向步行时间矩阵。实测填 `MEASURED`，估算填 `ESTIMATED`，未知填 `PENDING`；不得把估算写成实测。
3. `facts.json`：30 个剧情事实与线索，字段含 `factId`、`label`、`acquisition`（WITNESSED / HEARD / DOCUMENT / CHOICE）、`description`、`sourceRefs`、`storyIds`。
4. `events.json`：40 个剧情事件，字段含 `eventId`、`title`、`placeIds`、`preconditions`（AND/OR 组）、`produces`、`excludes`、`storyIds`、`summary`。
5. `tasks.json`：40 个互动任务，字段含 `taskId`、`placeIds`、`taskType`、`action`、`observe`、`cultureLink`、`estimatedMinutes`、`completion`、`resultType`、`allowedOptions`、`sourceRefs`。
6. `alternatives.json`：15 组任务替代关系，字段含 `groupId`、`originalTaskId`、`alternativeTaskId`、`conditions`、`irreducible`。
7. `ending-triggers.json`：12 个结局的触发条件，字段含 `endingId`、`requiresAny`、`requiresAll`、`selectedChoiceIds`、`minimumEvidence`。

## 硬性要求
- 地点、任务、事件、事实、结局用稳定 ID；小写 snake_case；所有引用必须可解析。
- 坐标、开放时间、步行时间、入口与可达性未实测的一律 `null` + `PENDING`；不得用示例值冒充实测。
- 事实只能由已验证的旅程事件产生；“听说”不能替代“亲见”。
- 每个任务必须有完成判定；每个事件必须有前置条件、产出与互斥关系；每个结局必须绑定可取得的事实/选择。
- 来源只用调研报告的 K/S 编号或 URL；不得编造。

## 输出
只输出 JSON/CSV，按文件名分段（`places.json`、`facts.json`、`events.json`、`tasks.json`、`alternatives.json`、`ending-triggers.json`、`walking-matrix.csv`）。不要解释、前言或“以下是”。数量必须与上面一致。

# P0.4 共享规划契约草案

2026-12-26 十站候选整合。Place.visitMinutes 字段仍必填，coordinateStatus=PENDING 时允许 null 表示未知，禁止按零分钟规划。VERIFIED 仍要求正整数。旧正整数有效。StopTiming.visitMinutes 不变，旧快照不迁移。

2026-12-26 更新。已注册只读 POST /replan。Proposal 增加可选 repair，终点接驳允许零分钟。旧草案中的接口状态以 [P3.4 说明和样例](B-replan-api.md) 为准。

2026-12-22 更新。P2.4 已注册只读 POST /plan。[接口约定与样例](B-plan-api.md) 补充 Proposal.details、HTTP 状态及服务故障处理。以下未注册接口的说明仅对应历史基线。旧 Proposal 缺省 details 时保持原格式。游客 Preview、TripService、状态机及存档不变。

P1.4 增加[任务规则草案](B-task-rules.md)。roleIds、substitutions 属于源表扩展，未更改现有线上 TaskTemplate、Route 或 Android 签名。Submission 用于本地规则测试，结果通过不等于已提交。

P1.3 复用 Fact、Event、Ending。引用限定在单个故事内，排斥关系只需声明一侧，同一证明路径需要共同身份。详见[规则作用域与测试输入](B-causality.md)。旧演示仅用于回归，当前正式人物、景点和剧情未确定。

2026-12-20 · B 分支 6197591 · B0-5、B0-6。以下新增字段、错误码和样例均待 A、B 共同确认。适用于新规划数据交换。现有 Android v0.1.1 公共方法、状态机、Room 格式、素材文件及 HTTP /health 保持原样。未注册 /plan、/replan 或任何写接口。

AB0 的逐项决议（字段映射、稳定 ID、版本、冲突码、主展示旅程）见 [AB0 联合评审决议](AB0-decision.md)，A 复签后本页与决议页一起作为 T1/T2 的实现依据。

## A 如何试读

[模型定义](../backend/models/planning.py) 和 [样例目录](../backend/tests/fixtures/p04/) 共用同一格式。每个交换文件含 success 和 failure 两个独立场景，取各自 request 作为输入，response 为期望输出。confirm 中 local 是测试时设备持有的版本，不能由模型提供。这些外层键只属于测试文件。

| 草案入口 | 请求 → 成功 | 失败样例 |
|---|---|---|
| [POST /plan](../backend/tests/fixtures/p04/plan.json) | PlanRequest → CandidateResult，34 分钟 | 终点 missing 不存在，INVALID_REFERENCE |
| [POST /replan](../backend/tests/fixtures/p04/replan.json) | ReplanRequest → CandidateResult，跳过堤后剩 12 分钟 | 仅剩 1 分钟，步行已需 8 分钟，BUDGET_EXCEEDED |
| [POST /replan（因果缺口）](../backend/tests/fixtures/p04/causal_gap.json) | 与 replan 同请求，无成功分支 | 结局要求亲见疑点、听闻不可替代，CAUSAL_GAP。与 TIMEOUT 分开判定 |
| [智能体只读工具](../backend/tests/fixtures/p04/tool.json) | ToolRequest 的 tool 为 plan 或 replan，arguments 与同名请求完全一致 → CandidateResult | 规划工具 TIMEOUT，允许有限重试，不能推断无解 |
| [本地 TripService 确认](../backend/tests/fixtures/p04/confirm.json) | ConfirmCommand → Confirmed，计划 1→2，状态 3→4 | 本地状态已达 4，STALE_VERSION。丢弃过期候选，从最新快照重新计算 |

从根目录运行以下 PowerShell 命令，无需启动服务器。第一条应显示 12 和游客预览，第二条验证整个契约。

```powershell
.\.venv\Scripts\python.exe -X utf8 -c "import json,pathlib; from backend.models.planning import CandidateResult; data=json.loads(pathlib.Path('backend/tests/fixtures/p04/tool.json').read_text(encoding='utf-8')); print(CandidateResult.model_validate(data['success']['response']).candidate.preview)"
.\.venv\Scripts\python.exe -m pytest backend/tests/test_planning_contract.py -q -W error
```

A 的 Python 调用方读取网络字节时使用对应模型的 model_validate_json，输出用 model_dump_json。含时间戳的请求保持 JSON 输入，严格模式直接校验 Python 字典时日期字段应已是带时区的 datetime。响应成功只有 candidate，确认回执只有 commandId、committed。失败统一为 error，具体 HTTP 状态映射留待联调。错误与成功不可混合。

## 字段字典

UTF-8、lowerCamelCase。默认字段必填，不接受额外字段。静态 ID 及新增实例 ID 按小写字母开头、其余小写字母数字下划线，ID 列表去重。tripId、commandId 为不透明非空字符串，兼容 UUID 和既有命令格式。时间用带时区 ISO 8601，时长为正整数分钟，半径为米，版本为整数。未知值只在声明可空处用 null，空列表表示已知没有记录。没有成本数据不能按零分钟计算。

### 内容与映射

[catalog.json](../backend/tests/fixtures/p04/catalog.json) 仅示范规划所需字段，是从[素材手册](../west-lake-content/README.md)对应记录选取的字段及约束扩展。不要把完整素材行直接传给严格模型，也不要将测试数据写回正式库。

| 模型 | 字段及规则 |
|---|---|
| Place | placeId 是稳定景点 ID。displayName 为名称，entrance、openingHours 未知可空。coordinateStatus=PENDING 时 latitude、longitude、coordinateSystem、triggerRadiusMeters 全为 null。VERIFIED 需入口、来源 sourceUrls、数值坐标、WGS84 或 GCJ02 和正半径。visitMinutes 只计驻足 |
| WalkEdge | fromPlaceId → toPlaceId 是单向边，反向独立。MEASURED、APPROVED、ESTIMATED 需正整数 minutes 和 evidence。PENDING、UNREACHABLE 的 minutes 为 null，不可达须有依据。新增的 APPROVED 和 UNREACHABLE 待 AB 评审。[矩阵口径](B-geography.md) |
| Character | characterId 在请求中作为 roleId，兼任 NPC 时沿用该 ID。displayName、characterType、isPlayable、canBeNpc 继承手册。至少一种身份可用，玩家不能同时扮演自己的 NPC。原创 verificationStatus 可空，其余需核验状态。已核验需 sourceUrls |
| Catalog | places、edges、characters、facts、events、tasks、endings 为对应对象数组。themeIds、storyIds、phraseIds 是为本次测试抽出的静态索引。正式库的核验缺口和来源继续按手册保存 |
| Fact | factId、description、acquisition 分别表示事实 ID、含义和取得方式。WITNESSED 亲见、HEARD 听闻、CHOICE 选择必须分开记录 |
| Event | eventId 通过 placeIds、taskIds、roleIds 绑定地点、任务、身份。roleIds 为空表示无额外身份限制。requiresAny 是事实 ID 二维数组，组内全部满足、组间任选一组，空外层表示无前置。producesFactIds 表示预计产出，excludesEventIds 表示互斥事件 |
| Ending | endingId 关联 storyId，requiresAny 沿用事件前置语义。原 stories.json 的 endings 仍是文字数组，新增规则独立表达，正式映射待 AB 确认，不能靠数组位置生成稳定 ID |
| TaskTemplate | taskId 标识可复用模板。placeIds、estimatedMinutes、completion 给出地点、耗时及判定。PHOTO 对应 PhotoResult，allowedTagIds 与 tagLabels 键一致。DIALECT 对应 DialectResult，allowedPhraseIds 非空且录音可选。另一组选项留空，tagLabels 默认 {} |
| Route / Stop / TaskInstance | stops 有序且非空。stopId 标识本趟停靠，允许多次引用同一 placeId。每站 tasks 内含 taskInstanceId、taskId、eventId。模板可复用，实例 ID 在本趟唯一。保留的实例沿用 ID，改路新增实例不复用历史 ID |

### 请求、快照与提案

| 模型 | 字段及规则 |
|---|---|
| Versions | schemaVersion 固定 p0.4-draft，与旧内容 schemaVersion 隔离。scenePackId、scenePackVersion 绑定内容包及正版本。tripId 关联旅程，planVersion 标识已采纳路线，stateVersion 标识已提交状态。预览初值均为 0。实际操作推进状态，采纳新计划同时推进两个版本 |
| PlanRequest | base 为 Versions，themeId、roleId、startPlaceId、endPlaceId、startTime、budgetMinutes、preferences 表示旅程需求。预算含接驳、步行、等待、驻足与任务，不重复计费 |
| Snapshot | request 保存初始需求及当前 base。route 为已确认路线。currentStopId 为活动目标，visitedStopIds 为实际到访，completedTaskInstanceIds 只能来自已到访站。acquiredFactIds、selectedChoiceIds 仅含真实取得内容。只用于活动中的规划，不替代完整 Android 存档 |
| ReplanRequest | snapshot 加 currentPlaceId、currentTime、remainingMinutes。skipStopIds 指向尚未到访的站，refusedTaskInstanceIds 指向未完成实例；两者可同时为空表示只调时长。保留历史，预算从当前位置起算 |
| Proposal | proposalId、base、operation（PLAN 或 REPLAN）与原请求关联。remainingRoute 是待执行部分，初次为整程。reason 供内部解释，projectedFactIds 和 endingId 只用于推演。preview 是游客预览 |
| Preview | 只向游客传递审核后的 summary、totalMinutes、placeIdsInOrder，地点 ID 由页面映射为名称。文字需另行检查剧透。禁止直接展示内部事实、结局、原始错误、版本、命令和个人数据 |
| Conflict | code、field、message、retryable 指明类型、相对字段路径、原因和是否允许同输入重试。闭集为 INVALID_REFERENCE、BUDGET_EXCEEDED、CAUSAL_GAP、TIMEOUT、STALE_VERSION。引用或预算错误先修改输入；CAUSAL_GAP 表示确定性无解，与 TIMEOUT 分开判定；过期版本重新读取；超时不允许伪造成功 |
| ConfirmCommand / Confirmed | commandId 和选定 proposal 由本地发起，matches_base 比较全部版本及旅程身份。成功回传同一 commandId 和 committed 版本。后续以 TripService 发布的真实快照为准 |

### 写入边界与旧数据

1. 页面读取同一旅程快照，A 的智能体只用只读工具。预览和拒绝均无写命令。切换候选不增加版本或获得预计事实。
2. 用户接受后才向本地 TripService 交确认命令。未来写入方先按 tripId、commandId 查重，同内容重试复用结果，异内容冲突。新命令复核 base、引用和可执行性，原子保存并发布快照。当前只有模型及版本比较，未实现事务或 Android 调用。
3. 旧档仍按原内容、剧本和 taskId 回放。禁止把旧结果直接当成新实例或重建覆盖旧档。运行时校验、数据全量引用校验、求解和恢复测试另行实施。

## AB0 评审清单（全部待双方确认）

| 项目 | B 的建议及 A 需核对内容 |
|---|---|
| AB0-1 | 以 origin/main 的 6197591 为本次基线，B 使用 B 分支。A 确认实际开发分支及合并方式，建议分别提 PR |
| AB0-2 | [启动与环境](../backend/README.md)沿用 Python 3.12.7、FastAPI、Pydantic、NetworkX、OR-Tools。B 维护 models、api、planner、repair、evaluation，A 维护 agents、services/llm、services/knowledge 和 Android 页面。后续目录按任务建立 |
| AB0-3、4 | 双方对照字段表逐项审阅，A 实际读取四组 JSON 并反馈命名、错误处理、时间格式和版本字段。B 的 Python 测试不能代替 A 端实读 |
| AB0-5 | 六类正式业务数组当前为空。请 A 提供 3 个主题、6 个可选人物、6～8 个 NPC 的名称和 ID，与 B 一起定 6～8 个地点及适配关系。测试中的 reunion、artist、bridge、bank、market 仅用于演算，不能直接作为正式名单 |
| AB0-6 | 建议演示断桥选择相信白素贞，跳过白堤，剩 30 分钟。若结局允许听闻，改由知情人提供证词；若必须亲见，只能安排合规现场或解释分支失效。原选择保留，未去白堤不能登记到访。样例用合成听读任务代替交互，正式证据内容、取得条件和对应人物待 A 审核。普通方言播放不能自动当作证词 |

B 侧对 AB0-1～6 的逐项结论、字段映射与待 A 复签的 9 项见 [AB0 联合评审决议](AB0-decision.md)。该页把 AB0-3/4 的字段与错误码、AB0-5 的候选 ID、AB0-6 的旅程拓扑和数值口径写成了可测试的条目，A 回复后本清单才勾选。

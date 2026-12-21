# B 方开发验收记录

## 2026-12-21 · P1.4 通用任务规则（B1-5、B1-6 工具部分）

基线 B 018b5ec，沿用本地 P1.1～P1.3。输入、[全量缺口与命令](B-task-rules.md)采用同一套七表读取器，正式表未写入。

| 操作 | 预期与实测 |
|---|---|
| `python -m pytest backend/tests/test_task_rules.py backend/tests/test_content.py -q -W error` | 58 项通过。临时 40 个任务和 15 条有向替代可通过发布检查，错误证据、未知组件、错误媒体和实例均被拒绝。目标耗时 3 分钟加 2 分钟，4 分钟预算被拒，5 分钟可预览 |
| `python -m pytest backend/tests -q -W error` | B 环境追加 `--ignore=backend/tests/agents`，140 项通过。临时联合环境 156 项通过 |
| `python -X utf8 -m backend.content.task_check` 和追加 `--mode release` | 正式 0 任务、0 替代，14 类缺口，61 项资源待核。开发检查允许空库，发布检查拒绝 |
| `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`、`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` | 构建成功，47 项 UP-TO-DATE。离线脚本返回 0，10 组 PASS |

首次校验发现旧合成替代缺少目标事件绑定，已同步样例和断言。负例发现目标事件排斥的已完成 ID 若不在候选列表内可能漏检，已直接检查已完成 ID 集合。待 A 提供正式玩法并核对文化含义和实际组件。未实测 Android 动态实例提交、真机媒体、模型、正式路线与补偿效果。

## 2026-12-21 · P1.3 故事内因果检查（B1-3、B1-4、B1-7 工具部分）

基线 B 018b5ec，接续本地 P1.1 和 P1.2。新[专项测试](../backend/tests/test_causality.py)使用独立合成输入，未引入真实主题、角色或路线。复核命令见[操作说明](B-causality.md)。

| 输入与预期 | 实测 |
|---|---|
| `python -m backend.content.story_check --root backend/tests/fixtures/p13`，逐步重放三条路径并核对选择与证据来源 | 三个结局均可达，听闻分支不依赖亲见分支。保留初始事实，检查前置先于产出。timeFeasibility 为 NOT_CHECKED |
| 破坏前置、制造无起点环、互斥选择或不兼容身份，另给可替代 OR 组 | 能定位缺失项、循环和冲突。存在合法替代来源时可重新证明。跨故事借事实与自我互斥被拒绝，达到分支检查上限返回 UNKNOWN |
| `python -m pytest backend/tests/test_causality.py -q -W error` | 17 项通过。合成 30 事实、40 事件、12 结局全部可重放。固定种子 73 的 100 组小样本与独立穷举对照一致 |
| `python -m pytest backend/tests -q -W error` | B 环境追加 `--ignore=backend/tests/agents`，112 项通过。独立联合环境 128 项通过 |
| 正式 stories.json 为空 | 单独读到 0 个事实、0 个事件、0 个结局条件，列出 3 类缺口，无可展示的正式路径 |

待 A 核实选择后果、证据可替代范围和正式 ID。尚未验证真实素材、计划时长、实地路线、模型和真机。没有改 Android 进度、旧档或正式数据。P1.4 未实施。

## 2026-12-21 · P1.2 通用地点和矩阵工具（B1-1、B1-2 的工具部分）

基线 B 018b5ec，沿用 P1.1 工作区和原两个 Python 3.12 环境。按[工具说明](B-geography.md)核对 [合成数据与测试](../backend/tests/test_geography.py)。未使用演示名单，正式地理数据未填写。

| 输入与命令 | 预期与实测 |
|---|---|
| `python -m pytest backend/tests/test_geography.py -q -W error` | 34 项通过。6、7、8 点分别检查 30、42、56 个方向。正向 3 分钟、反向 2 分钟可独立保留。删除一个方向后仅 29/30 已核，不回填反向。6 点中一个入口未知时可用方向降至 20 |
| 08:00–17:00，驻留 10 分钟，任务 5 分钟 | 16:45 到达可完成，16:46 无合规窗口。分段开放不跨午休。来源、非法分钟、冲突时段、不可达和只读检查通过 |
| `python -X utf8 -m backend.content.matrix` 及追加 `--mode release` | 正式库 0 个地点、0 个方向，verifiedRatio=null、ready=false。开发模式退出 0，发布模式按预期退出 1，清单提示先选点 |
| `python -m pytest backend/tests -q -W error` | B 环境追加 `--ignore=backend/tests/agents`，95 项通过。独立联合环境 111 项通过。未改 Android 或 HTTP 路由 |

遗留工作为 A 完成文化与实景调研、AB 选点并确认新增字段、核实正式入口与逐向步行时间。未实测路线、媒体、真机或跨日及临时闭馆条件，未运行正式求解。B1-1、B1-2 保持未勾选。

## 2026-12-21 · P1.1 按新版分工复核

基线 018b5ec，保留工作区已有 P1.1 实现。新增独立候选清单检查，不设正式地点、主题、角色、剧情或演示 ID。使用[临时合成输入](../backend/tests/test_content.py)核对 0、19、20、24 处候选，缺口分别为 20、1、0、0。独立的 6 点正式样例保持 30 个有向成本，候选 ID 无法引用正式地点。已测未知来源、重复 ID、候选禁止发布和正式地点超过 8 个。

执行 `python -m pytest backend/tests/test_content.py -q -W error`，30 项通过。沿用下方两个环境的回归命令，B 侧 61 项、联合 77 项通过。A 的真实调研清单尚未提供，未完成正式筛选、现场核验和后续矩阵生成。A 可选用[调研试读格式](B-content-checks.md)，具体业务内容待联合评审。

## 2026-12-21 · P0 复核及 P1.1 内容读取器（B1-8）

`git fetch origin` 后，B 与 origin/B 同为 e22a025，左右差异为 0/0。P0.1～P0.4 已通过 PR #15 进入 main。工作区原本干净，`git merge --ff-only origin/main` 快进到 018b5ec，双方文件树相同。AB0-1～6 等待 A 复签。

| 操作与预期 | 实测 |
|---|---|
| P0 回归，Android 构建和到站检查正常 | `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` 成功，47 项 UP-TO-DATE。运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，10 组 PASS |
| 完整 Python 回归，包含 A 的智能体测试 | B 的 .venv 初次全量收集缺 langgraph。保留原环境，在独立 Python 3.12 环境同时安装两份锁定依赖，pip check 无冲突。P1.1 前后分别执行 `python -m pytest backend/tests -q -W error`，47 → 70 项通过；B 环境追加 `--ignore=backend/tests/agents`，31 → 54 项通过 |
| `python -m pytest backend/tests/test_content.py -q -W error`，合法样例可发布，空库和坏数据按规则拦截 | [专项测试](../backend/tests/test_content.py) 23 项通过。首轮重复 ID 只指向后一行，已改为同时标出两条记录。临时合法库校验前后文件字节一致 |
| `python -X utf8 -m backend.content` 检查当前七份源文件 | dev 返回 0，0 项结构错误、14 类数量缺口。六份业务数组仍为空。61 个资产路径有效，58 LOCAL、3 DEBUG_ONLY，已核权 0 |
| `python -X utf8 -m backend.content --mode release --json` 拦截当前未填库 | release 按预期返回 1，passed=false。未补写正式数据 |

[统计口径和扩展字段](B-content-checks.md) 供 A 核对。待确认新增字段存放位置。未验证真实资料与授权、真机、在线模型或完整时空求解。P1.2 尚未实施。

## 2026-12-20 · AB0 决议与接口交叉校验（AB0-3、AB0-4，待 A 复签）

基线 origin/main a5e8cd3（PR #14）并入 B 分支。新增 [AB0 联合评审决议](AB0-decision.md)、[交叉测试](../backend/tests/test_ab0_crosswalk.py) 和 [因果缺口样例](../backend/tests/fixtures/p04/causal_gap.json)，`Conflict.code` 增加 `CAUSAL_GAP`。数据仍为合成样例，不含真实地点测量或游客素材。

| 输入与预期 | 实测结果 |
|---|---|
| `.\.venv\Scripts\python.exe -m pytest backend/tests -q -W error --ignore=backend/tests/agents` | 31 passed。契约专项 16 项（含新增因果缺口往返）、交叉测试 8 项、原 HTTP 与求解器回归 7 项 |
| `.\.venv\Scripts\python.exe -m pytest backend/tests/test_ab0_crosswalk.py -q -W error` | 8 passed。A0 报文的 45 个数据字段全部有决议，ID 逐条过形态正则，版本可从扁平三字段组装成 `base` |
| 试读 causal_gap.json 的 failure.response | 输出 `CAUSAL_GAP`，`retryable=false`，与 `TIMEOUT` 可区分 |
| 合并前后工作区核对 | 5 张 PNG 哈希不变；`.py`、`.json`、`.md` 内容哈希一致，仅换行符由 LF 变为 CRLF |

`--ignore=backend/tests/agents` 是因为 A 的 agents 依赖 langgraph 等，只在 `requirements-a.txt` 中，未进入 B 的 `.venv`；不带该参数会在收集阶段报错。A 的 16 项 unittest 在 A 的隔离环境通过，本轮未复跑。

未验证：A 未复签 R1～R9，AB0-1～6 未勾选；`/plan`、`/replan` 未实现；Kotlin 快照尚未承载 `route` 与实例 ID；正式数据集、步行矩阵与结局可达性未冻结。

## 2026-12-20 · P0.4 共用模型与接口样例（B0-5、B0-6）

基线 B 分支 6197591，沿用 P0.2、P0.3 工作区环境。新增 [Pydantic 模型](../backend/models/planning.py)、[脱敏样例](../backend/tests/fixtures/p04/)、[字段字典及 AB0 待确认项](B-planning-contract.md)。数据为合成输入，无真实地点测量、游客素材或模型输出。

| 输入与预期 | 实测结果 |
|---|---|
| 按字段字典用 Python 读取 tool.success.response，仅输出 preview | 输出“跳过堤，直接去集市听读”、12 分钟及 market |
| `.\.venv\Scripts\python.exe -m pytest backend/tests/test_planning_contract.py -q -W error` | 15 passed。四组成功与失败 JSON 往返，覆盖未知引用、预算不足、超时、版本失效，核对实例唯一性、样例成本和预览字段 |
| `.\.venv\Scripts\python.exe -m pytest backend/tests -q -W error` | 22 passed。包含原 HTTP 和求解器回归。首轮发现方言模板缺少显式空 tagLabels，补齐 {} 后原样往返通过 |

证据见[消费者测试](../backend/tests/test_planning_contract.py)。预览与拒绝只验证样例输入保持不变，确认只检查版本与回执结构。未运行真实规划、工具、客户端写入或并发恢复。本次没有改 Android、HTTP 路由或正式素材。A 仍需按交接文档独立实读并确认 AB0-1～6，未代签。

## 2026-12-20 · P0.3 图与求解器验证（B0-3、B0-4）

B 分支 6197591，沿用工作区 P0.2 的 .venv。Windows 11 26100 AMD64、Python 3.12.7。按原锁定清单约束安装 NetworkX 3.7 和 OR-Tools 9.15.6755，保留原 23 项版本，新增 9 项。pip check 无冲突，pip freeze 与更新后的 32 项清单一致。

从仓库根运行 `.\.venv\Scripts\python.exe -m pytest backend/tests -q -s -W error`，7 passed in 1.37s，含两个原 HTTP 用例。以下为本次控制台实测，均符合[预期和手算对照](B-solver-selection.md)。NetworkX 计建图与查询耗时，CP-SAT 记录 solver.wall_time。

| 输入 | 实际结果 | 秒 |
|---|---|---:|
| 五点链 0 至 4 | [0, 1, 2, 3, 4] | 0.002377 |
| x、y、z 取 0～2，x ≠ y | OPTIMAL，(1, 0, 0) | 0.020573 |
| B 先于 C，预算 9 | OPTIMAL，A→B→C，9 分钟 | 0.012602 |
| B 先于 C，预算 8 | INFEASIBLE，缺 1 分钟 | 0.000265 |
| 无先后要求，预算 8 | OPTIMAL，A→C→B，5 分钟 | 0.010441 |

证据入口为 [测试文件](../backend/tests/test_solver_smoke.py)。A 使用共享后端环境时按 [README](../backend/README.md) 更新依赖即可，HTTP 和 Android 调用不变。未测其他平台、正式库、真实模型或动态修复。未开展 P0.4。

## 2026-12-20 · P0.2 可复现的 Python 服务（B0-2）

基线 B 分支 `6197591`。本机默认 Python 3.14.0，另有 3.12.7。本次显式使用 3.12.7，独立于系统包。见 [启动与复核命令](../backend/README.md)、[版本清单](../backend/requirements.txt) 和 [请求测试](../backend/tests/test_health.py)。

| 输入与预期 | 实测 |
|---|---|
| 在工作区 .venv 解析依赖，再用 py -3.12 -m venv 创建第二个空环境，执行 python -m pip install --only-binary=:all: -r backend/requirements.txt 和 python -m pip check | 两个环境均无依赖冲突。第二环境 pip freeze 与清单的 23 项固定版本一致 |
| 不配置模型密钥，设置 UVICORN_HOST=127.0.0.1、UVICORN_PORT=18082，运行 python -m uvicorn backend.main:app | 临时环境真实启动成功，Invoke-RestMethod 请求 /health 得到 status=ok、model_available=false。/openapi.json 返回 OpenAPI 3.1.0，GET /health 的 200 响应引用 HealthResponse。验证后停止服务 |
| python -m pytest backend/tests -q -W error，验证健康响应与公开模型 | 最初 Starlette TestClient 发出 HTTPX 弃用警告，改用 HTTPX ASGITransport 后两个环境各 2 passed，无警告 |

A 可按启动文档独立核对 HTTP 入口，暂不改 Android。未验证 Python 3.14、其他操作系统、真机联网、模型或求解器。下一卡 P0.3 尚未开始。

## 2026-12-20 · P0.1 旧链路审查与基线回归（B0-1）

基线为 B 分支 `6197591`。按 [P0.1](B-development-plan.md) 与 [周清单](week-2026-12-21.md) 提前完成审查。Android 本地单测、Debug 构建与离线到站回归通过。仅记录现状和建议，未变更接口、数据或应用行为。

### 实际调用与存储

1. `MainActivity.kt:60–64` 调用 `AppGraph.demoTrip`，把图传给 TripViewModel。`AppGraph.kt:33–51` 构造绑定 RoomTripStore、TripPhotoStore 和 ValidatingStoryService 的 PersistedTripService。常规入口和内置剧本入口共用存储，故事卡读接口由常规服务提供。新行程使用内容 v3，仓库仍可加载 v1、v2。
2. `TripViewModel.kt:115–127,231–279,681,746` 从会话偏好读取 tripId 并 watch。创建行程时选择 trips 或 fallbackTrips 调 startTrip，经 TripService 提交 selectChoice、reportArrival、submitTaskResult，页面观察 observeTrip。会话 ID 用于找回记录，业务结果来自持久化快照。
3. `PersistedTripService.kt:55–155` 对已有行程先恢复。变更在 TripStore 事务内读记录、重放、核对命令、交 FixtureTripService 执行，成功后写事件，出现结局时同次写入 endingNodeId。`RoomTripStore.kt:42–63` 使用数据库 v1、everlogue-trips.db、withTransaction 和 DAO 读写与观察。StoredTrip 保存 tripId 以及场景、剧本、启动命令、事件四段 JSON。
4. `PersistedTripService.kt:101–115,156 起` 观察到记录后从绑定内容与事件重建快照。readStoryCardData 也从原记录恢复，只读返回卡片数据。`TripViewModel.kt:644` 读取同一 tripId 的成果。

### 限制、旧档策略和后续改造清单

下列建议均未实施。旧档继续使用绑定版本、原剧本和原事件语义，新能力应通过显式格式区分。

| 文件与符号 | 当前限制及影响 | 后续方向与旧档策略 | 对应检查与 A 侧影响 |
|---|---|---|---|
| TripViewModel.kt:232、ScenePackValidation.kt:82、AppGraph.kt:33 | 创建命令和整包检查写死 painter_apprentice，内置脚本枚举 old_friend、jianghu_letter。命令已有 roleId 字段 | 新行程按可选人物与主题校验，旧档沿用 startJson 身份 | PersistedJourneyTest 仅覆盖旧身份。A 核对选角页到启动命令的传值 |
| ScenePackValidation.kt:49–52、FixtureTripService.startTrip、ValidatingStoryService.kt:116–168 | 两站、不同任务、PHOTO 后 DIALECT，剧本也按首站标签和末站短句校验。仅放开站数仍会失败 | 旧校验保留，新格式统一验证站序、触发条件及任务实例 | PersistenceAcceptance 拒绝逆序，SceneV2Acceptance 回放旧版。A 的路线预览和定位需读取当前目标 |
| Contracts.kt 的 RouteStop、TripSnapshot，PersistedTripService.kt:229–234，FixtureTripService.kt:193–230 | 每站一个 taskId，taskResults 以 taskId 为键。复用模板时相同结果可能被视为已完成，不同结果可能被拒绝 | 新记录按停靠和任务实例关联，旧记录仍按原唯一 taskId 解释 | 旧版重复提交有覆盖，同站多任务与跨站复用待测。A 的任务页和媒体绑定需跟随实例 |
| FixtureTaskRules、RegisteredMediaTaskRules、FixtureTripService.submitTaskResult | 检查定义、结果、媒体归属和当前站状态。首站拍照后直接指向末站，末站方言触发结局 | 保留旧任务规则和可选录音，动态推进需独立判定剩余任务与结局 | PersistedJourneyTest 检查错误素材和已完成照片丢失。A 保留播放完成门槛，不能用录音与否替代 |
| MainActivity.kt:343–344、TripViewModel.kt:513–517、StoryCardContent.kt:41–44 | 页面区分首站，末站读取短句，卡片取首站照片和末站方言。新路线若缺任一类型，现有提取可返回 null | 旧卡继续按原顺序解析，新卡按真实结果和授权读取 | PersistenceAcceptance 检查只读卡片。A 后续核对任务分派、无图版式和撤权重导 |
| PersistedTripService.mutate、restore，RoomTripStore.transaction | 同命令同事件返回当前快照，内容冲突拒绝。恢复依赖绑定 JSON 与有序事件，内容 schemaVersion 要求为 1 | 保留缺早期选择或缺末站结局 ID 的兼容回放。未知格式、缺内容、坏历史分类报错，保留记录。新计划变更须能原子回放 | PersistenceAcceptance、ContentAcceptance 与版本回归。A 保留原 tripId 和恢复错误入口，避免错误时自动新建 |

**重复提交的边界**　FixtureTripService.kt:198 对同任务同结果可直接返回成功。PersistedTripService.kt:135–149 按 commandId 去重，未命中且操作成功时追加事件。因此新 ID 重交相同结果可能增加事件数，即便快照不变。后续需同时断言事件条数、结果数和解锁次数，并覆盖并发提交。此处为静态分析，未在真实 Room 中复现。

### 执行与证据

在仓库根目录运行以下命令。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --rerun-tasks
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1
```

| 输入与预期 | 本次观测 | 证据位置 |
|---|---|---|
| 强制重新运行 Android 本地测试并生成 APK | BUILD SUCCESSFUL，47 个任务执行。12 个测试类共 40 项，失败、错误、跳过均为 0 | app/build/test-results/testDebugUnitTest/TEST-*.xml、app/build/outputs/apk/debug/app-debug.apk |
| 启动 west_lake v1，接受委托，DEMO 到站，提交有效照片后重建服务 | PersistedJourneyTest 两项通过。无效素材不推进，重建服务恢复到 stop_hefang，已提交素材后来丢失仍可回放 | app/src/test 下 PersistedJourneyTest.kt 与对应 XML |
| old_friend、jianghu_letter 分别选择 willow、water，检查第二站对白和无录音结局 | 脚本退出码 0，四条路线分别进入 market_willow 或 market_water。phrase_01 未播毕拒绝，播毕且录音为 null 可完成，结局保存 | tools/acceptance/PersistenceAcceptance.kt、脚本控制台 PASS 输出 |
| 同命令重复交照片、方言，改变载荷，模拟提交失败后重试 | 同命令同内容快照与保存记录不变，冲突输入被拒绝，提交失败回滚后可重试。当前及兼容回放、卡片只读检查共 8 个独立旅程通过 | 同上，输出含 current and legacy replay、commit rollback/retry |
| 旧内容升级与错误恢复 | v1 升级、v2 的 8 条存档在 v3 下保留原对白与结局，非法包与分类恢复错误检查通过 | tools/acceptance/SceneV2Acceptance.kt、ContentAcceptance.kt 及脚本 PASS 输出 |

**未验与交接**　JVM 测试使用测试存储，脚本用离线样例、备用剧本及模型替身。没有在设备安装 APK、访问真实 Room、杀进程、实测 GPS、相机、麦克风、PNG 导出或在线模型。构建有 Kapt 语言版本回退、原生库未剥离、MainActivity.kt:328 条件恒真及 TripRecorder.kt:17 构造器弃用提示，未阻断构建。A 当前无需改接口，后续联调请在真机拍照提交后杀进程，再启动核对原 tripId、第二站、对白与无录音结局。下一卡为 P0.2，尚未开始。

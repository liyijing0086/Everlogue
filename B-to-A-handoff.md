# Everlogue B 到 A 对接说明

## 2026-12-28 · P7.3 B 方收尾 P73-02

以 [02 指纹](docs/P73-candidate-02.json) 为准，按 [复测单](docs/B-P73.md) 构建后运行 `python tools/p73_candidate.py --check docs/P73-candidate-02.json`。本轮没有页面、API 或存档迁移改动。先核对 [正式预检](docs/P73-ab3.json) 中 missingDirections、bindingErrors 和 confirmations，再验 /plan → /a4/v2/preview。当前两端 14 组均拒绝未就绪数据。请 A 核实 37 项组件判定、素材权限及现场依据，和 B 确认回执来源，联验时补设备与网络记录。

## 2026-12-28 · P7.3 最终复测与演示

部署须保留 docs/phase-0/interfaces.json，数据复核还需 docs/P35-A-review/02-substitution-review.json。请按 [P7.3](docs/B-P73.md) 在另一主机比对源码、内容、APK 指纹，安装后按 menu → plan → start → task → adjust → decline → adjust → accept → resume 验证跳站，另验正常、无解和途中断网。回填设备网络、版本、耗时、授权和回顾结果。接口与页面无改动，无须迁移或清档。A8 服务重启后旧票据失效，已归档作品应保留。

## 2026-12-28 · P7.2 服务稳定性与数据复核

接口、页面及旧存档无需调整。请 A 在同版 APK 与服务上按设备和网络分别记录冷启动、/a4/tour/action 的 plan → resume、断网后恢复耗时及失败数。切换 36/90 分钟旅程，核对 trip 和预览无串档。记录设备、网络、样本数、P50/P95、最慢值与用户可接受等待时间，和 B 共同确定阈值。回环数据见 docs/p72，不能直接作为手机阈值。

请 A 核实入口、开放窗口和停留依据，复审 15 条定向替代的事实范围。双方补齐步行方向实测或授权来源，B 再跑发布校验及受影响实验，保留旧版本。

## 2026-12-27 · P7.1 结果真实性回归

/a4/tour/action 的 adjust 和 decline 成功后刷新 version 和 card.binding.stateVersion。A3ViewModel.operate 已读最新结果，A 的页面请勿缓存旧 binding。接受前以最新预览版本发送 accept。409 重读 resume，503 忙时稍后重试，504 超时先重读进度。重复同一确认使用原命令和原请求。progress、站序和已交任务不随预览或拒绝推进。

A8 结束时 Shelf.archive 使用 durable=true 在 IO 线程确认写盘，成功后清 active，失败保留继续入口，重试调用 resume。旧归档和 Room 无迁移，损坏原文不覆盖。请 A 复测真实设备存储失败、重新提案时迟到的确认、仅提示后提前结束及在线回顾超时。复现见 [P7.1](docs/B-acceptance.md)。

## 2026-12-27 · P6.4 主线整合与交叉复测

请 A 按 [P6.4 复测单](docs/B-P64.md) 独立复跑并登记 APK、模型和界面结果。tools/start-a8.cmd 现在优先读取 VIRTUAL_ENV，未激活时沿用 A0。先构建 APK 再启动服务，设备 8001 反向转发至电脑 8008。调试探针在 A8 启用时补验 menu → plan → resume。A3ViewModel、正式接口和旧档无需调整。普通体验重启服务后不能续接在途会话，调试 Room 恢复另验。

## 2026-12-27 · P6.1 固定路线与贪心对照

本卡没有新客户端接口或数据迁移。两次后端全量回归中 backend/tests/agents/test_a3.py:42 期望 PHOTO，实得 EXPLORE。单跑通过。backend/a3_api.py 的预览用 randbits(32) 选种子。实测 AndroidFlow(None, seed=0) 与 seed=4 对 romance、scholar、duanqiao、30 分钟调用 stops_for，首站分别为 PHOTO 与 EXPLORE。请 A 核对预览策略，若该用例专测照片链路，可仅在该测试固定 seed=0，另外覆盖 seed=4 的探索链路。B 未改 A 的预览或断言。

## 2026-12-27 · P5.3 故障恢复与实验准备

A3ViewModel.kt 接入时在事务外请求提案。断开、超时、格式无效时保留当前快照，回包比对 tripId、内容版本和双版本。仅在游客确认时调用 confirm。恢复通过 resumeTrip 和 observeTrip 读取现态。重试沿用原 commandId 和载荷，旧回执只用于核对操作，不能覆盖较新的观察结果。旧两站和动态存档均无需迁移。请在真机补测切网、后台退出、迟到回包和重进页面，核对任务与结局不重复。见 [矩阵](docs/B-acceptance.md)。

## 2026-12-27 · P5.2 动态旅程与故事卡

A3ViewModel.kt 的原型流程有独立的 exercise、cardPhoto 和 cardWriting。JourneyResult.kt 的导出复用预览 bitmap。接动态 Room 时请按 tripId 隔离这些状态，确认后观察 observeTrip，按双版本丢弃旧回调。读行囊不提交任务。拒绝时丢弃候选，接受时 confirm 后更新目标。

到达结局后每次预览、保存、分享都重新调用 PersistedDynamicTrips.readStoryCardData(tripId)。用返回的 pack 和已绑定的主题、角色解析文案，按 visits 顺序映射实际站点、实例结果和选择，按 endingId 取结局。勿用剩余路线或暂选照片推导历史。用户明确授权后对已提交 PhotoResult 调用 TripPhotoStore.decodeForCard(tripId, assetId)，返回 null 则用文字版重新绘制。旧两站继续原入口，动态旧档直接重放。

按 [P5.2 样例](docs/B-acceptance.md) 复核两条路线，特别检查在预览后撤权再保存、跨行程切换、行囊返回和相册分享。模拟器已验证服务和绘图函数，A 页面接入及 AB 签收待办。

## 2026-12-27 · P5.1 设备连通与协议核对

A 继续使用 A3ViewModel.kt 的 Debug 地址 http://127.0.0.1:8001 和原明文回环策略。网络层每次操作生成 UUID 去连字符的 32 位小写十六进制 X-Request-ID，连续工具调用共用，读取响应同名头。排错只显示阶段、HTTP 状态与关联号。旧存档和错误正文沿用既有契约。待 A 选定 USB 调试机后按 [设备说明](docs/B-P51-connectivity.md) 运行，提供机型、Android API、应用版本、脱敏 trace 及九行服务端记录。练习和正式内容按包 ID 区分。

## 2026-12-27 · P4.5 联合入口与故障回退

A 的调度端在读取确认版本后向联合服务 POST /a4/v2/adjust 发送 text 与 base，绑定可信本地记录。A 在 backend/agents/demo.py 使用可选的 skip_target、content_root 和在线 client。调度端可按 [联调说明](docs/B-joint-adjustment.md) 注入 proposal_editor，冲突仅修正一次。展示 preview、取舍和需确认标志，用户同意后交原候选给本地 TripService，重试复用 commandId。旧两站沿用旧版存档。用 30 分钟跳站和虚构 heard 验证，在线签收需留 intentSource=model 的脱敏证据。

## 2026-12-27 · P4.4 工具联调

A 在 backend/agents 的调度入口按用户已授权约束调用 adapters.planning.tool_request，再把原始模型 JSON 与可信请求分别传入 backend.api.agent_tools.review。仅转交 public()，本地保存成功候选。失败按 field、relatedIds 和 allowedChanges 纠正，再读取当前版本并复验。修正次数由 A 控制。用户确认时交 TripService 复核，旧两站无迁移。验收以 event12 缺证据、恢复前置后 27 分钟、虚构到访被拒及快照不变为准。详见 [接口与示例](docs/B-agent-tools.md)。

## 2026-12-26 · P4.3 动态旅程接入

1. A 在动态行程 ViewModel 使用 AppGraph.dynamicTrips(verifier)，传入依赖可信内容的本地 RepairVerifier。默认拒绝新提案。已确认的 DynamicPlan 必须绑定 pack 与 revision。首次调用 startTrip(plan)，成功后记住 tripId 和动态格式标志，订阅 observeTrip(tripId)。
2. 重启调 resumeTrip(tripId) 加载快照，按 route、currentStopId、currentTaskInstanceId 和 phase 刷新界面、定位与对白。暂停的旅程由用户操作 resume(tripId, token) 才继续。旧两站通过原 trips 服务读取，Room v1 无需迁移。
3. reportArrival、selectChoice、submitTaskResult、pause、resume 和 endEarly 沿用 P4.2 的版本要求。预览用 previewRepair(tripId, candidate)，拒绝时丢弃，确认用 confirm(tripId, commandId, candidate)。重复回执仅用于应答，当前状态以观察流为准。
4. NOT_FOUND、UNSUPPORTED_FORMAT、INVALID_CONTENT、INVALID_HISTORY 或 STORAGE_FAILURE 时保留记录，提示重试或返回。观察异常为 TripReadException。禁止页面自行清库或新建同 ID 旅程覆盖错误。
5. 联调运行 [Room 验收](docs/B-acceptance.md)，验证退出后恢复、旧档共存及回滚。当前提供 Debug 装配入口，页面接线、正式核验器与实际授权仍需联合验收。

## 2026-12-26 · P3.5 待办与 P4.2 接入

| 负责人 | 待确认或交付 | 验收依据 |
|---|---|---|
| B 负责人 | 确定实际十站入口和主案例，提供已有测量表或获准使用的来源与时限，协调缺失数据采集 | 逐站核对坐标系、坐标、触发半径、开放、驻留、依据日期。按方向记录入口间分钟及证据，明确不可达方向 |
| A 内容与客户端 | 对照 [候选清单](docs/B-P35-candidate.md)逐 ID 审核 40 项完成证据、拒绝和授权、15 项定向替代及 12 个结局，提供练习到正式接口的差异 | 标出必须亲见、可听闻、实际送达与可披露对象。练习完成不自动转为正式事实 |
| B 工程 | 录入并验证数据、实现扩展证据判定与可信回执、复跑 AB3 和正式 T1/T2 | 以 bridge_meeting 对照身份、预算、跳站与拒绝，记录缺口与时间 |
| AB 共同 | 核对修复前后与授权边界，记录日期、内容版本、校验值、参与人及结论 | 主线通过后签收、冻结 |

### 动态行程调用顺序

1. AppGraph 为每个已确认旅程保留一个 DynamicTripService。DynamicPlan.fromRoute 成功后用 copy 绑定 PackIdentity 和已确认 TripRevision，再调 TripService.startDynamic(plan, media, verifier)。旧两站走原 PersistedTripService。P4.1 无 pack 的内存样例仍可单独推进。
2. TripViewModel 观察 observeTrip。绑定 pack 后每次提交携带 CommandToken(commandId, expected)，定位用 reportArrival(command, expected)。expected 从启动定位、展示对白或开始采集时捕获。重试沿用原编号和原载荷。严禁给旧事件补最新版本。
3. 从 /replan 取 candidate 对象的 JSON，调用 previewRepair。拒绝即丢弃。显式同意才调用 confirm(commandId, candidateJson)。RepairVerifier 在两次调用中都须依据可信请求、原提案、内容、预算、权限和选择后果重新核对并解析实例，失配返回 null。默认拒绝。页面只展示获准字段。
4. 以观察流中的 route、currentStopId、currentTaskInstanceId 为准。确认后取消旧定位和对白、清空旧任务草稿，重建目标与订阅。状态变化时按新版本重绑交互。STALE_VERSION 刷新重算，COMMAND_CONFLICT 提示命令编号冲突。重放回执仅供应答，禁止用它覆盖更新的快照。

| 操作 | planVersion | stateVersion |
|---|---|---|
| 新建已确认旅程 | 默认 1 | 默认 1，已有版本按可信值传入 |
| 有效到站、选择、任务、暂停、恢复或提前结束 | 保持 | +1 |
| 采用不同的余程 | +1 | +1 |
| 预览、拒绝、重放、业务重复、校验失败 | 保持 | 保持 |

本卡只在内存记录成功命令与变更。旧档无需迁移，动态持久化见 P4.3。

## 2026-12-26 · P4.1 调用迁移表

| 消费方 | 旧两站 | 动态旅程 |
|---|---|---|
| AppGraph 与行程入口 | PersistedTripService 读原场景、剧本和事件 | 引入 everlogue.trip.dynamic.startDynamic。已确认的 route 由 DynamicPlan.fromRoute 读取，按 stopId、placeId、taskInstanceId 从可信绑定解析 Instance，匹配 taskId、eventId。传入已确认初始事实、定义和 EndingRule。调用 TripService.startDynamic(plan, media) 并按 tripId 持有返回的会话 |
| TripViewModel 和到站页 | 观察旧 TripSnapshot | observeTrip() 读取 currentStopId 和 currentTaskInstanceId。调用 reportArrival，必要时 selectChoice，随后 submitTaskResult(InstanceCommand)。同站实例变化时保留到站，跨站等新到站。导航和收藏只读 |
| TaskPane、练习与媒体 | 模板键读取历史结果 | 实例键读取 taskResults。动态正式输入支持已登记 PHOTO 和播毕 DIALECT。练习票据、文字释义与转达意愿均无正式提交资格。使用 pause、resume 和 endEarly 管理会话 |
| 回顾和卡片 | 旧档使用 StoryCardDataReader | 仅 arrivals 是已到访，只有非空 endingId 可展示正式结局。ENDED_EARLY 保留已确认经历。回执待接入时不得把预计事实或意愿当作实际证明 |

P4.1 使用进程内会话。旧档直接走原入口，无迁移。联调以 P3.4 交换样例四站六实例及错事件拒绝为准。A4 练习仍使用独立会话，正式接线依赖确认后的可信绑定。

## 2026-12-26 · P1.2～P1.4 规则候选

十站 90 方向待核，45 事件、53 事实、12 结局与 15 条定向替代已录入。替代仅补同源摘记。37 项 CONTENT_ONLY 仅供编审，A 请按 taskLinks 核实组件与判定，再由 B 接入。旧档沿用原契约。requiredConfirmations 仅在内容层使用，回执接入前禁止选取对应结局。先验 /plan，再验 A4 预览及已确认行程 /replan。

联合环境 python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error 通过 381 项及 10 子测试。python -X utf8 -m backend.content.ab3 退出 1，299 项诊断，14 对均 503。逻辑可达 12 项。未验真机、真实模型、正式路线与签收。候选清单旧问题列表以当前预检为准。


## 2026-12-26 · PR #21 联合入口

使用两份 requirements 的联合环境，运行 python -X utf8 -m backend.content.ab3。按相同选择先请求 /plan，再以独立 X-A4-Session 请求 /a4/v2/preview，核对站序和时间。503 时保留未就绪提示，禁止使用 /a4/test-preview 替代正式候选。/replan 仍需可信已确认上下文。无页面字段或旧档变更。check_content 现接受 Story 的规则数组，A、B 需按 storyId 共同确认前置和结局条件。

## 2026-12-26 · 十站候选资料

places 已关联十站与 60 条文化资料。A 在目录读取时区分待核与可用，PENDING 的 visitMinutes 允许 null，不能转为零或启用定位。旧整数与已存路线照常读取。tasks 的三项 PHOTO 沿用 taskLinks 角色。先运行 backend.content.ab3，待 /plan 可用后再用 bridge_meeting 演练 /replan。请按 [候选表](docs/B-P35-candidate.md) 复核拒绝语义、选择权限、替代和结局，尤其 task_trust 不证明送达。

## 2026-12-26 · 十站联合预检

A 先核对 stations、taskLinks、endings 和主线授权条件，B 按 ID 补 places、方向成本与执行规则。再运行 python -X utf8 -m backend.content.ab3，核对十站、90 个方向和 14 组 /plan 结果。当前均返回 503 DATA_NOT_READY，页面保留未就绪提示。通过后双方复验主线及 /replan。无新增 HTTP 字段，页面与旧档无需迁移。

## 2026-12-26 · P3.4 只读修复

同步 planning.py 后，A 的 adapters/planning.py 用 replan → tool_request → POST /replan → check。按 [调用说明](docs/B-replan-api.md) 展示预览及待确认标志，丢弃不写入，终点标记不派发任务。旧提案无 repair 可读，旧 Android 存档不迁移。A4 暂不自动切换开发会话，待 TripService 接入可信读取后再联调。执行 pytest backend/tests/test_replan_api.py 可验证 27 分钟预览。

## 2026-12-22 · A3.5 与 B P2 同服联调

- 安装两份 requirements 后按 [后端说明](backend/README.md) 启动 backend.joint_api:app，端口 8001。原 tools/start-a35.cmd 仍启动独立 A3 服务。两种方式勿同时占用该端口。
- 先 GET /a3/catalog 核对主题、角色和地点，再按 [P2.4 契约](docs/B-plan-api.md) 补齐终点、出发时间与版本调用 POST /plan。A 的 /a3/preview 仍走开发逻辑。正式库未齐时 503 不应当作可确认方案。
- A 无需迁移旧会话或 Room 存档。后续接线需在 A3 预告前传入完整规划请求，保留任务实例和版本，正式规划不得使用随机路线替代。联合验收见 backend/tests/agents/test_joint_api.py。

## 2026-12-22 · P2.4 只读 POST /plan

- [调用示例和状态表](docs/B-plan-api.md) · [实测交换](backend/tests/fixtures/p24/exchange.json)。同步 backend/models/planning.py，Proposal 新增可选 details，旧数据省略即可。路由、媒体、Room 和旧行程无需调整。
- A 端 backend/agents/adapters/planning.py 先用 initial、tool_request 组装，再把 arguments 发到 /plan。500、503 按服务故障处理。其余响应原文交 check，传本地版本和可信内容校验策略。页面只显示通过检查的 preview，不能展示 details 或将预计事实写入快照。
- 运行 `python -X utf8 -m pytest backend/tests/plan_http_smoke.py -q -s`，应看到 A 适配器读到 27 分钟预览。正式包仍缺地点和规则。A 后续在初始规划调用点使用真实传输与授权策略，旧 demo_policy 仅保留历史回归。当前没有 /replan。

## 2026-12-21 · P2.1 候选核对

- 仓库根运行 `python -m backend.planner --theme friendship --role painter --event event_lake_frame --capabilities PHOTO`。先看 previewTaskIdsByPlace 中 sudi 对应 task_lake_frame，再看 readerErrors 和 taskIdsByPlace。当前正式映射为空，预览结果不能作为 allowed 传回任务上下文。
- 请 A 核对 storyLinks、events、taskLinks 的身份和主题范围，双方确认任务类型与事实语义。B 补核验地点及机器规则后按同一命令联调。页面、路由、媒体和工程配置无需调整，旧存档无需迁移。

## 2026-12-21 · P1.4 任务、结果与补偿

- A 提供玩法、观察对象、文化意义和稳定任务 ID 后，B 按同一条记录补充角色、地点、时间、结果和替代条件。双方用 [task_check](docs/B-task-rules.md) 检查引用与组件缺口，复核目标事件是否真的能提供证据。P2 主案例待选点后确认。
- 任务页后续按当前停靠与实例分派，切换实例或短句时清除旧播毕标记。由媒体层提供同一旅程的可读资产，先校验真实结果再交 TripService，页面观察快照。无录音可提交，未播毕不可提交。替代预览不能授予事实。
- 本次仅 Python 规则和报告，未改 TripViewModel、Android 任务签名、媒体、Room 或旧档。旧源表省略 roleIds、requiresAny 和 extraMinutes 时分别表示无额外身份限制、无额外前置、零额外耗时。已声明的替代关系需补齐证据与对应事件。请 A 联调同站多任务、跨站复用、拒绝录音和亲见证据不可替代。

## 2026-12-21 · P1.3 通用因果规则与结局验收

- 试读[独立规则样例](backend/tests/fixtures/p13/stories.json)，按[说明](docs/B-causality.md)先检查逻辑，再将双方核定的字段合入同一批 stories.json 记录，最后跑七表检查。无需把占位 ID 或旧演示情节填到正式库。
- 请 A 确认初始事实、事件产出、互斥选择、必须保留的回应、证词提供者和亲见限制。听闻与亲见须用不同事实 ID，只有显式允许的前置组可互为备选。请核对同一角色能否完成整条路径。
- 示例验收应有 3 个可达结局，end_heard 只走 select_b、listen、respond。报告中的预计产出不能提前写进度，真实写入仍由 TripService 负责。页面、媒体、导航、HTTP 和旧 Room 存档不变。旧 endings 文字保持原样，正式规则与文案按约定 ID 对应，不按下标配对。

## 2026-12-21 · P1.2 入口、时段和步行方向

- A 继续独立调研，不需要给候选点预填矩阵。双方选定正式地点后按 placeId 合并 A 的文化字段和 B 的地理字段，保留原稿。先运行 [矩阵工具](docs/B-geography.md)，再检查正式七表。请共同核对入口、时段、限制和步行证据。
- openingHours 文字保留，分段开放可增加 openingWindows。地点未知或时段不能计算时待核。WalkEdge.source 增加 APPROVED 和 UNREACHABLE 两个草案值，前者要有获准依据，后者须有不可达依据且 minutes=null。旧三种来源不变。后续算法只能使用矩阵非空成本，不能将空值填成 0。
- 无新增 HTTP 接口，无需改 Android、导航、媒体或 Room。联调检查正反向不同、反向缺失、跨闭馆和入口未核验。旧演示和测试样例不进入正式地点列表，正式 6～8 点待共同复核。

## 2026-12-21 · P1.1 调研与正式库分开检查

- 已收到 A 的新版分工。此前主题、身份、NPC、景点名单及展示情节暂停采用，历史演示数据仅供回归。先由 A 调研至少 20 处候选，双方再按文化价值、空间距离、实际游览时间和算法适配性筛选 6～8 处。
- 如需试读，A 可按[候选清单说明](docs/B-content-checks.md)导出独立数组，运行 `python -X utf8 -m backend.content --candidates <文件> --json`。无需先填写人物、剧情或正式七表。候选关系只在同一份清单内解析，未设计自动入选或写入。
- 联调可检查 19 个候选时缺 1 个、20 个时数量达标。正式库的地点和矩阵统计应始终不变。Android、Room 和旧存档无需调整。

## 2026-12-21 · P1.1 正式库只读检查

- A 按填写手册保留七份数组，完成一批后从仓库根运行 `.\.venv\Scripts\python.exe -X utf8 -m backend.content`。按文件、记录 ID、字段定位问题，先改引用和格式，再核对缺口。发布前追加 `--mode release --json`。
- [扩展字段和计数说明](docs/B-content-checks.md) 待双方复签。请核对 places.walkEdges、stories 下事实与事件、结局规则、tasks.substitutions 的位置。旧数据无需补版本或空数组，既有 endings 文本不变。Android、Room、页面及在线接口无需调整。
- 资源 path 相对仓库根目录，LOCAL 和 DEBUG_ONLY 不能作为已授权素材。短句可只读，方言播放任务还需已授权 DIALECT_AUDIO。联调时先确认开发模式能报告空库缺口，发布模式应拒绝缺项；待内容填齐后再验发布。

## 2026-12-20 · AB0 决议：接口、ID、版本与主展示旅程（B → A，待复签）

- 先读 [AB0 联合评审决议](docs/AB0-decision.md)。B 侧已就 D1～D7 给出结论，并列出 [R1～R9 复签清单](docs/AB0-decision.md#9-a-复签清单r1r9)；A 回复前周表 AB0-1～6 保持未勾选。
- 接口：线上只认 B 的严格模型。A 的 [interfaces.json](docs/phase-0/interfaces.json) 降为 Mock 样例。初始请求需补 `endPlaceId`、`startTime`、`base` 六字段；修复请求需补 `snapshot.route`、`visitedStopIds` 与任务实例 ID；输出候选需补 `taskInstanceId`、`eventId`，并去掉 `validationRef`。
- 冲突码：`BUDGET`→`BUDGET_EXCEEDED`、`INVALID`→`INVALID_REFERENCE`，其余同名；B 新增 `CAUSAL_GAP` 以区分确定性无解与 `TIMEOUT`（样例见 [causal_gap.json](backend/tests/fixtures/p04/causal_gap.json)）。A 的 `allowTestimony`、`feedback`、`goal`、`missingFacts` 不再上线。
- 版本：`base` 六字段，从 0 起算；预览与拒绝不发号，确认后 `planVersion` 与 `stateVersion` 同时 +1；`base` 与本地快照不一致即 `STALE_VERSION`，须重新观察后再算。A 的 `Version` 需改为非负。
- ID：形态规则不变；演示集苏堤 `ex_su`→`sudi`（`ex_` 是仅演算前缀），结局 `shouxin_zaihui`，事实 `met_bai`、`doubt`、`heard_doubt`、`trust_bai`。`s4` 是补偿新增实例，`s3` 保留历史且不复用。
- 旅程：断桥 →（可跳）白堤 → 苏堤；原预算 120，扰动剩余 30。听闻分支由结局条件第二组表达；若必须亲见，则 `/replan` 返回 `CAUSAL_GAP`。A0 的 100、60、48 分钟均为占位值，不再作为验收依据。
- A 需调整的位置：`docs/phase-0/interfaces.json`、`backend/agents/demo.py` 的 `RepairRequest`/`ToolResult`/`AgentProposal`、`backend/tests/agents/test_demo.py` 的断言，以及 Android 的版本类型与快照字段。快照里的 `route` 依赖 B4-5/B4-7（12/25），此前 T2 只用样例路线联调。
- 旧数据：不迁移、不回写。旧 v1–v3 仍按原内容与剧本回放，现有两站演示不受影响。
- 联调验收：B 侧 `pytest backend/tests -q -W error --ignore=backend/tests/agents` 应 31 项通过（含交叉测试 8 项），交叉测试 [test_ab0_crosswalk.py](backend/tests/test_ab0_crosswalk.py) 单跑 8 项通过；A 侧需独立读通 `causal_gap.json` 并逐条回复复签项。`/plan`、`/replan` 尚未实现，本轮不宣称真实规划可用。

## 2026-12-20 · P0.4 共享契约草案，待 A 评审

- 先读[字段字典与 AB0 清单](docs/B-planning-contract.md)，按其中命令试读 [JSON](backend/tests/fixtures/p04/)。核对 plan、replan、tool 和 confirm 的 success、failure 两种响应。当前无在线规划接口。
- A 的 agents 后续传 tool 与 arguments，Android TripViewModel 后续只展示 candidate.preview。拒绝丢弃候选，接受后交本地 TripService 确认，再观察新快照。命令重试沿用 commandId，任一版本过期则重新读取和计算。页面与模型均不写进度。
- 本次 A 不用改生产代码或迁移旧数据。现有两站和 Room 回放仍按旧契约。请 A 核对字段、正式名单、分支、演示路线和证据替代限制。联合验收需 A 实际读通样例，确认 34 分钟原计划、12 分钟调整预览、四类错误和无写入边界。

## 2026-12-20 · P0.2 本机服务入口

- 按 [后端说明](backend/README.md) 创建 Python 3.12 虚拟环境并安装依赖。先启动 backend.main:app，再 GET /health，最后 GET /openapi.json 核对响应模型。
- 本机默认地址为 http://127.0.0.1:8000。验收时应得到 200、status=ok、model_available=false，文档含 HealthResponse。服务可用不代表模型已接通。
- A 无需修改 Android 页面、网络配置或旧数据。手机的回环地址指向手机自身，真机接入另行联调。当前接口不读写旅程或 Room。

## 2026-12-13 · 西湖素材库与 AB2 接入准备

接口草案见 [建设清单](docs/west-lake-database.md)、[字段与样例](west-lake-content/README.md) 和 [一次生成示例](west-lake-content/ai-rules.md)。本轮只交付静态文件与说明。新目录独立于 Android sourceSets，现有 Kotlin、Room 和 Debug 装配继续使用当前契约。

1. A 先在 HomeScreen、RoleSelectionScreen、MainActivity 与 TripViewModel 串起主题、风格、人物和时长。B 交付按 themeId 查询的 playableCharacterIds，A 将选中的 characterId 传作 roleId。页面按 assetIds 查索引，再映射到本地 R.drawable。当前图片位于工作区未跟踪目录，双方联调前核对文件齐备。
2. A 用 DefaultRouteService 提供可达点和分段时长。B 合并约束和任务生成候选，按选择准备预览。A 显示标题、简介、站点、总时长和来源，确认后 B 在 startTrip 内复用同一份剧本并持久化。该预览能力待 AB2 开发。A 同期确认 app/build.gradle.kts 的资源目录和 AppGraph 装配入口。
3. A 观察 observeTrip，提交 selectChoice、reportArrival，按当前站 taskType 调用媒体组件，再交 submitTaskResult。B 校验结果后写事件并返回快照。A 用 DialectAudioCatalog 映射可用录音，按站隔离照片和播放状态。结束后经 StoryCardDataReader 取成果，渲染时复查授权。
4. 存量行程按原 tripId、场景、剧本和事件恢复，保留原媒体引用。新目录为空时禁止覆盖已绑定数据。未知格式或缺失内容保留原记录，页面提示原因和重试。

联调先验两主题换角色、预算缩短、无方言路线和连续两站拍照，再验播放中断、重复提交、强停恢复、断网备用及撤权导出。双 PHOTO 样例需 AB2 完成后才能在 App 运行。实地入口、正式发音与音频许可由 A、B 共同核实。

## 2026-12-12 · 用户授权发布与最新远端整合

用户已授权提交并推送 B，再合入 main。下方“待用户检查、未提交”描述前一轮状态。原已验证合并提交为 `96a0a86`；发布前发现远端 B 的另一份合并 `0011b90` 已经 PR #12 进入 main `1264a4f`，因此继续正常整合这段历史，保留双方功能与全部历史文档，不重写远端提交。

最终候选保留 v1/v2/v3 独立目录、B 核心/存档、双普通话试音、两类 Provider、A 页面/媒体/定位及新测试，修正远端重复合并带来的装配/语法残留。重新构建 Debug、Release Kotlin 和全部 39 项 JVM 单测通过，离线十组 PASS；APK SHA-256 `1D9BA578A8EAB20C2011989A17D433C7583B8E8745E8D9EB937B31491E63E8B3`。实际远端提交号以最终交付回复为准；设备与实地依赖沿用下一条，不因发布视为通过。

## 2026-12-12 · origin/main → B 合并整合（双方当前接入结果）

本条说明当前结果；下方 A、B 各轮记录保留原版本、设备与当时限制，不改写为本次验收。合并双方为 B `9c25c43` 与 origin/main `2ef53e6`，只解决并暂存冲突，等待用户检查，不创建合并提交。

- B 交付原样保留：西湖 v3 两主题/八组合、v1/v2 归档、开发包、共享 Kotlin 契约、分支校验、素材归属及 Room 事件恢复；未迁移表、未更换旧游览采用剧本。A 的 VersionedScenePackRepository 现在路由 1/2/3，AppGraph.latestSceneVersion=3，准备页读取此版本。
- A 页面整合：短句选择显示绑定场景资料，保留 selectPhrase/phraseOptions 入口并委托原逐行程选择逻辑；大图预览和结局页共用分享动作，先读 StoryCardData，再由媒体层检查本趟照片许可/可读性，生成新的独立 PNG，经 `.media` Provider 临时授权。保留接收方为空的提示，旧 PNG 保持原样，新分享不能绕过已撤销许可。
- 媒体接入：相机返回仍经 CaptureResultPolicy 后 importPhoto，取消/空文件不换原素材，过期行程不登记；照片和录音先复制校验后持久登记。A 新增的 RecordingPlayer 用于回听；B 已有 LocalRecordingController/逐短句索引负责当前录音流程，A 的 TripRecorder 与策略测试保留。旧 selected-recording/<tripId> 仅兼容到 phrase_01；新录音按 tripId+phraseId 保存，删除不改历史事件。
- URI 兼容：保留 `.photos` 的 captures/recordings/exports 旧路径，使用 CaptureFileProvider 子类；`.media` 保留 media 私有副本和 story-cards 缓存。两 Provider 不能复用相同 manifest 组件类导致其中一个声明被合并覆盖。不要清理旧文件或替换旧授权。
- 定位接入：A 的 measureArrival/confirmGpsArrival 保留显式距离确认；B 的连续定位与过滤由独立启用入口控制，权限回调现在保留用户选择的模式。WGS84/GCJ02 在 route 内统一，PENDING 场景不触发生产 GPS。DebugArrivalTargets 只在 Debug 显示且有测试标识，不能记为正式任务点。

当前双短句均映射已有普通话开发 WAV，沿用本轮开始前已修改的 DialectAudioCatalog 与 DemoDialectPlayer；A 历史记录中“phrase_02 无音频”描述的是旧 APK，不适用于当前 Debug。正式方言和发布许可依然未核实。旧行程不恢复播毕证明，切换/离页取消示范与录音临时状态；PNG 不嵌入录音。

联调复查命令：在根目录运行 CHANGELOG 2026-12-12 的 Gradle 命令和 `tools/verify-arrival.ps1`，本次实际构建/Release Kotlin 成功、39 项 JVM 单测通过、十组离线 PASS。手机待复验：新 v3 两主题×两标签×两短句；首站后强停恢复；预览分享前撤销授权应生成文字卡；旧 `.photos` 素材可读；取消/空拍照保留原图；无麦克风仍可完成；测距不自动提交、确认重新取位置、连续定位单独启用，拒权保留手动到站。

依赖仍为经核实短句/音频/许可、正式坐标与半径、真实地图配置、A 恢复错误分类显示。本轮没有真实模型/TTS、没有设备通过结论，P1 不因合并而标为全部完成。

## 2026-12-11 · AI 接入准备（B → A，仅文档与替身）

B 交付根目录 `AI-INTEGRATION.md`：两个待接入点、当前请求投影、完整 v3 ONLINE 协议样例、分支校验、超时/重试/回退、来源及旧游览恢复、固定短句语音与本地备用策略。样例来自已验证的手写备用剧本，不是模型实测输出。本轮不改应用源码、接口、内容版本、Room 或音频，不接供应商。

关键依赖：当前 HttpScriptModelClient 只发送 NPC ID，**未发送 NPC 设定或 cultureNotes**。未来可信网关需按 scenePackId+scenePackVersion 加载 B 的同版受控资料，并解释身份/主题 ID；服务端目录、负责人、部署与认证尚待交付。供应商模型/TTS 密钥留在可信服务端，客户端 bearerToken 只能是团队网关会话凭证。没有总截止、阻塞 I/O 即时取消、响应体积上限或 TTS 实现，不能将现有 10 秒连接/20 秒读取超时当成完整生成时限。

调用顺序与 A 装配点：

1. `MainActivity.onCreate` 在首次 `AppGraph.demoTrip(context, model)` 时注入 ScriptModelClient；singleton 后续传参不替换现有实例，当前入口仅 DEBUG。本轮仍保持不传 model。`AppGraph` 保留 `ValidatingStoryService(client, scripts)` 与同库的 `fallbackTrips=service(null)`。
2. `TripViewModel.prepare/startPrepared` 在路线确认后经 TripService 请求完整剧本，默认最多总尝试 2 次，再采用同主题备用；错误重试/显式内置继续沿用同一开始命令。取消不自动回退。网络适配层、网关和供应商需共享有限预算，实际总时限待联调确定。
3. `TripPhotoStore.playDialectSample`、`DemoDialectPlayer` 将来装配固定短句的缓存/合成/本地备用链；当前没有 TTS 注入点或 DTO。随包备用文件始终保留；网络、缓存或远端音频不可用时用本地。两者都无法真正播毕则 Failure，不解锁提交。`TripViewModel.playDialectSample` 和 DialectPlaybackGate 继续隔离过期回调、切短句、离页和取消。
4. 正式短句、方言读音及声音许可待 B 核实；当前仅有 PENDING 候选与 Debug 普通话 WAV。播放接口只有 phraseId，绑定内容版本/缓存版本的传递需 A 明确设计后再接入，不能串用新旧短句。

来源与旧数据：ONLINE/FALLBACK 已随采用剧本保存，重启使用本行程原 sceneJson/scriptJson/事件，不重新生成。`TripSnapshot` 尚未公开 scriptSource，hasOnlineModel 只表明是否装配 client；A 如需显示本趟实际来源，需后续补只读投影契约，不能读取 DAO。本轮不新增字段或迁移；已绑定记录的错误显示仍沿用下一条交接。

新增 `AiPreparationAcceptance.kt` 从文档提取完整 JSON，使用 ScriptModelClient 内存替身跑当前八组合，并核对来源保存、重启不再请求、总尝试 1/2/3、同主题回退、坏响应/超时替身与取消。实际运行完整脚本十组 PASS，较前一轮记录增加一组 AI 准备验收；定向执行 GeneratedScriptJourneyTest 与 DialectPlaybackGateTest 共两项单测通过。既有 HTTP 测试只请求本机 127.0.0.1 服务替身。复制命令及实际结果见 AI-INTEGRATION 和 CHANGELOG；这些结果不代表真实模型、TTS、HTTP 超时或手机播放通过。

## 2026-12-11 · 内容版本 3、整包校验和恢复失败状态（B → A）

本条为当前接入约定，较早条目保留当时状态。B 在 `B@e004fe8` 与已有未提交的 A 媒体/路线工作区上完成：西湖两主题动机及跨站、结局审读，第二站同时承接招呼与告别；“再会”的拟用释义收敛为“再见”，“期待再会”单列为剧情引申。新内容 `west_lake@3`，格式 1，全部业务 ID 复用；`v2/` 按基线提交归档原内容，`v1/` 保持不动。来源和发布许可缺口见 `CONTENT-SOURCES.md`、`AUDIO-SOURCES.md`；方言与坐标继续待核实。

B 已补 `validateSceneBundle`、统一解析校验、`TripReadProblem` 和恢复错误分类。A 现有 TripService、成果查询和媒体接口签名不变。为使当前包可运行，本轮仅在 A 的接线处将 `TripViewModel.prepare` 的新行程版本改为 3，`AppGraph` 保留 1/2/3 的版本目录读取，卡面普通话试音说明覆盖版本 2、3；不新增页面、相机或地图实现。当前两短句显示/播放仍复用 A 已有选择和播放门。

**A 尚需接入恢复状态显示。** `TripViewModel.watch` 仍统一显示“读取行程失败”，`runCommand` 仍只显示 code；`loadStoryCard` 仍将失败转为空结果。这些入口需保留 `tripId`，区分下表原因，允许重试/返回，禁止自动清除会话、清库或重生成剧本。成果读取失败时也显示对应原因，不能把损坏内容伪装成普通的“缺少照片”。

| 输入/状态 | A 显示及操作 |
|---|---|
| 整条行程不存在 | 原 `TripNotFoundException` 或 NOT_FOUND 且无 detail；显示“未找到该行程”，显式返回或新建 |
| MISSING_CONTENT / NOT_FOUND | “该行程绑定的内容缺失，请恢复原内容包”；原 tripId 与进度保留 |
| UNSUPPORTED_FORMAT / INVALID_INPUT | “当前版本不支持此行程格式”；提示使用兼容版本，不自动降格式 |
| INVALID_CONTENT / INVALID_SCRIPT | “该行程内容无法读取”；保留原数据，等待内容修复 |
| INVALID_HISTORY / INVALID_STATE | “行程记录无法恢复，原数据已保留”；不构造虚假的完成状态 |
| STORAGE_FAILURE | “本地记录暂时无法读取，请重试”；包括 Room 打开/迁移异常 |

连续订阅在 `observeTrip` 的 catch 处理 `TripReadException.problem`；一次性 API 的 `Outcome.Failure.detail` 为同名枚举字符串。数据库底层直接失败的 Outcome 允许无 detail，继续按 STORAGE_FAILURE 处理。一次性恢复调用示例（连续页面订阅沿用现有 collect）：

```kotlin
import everlogue.contracts.*
import everlogue.trip.TripNotFoundException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

suspend fun restoreOnce(trips: TripService, tripId: String): Outcome<TripSnapshot> =
    try { Outcome.Success(trips.observeTrip(tripId).first()) }
    catch (e: CancellationException) { throw e }
    catch (e: TripReadException) { Outcome.Failure(e.code, e.problem.name) }
    catch (e: TripNotFoundException) { Outcome.Failure(e.code) }
    catch (_: Exception) { Outcome.Failure(ErrorCode.STORAGE_FAILURE) }
```

内容检查调用复用 `everlogue.trip.validateSceneBundle(sceneJson, mapOf("old_friend" to friendJson, "jianghu_letter" to letterJson))`，成功值为 ScenePack；结构错误 INVALID_INPUT、剧本缺项或分支错误 INVALID_SCRIPT。此方法供发布检查，不需 UI 调用或接触 DAO。

旧数据与依赖：恢复从 Room 单条记录内的完整场景、采用剧本、开始命令和事件重建，不请求新模型或最新剧本。历史媒体 ID 保留，重放只检查结果结构和内容归属，不重读已删除的文件；A 新生成成果仍重新核对照片归属、可读性及当前许可。Room 继续为 version=1 原表五列，无新增迁移；未知格式/损坏记录有明确错误且不覆盖。将来改表需显式 Migration，未提供时保留数据库并报存储错误，不能加 destructive fallback。

联调验收：运行根目录 `tools/verify-arrival.ps1` 应见九组 PASS。当前西湖八组合、开发样例八组合均重建服务核对成果；另八条旧 v2 半途行程在 v3 环境继续显示原摊主对白、原结局，v1 回归也通过。错误注入含缺绑定 JSON、版本不符、未知 schema/事件、损坏历史及存储读取失败，读取和重试均不改原行。A 接入后用同样数据验证上述提示及重试；本轮只完成服务层错误验收，未完成手机分类提示验收。

第二包 `dev_workshop@1` 只用于离线复用检查，全部 ID 独立且标注开发样例，无坐标、无音频、不新增正式景区入口。任意站数、其他任务类型或正式方言不在此验证范围。详细版本、输入、结果与命令见 `tools/CONTENT-CHECKS.md`，哈希见 `tools/content-baseline-20261211.json`。

## 2026-12-10 · P1 分享与恢复联调

A 的结局页增加“分享 PNG”，每次调用 `TripViewModel.loadStoryCard(tripId)` 重新获取 B 的成果和 A 的当前素材许可；`prepareStoryCardShare` 只负责从这次结果渲染独立 PNG。文件经现有 FileProvider 的专用 cache-path 提供，ACTION_SEND 附 content URI、ClipData 和临时读权限。保存、分享均沿用同一成果读取和绘制逻辑，分享面板的返回不会重提末站任务。

B 的八组合验收使用正式 MediaAssetReader 契约校验照片与录音归属，覆盖重复到站、授权变化及已提交素材删除后的恢复一致性。原素材引用继续保存；A 每次新生成时重新检查归属、可读性与授权，缺图或无授权生成文字卡。旧分享 PNG 保留生成时内容，已完成行程继续读绑定剧本。

当前构建和 16 项 JVM 测试、六组离线验收通过。API 37 模拟器验证系统选图、本地播放回调、强停恢复、定位拒绝和三类分享生成。真机拍照/录音/声音、有效模拟 GPS 到站、真实地图弱网和实地定位待验收，P1 尚未全部通过。地图缺配置、坐标和正式方言仍待核实；详见 ROADMAP 的 2026-12-10 记录。

## 2026-12-11 A1-1 GPS 到站（A → B）

- A 已交付：到站页显示定位状态、当前距离与半径，“获取当前位置与距离”只测量，“用当前位置到站”重新取位置后按 `LocationArrivalPolicy` 判定并调用正式 `TripService.reportArrival`；换站清理状态，重复点击不重复上报。Debug 构建另有明确标注的测试坐标（两站，50 米测试半径，见 `DebugArrivalTargets`），Release 不启用。
- 生产到站仍只接受 `coordinateStatus=VERIFIED` 的 `Place`：当前西湖 v2 两站经纬度、`coordinateSystem`、`triggerRadiusMeters` 均为空，`initialTriggerRadiusMeters=80` 且为 PROPOSED，按契约不能用于到站。因此生产 GPS 目前会提示“本站尚无已核实的 WGS84 坐标和到站半径”。
- B 待交付：两站经核实的经纬度、坐标系（WGS84；若为 GCJ02 请给出与 WGS84 的转换规则）、实测触发半径，并把 `coordinateStatus` 置为 VERIFIED 让 `ScenePackRepository` 填充 `Place`。任务说明提到 50 米，但当前场景建议值为 80 米，请确认最终半径；A 的判定代码无需再改。
- 地图：A 已在到站页接入系统地图 Intent（不接 SDK/Key）。当前两站 PENDING，按钮为“在地图中搜索站名”，发送 `geo:0,0?q=杭州 <站名>`；B 提供 VERIFIED 坐标后同一入口会发送精确 `geo:` 目标。应用内地图仍需地图供应商 SDK/Key，本轮不做；真机地图目标目视待验。

## 2026-12-11 A1-2 游客可选录音与素材读取语义（A → B）

- A 已交付：清河坊可选录音，和方言示范音完全分开。`MediaService.saveRecording(RecordingInput)` 现在可用：A 用 `MediaRecorder` 写入 `files/recordings/<uuid>.m4a`，再以自有 FileProvider `content://com.everlogue.app.photos/recordings/…` 登记为 `assetId` + `tripId` + `mediaType=RECORDING`（`allowStoryCardUse=false`）。提交仍先要求方言示范音播毕；有录音时发送 `DialectResult(phraseId, true, recordingAssetId)`，跳过或拒绝麦克风时 `recordingAssetId=null`，两种都能完成。
- 语义变化：`MediaAssetReader.findReadableAsset(assetId)` 原先在 A 的实现里只接受 `PHOTO`，现已改为“已登记且可读即返回”，不再按类型过滤；类型由调用方（B 的任务规则）继续按 `PHOTO` / `RECORDING` 校验。若 B 期望该读取入口自行限制类型，请告知，A 可改为返回类型或新增按类型查询；当前 `RegisteredMediaTaskRules` 的类型检查已覆盖。
- 设备记录（APK `7ABA09DF…A13C`）：江湖送信×湖光 `b6782198-951c-489e-a7d9-5bb693b34521` 完成 `ending_water_phrase_01`，事件含 `recordingAssetId=7069b31d-91aa-413e-be17-26606485fe22`（m4a 38,373 B，回听完成）；另一趟拒绝麦克风提示“未授予麦克风权限，可跳过录音继续完成。”后无录音完成。原先带录音提交报 `ASSET_UNAVAILABLE` 是 A 侧实现缺陷，已修复并复测。
- 另三趟 v2 `phrase_01`：故人重逢×湖光 `fa08a068…`→`ending_water_phrase_01`、江湖送信×柳影 `6e94bf39…`→`ending_willow_phrase_01`、江湖送信×湖光 `b6782198…`→`ending_water_phrase_01`，均带图卡并由图库打开。
- B 待交付不变：`phrase_02` 经核实原文、释义、语境与获许可音频（及正式 `phrase_01` 音频、旧行程映射）；建议 `DialectPhrase` 暴露 `audioRef` 或给出 `phraseId → 音频` 映射。
- 旧数据：未迁移 Room；v1 行程继续按绑定版本恢复，本轮新增记录不影响旧行程读取。

## 2026-12-11 A1-2 西湖 v2 双短句接线（A → B）

- A 已交付：新行程绑定 v2（根目录 `scene.json` 与两份剧本），旧行程按 `scenePackVersion` 从 `v1/` 读取（`VersionedScenePackRepository`）。清河坊页读取当前末站 `TaskDefinition.allowedPhraseIds` 与 `ScenePack.phraseDetails` 生成选项，显示 `displayName`、`verificationStatus`、`mandarinMeaning`、`dialectText` 与 `sourceGap`；不复制八组合规则。提交仍为 `TaskCommand(..., DialectResult(selectedPhraseId, true, null))`，结局与故事卡由 B 的 `endingBranches` / `StoryCardData` 决定。
- 播放与门禁：`phrase_01` 只有 Debug 提示音，标识“开发提示音（非正式方言）”；`phrase_02` 无音频，页面明确“暂无可用音频”，播放与确认不可用，不以点击写 `samplePlayed`。切换短句会取消当前播放门；迟到的播毕回调不会为新选项解锁。设备实测：播放 `phrase_01` 时切到 `phrase_02`，旧音结束后无“已播毕”，确认不推进。
- 设备记录（APK `E2C34166…4260`）：旧 v1 `dceef19b-f830-4f34-a9f7-c0803e4b445b` 单选项完成 `ending`；新 v2 `2a0bfdfe-51d2-4d09-bbed-1587ce8a8261`（故人重逢 × 柳影，photo `8557758c-5f7d-48b3-978a-f829213aa09a`）选 `phrase_01` 完成 `ending_willow_phrase_01`，故事卡 94,882 B。`phrase_02` 仅完成选择与门禁验证，没有结局。
- B 待交付：`phrase_02` 经核实的杭州话原文、释义、使用语境与获许可音频；正式 `phrase_01` 音频与旧行程映射规则。当前场景 JSON 有 `audioRef`（两项均为 null），但公共契约 `DialectPhrase` 未暴露该字段；建议 B 增加 `audioRef` 或给出 `phraseId → 音频资源` 映射，A 不再维护本地音源清单。
- 旧数据：v1 场景与 `demo-photo` 行程继续按原绑定内容恢复，本轮未迁移 Room；离线 v1 五组回归 PASS。

## 2026-12-11 A1-2 现场拍照（A → B）

- A 已交付：柳浪闻莺任务页增加“拍一张照片”，使用 `FileProvider`（authority `${applicationId}.photos`，路径 `files/captures/`）与 `ActivityResultContracts.TakePicture`。拍照结果经“取消/空文件/可导入”判断后，仍调用既有 `MediaService.importPhoto(PhotoInput(tripId, sourceRef))`：先解码校验，再生成 UUID `assetId`、绑定当前 `tripId`、`allowStoryCardUse=false`。拍照只暂存，游客仍要选 willow/water 并确认才提交任务。公共契约、Room 与样例无变化。
- 与 B 的接口边界：`sourceRef` 现在可能是 A 自有 provider 的 `content://com.everlogue.app.photos/photos/<uuid>.jpg`；该 URI 不需要 `takePersistableUriPermission`，跨进程重启后由 A 的私有文件保证可读。`MediaAssetReader.findReadableAsset(assetId)` 的语义不变（编号、`tripId`、`PHOTO`、可读性），B 的任务校验与故事卡查询无需改动；授权仍由 `setCardConsent` 单独更新。
- 设备记录（API 35 模拟器，`com.android.camera2`，APK SHA-256 `7E95DCD3…EE8B`）：故人重逢×柳影 `b37a2208-1662-4a73-9027-06f14d15eb7c`，asset `d3261170-b8da-4e6b-bd08-035fd53918db`（授权 true，图库打开带照片卡 `入景-b37a2208.png` 86,190 B）；故人重逢×湖光 `a2440b8a-3dda-4e16-b081-3773671e0b15`，asset `afda12d0-fcb3-4d43-8984-caf95bf99a65`（授权 false，文字卡 81,160 B）。两趟均 5 条事件、`phrase_01`、`samplePlayed=true`。
- 其他路径：取消拍照保留原 asset；禁用相机应用时提示启动失败且不产生素材；相机打开期间横屏重建后仍导入同一行程。空图片与“相机打开期间切换行程”只有代码/单测覆盖，未在设备注入。
- 旧数据：不迁移 Room，`demo-photo` 与 12/06 旧行保持原读取规则；12/09 遗留的 0 字节采集文件未被任何 asset 引用。
- 复核建议：B 保持 `findReadableAsset` 校验不变；若要复核拍照素材，需要 A 提供保留该设备数据的实例或导出登记记录，tripId/assetId 见上。

## 2026-12-11 AB0-1 · `ff1c18e` 合并版设备复验（A → B）

- A 已交付：detached worktree 检出 `ff1c18e`（工作树干净）构建 Debug APK，SHA-256 `E124922BA47F8C72D8BF40AA4746898252E57B5A7438106508C95973ACAF0EFB`（10,163,001 B）。`adb install -r` 保留数据安装，安装前后证书均为 `fa337eeb…`。设备为 API 35 `Android SDK built for x86_64` 模拟器，`-no-audio`。
- A 已执行：四趟均用正式 `TripService`、Room、内置 `v1` 内容、A 的 `TripPhotoStore`、Debug `demo_dialect_tone.wav`；每趟导出 PNG 并用系统图库 `com.android.gallery3d` 打开。读取入口为 `AppGraph.cards` / `TripViewModel.loadStoryCard`，与 `trips` 使用同一 `PersistedTripService`。

| 路线 | tripId | 已提交 assetId / 用图授权 | 结局节点与短句 | PNG |
|---|---|---|---|---|
| 故人重逢 × 柳影 | `5d99a4c0-205e-46d0-a466-8100b10859b8` | `38129fe6-8fa1-491d-96ba-c8510b4af093` / true | `ending`、`phrase_01`、`samplePlayed=true`、`recordingAssetId` 缺省；按柳影台词收束 | `入景-5d99a4c0 (3).png` 88,513 B（带照片） |
| 故人重逢 × 湖光 | `d6147d7b-f014-4ef5-a618-e758eb28a6db` | `a87716bb-0904-48c8-861a-6f7f3b579a70` / false | `ending`、`phrase_01`、`samplePlayed=true`；按湖光台词收束 | `入景-d6147d7b.png` 81,160 B（文字卡） |
| 江湖送信 × 柳影 | `51c52cd1-5ee7-4f3e-8f7d-4c6623444f0a` | `a9b55c21-4144-40a3-b8af-2f111363549c` / false | `ending`、`phrase_01`、`samplePlayed=true`；失败重试后确认 | `入景-51c52cd1.png` 79,092 B |
| 江湖送信 × 湖光 | `a078291e-af85-4875-95fd-7959f1c37c8e` | `1639d0fd-2d81-41db-b1cd-f55fa1f32e15` / false | `ending`、`phrase_01`、`samplePlayed=true`；连点去重 | `入景-a078291e.png` 79,105 B |

- B 复核入口：对上述四个 tripId 调 `observeTrip(tripId)`，预期 `COMPLETED`、两站均完成、`taskResults` 仅 photo 与 dialect 各一次、5 条事件；调 `readStoryCardData(tripId)` 核对 themeId、地点顺序、photoAssetId、sceneryTagId、phraseId、endingNodeId 与绑定 v1 剧本的按标签结局。照片归属用 `MediaAssetReader.findReadableAsset(assetId)` 核对，跨行程不可用。
- 授权与卡面：柳影趟首次导出时授权仍为关，得到文字卡；随后在结局页打开 Switch，`allowStoryCardUse=true`，重新导出带照片卡（88,513 B，与 12/06 同尺寸）。其余三趟保持关闭，均为文字卡。B 复核时以 `trip-photos.xml` 当前值为准。
- 附加记录：取消选图测试行程 `728968ff-6b32-4dcc-bca3-7d086f946893` 只到首站任务页，未产生素材与任务事件，可忽略；12/06 的四条新行程与旧记录未被改写（本轮重新打开过 `c445118f` 的结局页）。
- 设备实例说明：四趟运行在从既有 AVD 复制到工作区的临时模拟器实例上，验收后已清理，上述 tripId 是记录值而非当前可在线查询的库。B 若要做在线字段复核，需 A 在保留设备数据的实例上复跑；离线六组（含 v2 八组合）不受影响。
- 音频：本轮只验证 `MediaPlayer` 播毕回调与页面门禁（失败注入、离页、重试、连点），模拟器 `-no-audio`，未验证听感；正式短句与音频仍待 B 交付。

## 2026-12-08 · 西湖版本 2 与双短句结局

B 交付根目录西湖 `scene.json` 版本 2 和两份四结局备用剧本。坐标与坐标系仍待核实，公开 `Place` 定位字段为空；80 米初始半径是内容 JSON 中的开发建议。三位 NPC 的背景和性格均标记虚构。两项短句候选的释义、来源缺口和 PENDING 状态位于 `ScenePack.phraseDetails`，完整资料见样例目录 `CONTENT-SOURCES.md`。

`endingBranches` 按 `sceneryTagId` 和 `phraseId` 指向 `nodeId`，首站标签与末站短句都来自实际提交。`TripService` 的签名沿用当前实现，A 继续提交 `DialectResult(phraseId, true, recordingAssetId?)`。末站完成后从快照或 `StoryCardData` 读取对应结局和短句，页面无需拼接结局。B 校验组合覆盖、节点引用和后继门槛，八条服务路线含重建服务与故事卡查询均有验收。

当前 `AppGraph` 暂时读取 `v1/scene.json` 与 `v1` 的两主题剧本，以配合 A 现有单短句页。A 切换 v2 时需要在同一次接线中完成以下动作。

1. `AppGraph` 将内容资源读取路径切回根目录；`TripViewModel.prepare` 的新行程加载改为 `scenePackVersion=2`。旧行程继续使用绑定内容，恢复时查询场景版本 1 应从 `v1/scene.json` 读取，不能让 v2 替换旧数据。
2. `TripViewModel` 中 `allowedPhraseIds.singleOrNull()` 改为两项列表，页面显示候选名称、释义及待核实状态。切换短句时取消播放器与已有播毕状态，以新 phraseId 开始播放请求，只有当前选中项播毕才能提交。
3. `DemoDialectPlayer` 当前只支持 phrase_01。phrase_02 无正式音频，需补齐经许可本地音频映射后再开放真实听读。开发模式如使用普通话试音，应明显标为试音，分别绑定两种语义；服务验收的成功播放输入不能当作设备音频通过。
4. `StoryCardContent` 的 phrase_01 固定“开发提示音”映射需按绑定版本更新。v2 使用 B 返回的候选显示名和核验状态，v1 继续标为原开发提示音。PNG 重新检查照片授权，结局按 B 返回正文显示。

旧版场景与剧本备份在 `v1/`，旧 Room 事件缺 `endingBranches` 时保持单一结局，缺 taskIdsByStopId 时按原绑定场景重建。结局 ID 在新版为 ending_willow_phrase_01 等组合 ID，A 不应写死 ending。纯内存旧 DemoTrip 仅作为 v1 回归，当前页面通过正式 TripService 接线。数据库无需迁移，版本 1 的照片与短句记录不改写为版本 2。

联调固定一个标签先选招呼，再开新行程选告别。故人线应分别落在回信开头的招呼与信末再会，江湖线应分别落在会合开口与下回约定；两种标签还应各自保留柳岸或水面线索。两主题 × 两标签 × 两短句共八趟，逐趟检查 PNG 与完成快照一致。坐标与正式方言资料未核实，GPS 和正式音频设备验收仍待补。

更新日期：2026-12-08。本文供 A 接入 B 的游览流程时使用。公共签名以 `west-lake-team-specs-v0.1.1/docs/contracts.md` 为准，状态变化以 `docs/state-machine.md` 为准。B 每次修改影响 A 的接口、字段、状态或调用顺序时，应先更新本文，再交付改动。

## 2026-12-06 · B 对合并版本的验收复核

B 在 `a25a952` 核对合并应用与 A 交付 `0d74e5a` 一致。修正离线验收中仍期待原始 `phrase_01` 的显示断言，补查正式成果数据到 `StoryCardContent.fromData` 的转换，五组离线检查及现有七项 JVM 单测通过。A 已有设备记录在 ROADMAP 保留来源；本机缺少 A 的 SDK、APK 和模拟器，Android 构建停在 Wrapper 下载并中止，本轮未执行独立设备复验。

A 重新核验时使用合并版本构建 APK，保留数据安装并记录提交和 APK 哈希。用真实选图、本地 WAV 分别完成两主题 × 两标签四趟，至少一趟首站后强停重开，逐张导出 PNG 并在系统图库打开，再复查取消选图、播放失败和连续确认。正式方言素材仍按既定交接待补。P0 的当前结论与未验证项见 ROADMAP 顶部。

## 2026-12-06 AB0-1 · A 端设备结果与 B 复核（A → B）

- A 已交付：`dev-a-android@8172732` 加未暂存 A0-1～A0-3，在 API 35 `Android SDK built for x86_64` 模拟器以保留数据的 `adb install -r` 安装 SHA-256 `A0214BBB3EAAF94D260615206420CDD484E18330583C44AE4B1B69402AFF0825` 的 Debug APK。四趟均用正式 `TripService`、Room、内置剧本、A 的 `TripPhotoStore` 和 Debug `demo_dialect_tone.wav`；每趟导出 PNG 并由系统图库打开。模拟器 `-no-audio`，只证实播放完成回调和门禁，不证实听感。设备经过和文件名见 `ROADMAP.md`。
- B 接入点：`AppGraph.cards` 与 `trips` 使用同一 `PersistedTripService`；结局页 `TripViewModel.loadStoryCard(tripId)` 调用 `StoryCardDataReader.readStoryCardData(tripId)`，随后 A 以已提交 `photoAssetId` 调用 `TripPhotoStore.decodeForCard`，经 `MediaAssetReader.findReadableAsset` 检查 tripId、PHOTO、可读性和用图授权。A 无需新公共字段。本轮设备卡片来自该调用链，但未增加直接显示完整 `StoryCardData` 的调试页面；B 应独立复核精确返回值。

| 新行程 tripId | themeId / sceneryTagId | 已提交 photoAssetId / 故事卡授权 | 方言结果 / 结局 | PNG 文件名 |
|---|---|---|---|---|
| `eb2a7aaa-45ad-477c-b35c-cf56ba406f59` | `old_friend` / `willow` | `cf3d07b0-0e60-4155-b74e-3c94c76300d4` / true | `phrase_01`、`samplePlayed=true`、`recordingAssetId=null`；从柳影那段岸写回信 | `入景-eb2a7aaa.png`（有 `PHOTO A`） |
| `a85206ae-6752-4f9e-bf4a-db9b12e20eb5` | `old_friend` / `water` | `08695289-f082-4f59-9211-f456bd765724` / false | 同一占位短句，播毕；先给她看水面 | `入景-a85206ae.png`（文字卡） |
| `80636f3b-5366-46a5-a356-b080f307e4b6` | `jianghu_letter` / `willow` | `64b220c9-139d-4624-b290-b844eb42a506` / true | 同一占位短句，失败重试后播毕；先找垂枝再对岸边 | `入景-80636f3b.png`（有竖图） |
| `c445118f-30e9-4ca0-b631-9eb3bff26d7f` | `jianghu_letter` / `water` | `a7c394f0-c00d-4724-819d-56252b8a356c` / true | 同一占位短句，播毕；先看水面再沿岸线对图 | `入景-c445118f.png`（有 `PHOTO A`） |

- A 的设备及持久记录核对：第一趟柳浪闻莺提交后强停重开，仍为同一 tripId、assetId，清河坊待到站；第二趟取消选图后无新增有效素材；第三趟播放中离页及注入失败均未推进，重试播毕才可确认；第四趟两处确认连点后 Room 仍各只有一次任务提交。四趟均为 5 条事件（委托选择、两次到站、两次任务）；末站事件 `samplePlayed=true`，序列化未写 `recordingAssetId` 字段，客户端实际提交 null。照片的所属 tripId、类型 PHOTO、用途授权已由 A 的媒体记录逐条核对。以上为 A 端观察；请 B 用正式快照及成果查询复核，而非以 PNG 文案倒推任务状态。
- B 待复核：对表中四个 tripId 分别调用 `observeTrip(tripId)`，确认 `COMPLETED`、两站已完成、photo 和 dialect 结果各一次；调用 `readStoryCardData(tripId)`，核对 themeId、按柳浪闻莺 → 清河坊排序的地点、photoAssetId、sceneryTagId、phraseId、phraseDisplayName、endingNodeId 和绑定剧本的 endingText；查询前后 Room 事件数不变。通过 `MediaAssetReader.findReadableAsset(assetId)` 核对归属，其他 tripId 的照片不能用于本趟卡片。正式音频短句及旧 `phrase_01` 映射仍待 B 交付，本轮真实 AI 未接入。
- 旧数据单独复核：安装前 Room 的 20 条记录中，A 抽取 `669c4a30-2766-4db4-9b30-7d8e182a0762`（故人柳影，旧 `demo-photo`，旧 URI 可读但无用途授权，文字卡）、`4ea10c7f-6a58-489c-991d-f953b22f0a40`（故人湖光，文字卡）、`d2cb04dc-124e-45b6-bbc3-4cfa2670dbbf`（江湖柳影，文字卡）、`cdbf7d07-f771-419e-8083-aafaad6e02a8`（江湖湖光，授权照片预览）。A 在不清数据的安装后，逐个把 Debug 会话指向该 tripId、重开 App，均看到原主题、完成结局和故事卡预览；最后恢复当前会话。B 需按已绑定旧剧本重放，复核 `readStoryCardData` 对这四条的结果、旧 photoAssetId 不被重登记、旧 `phrase_01` 不误称正式方言。此检查独立于本轮新建行程的强停恢复。
- 环境与复查：A 的 Gradle Debug、Release Kotlin 和 7 项 JVM 测试已在整合版通过，四趟共用上述 APK。B 的 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 本轮实际执行仍在编译前报 `Set -KotlinHome to the Kotlin compiler distribution directory.`，尚无脚本 PASS；B 在有独立 Kotlin 编译器发行目录时传 `-KotlinHome` 重跑五组检查。手机端按四种主题×标签完成任务并导出，特别检查第二趟取消选图、第三趟离页重播和失败重试、第四趟重复确认；PNG 用系统图库打开。真机声音和现场 GPS 仍未测。

## 2026-12-06 A0-3 故事卡查询接线（A → B）

- B 已交付与接入点：本地对齐的 B0-3 `PersistedTripService` 实现 `StoryCardDataReader.readStoryCardData(tripId)`；它从已完成的持久行程及绑定剧本返回 `StoryCardData`，包含 themeId、地点顺序、已提交 photoAssetId / sceneryTagId / phraseId、可选 phraseDisplayName、endingNodeId / endingText，不重新生成剧本。A 在 `AppGraph.cards` 装配与 `trips` 同一个实例，`TripViewModel.loadStoryCard` 按 tripId 查询，页面已停止用快照临时拼故事卡；进度及 NPC 仍由正式 `TripService.observeTrip` 的快照显示。
- A 已交付：`StoryCardContent.fromData` 组装显示字段；旧 `phrase_01` 统一显示“开发提示音（非正式方言）”。预览与每次保存共用 `StoryCardRenderer`，根据已提交 assetId 调用 `TripPhotoStore.decodeForCard`，其中重新执行 `MediaAssetReader.findReadableAsset`，校验当前 tripId、PHOTO、可读及 `allowStoryCardUse`。授权撤回或文件丢失时退回文字卡，保存失败不重提末站任务，可再次用系统 `CreateDocument` 保存。横竖照片保留比例，按 EXIF 朝向读取；结局文字按行换行并可增加卡片高度。
- B 后续依赖与旧数据：B 继续保证 `readStoryCardData` 对旧行程返回历史 photoAssetId 和绑定剧本结局，对未完成行程返回 `INVALID_STATE`；当前接口字段已足够，A0-3 不需新增公共字段、样例 JSON 或 Room 迁移。旧 `demo-photo/<tripId>` 即使有 URI 映射，也没有明确故事卡用途授权，A 仍显示文字卡。正式短句、获许可音频及 `phrase_01` 版本处理仍按 A0-2 交接；真实 AI 本轮不接入。
- 联调复查：完成一趟后允许用图，结局预览和 PNG 应显示同一张本趟照片、标签、地点和结局；另一趟选图但拒绝用图，PNG 应为文字卡。结局页取消系统保存仍可再保存；撤回授权或源图失效时预览与新导出都应退回文字卡，已导出文件不改。A 的 API 35 模拟器及 7 项 JVM 测试结果见 ROADMAP；B 离线脚本本机因 KotlinHome 缺失停在编译前。AB0-1 四趟联合验收等整合后执行。

## 2026-12-05 A0-2 播放完成约束与 B0-2 对接（A → B）

- B 已交付：`origin/main@8172732` 包含 B0-2 `42f5871` 及四分支修正 `7c5a3ee`。`PersistedTripService` 仍是 `AppGraph` 中的正式 `TripService`，并提供 `StoryCardDataReader.readStoryCardData(tripId)`；内置剧本已覆盖两主题 × 两标签的摊主对白与结局，第一站到站需已接受委托。A 已将这些团队文件按原样取入本地工作区，没有合并 main。`StoryCardDataReader` 已可供 A 的故事卡后续接线；当前结局仍按 `TripSnapshot.activeDialogue` 展示，素材按已提交 taskResult 查找并由 A 的 `MediaAssetReader` 复核。
- A 已交付：柳浪闻莺继续使用 A0-1 登记的真实 assetId 提交 `PhotoResult`；清河坊从绑定 `ScenePack` 的末站 `TaskDefinition.allowedPhraseIds` 读取短句 ID。`TripPhotoStore.playDialectSample(phraseId)` 暂由 Debug `DemoDialectPlayer` 播放 `demo_dialect_tone.wav`，只有当前 tripId、stopId、phraseId、播放请求 ID 的 `MediaPlayer` 播毕结果才解锁 `TripViewModel.submitDialect`。该方法仍调用正式 `TripService.submitTaskResult(TaskCommand(..., DialectResult(phraseId, true, null)))`，不以按钮模拟播放结果。播放中暂停、离页、失败、过期回调均不提交；Debug 故障注入可测一次失败后重试。页面明显标注“开发样例”。
- B 待交付：可正式使用的短句 ID、文字、音频文件及使用许可，`phraseId → 本地音频` 映射和旧 `phrase_01` 行程恢复规则。目前团队场景仅有 `phrase_01` / “联调占位短句”，没有正式音频；A 没有假定新 ID，也没有调整公共契约、样例字段或 Room 旧数据。B 交付时维护场景 `dialectPhrases`、任务 `allowedPhraseIds`、剧本引用及旧行程绑定版本的一致性；A 在 `DemoDialectPlayer` 的资源定位和页面短句显示处替换 Debug 提示音，保留播放门与正式提交调用顺序。
- 联调复查：用本工作区 Debug APK 分别跑故人重逢/江湖送信 × 柳影/湖光，第一站登记照片并提交真实 assetId，清河坊核对相应摊主对白；未播放及播放中确认不可用，离页返回要重播，注入一次失败后可重试，播毕再确认进入对应结局。第一站后 force-stop 不清数据重开，应保留 tripId、assetId 和第二站进度。API 35 模拟器四趟及中断/重试已通过，声音输出未测；B 的离线脚本本机因缺 KotlinHome 未跑到验收逻辑，Gradle JVM 测试和 Debug/Release Kotlin 构建已通过。详见 ROADMAP.md。

## 2026-12-05 A0-1 照片素材接线（A → B）

- 对齐基线：`origin/main` 已合入 B 的 `4c301c2`（A0-0）；A 在本地工作区取回该提交的媒体契约和任务规则，未合并 main、未提交。公共入口为 `MediaService.importPhoto(PhotoInput(tripId, sourceRef))`、`setCardConsent(assetId, allowed)` 和 `MediaAssetReader.findReadableAsset(assetId)`；`MediaAsset` 含 assetId、tripId、mediaType、allowStoryCardUse。公共字段和样例 JSON 本轮无新增。
- A 已交付：`TripPhotoStore` 同时实现媒体服务与只读查询，登记 UUID、行程归属、系统选图 URI 和默认 `false` 的用途授权；选图成功并校验可解码后原子切换本趟待确认引用。`TripViewModel.submitPhoto` 将真实 assetId 与标签交给 B 的 `TripService.submitTaskResult`。`MainActivity` 的缩略图、授权开关、故事卡预览和 PNG 导出按已提交素材重新核对授权、归属与可读性。`AppGraph` 的正式及内置备用服务装配都用同一 `MediaAssetReader`。
- B 已交付及接入点：B 的 `PersistedTripService(store, scene, scripts, mediaAssets = reader, stories = ...)` 在新提交时查 `findReadableAsset`，拒绝未知、跨行程、非 PHOTO 和不可读素材；历史事件重放不重新要求源文件。B 后续保持此校验语义，提供正式内容与旧行程处理所需的版本资料。A 的 `playDialectSample`、`saveRecording` 在本轮媒体实现中返回 `SERVICE_UNAVAILABLE`，现有清河坊 Debug 本地播放器单独工作，录音暂不接入。
- 旧数据：既有 `demo-photo/<tripId>` 只由 B 的已保存任务事件恢复；A 仅在该编号与旧 tripId 对应且旧 URI 可读取时提示映射存在。旧记录没有明确故事卡用途授权，因此预览和重新导出的 PNG 使用文字版；旧编号不会被登记成新素材。新行程按真实 assetId 规则执行，不迁移 Room 事件或剧本 JSON。
- 联调复查：在 Debug 版开始新行程，柳浪闻莺取消选图应留在任务页；选图未选标签不能提交。选有效图并保持授权关闭仍可提交标签，清河坊完成后导出文字卡；另一趟同意授权应在预览和 PNG 中显示照片。强制停止并重开检查同一 tripId、assetId 与授权。跨行程、类型错误和不可读素材须返回 `ASSET_UNAVAILABLE`，当前站保持 `IN_PROGRESS`。真实 AI 本轮不接入。

## 2026-12-05 本地音频联调交接（A → B）

- A 已交付：清河坊页面调用 A 端 `DemoDialectPlayer` 播放 `app/src/debug/assets/demo_dialect_tone.wav`；只有 `MediaPlayer` 播毕回调后才能确认并经 `TripViewModel.submit` 调用 B 的 `TripService.submitTaskResult`，提交 `DialectResult("phrase_01", true)`。失败可重试，提示音明确标为联调素材；未请求麦克风权限。
- B 需交付：核实正式短句的 `phraseId`、文字内容、音频来源与使用许可，维护场景 `dialectPhrases` 及任务 `allowedPhraseIds` 的一致性，并约定 `phraseId` 到本地音频的映射。当前 `phrase_01` 是旧样例占位 ID；修改 ID 时须同步场景、剧本、任务规则和旧行程恢复策略。
- A 接入点：替换 `app/src/main/java/com/everlogue/app/media/DemoDialectPlayer.kt` 的占位资源定位及 `MainActivity.kt` 方言任务调用；保留播毕后才能提交的语义，正式媒体资源和映射不要放在 Debug 占位目录。旧 Room 行程结果与剧本仍按原 ID 恢复，需 B 确认正式内容与旧 ID 的兼容处理。
- 联调验收：选任一内置主题，经柳浪闻莺提交 `willow` 或 `water`，到清河坊；播放前与播放中确认按钮不可用，音频播毕后启用，播放失败可重试，确认后 `TripSnapshot.tripStatus` 为 `COMPLETED`。再重开 App 检查原行程恢复。真实 AI 服务本轮不接入。

## 2026-12-05 · 故事卡只读成果数据

B 的 `PersistedTripService` 同时实现 `TripService` 和 `StoryCardDataReader`。A 在 `AppGraph` 中用已装配的同一个 `PersistedTripService` 实例作为读取器传给 `StoryCardService`。结局页传当前快照的 `tripId`。生成、预览和重新导出均按该 ID 读取成果、复核照片、再渲染。页面继续调用服务与观察快照，Room DAO 和存储实现留在 B。

`StoryCardData` 返回该次的主题 ID、有序地点和显示名、已提交的照片编号及景物标签、短句 ID 及可选显示名、结局 ID 和绑定剧本的结局文字。`phrase_01` 的显示名仍是联调占位。A 可用已有主题和景物标签显示映射。`INVALID_STATE` 表示行程未完成，`NOT_FOUND` 表示无此记录，`STORAGE_FAILURE` 表示读取失败或记录损坏。

```kotlin
import everlogue.contracts.MediaAssetReader
import everlogue.contracts.Outcome
import everlogue.contracts.StoryCardData
import everlogue.contracts.StoryCardDataReader

suspend fun <T> prepareStoryCard(
    tripId: String,
    trips: StoryCardDataReader,
    media: MediaAssetReader,
    render: suspend (data: StoryCardData, readablePhotoId: String?) -> Outcome<T>,
): Outcome<T> {
    val data = when (val result = trips.readStoryCardData(tripId)) {
        is Outcome.Success -> result.value
        is Outcome.Failure -> return result
    }
    val photoId = when (val result = media.findReadableAsset(data.photoAssetId)) {
        is Outcome.Success -> result.value.takeIf {
            it.assetId == data.photoAssetId && it.tripId == data.tripId &&
                it.mediaType == "PHOTO" && it.allowStoryCardUse
        }?.assetId
        is Outcome.Failure -> null
    }
    return render(data, photoId)
}
```

`render` 由 A 调用自己的媒体读取与绘制实现。当收到空照片编号或实际解码失败时，使用文字版式，仍显示原景物标签、短句和结局。旧行程里的 `demo-photo/<tripId>`、已删除的源文件、失效的读取权限或已撤销的展示授权，都保留原历史引用，不补用该行程后来选过的其他照片。早期纯内存演示没有 Room 记录时返回 `NOT_FOUND`。如果存档缺少必需的照片任务事件，无法确认该行程已完成，读取报告存档错误。

联调时在同一安装中完成故人重逢柳影与江湖送信湖光两趟，来回读取两个 `tripId`，逐条核对主题、地点顺序、照片编号、标签和师傅结局。再撤销一张照片的故事卡授权或删除源文件，重新生成应得到文字版式，原行程的成果数据保持原样。离线验收用同一存储检查四条新路线和四条旧路线，媒体授权和 PNG 渲染由 A 做设备验收。

## 2026-12-05 · P0 离线顺序与事务恢复

B 在 `TripService` 增加首站到站的接受委托门槛，并将 `endingNodeId` 随清河坊有效任务提交一起写入现有 Room 事件。A 沿用 `startTrip` → `selectChoice(accept)` → `reportArrival` → 首站 `submitTaskResult` → `reportArrival` → 末站 `submitTaskResult`。提前调用返回 `INVALID_STATE`，继续依据 `observeTrip` 的原进度渲染。遇到 `STORAGE_FAILURE`，同一输入沿用原 tripId 与命令 ID 重试；更改照片、标签等载荷时使用新命令 ID，已提交结果保持锁定。

A 继续在开始成功后保存 `tripId`，进程重启订阅该 ID。旧行程已保存的首站到站照常重放，停在开场的仍需接受委托。旧结局从绑定剧本恢复，无需清除应用数据或迁移 Room。离线验收使用事务存储替身模拟提交失败；设备联调时在首站提交后执行 `adb shell am force-stop com.everlogue.app` 并从桌面重开，确认仍在原行程清河坊，随后完成并再次重开核对原结局。

## 2026-12-05 · P0 内置基准剧本落地

B 已把 [STORY-DESIGN.md](STORY-DESIGN.md) 的完整委托、花匠引导、摊主分支和四条师傅回话写入 `old_friend.json` 和 `jianghu_letter.json`。两份剧本保留原 `scriptId`、节点 ID 和任务 ID。`endingTextBySceneryTagId` 由 B 在末站有效提交后按 `photo_01` 的已保存标签选取。旧绑定剧本缺少此字段时继续显示原 `ending.text`，升级保留同一个 tripId 即可读取旧记录。

- **AppGraph 与页面。** 现有 Debug 素材目录已打包这两份 JSON，`AppGraph` 默认使用内置剧本。沿用 `startTrip` → 接受委托 → 两站 `reportArrival` 与任务提交的调用顺序。`MainActivity` 继续显示 `activeDialogue.text` 并保留正文换行。`endingNodeId` 仍为 `ending`，A 无须解析新增字段或按标签拼接结局。
- **故事卡。** `StoryCardContent` 继续从完成快照读取 `photo_01` 的标签、`dialect_01` 的短句 ID 和 `activeDialogue.text`。同一行程的结局页和故事卡应显示同一句师傅回话。手机联调时请检查较长的故人柳影回话在带照片 PNG 上的换行与页脚间距；照片的素材级授权与读取仍按本文件的媒体交接接入。
- **本地音频。** 当前清河坊仍显示「模拟播放完成」，只能用于 Debug 走读。`phrase_01` 的真实音频与正式方言字词待核实。真实模式接入时以 `MediaService.playDialectSample` 播毕作为 `samplePlayed=true` 的依据，播放失败或中断时保持待确认，录音继续可空。
- **验收。** 每条路线开始一趟新行程，按两次演示到站、提交所选景物、模拟播放与确认、查看结局和故事卡走完两主题 × 两标签。故人柳影应从旧岸写回信，故人湖光应先说今天的水面。江湖柳影应先找垂枝再对岸边，江湖湖光应先辨水面再沿岸线对图。至少一趟在首站提交后强制停止并保留数据重开，核对主题、标签和第二站对白。覆盖安装前若已有旧行程，先恢复它并核对原对白，再开新行程检查更新稿。

## 2026-12-05 · P0 基准剧本显示与交互

B 在设计稿轮交付了两套走读稿和四条摊主分支。内置剧本已按上节落地。`phrase_01` 的原句和获准使用的本地音频待 B 核实后交给 A。下表保留页面和媒体的接线约定。

| A 的接入点 | 需要配合的行为 |
| --- | --- |
| `MainActivity` · 主题和路线确认 | 显示画坊学徒身份、所选主题、柳浪闻莺 → 清河坊及「虚构故事 · 西湖实景」。内置剧本提示和演示到站状态沿用已有入口，演示体验有清楚标识。 |
| `MainActivity` / `TripViewModel` · 师傅和到站对白 | 用 `activeDialogue.npcId` 识别说话人，以 `activeDialogue.text` 原样渲染正文和换行。`accept` 显示「接受委托」，随后显示下一站。花匠只在柳浪闻莺到站后出现，摊主在清河坊到站后随快照更新，页面无需根据标签改写台词。窄屏可滚动阅读，任务按钮放在对白下方。 |
| `TripViewModel` / media · 照片任务 | 到达首站后展示选图、预览和柳影/湖光，采用本文件媒体登记方案。真实任务的「确认照片与景物」依赖当前行程可读 `assetId` 和选定标签，游客明确确认才提交。演示占位与真实素材分别标识。恢复后以快照的目标站和已提交标签为准。 |
| `MainActivity` / media · 短句任务 | 摊主对白下展示一张 `phrase_01` 短句卡。核实后展示正文和普通话释义，联调试音要标明普通话。播放、播毕后确认、失败后重试均走各自入口，无录音也可完成。缺可用音频时提示并维持待完成，已标识的模拟演示按现有模式处理。 |
| `StoryCardContent` / recap · 结局与成果 | 末站提交成功直接展示 `COMPLETED` 快照里的师傅回话，无需增加跳转或返回画坊。卡面使用已提交的景物标签和可读的短句标签，保留文字版式。照片按当前授权和可用性读取，预览与导出一致。 |

联调按 `startTrip` → 接受委托 → 柳浪闻莺 `reportArrival` → `PhotoResult` → 清河坊 `reportArrival` → `DialectResult` → 完成快照及故事卡走通。固定故人重逢改柳影/湖光，应看到摊主分别谈旧景和今日所见。固定柳影改为江湖送信，应看到辨认垂枝及岸边的提示和师傅封信。再覆盖江湖湖光、首站后重开恢复、本地播放失败或未播毕、无录音确认与无授权文字卡。四条路径的预期对白见设计稿分支表。

旧行程继续使用已绑定的剧本与原有素材规则。P0 用每主题一个 `ending`，A 从完成快照显示 B 已按标签选定的回话及该次标签。

## 2026-12-05 · P0 媒体登记与任务校验

当前 Android 的 `AppGraph` 已装配 `RoomTripStore` 与 `PersistedTripService`。`TripPhotoStore` 以 `tripId` 保存选图 URI 和持久读权限，页面用 `demo-photo/<tripId>` 提交首站，故事卡按 `tripId` 读取照片。下文 2026-11-29 的条目保留为历史记录，P0 媒体接线以本节为准。

| 负责人 | 交付和接入点 |
|---|---|
| B | 补齐 `everlogue.contracts.MediaService` 的四个既定方法及 `PhotoInput`、`RecordingInput` 类型。新增只读 `MediaAssetReader.findReadableAsset`。`PersistedTripService` 新构造入口接收 `mediaAssets`，按当前 tripId 装配 `TaskRules` 并核对素材编号、归属、类型及可读性。原演示构造入口仍可编译。 |
| A · `TripPhotoStore` / media | 实现同一个持久化素材库上的 `MediaService` 和 `MediaAssetReader`。选图或录音保存时生成稳定 `assetId`，以 `assetId` 为键保存 `tripId`、`PHOTO` / `RECORDING`、位置和默认 `false` 的故事卡授权。先取得持久读取位置并确认可读，再提交素材登记；替换时生成新编号。A 可保留 `tripId` 到待确认素材的索引以恢复预览。`findReadableAsset` 查登记并探测位置可读，返回元数据；只做短时读取，不回调 TripService。 |
| A · `AppGraph` | 两处 `PersistedTripService` 装配共用 A 的只读读取器。切换真实媒体时用 `mediaAssets = reader` 替换 `FixtureTaskRules` 的编号前缀判断和 `ownsPhoto` 谓词；剧本用 `ValidatingStoryService(null, scripts)`。演示到站来源可以继续使用 `DEMO`。 |
| A · `TripViewModel` / `MainActivity` | 通过 `importPhoto` 暂存所选素材。游客确认后从当前快照取 `tripId`、`stopId`、`taskId`，提交登记返回的 `assetId` 和游客选择的标签。同一载荷重试沿用 commandId，改图或改标签后使用新的 commandId。真实媒体模式下，未登记照片或素材不可读时允许重选，确认保持禁用或显示 `ASSET_UNAVAILABLE`。清河坊调用 `playDialectSample` 播放本地音频，播毕后允许提交，游客不录音时传 `null`。 |
| A · recap | 从完成快照的 `taskResults[photoTaskId]` 取 `PhotoResult.assetId`，使用 A 的素材库重新检查归属、可读性和 `allowStoryCardUse`。预览、导出都执行检查，授权变化后重新生成预览，文件或授权不可用时生成文字卡。游客同意时调用 `setCardConsent`。 |

### 调用示例

`contentUri` 可传系统选图结果的 `uri.toString()`。选图和确认在不同的交互事件中调用。`commandId` 由调用方生成，并为同一载荷保留到重试完成。

```kotlin
import everlogue.contracts.*
import everlogue.trip.PersistedTripService
import everlogue.trip.TripStore
import everlogue.trip.ValidatingStoryService

fun assembleTripService(
    store: TripStore,
    scene: String,
    scripts: Map<String, String>,
    reader: MediaAssetReader,
): TripService = PersistedTripService(
    store, scene, scripts, mediaAssets = reader,
    stories = ValidatingStoryService(null, scripts),
)

suspend fun stagePhoto(
    media: MediaService, trip: TripSnapshot, contentUri: String,
): Outcome<MediaAsset> = media.importPhoto(PhotoInput(trip.tripId, contentUri))

suspend fun confirmPhoto(
    trips: TripService,
    trip: TripSnapshot,
    photo: MediaAsset,
    sceneryTagId: String,
    commandId: String,
): Outcome<TripSnapshot> {
    val stop = trip.routePlan.stops.singleOrNull { it.stopId == trip.currentStopId }
        ?: return Outcome.Failure(ErrorCode.INVALID_STATE)
    if (photo.tripId != trip.tripId) return Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
    return trips.submitTaskResult(TaskCommand(
        commandId, trip.tripId, stop.stopId, stop.taskId,
        PhotoResult(photo.assetId, sceneryTagId),
    ))
}
```

可执行的 Kotlin 示例在 [`tools/acceptance/MediaAcceptance.kt`](tools/acceptance/MediaAcceptance.kt)。它以同一个内存素材库实现 A 的两个接口，并调用 B 的真实持久化服务，游览事务使用内存替身。

### 切换与旧行程

1. A 完成真实素材登记、读取与故事卡授权检查后，在同一次 Android 接线中切换 AppGraph、首站确认入口和故事卡的读取键。真实模式提交由登记返回的 `assetId`；现有演示模式可以单独保留，继续走原演示构造入口。
2. 已提交的 `demo-photo/<tripId>` 和真实编号均按历史事件恢复。B 在恢复时不重新核对历史素材。旧 `TripPhotoStore` 里的按行程 URI 没有素材级授权，也无法证明是原任务确认的照片，因此旧演示记录在真实模式下生成文字卡。此前尚未确认的行程可重新选图登记；如复用旧 URI，A 须重新检查可读性并经游客确认，授权仍默认关闭。无需改写 Room 记录或提升样例版本。
3. A 联调时用内置剧本分别走一趟柳影和湖光。选图后缩略图可见、任务尚未推进；确认后到清河坊，强制停止并保留数据重开。确认清河坊对白仍匹配标签，音频完整播毕前提交禁用。再检查无录音也能完成。授权后重新预览和导出的 PNG 有本次照片，撤销授权或删除源文件后重新渲染变为文字卡。另用一条旧演示记录覆盖安装检查行程恢复和文字卡。
4. B 在仓库根目录运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，预期五组 `PASS`。媒体验收覆盖跨行程、错类型、不可读、旧编号恢复，以及历史素材失效后重放。Android 构建及上述设备操作随 A 的真实实现联调。

## 当前交付状态

- 2026-11-29 本轮在 `StoryScript` 增加可选 `taskIdsByStopId`，由 B 在解析已绑定内容包时校验并填充。`getDialogue` 只接受首站 `taskId` 下的 `PhotoResult`、末站 `taskId` 下的 `DialectResult`；错误键、缺失或歧义分支返回 `INVALID_SCRIPT`。两份西湖样例已同步。旧剧本 JSON 缺失此字段时，B 从该游览绑定的场景版本重建，无需 A 迁移旧记录。

- B 分支已有 `everlogue.contracts` 类型与 `TripService`、`StoryService`、`TaskRules`、`ScenePackRepository` 接口。
- `FixtureTripService` 用西湖样例和备用剧本完成离线流程。`PersistedTripService` 与 `RoomTripStore` 已写入 B 工作区，尚未完成 Android 构建和真机落盘验证。
- 在线剧本客户端及校验器已写入 B 工作区，使用替身通过离线验收，真实模型服务未验证。
- A 当前 `AppGraph` 已装配 B 的 `PersistedTripService`、`RoomTripStore` 与内置剧本；`TripViewModel` 读取 `TripSnapshot` 并调用公共 `TripService`。`DemoTrip` 仅留作历史回归测试。真实模型网关、正式方言音频与素材归属服务仍待接入。

## A 调用 B 的边界

| A 负责的动作 | 调用 B 的入口 | A 应读取的结果 |
|---|---|---|
| 确认身份、主题和路线 | `TripService.startTrip(StartTripCommand)` | `TripSnapshot` 中的开场对白、`tripId`、当前目标站 |
| 显示或恢复行程 | `TripService.observeTrip(tripId)` | 持久化快照中的 `tripStatus`、`currentStopId`、`activeDialogue`、站点和任务状态 |
| GPS、手动、演示到站 | `TripService.reportArrival(ArrivalCommand)` | 同一到站入口返回当前站的对白或错误码；三种来源仅改变 `arrivalSource` |
| 游客确认对白选项 | `TripService.selectChoice(ChoiceCommand)` | 新节点和可操作状态；任务节点仍须完成真实任务 |
| 照片与景物标签确认 | `TripService.submitTaskResult(TaskCommand)`，结果为 `PhotoResult(assetId, sceneryTagId)` | 第一站完成，目标变为清河坊；照片先由 A 的 media 模块保存并取得 assetId |
| 方言示范播放完成并确认 | `TripService.submitTaskResult(TaskCommand)`，结果为 `DialectResult(phraseId, true, recordingAssetId?)` | 第二站完成，`endingNodeId` 和 `COMPLETED` 已保存；录音可为空 |
| 生成故事卡 | A 的 `StoryCardService.generateStoryCard(tripId)` | 从已完成的游览记录读取主题、结局和任务结果；素材授权在生成时重新检查 |

跨模块传稳定 ID 和契约对象。A 的页面向 ViewModel 发动作并观察快照。游览进度由 B 的 `TripService` 写入，页面不直接写 B 的 Room DAO 或改快照。

## 接入时需要对齐的事项

1. **实例创建**：在 A 的 `AppGraph` 中创建或注入 `RoomTripStore`、内容包读取器、`StoryService`、`TaskRules` 和 `PersistedTripService`。使用本次 `tripId` 绑定内容包版本与剧本。演示到站可使用备用剧本。
   当前 `AppGraph` 已将这些依赖和 A 的 `MediaAssetReader` 交给 `TripViewModel` 使用，Debug 演示到站继续走相同的 `TripService`。
2. **媒体归属**：A 的 media 模块负责照片和可选录音的持久化、归属及成果授权。传给 B 的 `assetId` 必须属于当前 `tripId`。未取得有效素材时不要提交 `PhotoResult`。
3. **播放完成**：点击播放按钮不等于播毕。A 仅在示范音频完成回调后允许以 `samplePlayed=true` 提交方言结果；播放失败时提供重试。
4. **错误处理**：一次性调用返回 `Outcome.Success` 或 `Outcome.Failure(code)`。A 按错误码提示并允许重试，不凭按钮点击自行推进剧情。重复点击使用稳定 `commandId` 重试；新动作使用新 ID。
   如果 A 直接调用 `StoryService.getDialogue`，必须传当前快照的 `currentNodeId`、按发生顺序保存的 `selectedChoiceIds`，以及以真实 `taskId` 为键的 `taskResults`。不要以 `stopId` 或界面标签作结果键；`INVALID_SCRIPT` 表示上下文与绑定剧本不匹配，应停止推进并提示恢复或排查。
5. **恢复**：保存或查询正在进行的 `tripId`。重开 App 后订阅原行程，显示已保存的剧本、标签、站点与结局。不要在恢复时重新生成剧本或创建新行程。
6. **在线模型**：若 A 接入 HTTP 客户端，Android Manifest 需配置网络权限；地址与凭据由运行环境提供。无网络时使用同主题备用剧本。正式上线前核对模型服务的真实响应格式。
7. **依赖和构建**：Room、Kotlin kapt 与 Gradle 修改涉及双方共用的 `app/build.gradle.kts`。合并时检查依赖冲突，并实际运行 Android 编译。
   本轮没有调整依赖版本。A 已在 JDK 17、SDK 35 上运行 Wrapper 的 Debug 构建与 JVM 测试，结果为 `BUILD SUCCESSFUL`；真机仍待验收。

## 联调验收

用 `west-lake-team-specs-v0.1.1/fixtures/west_lake` 中的样例，按以下顺序检查：

1. `old_friend` 开始游览，看到师傅开场；提前到清河坊时进度不变。
2. DEMO 到柳浪闻莺，看到花匠；提交照片 `asset_01` 和 `willow`，当前目标变为 `stop_hefang`。
3. 关闭并重开 App，恢复相同 `tripId`；DEMO 到清河坊，摊主对白提到柳影。另开一趟改选 `water`，对白应改为湖光。
4. 示范音频真正播毕后提交 `DialectResult(phrase_01, true, null)`，看到结局与 `COMPLETED`。无录音也应完成。
5. 重复到站和重复任务提交不会产生第二条有效记录。拒绝定位可手动到站；播放失败时不能提交 `samplePlayed=true`。

B 的离线检查命令是在仓库根目录运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，预期输出四行 `PASS`。该结果只验证 Kotlin 样例流程。A 接入后还需验证 Android 构建、模拟器或真机操作、Room 实际落盘和权限流程。

## 后续变更如何交接

B 每次交付影响 A 的改动时，在本文件补充改动日期、改变的公共类型或入口、A 必须调整的调用点、旧存档处理、验收步骤及实际验证结果，并同步更新根目录 `CHANGELOG.md`。A 在接入时以当前代码和契约为准，发现冲突时双方先确定字段与状态语义，再同步修改样例和调用方。


## 2026-12-09 · A 路线接线交付给 B 复核

- A 交付：RouteService/RouteRequest 缺失类型、DefaultRouteService、前台系统定位共享、WGS84/GCJ02 距离转换、精度/漂移过滤、地图与路线列表、开始前起终点编辑。两站始终按内容包顺序保留。三种来源均调用现有 TripService.reportArrival；未改 B 的 trip、task、story、Room 实现，继续内置 v1 剧本和本地提示音，v2 双短句接线仍按上文独立处理。
- 接入顺序：loadScenePack → planRoute → 游客确认 → startTrip；observeTrip 的当前目标和状态决定 observeArrivals 的订阅。候选需校验当前 tripId/stopId 后统一上报。切站、离页、完成释放旧订阅；前台定位需用户明确启用。
- B 依赖与交付：现有 Place 空坐标继续禁止 GPS 候选；B 后续提供已核实经纬度、坐标系和触发半径即可，不应为测试给生产样例补假坐标。50 米是 A 可配置默认值，显式半径优先，仍需实地校准。
- 公共字符串补充：startPoint/endPoint 接受地点 ID 或 wgs84:纬度,经度；后者仅是起终点，不能代替 stops。B 既有持久化会原样保存字符串，无表迁移；请复核自选起终点开始、强停、恢复后的路线原值。旧行程继续使用已绑定版本与原路线，不重算时长。
- 联调：默认路线显示柳浪闻莺 → 清河坊、起终点、步行约 20 / 总计约 45 分钟参考值；起点选清河坊、终点选柳浪闻莺均拒绝并保留原路线；自选有效坐标可开始且两站不变。缺地图配置、拒权、定位关闭时手动入口可用。首站任务完成前不可到末站，完成后仅观察末站；离页和完成后无 listener。模拟输入、模拟器定位与实地定位的实际结果在本轮 CHANGELOG 及 ROADMAP 单独记录。


本轮验收结果：Debug/Release Kotlin 与 16 项 JVM 单测通过，B 离线六组 PASS；API 37 独立安装验证列表/时长、倒序拒绝、拒权与定位关闭回退、手动 reportArrival，模拟坐标显示及 Home 后注销定位。实地 GPS 与真实地图 Key/联网道路未验证；切站/完成注销只做合成流测试。完整命令和原数据保护方式见 CHANGELOG、tools/ROUTE-CHECKS.md。后续 B 提供正式坐标后双方另做实地校准。


## 2026-12-09 · A 现场拍照、v2 双短句与自愿录音（本轮）

A 已接入：现场拍照和相册统一 importPhoto，复制并校验到私有文件后登记；两条普通话开发试音分别绑定 phrase_01/phrase_02，切换取消旧播放门禁；自愿录音/试听/重录/删除、逐项用途授权。新行程改用 v2，旧行程继续绑定 v1 原资料。媒体接口、DialectResult 和 B 的 trip/story/task/Room 实现不变。

调用顺序：TakePicture 成功或 OpenDocument 选中 → importPhoto → 显示 assetId → 游客确认 PhotoResult；选短句 → 完整播放对应本地文件 → 可选录音 start/stop → saveRecording → 绑定本行程本短句 → 提交 DialectResult。拒麦克风或游客选择“不附录音完成”时传 null。游客录音试听不会解锁示范门禁。

用途授权分别保存在每个 PHOTO/RECORDING 的 allowStoryCardUse，默认 false；录音授权不会授权照片，重录新编号不继承旧授权，PNG 不嵌入录音。删除可用于未提交或已完成录音，不改写 B 事件；恢复已完成行程不得因录音被删而失败。

B 需复核：v2 两主题×两标签×两短句继续以实际 phraseId 选结局；有录音时校验同 tripId/RECORDING 类型，null 仍有效；删除后历史 recordingAssetId 保留且只读恢复成功。A 已提供两个版本的场景读取，B 无需迁移表或修改公共字段。正式杭州话录音与许可仍待 B/内容负责人提供，本轮按 A 确认使用普通话试音，PENDING 状态不改。

旧数据：原 photo 外部 URI 继续读，历史 demo-photo 仍按原规则文字卡；新素材复制到私有目录后不受原相册文件删除影响。旧行程不升级内容版本、不重写结果。所选短句、已保存录音和授权持久化；重开不恢复“已播毕”，未完成录音草稿清理，相机待回传信息保留且可放弃。

验收入口：tools/verify-media-device.ps1 创建独立 .mediasmoke 包运行 Android 媒体验证，拒绝在原包中执行；普通构建/单测与手机流程见 tools/MEDIA-CHECKS.md。本轮实际结果与限制将在 CHANGELOG 补记。

# 代码修改日志

## 2027-01-02 · Tailscale Funnel 稳定团队入口

- Tailscale Funnel 已启用；团队后端 8008 通过固定 HTTPS `https://ice.tail9201b8.ts.net` 暴露，公网 `/health` 为 200，无团队码 401、带团队码 200。
- 团队 APK 已用该地址重新构建，包含 360 秒读取超时；`TEAM_ORIGIN` 已确认指向 Tailscale 地址。之前的临时 Serveo APK 不再有效。
- 后端 `.env` 使用阿里云百炼兼容接口；团队访问码保留在服务端与 APK 中，模型 Key 只在服务端。Tailscale 账号登录完成，Funnel 已启用。
- 未在全新手机上做安装到 AI 生成的端到端验收。超时修复与本次文档改动提交到 `feat/a10-ui-design` 并推动已有 PR #32；此前 GitHub 网络曾失败。

## 2027-01-02 · 修复长生成被 App 提前超时

- 百炼版 A8 一次完整生成实测约 198 秒，App 的 HTTP `readTimeout` 原为 150 秒，导致后端最终返回 200 但手机端已超时。`A3ViewModel` 读取超时改为 360 秒；本机百炼直连与 A8 生成验证成功，App 已重新构建并安装到 A0。
- 团队仍需固定 HTTPS 公网入口：Cloudflare Quick Tunnel 返回 429、Serveo 匿名隧道 10 分钟过期；当前团队 APK 的临时地址不可继续使用。下一步用 Tailscale Funnel（免费、需要一次登录）或固定域名/VPS。
- 验证：Android 构建成功；本机 `/a4/tour/menu` 3 个主题；本机换百炼后 A8 生成成功；未执行团队公网端到端验收。

## 2027-01-02 · 临时团队服务与团队 APK（方案一）

- 本机 `backend/.env` 已设置随机 `EVERLOGUE_TEAM_CODE`（不写入仓库、不在输出中显示）；后端重启并验证：`/health` 公开 200，`/a4/tour/menu` 无码 401、带 Bearer 码 200。
- Cloudflare Quick Tunnel 本次返回 429，因此临时使用 Serveo SSH 隧道；公网 `https://874ff018ef31e5e4-175-2-80-162.serveousercontent.com` 已连通，`/health` 200，AI 菜单鉴权通过。
- 构建并复制预配置团队 APK：`C:\Users\z1033\Documents\ChatGPT\软创\Everlogue-team.apk`（BuildConfig `TEAM_ORIGIN` 已指向当前 Serveo URL，`TEAM_CODE` 已内置；模型密钥只在服务器）。
- 限制：当前 APK 的 URL 绑定本次临时隧道；SSH 会话断开/重连后 URL 会变化，必须重新构建 APK。没有在实际全新手机上做安装后端到端验收；旧安装可能保留本机联调偏好，需要清数据或在「我的 → 连接」重连。正式数据仍未就绪。
- 未执行 Git 提交、推送或合并。

## 2027-01-02 · 团队共享 AI：访问码与预配置 APK

- 新增 `backend/api/team_access.py`：设置 `EVERLOGUE_TEAM_CODE` 后，除 `/health` 和文档入口外的 API 都要求 `Authorization: Bearer <访问码>`；未设置时保持本地联调无鉴权。接入 `joint_api` 中间件；`.env.example` 增加访问码项。
- Android 增加构建期默认服务器：`-PteamOrigin=https://... -PteamCode=...`（或写入本机 `local.properties`）生成 BuildConfig；新安装没有旧偏好时直接使用团队服务器。原有「我的 → 连接」手动云端连接保留。
- 新增 [团队 AI 部署文档](docs/team-ai-deployment.md)：模型密钥只留后端 `.env`，后端通过 HTTPS 隧道/云服务器暴露；APK 只带团队访问码，不带 DeepSeek 密钥。团队访问码可被反编译提取，仅用于内部 demo，泄露后要更换并重构建。
- 验证：`test_team_access.py` 2 passed；Android 构建成功、82 项单测通过；后端全量 **504 passed, 2 skipped, 10 subtests passed**；`git diff --check` 通过。未实际部署公网 HTTPS 隧道，也没有把任何真实团队 URL/访问码/模型密钥写进 APK 或仓库。正式内容仍是 `preflightPassed=false`（37 个 CONTENT_ONLY、90 条方向待核），团队可使用 A8 的 AI 故事体验，但正式路线仍未就绪。未执行 Git 提交、推送或合并。

## 2027-01-01 · T1/T2 路线复核读取选项与 AND 结局

- `planner/graphs._story` 纳入 `Event.choices` 产出的事实，并把 `Ending.requiredFactIds` 与原有 `requiresAny` 组合成 AND 结局条件；未知选项事实会在加载时报错。
- `planner/checker.RouteChecker` 在 T2 修复快照有 `selectedChoiceIds` 时，只把已选选项的事实加入已知，并在事件执行时按所选分支产出；同一事件选多个分支返回 `CHOICE_CONFLICT`。测试覆盖“选择事实 + AND 结束条件”与未选择时无法达成结局。
- 仍未做：T1 初始 CP-SAT 求解器没有为 `Event.choices` 建互斥变量；初始规划前没有已选分支；AI StoryCatalog 还未转换成正式内容 `Event.choices`。正式数据仍是内容阻塞（37 CONTENT_ONLY、90 条方向待核）。NPC/景点/经典对应未改动。
- 验证：`test_route_checker.py` 13 passed；后端全量 **502 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。未执行 Git 提交、推送或合并。

## 2027-01-01 · App 展示 T2 调整对结局的影响

- `Tour.kt` 的调整确认页读取后端 `adjustment.storyEnding`：`keeps` 时提示当前故事结局仍可达成、接受调整会保留；`regenerate` 时提示当前结局依赖被跳过内容、接受后会重写后续故事与结局。玩家在确认跳站/缩时前能看到这项影响，不再只有后端标记。
- 正式数据仍是内容阻塞：`preflightPassed=false`；37 个任务 `CONTENT_ONLY`、90 条方向待核；本轮没有伪造正式数据。T1/T2 分支求解、正式存档和正式数据尚未完成。
- 验证：Android 单元测试 **82 passed**；`assembleDebug` 成功并覆盖安装到 emulator-5570；`git diff --check` 通过；后端 health 正常。未执行 Git 提交、推送或合并。

## 2027-01-01 · A8 活跃会话跨后端重启恢复

- 正式数据核对结果：`python -m backend.content.ab3` 仍为 `preflightPassed=false`；90 条地点方向全部待核，37 个任务仍为 `CONTENT_ONLY`；`matrixReady=false`、`endingStatus` 结构可达。这些是内容/审校缺口，不能用代码伪造。
- A8 增加活跃会话快照：每次 `plan/resume/action` 后将 `Candidate`（含 result 内的 `story_catalog`、`story_flags`、receipts/commands、journal、路线与人物状态；排除线程锁）原子写入本地目录；后端重启后非 `plan` 操作可按 trip 自动恢复。TTL 24 小时；目录可由 `EVERLOGUE_A8_SESSION_DIR` 指定，默认系统临时目录 `everlogue-a8-sessions`。
- 新增测试验证会话快照往返：故事标记、命令摘要、路线和锁可恢复。后端全量 **501 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。快照含当前旅程的私有内容，使用本机文件，不做跨设备同步；正式存档仍未接通。NPC/景点/经典对应未改动。未执行 Git 提交、推送或合并。

## 2027-01-01 · AI 备选结局（fallbackEnding）

- `Arc` 新增可选 `fallbackEnding`；T3 章节线提示词要求 AI 可选生成一条门槛不同、同样由人物关系/去留/信任/代价收束的备选结局。`check_story_graph` 会分别校验主结局和备选结局的事实存在性与可达性。
- `StoryCatalog` 保存 `fallbackEnding`，结局可达性/已选匹配改为“主结局或备选结局至少一条成立”。`closing.choose_ending` 优先主结局，未满足时使用达成的备选结局；App 收尾继续显示选中的结局标题与文本。
- 仍只作用在 AI 故事层：T1/T2 的正式结局/求解器未改变；备选结局未进入 T1/T2 正式数据；NPC/景点/经典对应未改动。
- 验证：`test_story_catalog.py`、`test_story_direction.py`、`agents/test_closing.py`、`test_a8.py` 共 24 passed；后端全量 **500 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。未执行 Git 提交、推送或合并。

## 2027-01-01 · T2 跳站预检使用剩余任务与已选故事事实

- `StoryCatalog.reachable(remaining_task_ids=None, acquired=())` 支持把本趟已选 `story_flags` 作为已满足事实，再用剩余任务选项检查当前结局是否还可达。
- A8 的 T2 调整预览现在计算 `storyEnding=keeps/regenerate`：若旧结局在跳站后仍可达则保留，否则标记为需要重写结局；接受调整后仍由 T3 生成新故事。
- A8 的正式 `story_plan` 在 T1/T2 全局 RouteChecker 校验之外，再按当前路线任务做 StoryCatalog 可达性检查；任一失败则为 `invalid`。
- 仍不是分支感知 T1 求解：T1 JointModel 没为 `Event.choices` 建 CP-SAT 变量；T2 的路线/时间仍由确定性 replan 生成；A8/A6 任务绑定仍不是同一套。NPC/景点/经典对应未改动。
- 验证：`test_story_direction.py`、`test_story_catalog.py`、`test_a8.py` 共 17 passed；后端全量 **499 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。实现中修正了行结构读取（任务实例 ID 在每行的 `actions` 中，不在行顶层）。未执行 Git 提交、推送或合并。

## 2027-01-01 · A8 故事目录进入正式 PlanRequest 校验

- `a7.context(q, story=None)` / `preview(q, story=None)` 可把每趟 StoryCatalog 放入 A7 快照的 `PlanRequest`；默认行为不变。
- A8 每次生成故事后编译 `story_catalog`，再用 A7 正式快照构造 `RouteChecker` 校验，记录 `story_plan=valid/invalid`。这把 A8 的实际故事接到 T1/T2 的 PlanRequest/RouteChecker 入口，不再只有独立测试能调用该字段。
- 仍未做：T1 求解器不按 `Event.choices` 做分支；T2 调整前的旧路线不消费 StoryCatalog（若旧故事结局依赖被跳站，仍由接受后的 T3 重新生成故事）；A8 生成的 StoryCatalog 与 A6 正式任务 ID 不是同一套绑定，当前校验只是整趟结局可达。
- 验证：`test_a8.py`、`test_a7.py`、`test_route_checker.py` 共 26 passed；后端全量 **499 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。NPC/景点/经典对应未改动。未执行 Git 提交、推送或合并。

## 2027-01-01 · T1/T2 PlanRequest 接入 StoryCatalog 校验

- `PlanRequest` 新增可选 `storyCatalog`（每趟 AI 选项/后果/结局目录），为空时序列化省略，旧 PlanRequest JSON 不变。
- `RouteChecker` 在加载请求时校验该 StoryCatalog 的结构和结局可达性；不可达时拒绝请求。T2/`ReplanRequest` 仍通过其 `snapshot.request` 继承同一校验。
- 新增 RouteChecker 测试：不可达结局目录被拒绝。T1 的路线/时间/任务类型求解仍按确定性路径运行，**没有**把 `Event.choices` 写成 CP-SAT 选择变量；A8 目前先 T1 规划再生成故事，尚未把每趟目录写回初始 PlanRequest。正式数据仍未就绪。
- 这一轮采用“T1/T2 管路线时间类型 + StoryCatalog 管分支结局”的方案 A；条件分支规划器（方案 B）未做。NPC/景点/经典对应未改动。
- 验证：`test_planning_contract.py`、`test_route_checker.py`、`test_story_catalog.py` 共 31 passed；后端全量 **499 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。未执行 Git 提交、推送或合并。

## 2027-01-01 · T1 正式模型支持选项分支与 AND 结局

- `backend/models/planning.py`：`Event` 新增可选 `choices: EventChoice[]`（同一事件的选择互斥；每个选择有 label/producesFactIds）；`Ending` 新增可选 `requiredFactIds`（AND 结局要求）。空列表序列化时省略，旧事件/结局 JSON 契约不变；新增契约测试覆盖分支事件和 AND 结局。
- 目前只是正式数据模型能表达选项/结局；T1 的 JointModel/求解器仍按确定性 `producesFactIds` 运行，没有实现“每个选项一个分支”的 CP-SAT 选择；T2 也尚未按分支修复；`StoryCatalog` 还没有传入 `PlanRequest/RouteChecker`。正式数据仍未就绪。
- 验证：`test_planning_contract.py` 18 项通过；后端全量 **498 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。下一步是分支感知的 T1 规划/T2 修复和 StoryCatalog→PlanRequest 接线。NPC/景点/经典对应未改动。未执行 Git 提交、推送或合并。

## 2027-01-01 · 每趟 StoryCatalog 编译器

- 新增 `backend/agents/story_catalog.py`：`StoryChoice/StoryTask/StoryCatalog` 把 AI 章节线的 `options/outcomes/ending` 编译成每趟独立目录；保留任务类型、地点、选项后果和结局要求。`reachable(remaining_task_ids)` 按剩余任务检查结局是否可达，`selected(flags)` 检查本趟选择是否满足结局。
- `TaskCopy` 保留 `taskType`（模板/AI 不改变类型）；`a8.generate` 每趟把编译结果写入 `item.result["story_catalog"]`（缺失/不齐时为空，不阻塞正文生成）。
- 新增 StoryCatalog 测试：编译、可达、跳过一个任务后不可达、已选标记满足/不满足结局。后端全量 **497 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。
- 边界：这个目录仍是 AI 故事层产物。T1/T2 的 `Event` 还是“无选项分支”的确定性产出，`PlanSource/RouteChecker` 仍从文件式正式 Catalog 加载，所以 T1/T2 尚未消费 `story_catalog`；正式数据仍未就绪。下一步是把 Event/Ending 改成选项分支并让 T1/T2 读这个每趟目录。NPC/景点/经典对应未改动。未执行 Git 提交、推送或合并。

## 2027-01-01 · T1/T2 任务模型扩展到剧情任务类型

- `backend/models/planning.py` 的 `TaskTemplate` 从只支持 PHOTO/DIALECT 扩展到 PHOTO、DIALECT、OBSERVE、CHOICE、CLUE、DIALOGUE、DIALECT_TEXT、WRITE、READ、LISTEN；`resultType` 对剧情任务采用 `<taskType>_EVIDENCE`，PHOTO/DIALECT 原有标签/短句约束保持。
- 新增规划契约测试验证 CHOICE 任务可被 T1 模型接受，同时仍拒绝给剧情任务附加 PHOTO/DIALECT 专属标签。后端全量 **496 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过。
- 这仍是 T1/T2 动态化的第一步，尚未接入 AI：T1 的 `Event` 仍是确定性产出一组事实，没有“每个选项一个事实”的分支；`PlanSource/RouteChecker` 仍从文件式正式 `Catalog` 加载，AI `TaskCopy/outcomes/ending` 还未进入 T1/T2。正式数据仍未就绪。下一步是 StoryCatalog（每趟动态 Catalog）和带选项分支的 Event/Ending 模型。NPC/景点/经典对应未改动。未执行 Git 提交、推送或合并。

## 2027-01-01 · AI 故事图可达性校验

- `t3_check.check_story_graph` 增加真正的结局可达性检查：每个任务只能选一个选项，所以两个必须由不同选项产生的结局标记不能同时成立。用事实→任务匹配检查一组互斥选择是否足以覆盖 `ending.required`；不可达则不接受这版章节线。
- 新增回归测试：同一任务的两个选项各自产生一个结局必需标记时，校验应失败；增加第二项任务提供另一个标记后可同时覆盖。后端全量 **495 passed, 2 skipped, 10 subtests passed**；Android 82 项通过；`git diff --check` 通过；后端已重启，health 正常。
- 这一步只完成 AI 故事图的“编译/可达性”前半段。**T1/T2 的正式事实图仍没有接收这些 AI 事实/结局**：T1 的 `Catalog/PlanRequest` 依赖文件式正式数据与固定事件/任务/结局，正式数据本身仍 `DATA_NOT_READY`。因此还不能声称已通过 T1/T2 求解，也未把 AI 结局条件写入正式存档。NPC/景点/经典对应未改动。未执行 Git 提交、推送或合并。

## 2027-01-01 · AI 结局上线与人物群像聚焦

- 叙事提示词进一步要求以人物关系、去留、信任、误解和选择为主：一个字、一封信、一张纸、一个抄本、一件信物只能作引子，不能成为章节/任务/结局核心；即使任务类型是 CLUE/READ/DIALECT_TEXT，也不能写成辨字、认物、借伞或猜谜。NPC/景点对应不变。
- `a47` 只为 `SUBMITTED` 的选择累加 `story_flags`。`closing.finish` 读取 `arc.ending`：当 `ending.required` 全部出现在本趟 `story_flags` 中，结局文本写入尾声并标记 `endingMet=true`；否则保留普通尾声并标 `endingMet=false`。摘要新增 `endingTitle/endingMet/endingRequired/endingActual`，缓存键包含故事标记。
- `JourneyResult.kt`：回顾页在结局达成/未达成时显示“故事结局 · …”或“故事结局未达成 · …”，达成时尾声使用 AI 生成结局文本。此改动只显示故事层结局，不改变 T1/T2 路线或正式结局。
- 验证：后端 **494 passed, 2 skipped, 10 subtests passed**；Android **82 项通过**，构建成功；`git diff --check` 通过。实时样章通过：标题“临安初逢”，结局“各自把话说完”要求 `listen_qing/leave_room/trust_her_walk` 等四个由选项产生的关系标记；五章主线围绕书生与许仙、小青、白素贞、梁山伯的去留/信任/放手，而不是辨字或认物。样例 [A10-story-sample-macro.txt](docs/A10-story-sample-macro.txt)。修复了结尾文本被游戏内 FUTURE 校验误伤、以及任务文案选项数量校验把正确 AI 结果退回的问题。T1/T2 的正式动态事实/结局编译仍未做，正式数据仍不可用。未执行 Git 提交、推送或合并。

## 2027-01-01 · AI 选项后果与章节结局条件

- `t3_check.py`：新增 `TaskOutcome(fact,text)`、`StoryEnding(title,required,text)`；`TaskCopy.outcomes` 与 `Arc.ending` 为可选扩展。新增 `check_story_graph`：选项后果数量与选项一致、结局 `required` 必须来自某些选项产生的事实标记。剧情/人物对应仍固定，API 结构沿用。
- `t3.py`：章节线提示词要求 AI 为每个选项生成 `outcomes{fact,text}`，并在 Arc 顶层生成 `ending{title,required,text}`；未通过的结局条件会走原有修正/兜底。`a47.feedback` 把用户选中的内部选项映射到 AI 生成选项文案和对应后果，并把事实标记累加到本趟 `story_flags`；反馈提示词可引用该后果，NPC/景点对应不变。
- 边界：这些 `story_flags` 是 AI 故事层标记，**尚未编译进 T1/T2 的正式事实图、结局求解与存档**；T1/T2 仍只约束路线、时间、任务类型/内部绑定。章节结局条件也尚未在 App 的最终卡片/回顾中展示。NPC/经典/景点对应未改动。
- 验证：`python -m pytest backend/tests -q -p no:cacheprovider` → **494 passed, 2 skipped, 10 subtests passed**；Android 未改，沿用上一轮 82 项通过；`git diff --check` 通过；后端重启。实时试生成：标题“临安初逢”，结局 `话说到明处` 需要 `men_qian_shuo`、`ta_wu_xin`，这些标记均来自对应选项的 outcomes；样例 [A10-story-sample-outcomes.txt](docs/A10-story-sample-outcomes.txt)。未执行 Git 提交、推送或合并。

## 2027-01-01 · 阶段一：故事与任务文案按每趟生成

- `story_direction.py`：删除固定的《人间有情》`MANREN` 故事圣经与 `own_story`；故事、人物处境和章节线现在每趟由长篇导演提示词生成。旧任务材料不再作为剧情脚本。
- `t3.py`：走长篇模式时，开场/章节线/角色对白不再收到旧 `culture`、`known`、旧任务名和旧选项；章节线只保留 taskId/taskType/optionCount 等结构绑定，AI 另生成 `TaskCopy.title/action/options`。`object` 的 `title/action/options` 为展示层，内部 taskId/eventId/options 仍由 T1/T2 与内容库绑定。`a47` 任务卡使用生成的标题/说明/选项文案，动态时隐藏旧 readings/restrictions；App `ExercisePane` 显示 AI 选项文案但提交内部值。路线预览的 `tasks` 改为类型标签（线索/问答/研读等），不再显示“两件信物/金钗/伞”。
- NPC/经典/景点对应按要求锁定：断桥、清波门、雷峰塔对应白蛇传人物，万松书院对应梁祝人物；章节 `voice`/任务卡 NPC 继续取内容库，不再提出每趟生成新人物名单的方案。可加入同行者、街坊等陪衬人物，但不能替换当前景点的 NPC。该规则已写入 `story_direction` 的 FORMAT/ARC/TASK_RULES。
- 本切片仍保留：任务内部选项值、事实、证据与结局仍由 T1/T2/内容库决定，尚未让 AI 生成选项的事实后果；这是下一段要动的非 NPC 部分。
- 验证：`python -m pytest backend/tests -q -p no:cacheprovider` → **494 passed, 2 skipped, 10 subtests passed**；Android `:app:testDebugUnitTest :app:assembleDebug` → **82 项通过**；`git diff --check` 通过；APK 覆盖安装，后端重启、health 正常。实时试生成：`story=None`，标题“桥边问约”，2366 字，首章无金钗/伞、任务标题为“半句话的两种读法”并出现新选项文案；样例 [A10-story-sample-stage1.txt](docs/A10-story-sample-stage1.txt)。后续章节的固定人物是景点对应，不是缺陷；未完成的是内部选项的事实后果。未执行 Git 提交、推送或合并。

## 2027-01-01 · 首页“我的”用户设置

- `UserSettings.kt`（新）：本机资料 `everlogue-profile` 保存名字与“减少动效”；首页右上角入口显示“我的”+名字首字头像。点击打开全屏“我的”界面：改名并保存、减少动效开关、连接（原有 ServerSettings）、关于版本、DEBUG 开发工具。
- `A3ViewModel` 启动时加载资料；`StoryStage` 对话里玩家一侧的称呼改为保存的名字（故事叙述仍用“你”）；`rememberReducedMotion` 同时尊重本机设置。名字默认“旅人”，只在本机，不发后端、不改旅程存档。
- 首页底部“行囊/入景/行迹”操作栏未改；打开全屏“我的”时临时盖住，关闭即回到原状态。
- 验证：Android `:app:testDebugUnitTest :app:assembleDebug` 成功，82 项通过；Debug APK 覆盖安装。A0 实测右上角“我的/旅”、打开“我的”、改名为 TingYu 并保存、头像变 T、返回首页；随后清除测试名字恢复默认“旅人”。截图见 [profile-settings.png](docs/A10-5-theme/profile-settings.png)、[home-profile.png](docs/A10-5-theme/home-profile.png)。
- 未验证：减少动效开关的实际动画效果、云端连接设置在新界面里的完整流程、真机；名字不进入故事文本/后端。未执行 Git 提交、推送或合并。

## 2027-01-01 · 前情缩短与全链路提示词统一

- `story_direction.OPENING`：首章前情从约 1000–1300 字缩为 350–550 字，只做引子，交代时代、眼前生活和主角挂心的一件事；家人经历、朋友往事、详细关系明确后移到对白和动作。总目标仍 1800–2600 字，细节在对话中展开。
- `StoryStage.kt`：前情页最多 3 页，每页至少 8 段（按总量均分）；之前每页 5 段、可能 4 页以上。标题卡、任务、输入框样式不变。
- 叙事提示词统一到当前版本：`t3.py` 的旧兜底 arc/opening/character（不再有 700–850 字、14–16 行、每句换行、物件串章）；`narrative.RULES` 增加人物/生活/关系优先、反对单件物品和硬造首尾呼应、细节进对话；`continuity` 的人物的对白与长短场景、`closing` 的回顾/尾声、`a47.feedback` 的反馈、`a7` 的信件/取景人提示词去掉强行意象/比喻，故事模式允许人物名；故事模式下 `continuity`/`a47` 使用故事语境校验。识图、意图、资料抽取等工具提示词不承担叙事，未改。
- 验证：`python -m pytest backend/tests -q -p no:cacheprovider` → **494 passed, 2 skipped, 10 subtests passed**；Android `:app:testDebugUnitTest :app:assembleDebug` 成功，**82 项通过**；`git diff --check` 通过。APK 已覆盖安装，后端重启。
- 未验证/限制：改动后没有重新跑实时长文，前情页数按新代码最多 3 页；T1 任务卡/选项仍是旧内容（“两件信物/金钗/伞”），《人间有情》第一章的“同行的分寸”还需改任务映射；故事圣经仅覆盖湖上有情·书生·断桥→雷峰塔；旧活动会话因后端重启失效，历史/归档保留。未执行 Git 提交、推送或合并。

## 2027-01-01 · 人间有情：湖上有情·书生故事圣经

- `story_direction.py`：在原有长篇叙事提示词上补“主角自己的要紧事（家书/亲事/学业/生计）”“先生活后相遇”“人物各有生计”“不以单件信物串章、不为首尾呼应和以小见大牺牲故事”；章节标题禁止站名/景点名/天气物名；长篇允许故事世界里的地点和其他人物。新增 `MANREN` 故事圣经：南宋临安、书生、许仙/白素贞/小青/周伯、五章标题（临安初逢/渐生情愫/此心难言/世俗之见/人间有情）和首章事件，只在“湖上有情·书生·断桥→雷峰塔”时启用；其他主题仍用通用长篇提示。
- `t3.py`/`a8.py`：该组合的开场、章节线、角色对白优先按故事圣经写；开场/对白不再注入旧的金钗/伞材料与 `initialKnowledge`，保留原 T1 任务绑定；角色对白可说故事人物；校验放行故事世界地点与固定人物；故事模式的兜底开场也使用对应章节标题；`a8.generate` 传递 `storyOffset`，续章/修复按实际章节取故事标题。
- 验证：`test_a8.py` 10 项 + `test_story_direction.py` 5 项通过（15 passed）。本机另设 `LLM_TIMEOUT=90` 后离线试生成一次：标题“临安初逢”，正文含湖州家书/亲事、许仙与保和堂、断桥货郎、白素贞/小青、周伯、雨中共船；末尾小青问许仙是否婚配，不含金钗/伞。样例见 [A10-story-sample-manren.txt](docs/A10-story-sample-manren.txt)。
- 未改 Android 代码/APK（标题卡已能显示后端 `chapter.title`）；本次不重新跑 Android 测试。当前运行中的 A8 还是旧代码，需重启；重启会使旧活动会话失效。限定：T1 任务卡/选项仍是旧内容（例如“两件信物/金钗/伞”），用户第一章的“同行的分寸”互动任务尚未替换，需下一步改任务映射；故事圣经只覆盖上述主题/身份/起终点。未执行 Git 提交、推送或合并。

## 2026-12-31 · 临安初逢式长篇叙事和多人对白

- story_direction、t3、a8、continuity、a47：依据身份选择旧交，首章用生活经历、故友相邀和场景铺垫过渡到互动。续章保留开篇人物背景及已授权的最近选择，允许用行为体现影响。放宽篇幅仅针对实时体验；对白限定在同传说人物与许可称谓，其他人名、完成状态和越权记忆继续校验。
- StoryStage 和 StoryPlayback：chapter.title 为可选字段，缺失时显示原站名。前情阅读到首句对白，之后按原顺序显示对白、心理、动作。保留原有视觉样式和任务操作。已存的旧稿不需要迁移。Android 与后端配套使用才能正确显示新增发言人。
- 离线复核：python -m pytest backend/tests -q -p no:cacheprovider，另跑 test_story_direction.py 五项。五章使用同一长文本替身检验到尾声的传递，不代表文学质量。Gradle 8.7 离线 :app:testDebugUnitTest :app:assembleDebug，82 项通过，APK 已构建。中文路径导致首次测试找不到类，临时 init 脚本 C:/workspace/story-gradle-1231/paths.gradle 将测试类路径复制到英文路径后通过，没有修改构建配置。
- 验收时新建书生爱情线，检查章名、角色轮换、对白中的动作、末段互动与下一章衔接。DeepSeek 在生成大纲时 ConnectTimeout，未验证实时成文、延迟、真机和部署。

## 2026-12-31 · 实时体验的长篇故事与人物关系

- 仅修改后端游玩叙事。保留 Android 页面、章标题、前情分屏、对白标记、原接口和存档格式。新建行程按主题与变体构思冲突，带变体的故事偏好优先选故事线，避免固定选中断桥信物。路线仍使用原来的模拟规划。
- A8、T3、continuity、a47、closing 共用本场戏与转折。前情使用允许的摘要，撤回或失效后不再重传前章正文。角色不接收旁白专用记忆。重排按剩余章节计算索引，提前结束不传未展开章。新增 story_direction.py 和 test_story_direction.py。
- python -m pytest backend/tests -q -p no:cacheprovider --tb=short --disable-warnings -rs，493 通过、2 跳过、10 子测试通过。跳过在线意图及指定 Android 目标。git diff --check -- backend/agents 通过。
- 断桥至雷峰塔，故事偏好，种子 0–99。书生 90 分钟与白素贞 36 分钟各出现四种首任务，完整任务名称序列分别 61 和 50 种。离线模型替身验证上下文及显示顺序，未实测线上文笔、等待时间、设备效果，未部署。

## 2026-12-31 · 修复生成反复 503（内容校验兜底）

- 根因不是模型/key/网络：后端 health 正常，`Chat` 配置有效；日志显示 `tour operation failed StopGeneration`，是开场/章节线连续 3 次出现其他站点或角色名（`LOCATION` / `NPC_SCOPE`）被 T3 校验拒绝，A8 统一包装成 503“生成服务暂不可用”。
- `backend/agents/t3.py`：在 arc/repair 和 opening 连续失败后增加安全兜底（用当前章节绑定生成不越界的章节线和五类标记开场），character 原有兜底保留；AI 仍先正常生成，只有反复校验失败才用兜底。`a8.py` 对剩余 StopGeneration 返回更清楚的“内容复核未通过，请点重试”。
- 验证：`backend/tests/test_a8.py` 10 项通过（新增 opening 兜底测试）；A8 重启后 A0 生成 3 站白素贞路线成功，显示第 1 章定帧标题卡（第 1 章/共 5 章）；Android 80 项单测通过；`git diff --check` 通过。
- 兜底内容比正常 AI 出样朴素；如果触发，开场/章节目标会较通用。当前模拟器停在标题卡，历史/归档保留。未执行 Git 提交、推送或合并。

## 2026-12-31 · 章节定帧页与前情阅读页

- `StoryStage.kt`：每章开头增加全屏定帧标题卡（`第 X 章 / 共 Y 章`、站名大标题+朱印、“轻触进入”），随后是全屏前情阅读：只使用开场里的背景/旁白/心理/动作，不含引路人/NPC 对白；每页最多 5 段，点击逐段浮现，可翻 1/4、2/4…，读完才进入游玩。游玩保留原有一句一句推进，开场前情不再重复。
- 章节状态按 `tripId+taskInstanceId` 保存；标题卡/前情读完进入游玩后不再重播，之前已推进到后面的章节直接进游玩。标题卡计数是内容章节（共 Y 章），游玩顶栏仍是路线站数（共 B 站）。底部常驻输入框在标题卡/前情页仍在，此时发送会切到同页对话模式。
- 验证：Android 80 项单测通过，构建成功；A8 9 项通过；`git diff --check` 通过。A0 第 1 章显示定帧标题卡（第 1 章/共 5 章），点击进入 4 页前情（1/4），逐段点击可见文字增加，读完进入游玩并从引路人对白开始。截图见 [A10-story-flow](docs/A10-story-flow.md)。
- 测试中 4 站“断桥残雪之行”连续两次生成失败，放弃后 3 站白素贞路线成功；长文本生成仍可能需要重试。当前旅程为湖上有情 · 白素贞（3 站），历史/归档保留。未执行 Git 提交、推送或合并。

## 2026-12-31 · 故事与任务组合多样化

- `backend/agents/t3.py`：删除开场提示词里硬写的“金钗/伞”和全局封死人物/地名的内容；改为只围绕本章给定的传说材料/事件，材料里有什么就讲什么，不自行添加信物、人物或故事；保留白话、清楚和分镜格式。样例 [A10-story-sample-variety.txt](docs/A10-story-sample-variety.txt)：“湖上疑云”，从清波门住处异文/无主传闻展开，不再围绕金钗/伞。
- `backend/agents/a8.py`：`Setup` 新增可选 `variant`；`make` 把 variant 传给 `layout`，非空时用固定种子打乱站点/候选、去掉固定 DIALECT/WRITE/READ 偏向，同一设置多次新旅程会得到不同故事/任务；空 variant 保持旧确定性行为，原测试不受影响。
- `Leaves.kt`：设置页头部新增“换个故事”，随机主题/身份/起终点/体验偏好并换 variant；体验偏好默认也随机；普通 plan 请求带 `variant`，正式预览不带。`UI` 的 5 个任务位尽量覆盖 5 种不同任务类型，具体哪 5 种随 variant/起点/偏好变化。
- 验证：`backend/tests/test_a8.py` 9 项通过（新增 `test_variant_changes_task_kinds`）；Android 80 项单测通过，Build 成功；A0 用“换个故事”选中“山河有志 · 岳飞”，西泠桥·秋瑾墓→岳王庙，生成了“你站在西泠桥畔的墓前……”的新故事；样例二的任务类型为 CHOICE/CLUE/DIALOGUE/READ/WRITE 五种。记录见 [A10-story-flow](docs/A10-story-flow.md)。
- 说明：T1 路线仍是 5 个任务位，数据库 8 种任务类型无法同趟全出；要一趟覆盖更多类型需改 T1 路线增加任务位。其他主题/身份仍需抽查；长文本生成偶尔仍会因校验失败，界面提供重试。未执行 Git 提交、推送或合并。

## 2026-12-31 · 常驻对话输入条与白话文案

- `StoryStage.kt`：把“我想自己说…”输入框固定在屏幕最下方，故事/对话/任务三种状态都可见；发送后同一纸面切到对话模式，显示游客刚才的话和 NPC 实时回应，“返回当前”回到原进度；保留“撤回历史授权”。移除页内折叠的“自由对话”，输入文字/对话状态按 `tripId+taskInstanceId` 保存。
- `backend/agents/t3.py`：序章、NPC 对白和任务引子改为偏白话、因果清楚、能用两句不压一句；禁止连续比喻、四字成语堆叠、谜语和元叙述；开场只提当前一处与金钗/伞两种说法，明确不写许仙、法海、小青、白素贞及其他站名/地名，减少地点/人物范围校验失败。样例 [A10-story-sample.txt](docs/A10-story-sample.txt)：13 行、601 字，五类标记齐全，5 次模型调用约 16.7 秒。
- 验证：Android `:app:testDebugUnitTest :app:assembleDebug` 成功，80 项通过；A8 后端测试 8 项通过；A0 新旅程生成成功，底部输入框常驻，输入 `hello` 发送后同一纸面显示“你 hello”和“小青”的实时回应，“返回当前”回故事；任务同屏此前已验证。当前模拟器停在第 1 站任务页，输入框仍在底部。记录见 [A10-story-flow](docs/A10-story-flow.md)。
- 长文本生成仍可能因地点/人物范围校验反复而失败并提示重试；本次最终生成与对话成功。其他主题/身份、TalkBack、小屏超长文案未逐一验证；场景仍用现有西湖封面，人物/信物素材未就位。未执行 Git 提交、推送或合并。

## 2026-12-31 · 单屏互动小说与分镜文案

- `StoryStage.kt`（新）：播放页改为单屏互动小说，不插入设计稿图片，场景暂用现有西湖封面。顶部返回/主题/“查看路线”；章节标题+朱印、站数进度；下方纸面只显示上一句小字和当前一句大字，轻触纸面或“轻触继续”推进；无页签。任务在同一纸面展开，自由对话、资料与行囊同页折叠；路线、调整/提前结束、回看用弹窗。进度按 `tripId+taskInstanceId` 保存；对白引号清理。
- `Core.kt`/`Tour.kt`：故事播放时隐藏旧顶栏与滚动内边距，整屏交给 `StoryStage`；计划预览/调整/结束沿用原布局。旧故事/对话/任务/路线页签代码移出播放页。
- `backend/agents/t3.py`：开场改分镜脚本（约 850–1000 字、16–18 行，`【背景】【旁白】【心理】【动作】【引路人】` 五类）；NPC 台词约 160–220 字、4–6 句；任务引子 100–150 字、2–3 句；保持身份，禁止“你以……的身份”等元叙述。样例见 [A10-story-sample.txt](docs/A10-story-sample.txt)（白素贞，18 行、697 字，五类齐全）。
- 验证：`:app:testDebugUnitTest :app:assembleDebug` 成功，Android 80 项通过；`backend/tests/test_a8.py` 8 项通过；`git diff --check` 通过。A0 实测新旅程第 1 站“背景”、第 2 站“许仙/线索”、同屏任务与回看/路线弹窗，见 [A10-story-flow](docs/A10-story-flow.md)。
- 重启 A8 后端后旧活动会话失效，当前为新建的 3 站测试旅程，停在“湖上有情 · 白素贞”第 1 站“断桥残雪”；历史/归档保留。仅实测该主题/身份；设计稿中的角色立绘与信物插画素材未就位，未逐一验证其他组合、TalkBack 与小屏超长文案。未执行 Git 提交、推送或合并。

## 2026-12-31 · 叙事逐句浮现与任务延后解锁

- `backend/agents/t3.py`：序章提示词改为约 450 字、三到四段，先由不具名“引路人”叙述带游入景并说明规矩，再落到游客处境与目标；强调保持当前身份的职业/知识/语气，避免串成其他身份；角色台词更自然，任务引子改同行者口吻。
- `app/.../a3/Tour.kt`：序章、NPC 台词、引子按句子/换行逐句显示，间隔 520 ms，最新一句 380 ms 淡入上移 6 dp；加“引路人/线索”标签和 NPC 竖线块。序章、NPC、线索全部浮现后才显示“对话/任务”、查看任务、聊聊天和资料；每折进度按 `taskInstanceId` 保存，减少动态效果时直接终态。
- 验证：`backend/tests/test_a8.py` 8 项通过；新提示词独立生成“湖上有情 · 白素贞”开场 440 字、四段、含引路人叙述，3 次调用约 10.5 秒，无修正；Android 单测 80 项通过，Debug 构建并覆盖安装；A0 实测早期仅“故事/路线”，浮现完成后四页签齐全，下滚可见序章→小青→线索→查看任务。记录见 [A10-story-flow](docs/A10-story-flow.md)。
- 重启 A8 后端后旧活动会话失效，当前这趟被替换为新建的“湖上有情 · 白素贞”旅程；本地历史与归档保留。仅实测该主题/身份，其他组合未逐一出样。未执行 Git 提交、推送或合并。

## 2026-12-31 · 修复剧情生成 503（本地 LLM 配置）

- 复现：主题/身份/路线可正常规划，但“确认路线，生成序章”返回 503“生成服务暂不可用”。定位为后端进程没有读到 LLM key：`backend/.env` 缺失，本机用户级 `DEEPSEEK_API_KEY` 未进入该后端进程，`Chat()` 构造抛 ValueError，被 A8 统一按生成服务不可用处理。
- 用本机已配置的 `DEEPSEEK_API_KEY` 恢复 `backend/.env`（已在 .gitignore 中，不提交），后端无需重启；未修改业务代码、T1/T2/T3 或公共契约。
- 重试成功：5 次模型调用、约 11.3 秒，A0 进入第 1/5 折“断桥残雪 · 小青”；活动旅程“湖上有情 · 白素贞”，互动 1/5。未在日志或文档中输出 key。

## 2026-12-31 · 行囊图片淡入与界面过渡

- 行囊 `BagLanding.kt`：标题和三幅插画改用已有采样缓存 `rememberSampledImage`，位图就绪后 220 ms 淡入；复用 32 MiB LRU 和 IO 解码，动画帧不重新解码。
- `Core.kt`：页面背景用 `AnimatedContent` 230 ms 交叉淡入淡出；页面内容 230 ms 从透明淡入并上移 8 dp；返回首页只播页面进入，不重播封面书法/诗句/英文。`Leaves.kt` 的设置步骤切换增加 220 ms 淡入上移。
- 验证：80 项单测通过，Debug APK 构建并覆盖安装；A0 录制 [transitions.mp4](docs/A10-5-theme/transitions.mp4)，抽查首页→行囊→行迹→首页→主题→身份→返回的过渡和行囊图片淡入，未见黑帧/闪烁；`git diff --check` 通过。最终停在首页。未执行 Git 提交、推送或合并。

## 2026-12-31 · 启动图标与重新打开回首页

- 启动图标换成红舟山水图：新增自适应图标 XML、宣纸底 `ic_launcher_background`、`drawable-nodpi/ic_launcher_foreground.png` 及 mdpi–xxxhdpi 传统图标，`AndroidManifest.xml` 绑定 `icon` / `roundIcon`。A0 应用抽屉已确认显示。
- `Core.kt` 通过 `LifecycleEventEffect(ON_STOP)` 在非旋转、非结束的后台离开时把页面归位“首页”，使从桌面/最近任务/图标重新打开都从首页开始；旋转仍保留当前页。进行中的旅程、行迹、收藏、本地数据和封面入场标记均保留。
- 验证：`:app:testDebugUnitTest :app:assembleDebug` 成功，80 项单测通过；A0 实测主题页按 Home 后从图标重开进入首页、旋转保留主题页、新图标显示；最终停在首页。`git diff --check` 通过。见 [A10-5 记录](docs/A10-5-theme.md)。

## 2026-12-31 · A10-5 一卷三境与统一动效

- Android 新增主题选择页（`Leaves.kt` / `SetupLeaves`）：稳定 ID 绑定三套主题、信物与引子，Canvas 曲线裁剪、云雾分隔、57.5/21.25 宽度展开、点击与左右滑动、480 ms 展开、320 ms 引子信物切换。保留身份选择、需求设置、角色筛选、起终点校验、正式/测试模式与规划绑定；新旅程使用 `setupGeneration` 重置旧表单。
- 新增统一动效入口 `EverlogueMotion.kt`、`MotionModifiers.kt`、`EverlogueImages.kt`。封面题字/诗句/英文分层入场首次播放；主按钮、返回、底栏、行囊入口、主题标题复用 80/160 ms 按压反馈和 3 dp 箭头位移；图片按目标尺寸采样缓存。减少动画模式由系统动画倍率驱动。详见 [动效系统](docs/A10-motion-system.md)。
- 复制 `theme_*` PNG/XML 到 `app/src/main/res`，未覆盖封面、行囊或素材包 demo。保留未提交开发成果与既有数据。
- 验证：Android 80 项单测通过（新增 `ThemeSpreadTest` 5 项），`:app:assembleDebug` 成功，`git diff --check` 通过（仅原有 `backend/services/llm/chat.py` 换行警告）。A0 覆盖安装未清数据；冷启动、三主题选中/快速切换/滑动、身份往返、返回封面不重播、旋转/后台/进程恢复、系统关闭动画、320 dp + 1.3 倍字号、横屏、行囊三入口、行迹均实测。录屏与截图见 [A10-5 记录](docs/A10-5-theme.md)。
- 未验证：完整九类任务/故事卡/正式景区链路、真机、TalkBack、0.5 倍动画倍率逐帧时长。此前进行中旅程的 A8 会话已过期，已用新规划预览验证继续后替换；行迹 10 段历史与本地数据保留。未提交、推送或合并。

## 2026-12-28 · A10 西湖界面第一版

- Android 更新三入口、分步开局、路线与故事、互动、收藏及故事卡。续玩摘要仅供本机显示。详见 [界面记录](docs/A10-ui-v1.md)。
- Debug 构建成功，Android 75 项通过，Python 选测 90 通过、1 跳过。A0 核实冷启动、旧档、开局、对话和 PNG 导出。正式路线、全任务提交、真机媒体与分享接收端待验，见[验收记录](docs/A10-ui-acceptance.md)。

## 2026-12-28 · P7.3 B 方收尾 P73-02

修正 backend/content/ab3.py 方向来源、依据、重复和任务关联漏检，复用 reader.py 素材提示规则。补充反例和候选指纹比对。41 项专项、487 项后端及 10 子测试通过，2 项跳过。隔离部署 98 次请求符合预期、10 项通过。正式预检仍受阻，真机和在线意图未复测。见 [候选 02](docs/B-P73.md)。

## 2026-12-28 · P7.3 最终复测与演示

隔离部署首轮缺少 docs/phase-0/interfaces.json，补入该文件及替代复核表后 98 次请求符合预期，10 项专项通过。新增 tools/p73_candidate.py、候选指纹和 [演示单](docs/B-P73.md)。独立虚拟环境后端 484 项及 10 子测试通过、2 跳过，模拟器专项 13 项和六阶段通过，Gradle 构建与到站回归通过。正式库、异机真机、在线模型及 A 签收待验。

## 2026-12-28 · P7.2 服务稳定性与数据复核

新增 backend/evaluation/stability.py 和 docs/p72 两轮回环证据，覆盖真实求解、超时恢复、旅程隔离、资源采样和正式库核对。196 次请求符合预期，pytest 484 项及 10 个子测试通过，2 项跳过。旧实验 90 条汇总一致。正式库 299 项问题未清，真机网络、真实模型及长时资源未验。命令见 [验收记录](docs/B-acceptance.md)。

## 2026-12-27 · P7.1 结果真实性回归

B 基于 799db1a 修复 A8 回顾失败后提前推进、损坏归档覆盖、旧确认误用、提示入卡、候选复核和会话等待。同步 A8 调用与测试、状态机和交接。旧 Room 格式不变。[同输入前后对照](docs/B-acceptance.md)。

后端专项 10 通过，全量 484 通过、10 子测试通过、2 条件跳过。Android 74 通过，API 37 设备协议、归档、两路 PNG、四进程恢复、旧档及到站回归通过。未验真机、在线模型、磁盘耗尽或正式内容。

## 2026-12-27 · P6.4 主线整合与交叉复测

B 991d0d6 快进整合 main 0c0ceb7。启动器支持 VIRTUAL_ENV，保留 A0 默认路径。新增 A8 双路线 HTTP 验收及 Android 菜单、预览与恢复联调。无业务协议或存档迁移。[验收与交付](docs/B-P64.md)。

新环境后端 474 通过、10 子测试通过、2 条件跳过。另跑设备协议 3 通过。Android 74 通过，APK、两路 PNG、四进程恢复、到站及 90 条重放通过。正式发布、在线模型、实体机与双方签收待办。

## 2026-12-27 · UI 前主线整合

从包含 #26 的 A8.5 整合分支汇总 #25、#27、#28，更新 [AB 交接](docs/A8-5-A-to-B-handoff.md)。五组逐 ID 审核重算一致，专项 180 项通过，1 项在线意图条件跳过。正式发布仍有 299 项问题，14 组预检均为 DATA_NOT_READY。本轮不更改业务、美术或发布条件，未做真机与现场验收。

## 2026-12-27 · A8.5 界面设计前整合

普通旅程切站回到顶部，提前结束增加确认，归档成功后清除继续标识。增加仅限测试旅程的受检对白兜底和按绑定任务修复章节，补充身份站数提示、方言文字降级和对白字段检查。验收和剩余限制见 [A8.5 验收](docs/A8-5-acceptance.md)。

## 2026-12-27 · A8 产品整合（本地）

- 入景接入路线预览、实时测试求解、确认后生成、角色交流、九类任务组件、有限调整与余章生成。正式景区缺数据仍明确阻断。
- 共用行囊、旅程回顾和行迹导出，保留旧开发工具和启动脚本。新增 tools/start-a8.cmd。
- 修复线上自由问答缺少跟踪参数的问题，补充会话、授权、调整和任务回归。详见 [A8 验收](docs/A8-acceptance.md)。

## 2026-12-27 · A7 本地实时联调

新增 [A7 实时模式](docs/A7-realtime-integration.md)、[合成算法评测](docs/A7-algorithm-evaluation.md)和[设备验收](docs/A7-acceptance.md)。使用隔离合成包、在线 T3、T2 确认后局部更新、Room 恢复及行迹重读。A6 回放保留。修复摄影测试随机性及构图反馈字段外泄。Python 453 通过、10 子测试、2 条件跳过，Android 73 通过，两种 APK 构建成功。正式西湖未通过发布检查。

## 2026-12-27 · A6 联合演示与 PR #24 回归

新增 [A6 联调报告](docs/A6-integration-status.md)、合成录制、受开关控制的 T2 调度入口、Room 实时回执与重放、行迹演示卡及 tools/start-a6.cmd。修正换站意图字段提示和行迹重读。正式西湖发布未通过，未变更 B 求解器和发布门槛。

## 2026-12-27 · P3.5 A 方联审与 A6 接入准备

新增 [逐 ID 评审](docs/P35-A-review/README.md)、真实候选审核程序、T3 授权投影及 Android 动态旅程适配。使用 B 内存服务和夹具验证版本、命令重放、候选确认与照片结果，不新增正式状态库或更改公共契约。原 A5 独立体验与存档保留。

Python 429 项、10 子测试及 Android 68 项通过，Debug 构建成功。AB3 十四组返回 DATA_NOT_READY，release 299 项问题。缺地理、扩展结果及可信确认，未进行正式西湖现场、在线模型与设备回归。

## 2026-12-26 · A5 基于 PR #23 补充复核

复用现有 A5 三入口，补强任务实例和旅程绑定、无上传照片返回、识景结果隔离、草稿清理、地图目标校验、TTS 可见性、行迹筛选及损坏记录处理。正式服务与旧库保持原样。

[复测详情](docs/A5-acceptance.md) · Python 395 项及 10 个子测试、Android 66 项和 Debug APK 通过。A0 已覆盖安装并验证听景收藏、授权识图、跨站草稿、三站归档、撤回收藏授权和重启后导出。正式发布检查未通过，中文朗读与真实地图往返待验证。

## 2026-12-26 · A5 三模块

Android 新增统一首页、独立行囊与本机行迹。复用图片处理、任务绑定与故事卡绘制，增加文化问答、授权识景、收藏、按名称打开地图和归档重绘。联合后端增加只读行囊工具。未修改正式 TripService 或规划算法。

[模拟器与测试证据](docs/A5-acceptance.md)。Python 350 项及 10 个子测试、Android 53 项及 Debug 构建通过。正式发布检查失败，真机相机、中文语音与外部地图尚待验收。

## 2026-12-27 · P6.3 统计与失败复盘

- B 增加 backend/evaluation/report.py 和 test_p63.py，复读 run-001 全部 90 条原始记录，生成[指标表](docs/p63/summary.md)、逐条明细与[失败复盘](docs/p63/README.md)。原始实验、客户端及业务接口不变。
- P6 专项 9 通过，后端 419 通过、10 子测试通过，在线模型与 Android 网络 2 项跳过。未测真机、正式内容及 T3 增益。

## 2026-12-27 · P6.2 批量对照实验

- B 在 backend/evaluation 增加批量入口和逐方法调用，冻结 p62_synthetic@1 合成包，新增 test_p62.py。已保存 [run-001](docs/p62/run-001/results.jsonl)、输入和环境，见 [验收记录](docs/B-acceptance.md)。
- 7 项专项通过，10 条初始旅程、30 个场景、90 条唯一调用实测完成。全量 417 通过、10 子测试通过，在线模型和设备网络 2 项跳过。未验证正式西湖数据和真机，无客户端或存档变化。

## 2026-12-27 · P6.1 固定路线与贪心对照

- B 新增 backend/evaluation/compare.py 和 test_p61.py。RouteChecker 内部支持动作前缀计时，完整回放的默认行为不变。三组共用 P5.3 输入与终局核验。无客户端、公共 API 或旧档变更。
- 29 项专项通过，含命令行、手算、并列、拒绝、后果缺失和终点不可达。两次全量均为 414 通过、10 子测试通过、1 失败、2 跳过。A3 随机首站断言单跑通过，种子差异已复现并交接。见 [验收记录](docs/B-acceptance.md)。未运行正式 90 次、在线模型或 Android。

## 2026-12-27 · P5.3 故障恢复与实验准备

- B 扩展 DynamicRoomAcceptance 四进程断点验收。新增 backend/evaluation/pilot.py、单场景输入、无解和伪造耗时回归。[故障矩阵](docs/B-acceptance.md)及[试跑记录](docs/B-P53-pilot.json)随附。无正式业务接口、存档或配置变化。
- Debug、设备包、64 项 Android 单测、到站回归和 API 37 模拟器四进程及 journeys 通过。后端 410 项、10 子测试通过，2 跳过。未验在线模型、实体机、真实网络切换与页面。试跑不计入正式 90 次。

## 2026-12-27 · P5.2 动态旅程与故事卡

- B 基于 ae9ca14 在 PersistedDynamicTrips 增加按 tripId 回放实际到访、任务、选择和结局的只读入口。补充 DynamicArchiveTest 与 Android journeys 验收。旧档、Room 版本与 A 页面不变。
- Android Debug 和设备测试包构建成功，64 项单测通过，到站脚本退出 0。API 37 模拟器两条路线与六次 PNG 读回通过。详见 [复测步骤](docs/B-acceptance.md)。
- 合成计划、演示到站、备用对白。正式求解到页面的联调、真机 GPS、在线模型、相册和分享待验。

## 2026-12-27 · P5.1 设备连通与协议核对

- B 在 backend/joint_api.py 增加 X-Request-ID 与脱敏错误位置，补充隔离测试宿主、Android 测试探针、[设备核对表](docs/B-P51-connectivity.md)及 A 交接。
- Debug 和测试 APK 构建成功，API 37 模拟器 3 项通过，后端 409 项及 10 子测试通过，1 项跳过。未验实体机、正式路线、真实 GPS 和在线模型。

## 2026-12-27 · P4.5 联合入口与故障回退

- B 在 joint_api 接入 A 的调度、T2 缺口分析、约束复核、同包内容与角色回应。增加冲突修正和确认重放断言。
- 后端 406 项、10 子测试通过，在线意图一项跳过。Android 5 项确认通过。真实模型、正式路线及真机联调待验。详见 [复现证据](docs/B-joint-adjustment.md)。

## 2026-12-27 · B P4.4 智能体规划工具和冲突反馈

- backend/api/agent_tools.py 封装只读 T1、T2，校验操作、双版本、披露与路线。补充错误表、重提样例和 AB 调用说明。
- 六项专项及联合回归 396 项、10 子测试通过。真实算法使用合成包，未验真实模型、正式地理、真机及线上联调。

## 2026-12-26 · B P4.3 Room 原子保存与恢复

- 动态旅程复用 TripStore 和 Room v1，增加动态格式 v1、历史回放、快照一致性校验、命令回执重建及 AppGraph 入口。增加 JVM 测试和独立模拟器验收入口。
- [验收](docs/B-acceptance.md)通过 63 项单测、Debug 构建、旧版脚本及 API 37 模拟器三进程 Room 验收。未验物理真机、正式 T2、在线模型、真实 GPS 或页面完整流程。

## 2026-12-26 · B P4.2 动态行程版本与确认

- 动态 TripService 增加双版本、候选复核、命令重放和变更记录。采用 P0.4 确认、P3.4 修复样例，版本规则见 [交接](B-to-A-handoff.md)。
- Android 59 项单测和 Debug 构建通过。旧版到站脚本首次因 JSON 迭代器类型编译失败，显式转为字符串后复跑通过。未验 Room 重启、正式 T2、真机定位和在线模型。

## 2026-12-26 · B 同步 main #22 与 P4.1 动态任务

- 合入 05e1fb2，保留双方日志，修正候选清单状态。TripService 增加动态旅程入口，按站和实例处理到站、选择、媒体结果、事实、暂停、恢复与结束。旧版存档按原路径回放。
- [验收记录](docs/B-acceptance.md)含 Android 单测 54 项、Debug 构建、到站与旧档脚本、后端 390 项和 10 子测试通过。AB3 仍有 14 对 503。动态旅程仅在内存验证，正式地理、动态 Room、真机定位及在线模型待验。

## 2026-12-26 · P1.2～P1.4 规则候选

十站 90 方向待核，45 事件、53 事实、12 结局与 15 条定向替代已录入。替代仅补同源摘记。37 项 CONTENT_ONLY 仅供编审，A 请按 taskLinks 核实组件与判定，再由 B 接入。旧档沿用原契约。requiredConfirmations 仅在内容层使用，回执接入前禁止选取对应结局。先验 /plan，再验 A4 预览及已确认行程 /replan。

联合环境 python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error 通过 381 项及 10 子测试。python -X utf8 -m backend.content.ab3 退出 1，299 项诊断，14 对均 503。逻辑可达 12 项。未验真机、真实模型、正式路线与签收。候选清单旧问题列表以当前预检为准。


## 2026-12-26 · B 合并 main PR #21 与 A4 联合复验

- 合并 bcadd33 与 084f2b4，保留双方记录和 A4、/plan、/replan 路由。知识库采用共享 Story 模型校验规则，AB3 对照正式规划与 A4 v2 预览。
- 联合后端通过 381 项和 10 个子测试，Android 单测、Debug 构建和旧版到站回归通过。14 对正式请求一致返回 503，缺地理依据和机器规则。未验证真机、在线模型和正式 T2，未冻结。见 [复验](docs/B-acceptance.md)。

## 2026-12-26 · B 十站候选数据和跨表预检

- 合并 stations 和 culture 到 places，按 taskLinks 补三项摄影角色。Place 仅待核状态允许未知驻留时长。AB3 逐 ID 校验任务、事件和结局。更新候选摘要及交接。
- [联合回归](docs/B-acceptance.md)通过 344 项和 10 个子测试。正式预检退出 1，14 个请求均 503，正式地理、机器规则与 AB 签收仍缺。未重测 Android、线上或真机。

## 2026-12-26 · B 联合复查 P0.1～P3.5

- backend/content 通用地点上限由 8 调至 10，兼容旧库。新增只读 ab3 预检与十站、单向缺边测试。无存档、页面或 API 变更。
- [验收证据](docs/B-acceptance.md)记录联合回归 342 项及 10 子测试通过，Android 单测与构建、旧版到站脚本通过。正式库 72 项问题，14 组规划均 503，未验正式 T2、真机及真实模型，未推送。

## 2026-12-26 · B P3.5 数据冻结复核与 T2 验收

- 仅更新 [验收记录](docs/B-acceptance.md)、[候选清单](docs/B-P35-candidate.md)和周清单。记录 17 份 JSON 校验值与逐条限制，保留候选版。
- A 目录通过，七表及任务检查报 72 项，地理发布失败，故事检查缺三类规则。正式 /plan 14 组均为 503 DATA_NOT_READY。合成 T2 专项 16 项、联合回归 341 项与 10 个子测试通过。
- 正式可达性、替代与主线、AB 联审、Android 到站与持久化、备用剧本、真机定位及在线服务未验。


## 2026-12-26 · B P3.4 重规划预览与可恢复性

- 新增只读 /replan、可信记录读取与候选成对模拟，复用工作区已有 RepairDetails，补充补偿与终点接驳复核。同步样例和 [接口交接](docs/B-replan-api.md)。
- pytest backend/tests/test_replan_api.py 通过 5 项。联合 pytest backend/tests backend/tests/plan_http_smoke.py 通过 341 项和 10 个子测试。
- 仅用临时合成内容验证修复，正式库、真实存档和 Android 未联调。

## 2026-12-22 · B P3.3 补偿检索与剩余旅程求解

- 在 backend/repair 增加有向替代检索、剩余路线求解、差异和代价报告。复用 P2 约束与独立检查器，按规则限定预计证据和附加分钟，保留已完成历史、选择后果和原定结局。
- P3 专项 pytest 通过 35 项，含新增 11 项。联合 pytest backend/tests backend/tests/plan_http_smoke.py 通过 336 项及 10 个子测试。见 [复核说明](docs/B-repair-solver.md)。
- 仅验证合成修复案例。正式西湖内容、真实存档和手机修复未验，未新增 HTTP 接口。

## 2026-12-22 · B P3.2 剩余剧情事实缺口分析

- 新增 backend/repair/gaps.py 和 backend/tests/test_repair_gaps.py。按原路线对照扰动前后能执行的任务，逐组检查事实，追溯受影响的事件、选择后果及结局。保留同一事实的其他来源。
- pytest backend/tests/test_repair_gaps.py backend/tests/test_repair_inputs.py 通过 24 项。联合 pytest backend/tests backend/tests/plan_http_smoke.py 通过 325 项及 10 个子测试。详见 [验收记录](docs/B-acceptance.md)。
- 使用合成故事和显式选择后果规则。未验证正式西湖剧情、真实存档、替代检索或重新求解。未更改公共接口和 Android。

## 2026-12-22 · B P3.1 冻结历史与归一化扰动

- 新增 backend/repair/inputs.py、四类扰动样本和历史隔离测试。复用 Snapshot、Submission、ReplanRequest，按实例过滤任务，保留选择后果，单列已到访站未完成任务。
- pytest backend/tests/test_repair_inputs.py 通过 16 项，联合 pytest backend/tests backend/tests/plan_http_smoke.py 通过 317 项与 10 个子测试。详见 [验收记录](docs/B-acceptance.md)。
- 本次仅处理只读输入，未接入真实 TripService 存档、缺口分析、修复求解或 /replan。

## 2026-12-26 · A4-7C 与 A4-9A 交付复核

更新 [AB 交接说明](docs/A4-AB-handoff.md)。提交前重跑后端 345 项及 10 个子测试、Android 49 项通过，Debug APK 全量构建通过。正式发布缺 6 个地点，设备截图和模型样例沿用此前验收。

## 2026-12-26 · A4-7C 补验与 A4-9A 旅程回顾

补图片授权分析、三轮问答、静听计时和测试旅程总结，增加带隐私选项的 PNG 预览、相册保存及系统分享。后端 345 项和 10 个子测试、Android 49 项与 Debug 构建通过。A0 覆盖九类代表任务与白蛇传三站，读回五张 PNG。正式地点、结局、真机与跨设备撤回未验证。[验收](docs/A4-7C-acceptance.md) · [评测](docs/A4-9A-evaluation.md)。

## 2026-12-26 · A4-7C 独立任务练习

- Android Debug 新增按主题、身份和故事筛选的练习入口。A4 后端复用候选会话、任务证据与记忆组件，支持单项及同故事多站。未修改正式 TripService、B 端算法或存档格式。
- python -m pytest backend/tests -q 通过 339 项及 10 个子测试。40 项模拟证据均通过接口往返，另测三个主题、两种身份的多站拒绝推进。Gradle assembleDebug 和 compileDebugUnitTestKotlin 成功。GradleWorkerMain 加载失败后用 JUnitCore 直接执行，48 项通过。
- 未验证在线模型、设备交互、媒体识别及正式判定。模拟器无法获取硬件加速。检查入口和素材索引见 [任务练习说明](docs/A4-7C-task-engine.md)。

## 2026-12-26 · A4 汇总交接

补充[AB 交接](docs/A4-AB-handoff.md)。本次重跑后端 336 项及 10 个子测试、Android 47 项通过，Debug APK 构建成功。正式发布检查仍缺 6 个地点。未重跑在线生成和现场验收。

## 2026-12-26 · A4-7B 跨景点连续叙事

增加候选内旅程记忆、角色可见性、逐章修正、Android 前情及回顾、三组对照。[验收报告](docs/A4-7B-causal-narrative.md)。pytest 完整后端 336 项和 10 个子测试通过，Android 47 项与 Debug 构建通过，A0 走完三站；最后追加的超前行为检查在后端复验。正式路线、送达与持久化仍待 B。

## 2026-12-24 · A4-7A 独立任务测试

新增三站证据与角色反馈、40 项清单、录音试听。Python 333 项和 10 个子测试、Android 47 项、Debug 构建和 A0 三站通过。正式数据未就绪，其他任务及真机媒体待验证。见[记录](docs/A4-7A.md)。

## 2026-12-24 · A4-5 候选与 AI 叙事预览

- A4 新增带会话和版本检查的只读候选、独立西湖叙事测试入口和开场接口。保留原规划预览与 A3.5，候选不写入正式旅程。
- LangGraph 调度行程读取、文化检索、导演与角色生成。按章节和任务实例核对结果，限制局部重试，分开大纲与开场字段要求。
- Android 展示动机、目标、开场、角色及任务引导，可返回查看同一预览。启动器支持单独运行后端。
- 增加回归、显式计费测试、[实测记录](docs/A4-5-narrative.md)及[三类任务证据建议](docs/A4-5-task-evidence.md)。合成 T1 和西湖叙事独立验证，正式西湖仍为 DATA_NOT_READY。

## 2026-12-22 · A4-1～4 联合只读规划和内容审查

- A4 启动入口复用 A3.5 的设备、构建及健康检查流程。联合服务位于本机 8004，设备仍访问 8001。旧服务 8001 与 A3 演示可单独使用。联合目录增加可选 t1Available，不改 B 公共契约。
- Android 增加正式只读预览、终点、杭州时间和可选偏好。/a4/preview 通过 initial、tool_request 调 B 原 plan，再用 check、RouteChecker 和证据核对生成内部 Skeleton。仅投影来源、地点序列和总时长。超时最多重试一次，不回落至演示。
- python -m backend.agents.a4_mapping 生成逐项 JSON 与 Markdown。A 侧内容校验通过。10 个驻点无正式地点，3 个公共任务引用未满足，37 个内容任务和 45 个事件待接入。详见 [交接](docs/A4-integration.md)。
- Python 运行 pytest backend/tests backend/tests/plan_http_smoke.py -q -W error，301 项与 10 个子测试通过。Windows 临时目录受限，测试进程以工作区独立目录提供 tmp_path。真实回环 HTTP 合成包得到两站三任务 27 分钟，正式西湖 /plan 和 /a4/preview 均为 503 DATA_NOT_READY。未改正式素材、未调用在线模型、未接入 T2 或正式写入。
- Android 离线 :app:assembleDebug 完成。:app:testDebugUnitTest 的 GradleWorkerMain 加载失败，使用本次编译的 13 个测试类和 Gradle 测试类路径运行 JUnitCore，45 项通过。未修改工程依赖或签名配置。
- 本机手动启动 backend.joint_api:app 后，tools/start-a4.cmd -Serial emulator-5570 复用服务、覆盖安装 APK 并打开应用。湖上有情、书生、90 分钟、断桥到清波门触发真实 T1 数据缺口提示，见 [模拟器截图](docs/A4-emulator.png)。未验证脚本冷启服务、真机、手机成功路线及正式故事生成。

## 2026-12-22 · B 合并 A3.5 与 P2 联调

- 整合 main 的 PR #19（3fe17ce）与 B 的 P2（7555282），保留双方开发记录。新增 backend/joint_api.py 供同端口联合调试，保留两个独立入口及 A3 会话边界。
- 联合环境运行 `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short`，279 项及 10 个子测试通过。运行 `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline` 构建成功。Kapt 回退和 MainActivity.kt 第 337 行恒真条件有警告。
- 目录和合成库规划可同服调用。正式库仍缺机器规则和地理数据。未验证真机、在线模型或用正式规划驱动 Android。

## 2026-12-22 · B P2.4 初始规划接口

- 注册只读 POST /plan，服务端绑定内容版本，复用请求内双图，接入 CP-SAT、独立复核和预算诊断。Proposal 增加可选内部 details，旧样例可读。同步接口说明、真实 HTTP 样本及 A 交接。
- pytest backend/tests/test_plan_api.py 通过 8 项，单独运行 backend/tests/plan_http_smoke.py 通过 1 项。后端联合 pytest backend/tests 通过 245 项与 10 个子测试。A 适配器读取合成库真实解，参见 [接口验收](docs/B-plan-api.md)。
- 正式库四次请求均返回 503 DATA_NOT_READY。未验证正式旅程、线上部署、完整智能体和手机链路。

## 2026-12-21 · B P2.3 CP-SAT 联合规划

- 新增 backend/planner/joint.py、solver.py 及 test_joint.py。双图补充文化、标签和结局适配信息，检查器同步校验结局。联合决定动作、访问与时间，按收益和步行成本生成多条去重候选，逐条重放。
- pytest backend/tests/test_joint.py 通过 20 项。pytest backend/tests 通过 237 项与 10 个子测试。穷举、时间边界和模拟状态测试见 [算法与实验](docs/B-joint-planner.md)。
- 正式库检查返回 DATA_NOT_READY，尚无正式路线、实地或在线联调结论。未新增 HTTP 接口。

## 2026-12-21 · B P2.2 独立路线检查

- 新增 backend/planner/checker.py 和 backend/tests/test_route_checker.py。顺序检查剧情依赖、互斥、终点接驳、开放窗口和总预算。验证提案用时及预计事实，不写快照。
- 运行 pytest backend/tests/test_route_checker.py，11 项通过。联合 pytest backend/tests，217 项及 10 个子测试通过。手算示例和复现步骤见 [验收记录](docs/B-acceptance.md)。
- 使用合成库。正式地理、剧情条件、求解器输出、Android、模型及现场链路未验。

## 2026-12-21 · B P2.1 双图与地点事件索引

- 新增 backend/planner 和 backend/tests/test_graphs.py。复用 P1 读取器、矩阵、任务绑定与因果分析，单独展示 A 的 Catalogue 候选。未改内容、公共接口或行程状态。
- 在 a49bc54 上运行 python -m backend.planner 和 pytest backend/tests，专项 5 项、联合回归 206 项及 10 个子测试通过。45 条事件可预览，3 条摄影任务缺正式地点。详见 [验收记录](docs/B-acceptance.md)。
- 未验证正式路线、在线模型、Android 和实地到站。
## 2026-12-22 · A2 至 A3.5 联合交付复验

- 合入 main a49bc54 后运行 python -m pytest -q -W error，234 项和 10 个子测试通过。A 素材读取 10 站、45 事件、40 任务。B 七表仍缺正式地点、事实、任务映射及结局规则，公共模型和内容包未修改。
- Android testDebugUnitTest 43 项通过，assembleDebug 成功。API 35 模拟器保留数据更新 APK，验证服务连接、存档入口和主题切换到身份选择。未重跑付费模型及真机采集。
- [启动与 A4 联调边界](docs/A3-ANDROID.md)。本次未接入正式 TripService。

## 2026-12-22 · A3.5 体验启动和存档保护

- 增加 tools/start-a35.cmd 和 PowerShell 脚本。检查本机环境和 A3 服务，优先选择已授权真机，回退 A0 模拟器，配置 adb reverse 后安装并启动 Debug APK。可单独停止回环服务。
- Android 加入多个旅程入口，保留旧版最近一次的存档指针。明确模拟到站，在连接失败时提供重试，在版本冲突时保留恢复入口。
- 本机检测到 emulator-5570，未检测到真机。安装并启动原 A3 APK，确认应用可见。实际调用 DeepSeek 文本、图片测试图及合成录音转写均成功。A3.5 使用原会话运行 -SkipInstall 验证脚本和端口映射，未打断正在体验的 App。
- 后端 234 项和 10 个子测试通过，Android 43 项单元测试通过，Debug APK 重建成功。新版存档入口尚未覆盖模拟器中正在运行的 A3，真机拍摄和录音待连接后验收。使用说明见 [A3.5 一键启动](docs/A3-ANDROID.md)。

## 2026-12-22 · A3 Android 可玩原型

- Compose Debug 入口接入 A2 大纲、序章、NPC 对话、互动任务、途中调整和故事卡，保留旧离线演示和 Room 进度。新增 A 侧回环 API，手机经 adb reverse 调用，密钥留在后端。
- 按稳定任务 ID 适配摄影、寻物、录音、共创和选择。游客确认后才上传媒体。主动选入游记的观察或创作可在后续站点引用。模型输出与开发任务结果独立保存，正式状态继续由 B 管理。
- API 35 模拟器走完《断桥旧札》两站，实测照片拒收与重试、真实识别、跨站引用、调整确认、共创、回顾和故事卡。共创初稿中出现过虚构出处表达，已加入拦截及回归测试。清波门在 App 确认上传合成 WAV，获得真实转写及许仙反馈。详见 [模拟器实录](docs/a3-evidence/README.md)。
- 后端 234 项与 10 个子测试通过，Android 42 项单元测试通过，Debug APK 构建成功。正式路线、实地定位、B 端因果补偿、奖励及结局待联调。安装命令见 [A3 Android 开发体验](docs/A3-ANDROID.md)。

## 2026-12-21 · A2 完整旅程、互动任务与故事卡

- 终端依主题、身份、起终点、时间及互动偏好拟定大纲，确认后才生成序章。站点按已确认大纲进入。支持中途缩时、跳过和选用文字，保留原始大纲与已玩记录。
- 新增任务指引、对话自动判断、创作反馈、照片识别及录音转写。程序核验当前任务、接受状态和提交证据。模拟时间和结果独立于 TripService。
- 生成旅程回顾和故事卡，程序单列实际到访以及完成、拒绝的任务。以 DeepSeek 真实跑通苏堤与放鹤亭，以及断桥拒绝委托后缩时至 30 分钟、跳过雷峰塔、继续清波门两案。图片和语音使用合成文件。详见 [旅程实录](docs/phase-2-complete-tour.json) 与 [媒体实测](docs/phase-2-media-check.json)。
- 全量后端测试 230 项、10 个子测试通过。P1 地点表仍空。实地步行、真实因果补偿、任务授权、杭州方言口音判定、正式结局、HTTP 与 Android 未验收。

## 2026-12-21 · A2 DeepSeek 交互与跨站叙事

- 新增 `backend.agents.play` 终端体验，读取正式素材并生成序章、参与者剧情和 NPC 多轮对话。支持建议回复、模拟任务、文化出处、角色独立记忆、承诺、本地保存恢复和跨站过渡。过渡旁白调用和 NPC 调用分别接收资料。B 的正式发布检查可在程序内只读调用。
- 扩展 `Chat.call` 的消息、系统提示、采样、输出长度、JSON 和序章流式生成，保留原意图与工具调用。校验截断、超时与模型结果，失败可以重试。
- `python -m pytest backend/tests -q -W error` 通过 218 项与 10 个子测试。终端快速体验写入存档并从菜单恢复。DeepSeek 完成五组指定场景、断桥连续十轮和清波门过渡，合成私话未跨站，拒绝及承诺在开发存档中保留。短入场文可请求模型补写旁白，保留已校验对白。补写失败时仍保留可用的短稿。完整样例和计量见 [A2 真实生成记录](docs/phase-2-live-a2.json)。
- 模拟站序、任务完成与反馈不写 TripService，不产生正式事实。B 发布检查仍报告地理及因果规则缺口，HTTP、Android、实地任务与模型抗提示注入的全面验收待完成。

## 2026-12-21 · 品牌资源与 A/B P1 联合验证

- 收录项目标识与队徽的原图及透明版，补充首页和素材索引入口。四张 PNG 均成功解码，尺寸 1254 × 1254，透明版带 alpha 通道。
- 同步主线 `9e74c69`。A 素材校验及五组上下文查询通过。运行 `python -m pytest backend/tests -q -W error`，201 项和 10 个子测试通过。B P1 单跑 109 项通过，A 智能体与 AB0 交叉测试合计 39 项和 6 个子测试通过。离线 LangGraph 得到 `heard_doubt` 和 `shouxin_zaihui`，亲见用例返回 `CAUSAL_GAP`。
- B 的七表发布检查可读 3 主题、13 人物、15 故事和 8 条方言。十站、60 条文化、45 个事件和 12 个结局原型在 A 的扩展文件中，37 项扩展任务也待映射。B 当前缺正式地理和机器规则，三项摄影任务因此无法通过地点引用检查。B 报告的 67 为故事中的结局引用次数，A 有 12 个独立结局原型。A/B 仍需确认十站与 45 事件的发布规模、按 ID 的字段映射和运行验收。
- 本轮验证范围为 Python 离线与品牌文件。真实模型、线上规划求解、实地步行与 Android 未验证。

## 2026-12-21 · 合并 B 的 P1 工具与主线 PR #17

- 保留双方验收记录，周表沿用主线十站目标。将智能体测试目录标记为 Python 包，解决两份 test_content.py 的收集冲突。
- 合并后执行 python -m pytest backend/tests -q -W error，201 项测试和 10 个子测试通过。此前空库和 6～8 站记录为合并前结果，十站规则与新素材扩展表尚未完成联合适配。

## 2026-12-21 · B P1.4 通用任务执行与有向替代校验

- 新增 [任务规则与全量缺口报告](docs/B-task-rules.md)，检查实例、身份、地点、结果、素材归属、播放条件及替代证据与代价。补充七表集成测试、周清单、验收及 A 侧交接。
- 任务与读取器专项 58 项、B 侧 140 项、联合环境 156 项通过。Android 构建复用已有结果，离线到站回归 10 组通过。正式空库仍按预期拦截发布。
- 40 个任务与 15 条替代仅为合成验证。正式玩法、文化适配、P2 主案例和真机验证待双方落实。

## 2026-12-21 · B P1.3 事实、事件依赖与结局证明

- 将七表检查从全库事实汇总改成逐故事验证，处理互斥选择、同一身份、无起点循环与备选证据。新增独立检查命令、[事实字典和报告说明](docs/B-causality.md)、合成样例及双方交接记录。
- 因果专项 17 项、B 侧 112 项、联合环境 128 项通过。100 组随机小样本与穷举一致。合成 30 个事实、40 个事件、12 个结局条件可重放。
- 正式库仍为空，未绑定人物、地点和剧情。逻辑证明不包含实际时空求解、任务执行、在线模型或真机验收。

## 2026-12-21 · B P1.2 通用地理结构与步行矩阵工具

- 新增开放窗口、驻留与任务时长检查、[有向分钟矩阵和现场复核报告](docs/B-geography.md)。扩展 WalkEdge 来源，区分获准数据与已确认不可达，统一七表检查口径。旧格式仍可读，未填入任何正式地理记录。
- 地理专项 34 项、B 侧 95 项、联合环境 111 项通过。6～8 个合成点覆盖 30、42、56 个方向。正式空库试跑开发模式通过，发布检查按预期失败。
- 真实地点、入口、开放条件和每个方向的步行成本待 AB 筛选及现场核验。未做正式路线求解或真机验证。

## 2026-12-21 · B P1.1 调研清单与正式库隔离

- 按新分工暂停旧名单及演示案例的正式选用。新增只读候选清单检查，首轮目标至少 20 处，不纳入正式 6～8 处景点及步行边统计。同步计划、交接和[验收记录](docs/B-acceptance.md)。
- 临时样例覆盖候选数量、引用、来源与发布隔离。专项 30 项、B 侧 61 项、联合 77 项通过。未读取真实调研清单，未选定景点或改写正式数据。

## 2026-12-21 · B P1.1 西湖内容读取与缺口报告

- 在 main 018b5ec 基线上新增 backend/content，按七份源表建立索引，检查字段、来源、资源、跨表引用和因果可达性。提供开发和发布两种检查及 JSON 报告。同步[说明](docs/B-content-checks.md)、周清单、验收和交接文档。
- 23 项内容测试、54 项 B 侧回归和独立环境 70 项联合回归通过。Android 构建与单测任务复用已有结果，到站脚本 10 组通过。正式库开发检查通过，发布检查因 14 类缺口按预期失败。
- 未写入正式素材。扩展字段待双方确认，未验真实资料、媒体许可、真机、在线模型和正式路线可行性。

## 2026-12-21 · 西湖经典原型版与离线检索

- 备份旧内容和校验套件。重填三主题、六身份、十驻点与 13 条去重人物记录，关联 15 个故事、45 个事件、40 个任务、60 条知识、8 条方言及 12 个结局。新增 Catalogue 与五例演示，更新校验、测试、填写说明与[交接](docs/west-lake-v1/03-ab-handoff.md)。
- python -m backend.services.knowledge.check_content 通过。python -m backend.services.knowledge.demo_content 实测三次对话上下文、一次隔代读卷、一次本人回忆。python -m pytest backend/tests -q 通过 92 项和 10 个子测试，单跑原契约与智能体通过 62 项和 6 个子测试。离线演示得到 heard_doubt，--witness 得到 CAUSAL_GAP。
- 尚未验证真实模型输出、连续会话、实地可达性、扩展任务执行、结局触发、音频授权与 UI。B 的地理数据仍为空。

## 2026-12-21 · 西湖素材库 V1.0 A 端数据与校验

- 正式写入 3 个主题、6 个游客身份、6 个 NPC、6 个母题和 8 条方言文字。按[合并交接](docs/west-lake-v1/03-ab-handoff.md)提供 8 组地点字段、60 条文化记录和 12 个结局，不占用 B 的地理与触发字段。周表更新 A1-1～7。
- 新增 backend/services/knowledge/check_content.py 和测试。运行 python -m backend.services.knowledge.check_content 通过。python -m pytest backend/tests -q -W error 通过 80 项及 17 个子测试。排除新版及历史内容套件后通过 62 项及 6 个子测试。离线 demo 和 --witness 分别得到 heard_doubt 与 CAUSAL_GAP。手工复核人物关系、来源和分主题使用限制。
- 未验证真实游览、地理成本、结局可达性、音频授权及 UI。没有将候选位置作为有效外键，40 个事件、40 个任务和 15 组替代尚未建设。未改 Android 或规划模型。

## 2026-12-21 · 撤回 A1.1 初稿，按新版架构重建

- 将旧主题、人物与专用检查器隔离到 backend/tests，旧交接单停用，重新打开 A1-1～3。见[重建说明](docs/content-restart.md)。
- python -m pytest backend/tests -q -W error -p no:cacheprovider 通过 69 项及 10 个子测试。含历史样例，未验证新内容、Android 或实地路线。

## 2026-12-21 · A1.1 西湖主题、人物和候选名单

- A1-1～3 写入 3 个主题、6 位游客和 8 位 NPC（共 12 人），关联 27 个资源。新增[盘点](docs/phase-1/01-content-inventory.md)、人物设计、ID 登记、五张矩阵与 [AB0-5 复核单](docs/phase-1/05-ab1-handoff.md)。同步周表，未勾选共同验收。
- 新增只读检查器与回归测试。联合环境运行 python -m backend.services.knowledge.check_content 通过，8 个候选地点、31 个主题内搭档组合。python -m pytest backend/tests -q -W error 通过 69 项和 10 个子测试，排除 test_content.py 的原套件通过 62 项和 6 个子测试。python -m backend.agents.demo 与追加 --witness 的离线演示分别得到听闻候选和 CAUSAL_GAP。
- 未验证现场可达、馆藏授权、小青传本与运行时披露控制。地点外键待 B 落库，五位原创 NPC 缺图。未改 Android、B 端模型与数据，未接真实求解或付费模型。

## 2026-12-20 · A0.5 契约复签、只读适配与交叉验证

- [A 端复签](docs/AB0-A-review.md) 记录 D1–D7、R1–R9、Android 依赖和 A1 边界。采用 B 公共模型，更新 A 智能体、Mock、模型探针输入、报文和轨迹；旧报文归档，历史真实日志未改。
- 共享交叉测试保留 A0 字段映射，改为正向验证 A0.5 完整报文。未改 B 模型、TripService、Room、正式素材。周表保留 AB 共同复验。
- A unittest 16→30、B 范围 pytest 31→32、联合 47→62 通过。规划专项 16、交叉 9 通过。离线 120→30 演示仅预览，必须亲见时一次 CAUSAL_GAP。未调用付费模型，未接真实求解、Android 持久化或实地验证。

## 2026-12-20 · 同步 main a5e8cd3 并完成 AB0 接口评审

- 范围：合并 origin/main（PR #14）；新增 [AB0 决议](docs/AB0-decision.md)、[交叉测试](backend/tests/test_ab0_crosswalk.py)、[因果缺口样例](backend/tests/fixtures/p04/causal_gap.json)；修改 `backend/models/planning.py`、`backend/tests/test_planning_contract.py`、[契约草案](docs/B-planning-contract.md)、[B 验收](docs/B-acceptance.md) 与 [B→A 交接](B-to-A-handoff.md)。未改 Kotlin、Room、Android 页面、正式公共契约或素材。
- 合并：B 分支与 origin/main 无分叉，快进至 a5e8cd3；仅 `CHANGELOG.md` 冲突，按"双方记录都保留"解决。合并前把未提交成果（含未跟踪目录）整体 stash，恢复后 5 张 PNG 哈希不变，`.py`/`.json`/`.md` 内容一致、仅换行符由 LF 变 CRLF。
- AB0：线上契约定为 B 的严格模型，A0 报文降为适配层输入并逐字段登记 45 项映射或丢弃理由；冲突码统一为五值闭集并新增 `CAUSAL_GAP` 区分确定性无解与超时；版本内嵌 `base`、从 0 起算、预览不发号；演示集冻结 `sudi`、`shouxin_zaihui` 与 `met_bai`/`doubt`/`heard_doubt`/`trust_bai`；主展示旅程定为断桥→（可跳）白堤→苏堤，预算 120、扰动剩余 30，A0 的 100/60/48 分钟作废。
- 验证：Python 3.12.7 的 `.venv` 下 `pytest backend/tests -q -W error --ignore=backend/tests/agents` 31 项通过（契约 16、交叉 8、原 HTTP 与求解器回归 7）；交叉测试单跑 8 项通过；读 `causal_gap.json` 输出 `CAUSAL_GAP`；`tool.json` 预览仍为 12 分钟与 `market`。A 的 agents 依赖不在该环境，未复跑其 16 项 unittest。
- 未验证/未完成：`/plan`、`/replan` 未实现；Kotlin 快照尚未承载 `route` 与实例 ID（B4-5/B4-7）；A 未复签 R1～R9；正式数据集、步行矩阵、内容时长与结局可达性未冻结。

## 2026-12-20 · A 端首日审查、智能体与 AB0 草案

- backend/ 增加 A 端隔离依赖、配置模板、OpenAI 兼容适配、五角色 LangGraph 示例和测试；.gitignore 排除虚拟环境与缓存。新增 [阶段报告](docs/phase-0/07-test-report.md)、[改造清单](docs/phase-0/02-dynamic-refactor.md)、[交接稿](docs/phase-0/06-ab-handoff.md) 和 JSON 样例，周表仅勾选 A0。未改 Kotlin、Room、正式契约或素材。
- 正式中文路径直接构建遇 AGP 路径检查和测试类加载失败。英文目录联接下 Gradle 8.7 执行 :app:testDebugUnitTest :app:assembleDebug 成功，40 项通过。API 35 模拟器两主题均以演示到站、内置剧本和本地试音完成；首趟验证 PNG 和重启恢复。
- pip check 通过，unittest 16 项通过。deepseek-flash 实测文本、JSON、中文意图、角色问候、工具请求与主动超时；真实意图驱动 Mock B 一次修正得到待确认预览。
- 未验证真机、实地定位、真实方言、拍摄录音分享、在线 Android 链路、真实 T1/T2、版本提交和 AB 联调。候选数据待共同审核。

## 2026-12-20 · B P0.4 共用规划模型与契约草案

- 新增规划数据模型、四组成功与失败 JSON、合成内容样例、契约测试及[字段字典](docs/B-planning-contract.md)。同步后端说明、周清单、B 验收和 A 侧交接，保留旧档及现有服务行为。
- 执行样例试读、契约测试和后端严格回归，预览为 12 分钟，15 项契约及全部 22 项后端测试通过。
- AB0 联合评审、真实 HTTP 规划与修复、模型工具调用及 Android 确认写入未验证。

## 2026-12-20 · B P0.3 图与求解器验证

- 在 backend/requirements.txt 固定 NetworkX、OR-Tools 及新增依赖，补充官方示例和三点有向图测试，更新启动说明、[选型记录](docs/B-solver-selection.md)、周清单和验收记录。
- Windows 11、Python 3.12.7 下 pip check 通过，后端严格测试 7 项通过。保留先后依赖时 9 分钟可行、8 分钟确定无解，取消依赖后最优耗时 5 分钟。
- 仅验证合成数据。未测正式旅程、真实模型、其他平台及规模性能。未修改服务接口与 Android 行为。

## 2026-12-20 · B P0.2 本地 FastAPI 服务

- 新增 backend 入口、健康路由、Pydantic 响应、依赖清单、配置示例、启动说明和请求测试。忽略虚拟环境及测试缓存，更新周清单、B 验收记录和 A 侧交接。
- Python 3.12.7 两个隔离环境 pip check 均通过，严格请求测试各 2 项通过。干净环境按固定版本安装后实际启动 Uvicorn，验证 /health 与 /openapi.json，无模型时明确返回不可用。
- 未验证 Python 3.14、其他平台、Android 真机、在线模型和算法。本次未修改 Android 代码。

## 2026-12-20 · B P0.1 旧旅程链路审查与基线回归

- 新增 [B 验收记录](docs/B-acceptance.md)，勾选周清单 B0-1。记录固定身份、两站顺序、任务结果索引、重复提交与旧档回放限制。未改应用代码或公共接口。
- 强制重跑 Android Debug 单测及构建，40 项测试全部通过，生成 APK。运行 tools/verify-arrival.ps1 通过，覆盖拍照后恢复、无录音结局、重复提交和写入回滚。
- 未验证真实 Room 并发、杀进程恢复、真机定位与媒体、在线模型。新命令 ID 重交相同结果的事件数待核对。

## 2026-12-20 · 排定 12 月 21–27 日任务与 AB 分工

- 新增[七天任务清单](docs/week-2026-12-21.md)，记录 A、B 任务和共同验收，明确接口、素材字段交接和周日原型交付范围。
- 同步项目首页、阶段计划、架构、素材库与填写手册入口。保留两站演示的原有记录，旧任务表折叠归档。
- 核对七天日期、任务编号、验收入口和本地链接，检查文档空白。仅调整文档，未运行应用构建、模型或算法实验。

## 2026-12-20 · 确定西湖篇目标架构

- 新增[项目总体架构](docs/architecture.md)，明确三个产品模块、七项创新、因果修复样例、数据与旧存档边界、AB 分工和验收目标。
- 更新 README、素材库流程和旧版 AI 示例入口。仅修改文档，未修改应用、运行构建或验证算法效果。
- 已核对 3+2+2 项创新、两张 Mermaid 图的代码块及新增本地链接，git diff --check 通过。

## 2026-12-14 · 添加两款 Logo 原图与透明版

- 在 `docs/design/brand/` 收录「入景」和「游点东西」的原图与透明 PNG，将品牌标识页的链接改为本地相对路径。
- 已比对原图 SHA-256，核对透明版尺寸、透明通道及深浅底显示效果。本次仅更新设计资源，未更改 Android 启动图标或运行应用构建。

## 2026-12-13 · 项目与队伍标识定稿

- 在项目首页和设计素材索引中新增[品牌标识](docs/design/brand.md)入口，记录「入景」项目 Logo 与「游点东西」队徽的原图链接和用途。
- 已核对两处相对链接和两个定稿文件 ID，`git diff --check` 通过。工作区下载时域名解析失败，PNG 原图尚未复制到仓库。未改动 Android 资源或执行应用构建。

## 2026-12-13 · 整合西湖素材库、AB 分工与 UI 设计

- 汇总 Android 首页、身份选择页、七个 JSON、交接文档及八页设计说明。在 README 增加协作入口，补充可离线查看的原稿与图层，未收录的参考图在对应页面标明。
- 复核 61 条资源记录与 69 个设计组件。初次构建的 JVM 测试进程找不到 GradleWorkerMain，在纯英文路径下核对相同构建输入后离线重跑 `:app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin` 成功。40 个测试全部通过。
- 未重测模拟器、真机或在线模型。候选图和新交互顺序尚未接入运行时。

## 2026-12-13 · 西湖素材库小范围检查与候选美术补齐

- 调整 `docs/west-lake-database.md`、`west-lake-content/README.md` 和 `ai-rules.md`，明确 Demo 固定流程的适用范围。正式路线可跨站复用任务、按需安排多项任务，剧情衔接和结局可回应此前选择。
- 按设计目录 `catalog.csv` 与实物 SHA-256 去重。复用项目已有 34 张位图，将缺少的 24 张原图放入 `west-lake-content/art/` 并追加到 `assets.json`。11 个 SVG 均有同名 PNG，采用位图。人物和主题图仅供候选。
- Python 检查通过，七个 JSON、七类填写样例和 AI 输入输出均可解析，任务复用、示例分支、本地链接及 20 个 AB 任务编号通过检查。61 条索引的 ID、路径、文件哈希各自唯一，覆盖设计目录全部 58 张组件位图与 3 个 Debug 音频。PowerShell 调用 System.Drawing 成功读取 58 张图片。
- 本轮只检查静态素材和文档，未重跑 Android 构建或设备流程。候选图接入、动态任务编排和真实模型效果待 AB2、AB3 验证。

## 2026-12-13 · 西湖结构化素材库、生成示例与 AB 分工

- 范围包括 `docs/west-lake-database.md`、`west-lake-content/` 和 `B-to-A-handoff.md`。建立六个空内容数组，索引本机 34 张图片和 3 个 Debug WAV，提供七类填写示例、一次生成输入输出及 AB0～AB3 共 20 项任务。示例与正式数据分开，Android 源码、工程配置、Room、演示场景和备用剧本均沿用工作区现状。
- 使用 Python 标准库读取七个 JSON、README 七段示例及 AI 两段示例。字段表、主键、交叉引用、资源路径、多对多关系、候选时长、分支集合、文档链接及任务卡检查通过。核对 Debug APK 内 scene.json 和两份备用剧本与共享源文件逐字节一致。
- 离线 Gradle 首次遇到默认签名目录拒绝访问，切换工作区 Android 用户目录后 Release 的 AAPT2 启动失败。使用本机 SDK 的 AAPT2 和下列进程级配置复跑成功。Debug APK、Release Kotlin 编译通过，12 组 JVM 测试共 40 项，失败、错误和跳过均为 0。保留 SDK XML、Kapt 语言回退、冗余条件及 MediaRecorder 弃用等警告。

```powershell
$env:JAVA_HOME=(Get-ChildItem -LiteralPath "$env:TEMP\everlogue-jdk17" -Directory | Select-Object -First 1).FullName
$env:GRADLE_USER_HOME=(Resolve-Path -LiteralPath '.gradle').Path
$env:ANDROID_USER_HOME=Join-Path $env:GRADLE_USER_HOME 'android-user'
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --max-workers=2 "-Pkotlin.compiler.execution.strategy=in-process" "-Pandroid.aapt2FromMavenOverride=$env:TEMP\everlogue-sdk\build-tools\35.0.0\aapt2.exe" --continue --offline --no-daemon --console=plain
```

- 未验证新库运行时读取、动态路线及双 PHOTO 示例、真实模型、真机媒体、实地 GPS 和正式方言。未执行设备演示到站或独立 verify-arrival.ps1。正式名单、现场参数与音频许可待团队确认。

## 2026-12-12 · 02 选择身份界面

- 素材：桌面 `Everlogue_Role_02.zip`，使用 `role_west_lake.jpg` 背景、四套 `role_*` 立绘/`avatar_*` 头像/`name_*` 题签、`role_brush_ring` / `role_selected` / `role_prev` / `role_next` / `role_stamp` 等图层；按钮与声音图标复用首页。
- 修改范围：新增 `RoleSelectionScreen`，按 841×1870 原稿坐标按高度等比映射；四身份可点头像或左右切换，立绘/题签交叉淡入，选中圈随下标平滑移动；原生标题、两行小传、“确认身份”按钮与返回/声音控件。首页“开启旅程”改为进入身份选择，确认后回到主题选择（故人重逢/江湖送信）。
- 验证：Debug 构建通过；API 35 模拟器清数据安装，首页点“开启旅程”进入“选择身份”，显示画坊学徒小传与确认按钮，截图 `demo-p2/role-selection.png`。角色切换、确认后的主题选择与真机字体尚未逐步核对；身份暂未写入后端，仅作为界面选择。

## 2026-12-12 · 首页按分层素材包重制（动效版）

- 素材：桌面 `Everlogue_Home_V2`，使用 `west_lake.jpg` 山水底图、`rujing_title.png` 飞白题字、`west_lake_seal.png` 朱砂印、`gold_arc.png` 金环、`traveler_boat.png` 小舟、`ink_button(_pressed).png` 笔刷按钮及地点/声音/书册/菱形图标。
- 修改范围：按原稿 841×1870 坐标等比映射；题字竖向上墨、金环轻摆、印章延迟落印回弹、小舟缓慢漂移、背景极慢推近；主按钮按下切换墨迹扩散态并缩放，原生金字保持可改；顶部地点/声音、游记、主题面板均为原生控件。未改动行程内页面。
- 验证：Debug 构建通过；API 35 模拟器安装后截图 `demo-p2/home-layered.png`，首页显示山水、题字、印章、按钮与图标，主题面板可打开；动效与真机性能尚未逐帧核对。

## 2026-12-12 · 首页按确认稿整幅落地（终版）

- 参考：用户提供的 V2 确认稿（841×1870，见会话图片）；裁掉 iOS 状态栏与底部指示条后存为 `app/src/main/res/drawable-nodpi/home_v2.webp`（841×1740，386 KB）。
- 修改范围：`HomeScreen.kt` 改为整幅插画全屏 `ContentScale.Fit` 展示，保留原稿题字、朱砂印、小舟旅人和两个入口；用透明热区对位“杭州·西湖 / 声音 / 开启旅程 / 我的游记”。点“开启旅程”在底部弹出故人重逢/江湖送信选择，点游记给提示。行程内页面不变。
- 验证：Debug 构建通过；API 35 模拟器清数据安装，点“开启旅程”原生面板出现“选择一段西湖故事 / 故人重逢 / 江湖送信”，返回后仍为首页；截图 `demo-p2/home-v2-final.png`。真机字体、全面屏比例和原稿逐像素对照尚未验证。

## 2026-12-12 · 首页 V2「青绿江湖」按 01-home.md 落地

- 参考：桌面 `01-home.md` 选定的 V2「青绿江湖」；原稿链接未随文件分发，按文字描述实现左上赭橙云霞、右侧青绿山体、湖面与云雾留白、中央竖排浓墨“入景”、右侧朱砂“西湖篇”印、湖上小舟与青衣旅人。
- 修改范围：重写 `ui/HomeScreen.kt` 并让 `MainActivity` 在无行程时全屏渲染首页（不再受页面 24dp 内边距和滚动容器影响）。顶部保留“西湖篇 ⌄ / 杭州 · 西湖”和声音入口；主操作黑色笔刷底“开启旅程”，点开后在原位展开“故人重逢 / 江湖送信”主题选择；次操作“我的游记”。行程内页面未改动。
- 验证：Debug 构建通过；API 35 模拟器清数据安装后截图 `demo-p2/home-v2.png`，竖排题字、朱砂印、开启旅程/我的游记等文案完整，点击“开启旅程”可展开两段故事。真机字体、原稿目视对照与动效尚未验证。

## 2026-12-12 · 主界面新中式视觉改版

- 参考图：项目仓库内未发现效果图，按本机下载目录当天新增的第一张 `IMG_0289.PNG`（新中式纸感、墨绿与暖金配色）做风格迁移；如果参照对象不是这张，下一轮可按正确文件调整。
- 修改范围：新增 `ui/HomeScreen.kt`，把无行程时的首页改为纸感底色、书法感衬线标题、西湖水墨主视觉、两段主题卡（故人重逢 / 江湖送信）和底部“首页 / 行程 / 故事卡”导航；点击主题仍调用原有 `vm.prepare(...)`，行程中的到站、任务、结局页面未改。
- 验证：Debug 构建通过；API 35 模拟器安装后截图 `demo-p2/home-redesign.png`，首页显示“入景 / 选择一段故事 / 故人重逢 / 江湖送信”等完整文案，未进入行程流程。真机视觉与字体回退尚未核对。

## 2026-12-11 · P2 演示候选包验收

- 修改范围：仅补充 `README.md` 的演示候选包安装、两趟点击顺序、预期结果与演示素材说明，并在 `ROADMAP.md` 记录验收；本轮没有代码改动。
- 实际验证：从专用 API 35 模拟器的未安装状态安装 Debug APK（提交 `2c55988`，10,266,217 B，SHA-256 `E002BEF4180E4AE6A8A71C4DA4785050767E43FC2D1EE294B23A49617C8AF949`），两趟使用同一 APK：
  - 第一趟故人重逢×柳影：相册选图、允许故事卡用图；两站演示到站、`phrase_01` 播放完成；结局“西湖·故人重逢”、`ending_willow_phrase_01`；导出/分享 900×1223、92,849 B 含照片卡，接收端实际打开。
  - 第二趟江湖送信×湖光：系统相机拍照、默认不用于故事卡；两站演示到站、`phrase_01` 播放完成；结局“西湖·江湖送信”、`ending_water_phrase_01`；导出/分享 900×1200、89,159 B 文字卡，接收端实际打开，未沿用第一趟主题、照片或授权。
  - 对照图保留在 `demo-p2/p2-trip1-old-friend-willow.png` 与 `demo-p2/p2-trip2-jianghu-water.png`（本地文件，未入库）。
- 尚未验证：真机第三方分享、真实相机与实地 GPS；模拟器相机使用 `-camera-back emulated`，相册图为演示素材，方言为 Debug 提示音。

## 2026-12-11 · A1-2 故事卡用图撤回与分享一致性

- 修改范围：分享前不再无条件复用已导出的 PNG。`StoryCardSharePolicy.shouldReuseExport()` 只在“导出时的用图授权”与“当前授权”一致时复用导出 URI；撤回后即使旧 PNG 仍可读，也重新渲染并覆盖 `files/exports/share-<tripId>.png` 私有副本再分享。结局页撤回开关旁增加说明，用户已导出的旧 PNG 不会被改动。新增 5 项分享来源判定测试。
- 实际验证：Debug、Release Kotlin 编译通过；29 项 JVM 测试 0 失败；`git diff --check` 通过。API 35 模拟器 + ShareCatcher：
  - 路径 A（`eac098aa-2bb5-4555-acbf-488e5915307c`）：允许后导出含照片 PNG 94,882 B（900×1223，照片区与源图 MAE 0.0），预览截图橙色照片像素 105,060；撤回后同一预览降为 0，重新导出文字卡 90,510 B（900×1200），分享接收端 `bytes=90510`，旧导出文件哈希与时间戳不变。
  - 撤回后旧照片导出仍可读时再分享：接收端走 `content://com.everlogue.app.photos/exports/share-eac098aa….png`、90,510 B，没有复用 Downloads 里的旧照片导出；随后强制停止重开仍为文字卡。
  - 路径 B（`abd05846-b3cd-4fe7-a8d1-aa4828fdd666`，不导出）：私有副本含照片 91,033 B（900×1223）；撤回后同一路径覆盖为文字卡 89,461 B（900×1200），接收端实际打开；强制停止重开后仍无照片。
  - 跨行程：A 已撤回时，B 的已授权卡片仍以 91,033 B 含照片分享；旧行程继续显示无照片文字卡。两趟的景点、结局事件均保留（A：willow / `ending_willow_phrase_01`；B：water / `ending_water_phrase_01`）。
- 尚未验证：真机微信等第三方接收端；系统“仅本次允许”等授权逐次变化；B 侧故事卡数据接口不变，本轮未改。APK SHA-256 `E002BEF4180E4AE6A8A71C4DA4785050767E43FC2D1EE294B23A49617C8AF949`。
## 2026-12-12 · 按用户授权提交并发布合并结果

- 用户已检查本地冲突整合结果并授权提交、推送 B，再合入 main。复用前一条记录的 Debug/Release Kotlin 构建、39 项单测及十组离线验收；提交前确认原 29 项暂存内容无新增源码改动、无未合并路径，差异检查通过。
- 发布前 fetch 发现远端 B 已有 `0011b90`，main 已由 PR #12 形成 `1264a4f`，两者内容树相同，与本地已验证整合不同。保留远端全部提交历史，继续整合本地对版本目录、双音频、Provider、分享授权和定位等修正，再作普通快进推送；不强制推送或重写历史。
- 原合并已提交为 `96a0a86`，随后正常合入远端 `1264a4f` 的历史。重新逐块处理重叠的合并，保留有效功能、双方完整文档记录和远端无害格式调整，清除旧合并中的错误装配参数、重复成员与孤立大括号；B 的核心实现、内容包及旧存档数据格式没有变化。
- 最终发布候选实际复验：同一 Gradle 命令再次 BUILD SUCCESSFUL（1 分 19 秒，64 项任务，15 执行/49 最新），12 suite、39 tests、0 失败/错误/跳过；B 离线十组 PASS。新 Debug APK SHA-256 为 `1D9BA578A8EAB20C2011989A17D433C7583B8E8745E8D9EB937B31491E63E8B3`。发布前核对远端仍为 `B@0011b90` / `main@1264a4f`；采用包含两者的后继合并提交推送。
- 本轮继续使用内置剧本和本地音频，不接真实 AI/TTS；手机媒体、正式方言/许可及实地 GPS 等未验证项沿用上一条，不因发布改变验收结论。实际提交号、推送与 main 合并结果在交付回复中核对。

## 2026-12-12 · B 合并 origin/main 的冲突整合（未提交）

- 合并基线：`B/HEAD=9c25c4346c21b0ce30ce2e874baeb42968091976`，`MERGE_HEAD=2ef53e60c54016ecf1a995a4526297cd1629235c`。开始时索引有 10 个双方修改冲突、16 项已暂存改动、4 项未暂存修改和 CaptureFileProvider 新文件；工作区已有人工作过的无标记整合结果。逐项阅读三阶段及双方完整增量，备份到系统临时目录 `everlogue-merge-20261212-c706cxtw`，继续该合并，不执行 abort/reset，不选择整文件 ours/theirs。
- 保留 B 的全部剧本、场景/开发样例、contracts Kotlin 类型、TripService/TaskRules/StoryService、Room 与存档逻辑，以上实现和内容相对合并前 HEAD 无变化。A 的 VersionedScenePackRepository 接入 v1/v2/v3；新行程仍绑定 v3，旧行程按原内容恢复。三份历史记录文档合并双方全部新增条目，逐行核对没有丢失。
- 页面/媒体：保留 A 的短句资料展示、大图预览、地图 Intent、接收方空态、拍照取消/空结果策略、录音播放器及新增测试，整合 B 的照片/录音私有副本、逐短句录音索引和授权、双普通话 WAV、录音可选与历史引用恢复。`.photos` 旧 URI 与 `.media` 新 URI 使用不同 Provider 类并共存；沿用已有人工作出的 CaptureFileProvider 兼容处理。分享每次重新读取本趟成果并重查当前用图许可，生成独立 PNG，不复用可能含已撤销素材的旧导出。
- 定位：保留 A 的距离/半径/状态与显式确认，同时保留 B 的 WGS84/GCJ02 转换和连续定位过滤。修正错误放进 ArrivalFilter 的重复确认方法；未知坐标和无效半径继续拒绝。首次权限回调区分“测距”和“连续自动到站”，避免连续模式授权后误走仅测距。录音中禁用示范播放，真实播放完成才可推进。Debug 坐标仅用于测试，生产场景 PENDING 不改变。
- 实际验证：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 通过，1 分 37 秒，64 项任务（16 执行、48 最新）；12 个 suite、39 tests、0 失败/错误/跳过。`tools/verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'` 十组 PASS，含两场景各八组合、旧 v1/v2 恢复、存储失败及媒体归属、AI 文档/模型替身。Debug APK 为 10,632,835 B，SHA-256 `AD61B850283FCCCDC9F00FC3BCFB0492A3E339B68D3D5EA2D5E7BE7E55E16202`。构建只报告 Kapt 语言回退、旧 MediaRecorder 构造器弃用和冗余条件等警告，无失败。
- 完整性检查：16 项原已暂存改动的工作区内容均与本轮开始时相同，4 项原未暂存修改和 CaptureFileProvider 也逐字节保留；仅按清单暂存解决结果及既有必要接线，不删除新增文件。最终检查无未合并路径、无冲突标记、差异检查通过；保留 MERGE_HEAD，停在“冲突已解决、合并未提交”状态，不 commit/push。
- 未验证：本轮未安装 APK 或复验手机拍照/选图/录音/分享/权限、GPS 与地图接收端。原 A/B 设备记录均保留为对应旧 APK 的历史证据，不当作本次合并设备通过。正式方言/许可、实地坐标与半径、地图配置及恢复分类页面仍待交付；未接真实 AI/TTS。

## 2026-12-11 · B AI 接入准备（仅文档与测试替身）

- 核对 ScriptModelClient、HttpScriptModelClient、StoryService、有限尝试与同主题备用、PersistedTripService 保存/恢复，以及 A 的 AppGraph/准备页/播放装配点。新增 AI-INTEGRATION.md，含身份、主题、路线、NPC 与文化资料输入说明、完整 v3 剧本 JSON、现有分支校验、来源及旧游览恢复。明确当前 NPC 仅传 ID、cultureNotes 未传；服务端按同版本目录补齐仍待实现。
- 标记出发前完整剧本生成与固定短句方言合成两个待接入点；合成链始终保留本地备用，实际播毕才可提交。供应商凭据由可信服务端管理，客户端只持团队网关会话凭证。记录当前 HTTP 10 秒连接/20 秒读取、默认总尝试 2 次，以及尚无总截止、阻塞 I/O 即时取消、体积限制或 TTS 实现。更新契约说明、B-to-A 装配交接及验收入口文档，不改应用源码、公共签名、内容版本、Room 或音频文件。
- 新增 AiPreparationAcceptance.kt，直接解析文档完整 JSON，以内存 ScriptModelClient 和既有 TripStore 替身验证当前八组合、ONLINE 来源持久化、重启不重生成、1/2/3 总尝试、坏响应/超时替身同主题回退、备用缺失/损坏及取消不写记录。tools/verify-arrival.ps1 增加该组，实际十组 PASS；既有 HTTP 检查只访问本机 127.0.0.1 服务替身，无供应商请求。
- 实际验证：`./tools/verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'` 退出 0；`./gradlew.bat :app:testDebugUnitTest --tests '*GeneratedScriptJourneyTest' --tests '*DialectPlaybackGateTest' --offline --no-daemon --console=plain` 成功，18 秒，2 tests、0 失败/错误/跳过。前轮记录中的 28 项内容/音频及实现文件哈希不变（扩展的 verify-arrival.ps1 除外），`git diff --check` 通过。复用前轮 APK 构建，本轮没有重新 assemble。复制命令与检查重点见 AI-INTEGRATION.md。
- 未验证：真实模型质量/成本/时延、实际网络超时与取消、网关认证和服务端内容目录、TTS 与方言准确性、声音许可、手机播放。当前短句/正式音频仍待核实。本轮未调用真实模型或 TTS，全部改动留本地未提交、未推送。

## 2026-12-11 · B 内容审读、场景包校验与旧版本恢复

- 基线 `B@e004fe8`，保留开始前已有 A 媒体、路线、工程及 P1 分享改动。校对两主题动机、两站回应及八条结局，修正第二站只引导招呼却允许告别的不一致；“再会”的拟用释义为“再见”，“期待再会”列为剧情引申。西湖内容升至 3，原 v2 从基线逐字节归档，v1 不变，稳定 ID 沿用。复核三条资料链接，保留坐标/方言 PENDING 和普通话 WAV 发布许可缺口。
- 新增统一场景解析与 `validateSceneBundle`，拒绝重复 ID/选项、断开引用、未知格式/枚举、孤立节点及未覆盖主题/标签/短句分支。新增独立 ID 的 `dev_workshop@1` 虚构开发包，在同一核心服务验证八条组合，不新增正式景区或页面。恢复新增 TripReadProblem/TripReadException，区分内容缺失、格式不支持、内容/历史损坏和存储失败，失败保留原记录；历史任务仍不重读媒体。
- 调用方同步：A 的 AppGraph 可读 v1/v2/v3，TripViewModel 新行程绑定 v3，卡面试音说明覆盖 v2/v3。契约、状态/架构、样例、来源说明和 B-to-A 交接同步；A 分类恢复提示尚待接入。格式 1、Room version=1 原表不变，旧缺可选字段继续兼容，未知格式明确报错且不清库。
- 实际验证：`tools/verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'` 九组 PASS，含当前西湖八组合、开发包八组合、旧 v2 八条升级恢复、v1 回归及错误注入后不改原行。Gradle Debug 构建、Release Kotlin 编译和 JVM 单测通过（BUILD SUCCESSFUL，64 项任务；6 suite、16 tests、0 失败/错误/跳过）；`git diff --check` 通过。输入/APK 哈希见 `tools/content-baseline-20261211.json`。详细输入、结果与复制命令见 `tools/CONTENT-CHECKS.md`。
- 未验证：当前 APK 手机安装与逐趟、真实声音、A 分类恢复提示、真实 Room 新表迁移或损坏数据库注入、实地 GPS。正式方言与授权音频、可用坐标和地图配置仍待交付，不据此标记 P1 全部完成。未接真实 AI，未提交或推送。

## 2026-12-10 · P1 PNG 分享及联调核验

- 在已有未提交的 A 媒体与路线改动上增加系统 PNG 分享。每次分享重新读取成果并核对照片许可，使用独立缓存文件、专用 FileProvider 路径和临时读取授权打开系统面板。扩展 B 的八组合验收，检查照片/录音跨行程拒绝、重复到站、授权变化与素材删除后的进度及成果一致性。
- 实际验证：Debug 构建、Gradle 单测与 Release Kotlin 编译通过，6 suite、16 项 JVM 测试全部通过；离线六组 PASS。API 37 模拟器保留数据覆盖安装成功，真实系统选图后首站提交、强停重开恢复原 tripId，拒绝定位仍可手动到站，本地试音播毕后无录音完成。系统分享面板和生成 PNG 已核对有授权照片、授权撤销文字卡及缺图降级。八条新组合为服务验收，模拟器本轮复验的是原 v1 故人柳影行程。逐项与 APK 哈希见 ROADMAP。
- 未验证：真机拍照/选图/播放/可选录音，八组合设备逐趟、有效模拟 GPS 和实地定位。弱网只验证本地生成与分享不受影响，地图未配置，未验证在线地图故障。两站坐标和正式方言均待核实。P1 尚未全项完成。

## 2026-12-11 · A1-1 到站页外部地图

- 修改范围：新增 `MapTargetPolicy`（VERIFIED WGS84 才给精确坐标，否则按“杭州 + 站名”搜索）及 3 项 JVM 测试；`TripViewModel` 暴露当前站点 `Place`；到站页新增“在地图中查看 / 在地图中搜索站名”，Debug 构建另有明确标注的测试坐标入口；Manifest 增加 `VIEW geo` 查询。未接入地图 SDK 或 Key，未申请定位权限即可查看。
- 实际验证：Debug、Release Kotlin 编译通过；28 项 JVM 测试 0 失败；`git diff --check` 通过。API 35 模拟器 + 本地 MapCatcher：行程 `b81e6d10-abed-40c6-9d89-7e1ce3edc2a0` 第一站发出 `geo:0,0?q=杭州 柳浪闻莺`，返回后仍在该到站页、tripId 与事件数不变（1）；Debug 入口发出 `geo:30.241,120.149?q=30.241,120.149(柳浪闻莺)`；禁用唯一地图接收方时提示“未找到可打开地图的应用，可继续当前行程。”；撤销定位权限后仍可打开地图且未产生到站事件；完成第一站后第二站发出 `geo:0,0?q=杭州 清河坊`，未沿用第一站，事件数保持 3。
- 尚未验证：真机上高德/Google Maps 的目标点目视核对；B 的 VERIFIED 坐标到位后的精确 `geo:` 目标；应用内地图（本轮不接 SDK）。APK SHA-256 `636B332AFD5C6ED5D19745B4BF53C264F7D23AF69A225FC032946AA2F81AC79E`。

## 2026-12-11 · A1-1 GPS 到站距离与模拟器验收

- 修改范围：`LocationArrivalPolicy` 增加距离、`ArrivalCheck/ArrivalStatus` 与 `withinRadius`；`TripViewModel` 拆分“测量距离”和“确认到站”，保存距离/半径/状态并阻止重复确认，换站清理；到站页增加定位状态、距离、Debug 坐标标识和分步按钮；新增 `DebugArrivalTargets`（仅 Debug，50 米测试半径）和边界单测。生产仍只接受 VERIFIED 的 WGS84 坐标与正半径，不使用场景 `initialTriggerRadiusMeters`。
- 实际验证：Debug、Release Kotlin 编译通过；25 项 JVM 测试 0 失败；`git diff --check` 通过。API 35 模拟器注入位置：行程 `396b3815-a551-4da0-a10a-854f0ef816ac` 第一站 100 米被拒、20 米通过；第二站（清河坊）100 米被拒、20 米通过；Room 共 2 条 `arrivalSource=GPS`，双击确认只 1 条；拒权与关闭定位均有提示并可恢复。APK SHA-256 `A125184FAECFD0D565A37E0D5B233A098BC69B1E6D4F138756411F376AEA5348`。
- 尚未验证：地图入口与目标点展示（无 SDK/Key/入口）；真机实地 GPS；B 的正式 VERIFIED 坐标、坐标系与半径（当前两站 PENDING，`initialTriggerRadiusMeters=80` 仅为建议）。Debug 测试坐标不进入 Release。

## 2026-12-11 · AB1-1 故事卡预览分享

- 修改范围：结局页的缩略故事卡可点击打开全屏预览（Compose `Dialog`），预览内含大图、同一个“分享故事卡”和“关闭预览”。预览复用结局页已有的 `shareCard`、`StoryCardSharePolicy` 与 FileProvider：优先分享可读的导出 URI，缺失时复用该 tripId 的稳定私有副本，不新增第二套导出流程。已提示“点击卡片查看大图，可在预览中分享”。
- 实际验证：Debug、Release Kotlin 编译通过；21 项 JVM 测试 0 失败；`git diff --check` 通过。API 35 模拟器 + ShareCatcher：故人重逢×柳影 `b090fd63…` 未导出时从预览分享，生成副本 94,882 B，接收端 `900×1223 bytes=94882`，页面提示“使用应用内故事卡副本”；导出 `入景-b090fd63.png` 后从预览分享，接收端 URI 为 Downloads `document/18`、同尺寸同字节；取消分享后仍留在预览，关闭回结局页。另一趟故人重逢×湖光 `f92e2380…`（竖图）从预览分享，副本 89,461 B，接收端 `900×1200 bytes=89461`，确认为新行程卡片。
- 尚未验证：真机第三方应用（微信文件传输助手等）的接收与保存；未连接真机，本轮按指示先完成预览入口；无接收方与导出文件失效路径沿用上一轮模拟器证据。APK SHA-256 `85C9AA4B25F7FE2279613BDFC575ED904AEED76ADBD586D582EB89FD0C3E2605`。

## 2026-12-11 · AB1-1 故事卡系统分享

- 修改范围：结局页新增“分享故事卡”，复用导出结果：已导出且可读的 content URI 直接通过 `ACTION_SEND` + `FLAG_GRANT_READ_URI_PERMISSION` 分享；导出文件失效时按 tripId 生成一份稳定的应用私有副本（`files/exports/share-<tripId>.png`），经现有 FileProvider 暴露，重复分享复用同一文件。新增 `StoryCardSharePolicy`（完成态与文件命名）及 2 项 JVM 测试；Manifest 增加 SEND/image/png 的 `<queries>`，FileProvider 增加 `exports/`。
- 实际验证：Debug、Release Kotlin 编译通过；21 项 JVM 测试 0 失败；`git diff --check` 通过。API 35 模拟器 + 本地接收应用 ShareCatcher：故人重逢×柳影 `b57549cc…` 导出 94,882 B 后分享，接收端读取 `900×1223 bytes=94882`（URI 为 Downloads 文档）；取消分享返回结局页并可再次分享；重复分享未新增导出文件；删除导出文件后分享自动改用私有副本（接收 URI 为 `content://com.everlogue.app.photos/exports/…`，字节与尺寸一致），重复分享仍只有一个副本；另一趟 `bc9d93f2…` 分享读取 `900×1223 bytes=93492`，使用新行程自己的导出。临时禁用 ShareCatcher/信息/打印/蓝牙后分享，页面提示“未找到可接收图片的应用。”，未弹面板。
- 尚未验证：真机分享到微信/相册等真实第三方应用与接收端保存行为；无接收方面板空态由禁用系统接收方模拟，未在原生空列表环境复现；分享后接收端二次转发的权限边界未测。APK SHA-256 `9925FE62BCC6033D64DB36C39ADA2039084EF5815A0D81E1B9E40D0E4512938C`。

## 2026-12-11 · phrase_01 三趟补齐与游客可选录音

- 修改范围：新增 `TripRecorder`、`RecordingPlayer`、`RecordingResultRulesTest`；`TripPhotoStore` 实现 `saveRecording`（RECORDING、tripId、默认无卡片用途）、`selectedRecording`、`playRecording`，并修复 `findReadableAsset` 误把非 PHOTO 素材判为不可用；`TripViewModel` 增加录制/停止/回听/删除状态与离页清理；`MainActivity` 增加录音区与麦克风权限拒绝提示；Manifest 增加 `RECORD_AUDIO`，FileProvider 增加 `recordings/`。未改 B 的契约与规则。
- 实际验证：Debug、Release Kotlin 编译通过；19 项 JVM 测试 0 失败；`git diff --check` 通过。API 35 模拟器新增三趟 v2 `phrase_01`：故人重逢×湖光 `fa08a068…`→`ending_water_phrase_01`，江湖送信×柳影 `6e94bf39…`→`ending_willow_phrase_01`，江湖送信×湖光 `b6782198…`→`ending_water_phrase_01`；三张卡 91,500/92,703/93,164 B，均 900×1223 且图库打开，卡内照片区与所选用图的 MAE 0.37/0.07/0.07。相机照片强停恢复、取消拍照保留原图、新行程不带旧图同轮复验。录音：允许麦克风后保存 38,373 B m4a、回听完成、提交事件含 `recordingAssetId`；拒绝麦克风后提示且无录音完成结局。
- 尚未验证：真机麦克风与音质；`phrase_02` 设备结局（仍缺音频）；v2 其余四个组合；B 离线验收本轮未重跑（改动仅在 A 侧 media/UI，未触及 B 编译单元）。APK SHA-256 `7ABA09DF5682D68D3646FFBEE4F8C137FBD1A35169592BBC3DFDBE5DE6E6A13C`。

## 2026-12-11 · A1-2 西湖 v2 双短句选择

- 修改范围：`AppGraph` 新行程改用根目录 v2 场景与剧本，保留 `v1/`；新增 `VersionedScenePackRepository` 按绑定版本取包。`TripViewModel` 从 `allowedPhraseIds` 与 `phraseDetails` 生成 `phraseOptions/selectedPhraseId`，新增 `selectPhrase()`（先取消播放门），播放与提交都使用当前选择。`MainActivity` 清河坊页改为短句选项 + 资料/素材状态 + 播放/确认。新增 `DialectAudioCatalog`。未改公共契约、Room 与 B 侧服务。
- 实际验证：Debug 构建、Release Kotlin 编译通过；17 项 JVM 测试 0 失败（新增版本路由、切换短句门禁、音源目录）；`git diff --check` 通过；B 离线六组 PASS（含 8 个 v2 组合）。API 35 模拟器：旧 v1 行程 `dceef19b…` 只显示 `phrase_01` 并完成 `ending`；新 v2 行程 `2a0bfdfe…` 显示两条候选，`phrase_01` 完成 `ending_willow_phrase_01` 并导出 94,882 B 带图卡（照片区对照 MAE 0.07）；播放中切到 `phrase_02` 无“已播毕”、确认不推进；`phrase_02` 显示无音频且不能确认。APK SHA-256 `E2C34166C4DE71BDF1F3BBB4AA647DE8979E5EE48189FE6D548C8FD4DB404260`。
- 尚未验证：`phrase_02` 的端到端结局（缺音频，仅离线八组合与服务层验证）；v2 八组合的 Android 设备实测（1/8）；真机与正式音频。P0 状态保持“A 端设备复验通过，待 B 确认”。

## 2026-12-11 · A1-2 现场拍照（相机）初版

- 修改范围：新增 `media/CaptureResultPolicy.kt` 与 `CaptureResultPolicyTest.kt`；`MainActivity` 的拍照回调按“取消 / 空文件 / 可导入”分支处理，导入失败或行程变化时删除临时文件并提示；`TripViewModel.selectPhoto` 的丢弃回调增加 `stale`/`failed` 原因；`TripPhotoStore` 用同一策略判断自有 FileProvider 权限。Manifest、FileProvider、`res/xml/capture_paths.xml` 沿用上一轮未提交改动。未改公共契约、Room、B 侧服务与样例。
- 实机修正：移除 `resolveActivity(ACTION_IMAGE_CAPTURE)` 预检，Android 11+ 包可见性会把它判成无相机并禁用按钮；改为启动失败时提示。
- 实际验证：Debug 构建、`:app:testDebugUnitTest`、`:app:compileReleaseKotlin` 通过（64 个任务，11 项 JVM 测试、0 失败）；`git diff --check` 通过。API 35 模拟器 + `com.android.camera2` 上完成：相册照片→取消拍照（原 asset `cb7b4a1d…` 保留、提示正确）→重拍替换（`d3261170…`，74,424 B）→柳影提交→强停重开同 tripId/assetId→结局打开授权→`入景-b37a2208.png` 86,190 B 图库打开，卡内照片区与拍摄 JPEG 的 MAE 0.36（文字卡 40.1）；第二趟 `a2440b8a` 无旧素材、拍照 `afda12d0…`、授权 false、文字卡 `入景-a2440b8a.png` 81,160 B。另验证禁用相机应用时提示“无法打开相机”、横屏重建期间拍摄仍导入同一行程 `d8b9975a`（`0c394f5d…`）。
- 尚未验证：设备上的空图片注入、相机打开期间切换行程、进程死亡中断、相机权限拒绝与真机；遗留 12/09 的 0 字节采集文件 `290fd2c9….jpg` 未被引用。双音频、录音与地图未开始。APK SHA-256 `7E95DCD35472F1A77AA04748F2F9B04C8E138CDE5195CA1444DB253FF075EE8B`。

## 2026-12-11 · AB0-1 合并版 `ff1c18e` 设备复验

- 修改范围：未改应用源码、公共契约、样例或资源。原 `dev-a-android` 工作区的 P1 拍照改动（4 改 1 增）保持未提交；另建 detached worktree 检出 `ff1c18e` 构建验收 APK。本文件、`ROADMAP.md`、`B-to-A-handoff.md` 仅追加本轮记录，未 commit、未 push。
- 构建与离线：干净版本执行 `:app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain`，`BUILD SUCCESSFUL`（64 个任务执行），7 项 JVM 测试 0 失败，`git diff --check` 通过。`verify-arrival.ps1` 六组全 `PASS`（v1 五组 + v2 八组合）。APK 为 `app/build/outputs/apk/debug/app-debug.apk`，10,163,001 B，SHA-256 `E124922BA47F8C72D8BF40AA4746898252E57B5A7438106508C95973ACAF0EFB`。
- 设备：AVD `Everlogue_API_35`，`Android SDK built for x86_64`，API 35，`-no-audio`。已装应用与本 APK 证书同为 `fa337eeb…`；`adb install -r` 成功并保留原有数据（含 12/06 四趟）。
- 实际验证：故人重逢×柳影 `5d99a4c0`（授权 true，带图卡 88,513 B，首站后强停重开恢复同 tripId/assetId）、故人重逢×湖光 `d6147d7b`（取消选图不推进，授权 false，文字卡 81,160 B）、江湖送信×柳影 `51c52cd1`（播放中离页需重播，注入失败后重试播毕才完成，文字卡 79,092 B）、江湖送信×湖光 `a078291e`（新行程无旧图，未播放时确认不推进，两处连点各一条事件，文字卡 79,105 B）。四张 PNG 均 900×1200 并由系统图库打开。
- 尚未验证：正式方言音频与真机听感；v2 八组合的 Android 设备实测；实地 GPS；EXIF 旋转 JPEG；外部文档提供方写入失败。P0 的联合收口仍待 B 侧独立复核/设备与正式音频。


## 2026-12-08 · B 端西湖版本 2 与八组合剧本

- 场景资料：新增三个虚构 NPC 设定、文化背景出处及核验范围、两项待核短句候选和释义。两站缺可靠任务点坐标与坐标系，定位字段留空；80 米半径单列为待实测建议。来源与缺口写入 CONTENT-SOURCES.md 和场景 JSON。
- 剧情：新增 endingBranches，完整校验标签×短句的组合，末站提交按两站实际选择进入对应结局。序列化采用的分支并复用 Room 回放与成果查询；旧单结局和标签台词格式继续读取。场景内容升级为 2，保留 v1 样例，当前 A 单短句页暂读取 v1 包，交接列出切换版本、选择与播放、卡面文案所需改动。
- 验证：执行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，五组 v1 回归及新增八组合组均 PASS。固定标签改变 phraseId 可得到不同结局，覆盖保存后重建、无效提交、结局分支漏项/重复/未知引用及 v1 半途行程恢复到旧结局。独立 Kotlin/JUnit 执行七项既有 JVM 测试通过，原单短句测试明确绑定 v1 样例。`git diff --check` 通过。
- 尚未验证：真实坐标与触发半径、经核实方言原句和授权音频、A 的 v2 选项页面及设备播放。未接入真实 AI。

## 2026-12-06 · B 对当前合并版本的 P0 验收

- 基线与范围：`B@a25a952`，初始工作区干净。核对 app、构建配置与 tools 同 A 交付 `0d74e5a` 完全一致。更新 ROADMAP 的 P0 结论和 B 到 A 交接，保留 A 原有四趟设备记录的来源、设备、输入与 APK 哈希。
- 验收修正：B 离线脚本首次在故事卡短句显示断言失败。将旧 `phrase_01` 显示断言同步为 A 的“开发提示音（非正式方言）”，并在八条新旧行程检查中增加正式 `StoryCardContent.fromData` 的主题、地点、标签、短句说明及结局核对。
- 实际结果：重跑 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 五组均 `PASS`；直接使用现有 Kotlin 编译器与 JUnit 4.13.2 执行现有五个测试类，`OK (7 tests)`；`git diff --check` 通过。JVM 所需小型依赖和编译结果位于系统临时目录。
- 构建与未验证项：执行 Android Debug 构建、Gradle 单测及 Release Kotlin 编译命令，Wrapper 只下载到部分 Gradle 8.7 发行包，随后中止，未进入 Android 项目配置或编译。本机无 A 的 SDK、APK、adb 或模拟器，本轮未独立完成四趟设备、强停恢复、真实选图/播放、PNG 打开和异常操作复验。既有 A 设备记录为复用证据；本轮 P0 不记为全项通过。正式方言及声音听感仍待验收。

## 2026-12-06 · AB0-1 P0 联合验收 A 端设备部分

- 修改范围：本轮未改应用源码、公共契约或 APK。使用本地 `dev-a-android@8172732` 加未暂存 A0-1～A0-3 工作区生成的固定 Debug APK（SHA-256 `A0214BBB3EAAF94D260615206420CDD484E18330583C44AE4B1B69402AFF0825`），`adb install -r` 保留 API 35 模拟器数据；将四趟新行程、四条旧行程恢复与 B 复核字段写入 `ROADMAP.md`、`B-to-A-handoff.md`。ZIP 备份和 stash 保留，未暂存、未提交、未推送。
- 实际验证：同一 AVD `Android SDK built for x86_64` 上完成故人重逢×柳影、故人重逢×湖光、江湖送信×柳影、江湖送信×湖光；四趟照片均有真实 assetId，Room 各 5 条事件，方言事件 `samplePlayed=true`，客户端 `recordingAssetId=null`。首趟第一站后强停重开恢复原 tripId、assetId 和清河坊进度；第二趟取消选图后仍在任务页，无新增素材，拒绝用图仍完成文字卡；第三趟播放中离页和 Debug 注入失败均不推进，重试播毕后完成；第四趟两处确认连点各只提交一次且新行程未继承竖图。四张 PNG 经系统文件选择器保存，并由系统图库打开核对主题、标签、照片授权、开发提示音说明与结局。安装前已有 20 条 Room 旧行程，另抽四条覆盖两主题两标签重新指向会话并恢复结局与预览；旧 `demo-photo` 无授权时为文字卡。既有整合版 Debug/Release 编译及 7 项 JVM 测试通过，本轮 APK 未重建；`git diff --check` 通过。B 离线脚本实际执行后仍在编译前因缺 KotlinHome 报错。
- 尚未验证：B 独立调用 `observeTrip`、`readStoryCardData` 和媒体查询逐字段复核；真机音频听感、正式方言音频、在线模型与实地 GPS。模拟器以 `-no-audio` 运行，本轮只能验证本地 Debug 提示音的播放回调和页面状态。

## 2026-12-06 · 本机 Android SDK 35 修复与整合版复验

- 修改范围：仅处理本机 SDK 构建环境；项目的 `compileSdk`、Gradle 版本、A0-1～A0-3 工作区代码均未调整。核对发现 `local.properties` 原不存在、SDK 环境变量未设置，前次 Gradle 明确使用 `C:\Users\z1033\AppData\Local\Temp\everlogue-sdk`。该 SDK 的 Platform 35 有 `android.jar`，Build Tools 35.0.0 缺少 `aapt.exe`。损坏目录移至临时备份 `everlogue-sdk-repair-backup-20261206`；下载并校验 Google 官方命令行工具，在使用者确认许可后以 `sdkmanager` 安装原版本。新建被 Git 忽略的 `local.properties`，将 `sdk.dir` 指向修复后的 SDK。
- 实际验证：官方命令行工具 ZIP 的 SHA-256 与发布页一致；修复后检查 `aapt.exe`、`android.jar` 和 `build.prop` 均存在。执行 `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --console=plain` 成功（64 个任务命中缓存）；追加 `--rerun-tasks --no-daemon` 强制重跑成功（64 个任务执行）。JVM 报告为 5 个 suite、7 项测试、0 失败、0 错误、0 跳过。Debug APK `app/build/outputs/apk/debug/app-debug.apk` SHA-256 为 `A0214BBB3EAAF94D260615206420CDD484E18330583C44AE4B1B69402AFF0825`。`git diff --check` 通过；工作区仍未暂存、未提交。
- 尚未验证：本轮不做 AB0-1 四趟设备验收；B 的独立 KotlinHome 脚本本轮未运行，先前因无独立 KotlinHome 停在编译前。构建仅有 SDK XML、Kapt 和弃用定位 API 的兼容性警告。

## 2026-12-06 · A 分支本地基线整合

- 修改范围：确认 `dev-a-android@c59535d` 是团队提交 `8172732` 的祖先；备份并核验含未跟踪文件和 Debug WAV 的 31 个本地文件后，将本地分支快进到 `8172732`。恢复 A0-1～A0-3 源码、资源、测试与文档；合并本文件及 `B-to-A-handoff.md` 中 A、B 双方条目。原先未跟踪的 `STORY-DESIGN.md`、`MediaAcceptance.kt` 与团队版本内容一致，未重复覆盖。全部 A 改动保持未暂存、未提交；保留 ZIP 和 stash 备份。
- 实际验证：备份 ZIP CRC 与文件哈希核验通过；恢复后 29 个非合并文档文件与备份内容一致（其中 7 个仅换行符不同）；`git merge-base --is-ancestor 8172732 HEAD` 与 `git diff --check` 通过。Gradle Debug 构建、JVM 测试、Release Kotlin 编译在 SDK 环境检查阶段受阻：临时 SDK 35 的 Build Tools 35.0.0 缺少 `aapt.exe`，报 `Installed Build Tools revision 35.0.0 is corrupted`，尚未进入源码编译或测试执行。
- 尚未验证：本次整合后的 APK 与设备 AB0-1 联合流程；需安装完整 Android SDK Platform 35 和 Build Tools 35.0.0 后重跑 Gradle 与设备验收。

## 2026-12-06 · A0-3 简版故事卡

- 修改范围：A 的成果预览与保存改从 B0-3 `StoryCardDataReader.readStoryCardData(tripId)` 读取同一已完成行程的主题、地点、提交标签、短句 ID 和实际结局。按已提交 photoAssetId 在每次预览及保存时重新核对素材归属、可读性和故事卡授权。复用系统 `CreateDocument`，保存取消保留结局页、写入失败可重试；预览与 PNG 共用同一内容组装和绘制。照片采用等比例适配及 EXIF 朝向，长结局自动增加卡片高度；旧 `phrase_01` 明示为开发提示音。
- 验证：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 最终成功，7 项 JVM 测试通过；`git diff --check` 通过。API 35 模拟器上用本工作区 APK 完成授权竖图柳影卡 `入景-177ca3e1.png` 和拒绝用图的湖光文字卡 `入景-cdbf7d07.png`，均由系统图片应用打开，地点、标签、开发音频说明和各自结局可读。另观察横图授权预览比例正常、撤回授权立即切换文字预览、取消保存保留结局、Debug 注入写入失败显示重试且清理空文件、源图删除并强制停止后仍恢复结局及文字预览，重新保存文字 PNG 成功。B 的离线脚本仍在 KotlinHome 检查处失败，未执行其验收逻辑。
- 尚未验证：真机、正式方言音频、长于内置结局的在线生成文案、外部文档提供方写入失败、系统撤销 URI 授权；EXIF 旋转分支已实现但本轮设备图为普通 PNG，尚未用带 EXIF 旋转的 JPEG 验证。没有修改公共字段、样例 JSON 或 Room 事件，旧 `demo-photo/<tripId>` 由 B 读取为历史引用，A 无用途授权时继续生成文字卡。

## 2026-12-05 · A0-2 正式行程接线与本地播放约束

- 修改范围：保留 A0-1、播放器、Debug 资源及文档的既有未提交改动；从 `origin/main@8172732` 对齐 B 已合并的四分支内置剧本、`StoryCardDataReader` 和任务规则文件，没有合并分支或创建提交。A 端清河坊短句从绑定场景的末站任务读取；本地提示音通过可取消的 `MediaPlayer` 播放，按 tripId、stopId、phraseId、播放请求 ID 限定播毕回调。播放中离页、暂停、失败或过期回调不解锁确认，失败可重试；Debug 增加一次失败注入入口。确认仍调用正式 `TripService.submitTaskResult`，`recordingAssetId=null`，公共字段和 Room 结构未变。
- 验证：`./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 成功，7 项 JVM 测试通过；`git diff --check` 通过。API 35 模拟器安装本工作区 APK，故人重逢×柳影、故人重逢×湖光、江湖送信×柳影、江湖送信×湖光均使用真实登记照片，完成两站、对应摊主对白、本地播放及各自结局。柳影行程第一站提交后强制停止并重开，恢复同一 tripId、assetId 与清河坊进度；播放中回桌面再进入保持未播毕，Debug 注入失败后重试播毕才可确认，连续点击只完成一次。
- 尚未验证：模拟器以 `-no-audio` 启动，未验证扬声器听感；正式短句 ID、文字及音频映射仍由 B 交付，`phrase_01` 只是开发占位。B 的 `tools/verify-arrival.ps1` 实际执行后在编译前因缺独立 KotlinHome 报 `Set -KotlinHome to the Kotlin compiler distribution directory.`；真机和在线 AI 未测。

## 2026-12-05 · A0-1 真实照片登记与故事卡授权

- 修改范围：从远端 `origin/main` 的 B 提交 `4c301c2` 取回已合并的 `MediaService`、`MediaAssetReader`、素材任务规则和契约说明，未合并分支。A 的 `TripPhotoStore` 按真实 UUID 登记照片、tripId、持久 URI 与默认拒绝的故事卡用途授权；AppGraph 将同一读取器交给 B 的 `PersistedTripService`。页面在照片与标签齐备后提交真实 assetId；预览和导出按已提交结果重新检查归属、可读性及授权。旧 `demo-photo/<tripId>` 结果沿 B 的历史事件恢复，只有匹配旧 URI 的映射才显示可读提示，未获明确用途授权的旧卡片显示文字版。保留上一轮未提交的本地音频改动。
- 验证：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 成功，6 项 JVM 测试通过；新增用例检查未知、跨行程、类型错误素材被 B 规则拒绝，成功提交后源文件不可用仍能恢复旧进度。API 35 模拟器上完成取消初选、未选标签禁用确认、取消替换、真实 assetId 提交、强制停止后恢复、同意用图的柳影预览与 PNG、拒绝用图的湖光文字卡与 PNG、损坏 PNG 替换失败保护及结局页授权切换。两张 PNG 均在系统图片查看器打开。详情见 ROADMAP.md。
- 尚未验证：真机、系统撤销 URI 权限及源文件删除后的交互；真实 AI 与正式方言音频不在本轮范围。

## 2026-12-05 · A 端本地提示音播放

- 修改范围：增加仅随 Debug 打包的联调提示音和 A 端 `DemoDialectPlayer`；清河坊页面以真实播放完成回调开放方言任务确认，播放中禁止重复触发，失败可重试。同步更新 README、ROADMAP 和 B-to-A-handoff。内置剧本及 `phrase_01` 占位 ID 不变；公共契约、样例 JSON、Room 旧数据无需迁移。
- 验证：`git diff --check` 通过；`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain` 成功，5 项 JVM 测试通过；`:app:compileReleaseKotlin` 成功。API 35 模拟器安装 Debug APK，内置故人重逢柳影路线到清河坊；确认按钮在播放前及播放中不可用，播毕启用，提交后进入结局。
- 尚未验证：媒体解码失败时的设备重试路径、真机听感与正式方言短句。模拟器以无音频输出模式启动；真实 AI 与 GPS 不在本轮范围内。

## 2026-12-05 · B 端故事卡只读成果数据

- 修改范围：`PersistedTripService` 实现 `StoryCardDataReader`，按 `tripId` 复用 Room 单条记录和绑定内容回放，返回主题、有序地点、照片历史编号、景物标签、短句及结局。未完成返回 `INVALID_STATE`；读取失败时保留原记录。Room 表结构和现有游览方法继续使用。
- 交接：同步契约、架构、样例与 A 的 Kotlin 接线示例。A 在生成预览或 PNG 时检查当前照片归属、类型、可读性和用途授权。照片不可用时用文字版式，原素材编号和已提交结果保留。
- 实际验证：`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 五组均通过。覆盖同一存储中八条新旧行程的成果隔离、未完成及未知行程错误、错行程返回值拒绝、读取前后存档一致，以及旧演示照片和已丢失照片的历史引用。交接示例与共享 Kotlin 契约一起编译通过。`git diff --check` 通过。
- 尚未验证：A 的 Android 生成入口接线、设备上的照片解码和 PNG 渲染。

## 2026-12-05 · B 端 P0 两站顺序与事务恢复

- 修改范围：首站到站前必须接受委托，首站有效提交后才允许末站到站。末站任务结果与 `endingNodeId` 同事务写入现有 Room 事件。同一命令重复返回已保存进度，同 ID 不同输入或新命令企图覆盖已完成任务会失败。P0 开始事务绑定内容包版本和采用的剧本，恢复只读取原 `tripId` 的绑定内容和事件。
- 兼容与交接：旧事件中已保存的提前到站照常回放；仍处于开场的旧行程按现有顺序接受委托。旧末站事件缺少 `endingNodeId` 时从绑定剧本恢复，原 Room 表和应用数据可继续使用。同步契约、状态机、样例与 A 的重试及重开检查步骤。
- 实际验证：运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，五组均输出 `PASS`。覆盖故人重逢、江湖送信各走柳影和湖光，四条旧行程恢复，提前到站、提前提交、重复命令及禁止覆盖。通过事务存储替身在开始、接受、两次到站、照片与方言提交时注入提交失败，核对原快照与存档无变化并用原命令重试。`git diff --check` 通过。
- 尚未验证：本机未找到 Android SDK 或 `adb`，Room 在设备上的实际落盘、存储故障和强停恢复尚未实测。方言使用联调结果，未验证真实本地音频。

## 2026-12-05 · B 端 P0 内置基准剧本落地

- 修改范围：将确认稿的完整委托、花匠引导、四条摊主对白及四条师傅回话写入两份内置 JSON。新增可选 `endingTextBySceneryTagId`，末站有效提交后按已保存的照片标签解析台词。现有节点、任务 ID 与公开方法继续使用，旧绑定剧本保留原文，无需迁移游览数据库。
- 接入：同步契约、状态机、样例说明、设计稿和 A 端交接。现有 Android 页面和 `StoryCardContent` 继续读完成快照，卡面使用同次行程的标签与结局。
- 实际验证：`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 五组均输出 `PASS`，覆盖四条新路线及卡片数据、未到站或未播毕的提交限制、四条旧路线在新版素材下的绑定内容恢复与无效结局映射。逐字对照设计稿核对 14 段台词并检查稳定 ID，通过。`git diff --check` 通过。
- Android：执行 `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain`，停在 Wrapper 下载 Gradle 8.7，且本机未找到 Android SDK，已中止下载。尚未进入 Android 编译或 Gradle 单测，也未验证手机点按、PNG 版式和正式方言音频。在线剧本相关测试使用替身和本机回环服务，未调用真实 AI。

## 2026-12-05 · B 端 P0 基准剧本设计

- 交付 [STORY-DESIGN.md](STORY-DESIGN.md)。完成故人重逢与江湖送信的两站游玩稿、四条摊主分支、各主题可直接承载的师傅结局与按标签细化的备稿。列出单结局运行限制、`phrase_01` 的拟用语义及待核资料。
- 同步 [B 到 A 交接](B-to-A-handoff.md)，写明虚构标识、对白与任务卡、播放确认、旧行程恢复和故事卡的显示及联调约定。本轮交付为文档，沿用当前应用和 JSON 样例。
- 实际验证：用 PowerShell 将设计稿对照 `scene.json` 与两份现有剧本，确认两线各四步、四条标签分支节点、一条短句和引用链接。`git diff --check` 通过。
- 尚未验证：正式方言原句、发音、授权本地音频及景区文化资料，新对白上屏和手机端实测。此次未调用在线模型。

## 2026-12-05 · B 端 P0 媒体对接

- 修改范围：补齐 `MediaService` 既有签名与输入类型，新增只读 `MediaAssetReader`。`PersistedTripService` 增加真实素材接线，校验新提交的照片及可选录音的编号、行程归属、媒体类型与可读性。保留演示接线和历史事件回放，旧行程无需 Room 迁移。
- 交接：同步 `contracts.md`、西湖样例说明和 `B-to-A-handoff.md`。写明 A 的素材登记、持久位置、用途授权、`demo-photo` 切换、故事卡读取键和旧记录处理，并提供 Kotlin 调用示例。
- 实际验证：运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，五组均输出 `PASS`。新增媒体组以 A 侧内存实现调用 B 的服务，验证错误素材不推进、授权不阻塞任务及旧事件恢复。提取交接文档的 Kotlin 片段并与项目源码一起编译，成功。`git diff --check` 通过。
- 尚未验证：Android 构建和设备上的 URI 权限、真实素材读取、故事卡授权及本地音频播毕回调。设备联调依赖 A 的素材库与页面接线。

## 2026-12-05 · B 分支开发前基线检查

- 检查范围：`B` 分支 `ad1e3b3`，初始工作区干净。Android 默认入口使用内置剧本；清河坊仍使用模拟播放事件，仓库未跟踪本地示范音频。本次仅记录基线。
- 实际验证：运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，四组均输出 `PASS`，覆盖两主题与两标签、方言任务校验、记录恢复，以及模型替身校验和备用剧本回退。
- 尚未验证：Android 构建和设备播放。本轮真实 AI 服务暂不接入。

## 2026-12-02 · A 端剧本准备与路线确认

- 修改范围：AppGraph 显式装配 B 的 `ValidatingStoryService`，预留 `ScriptModelClient` 注入点及独立备用服务；ViewModel 增加路线准备、同一 `StartTripCommand` 重试和生成状态；Compose 增加路线确认、内置剧本说明、失败重试与显式备用入口，并显示本次 `scriptId`。不改 B 公共契约、剧本 JSON 或 Room 结构。
- 验证：`git fetch origin` 后核对 B/main 提交；`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain` 成功，5 项 JVM 测试通过。新增测试模型用例验证返回对白驱动服务快照且恢复后不再调用模型。API 35 模拟器核对故人/江湖两主题固定柳影、江湖剧本柳影/湖光分支、故人行程强制停止后恢复及带照片 PNG 在系统查看器打开。逐项见 ROADMAP.md。
- 尚未验证：真实模型调用与在线生成对白上屏、失败时双重降级的设备异常路径。B 尚需正式网关与已核实的景区/NPC 资料；供应商密钥不放入 Android 工程。

## 2026-12-02 · A 端本地照片与故事卡

- 修改范围：柳浪闻莺 Compose 任务页、TripViewModel、A 端私有 TripPhotoStore、AppGraph 和故事卡绘制。系统 `OpenDocument` 选图，按 `tripId` 保存 URI 与持久读取授权；缩略图可替换，取消不覆盖；按需降采样，读取失败时回退文字卡。照片不代替景物标签确认，原 TripService 分支规则不变。
- 验证：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain` 成功，4 项 JVM 测试通过。API 35 模拟器实际选图、取消替换、强制停止后恢复、柳影与湖光两趟及系统文件选择器导出均通过；系统图片查看器打开两张 900×1200 PNG，第一张包含测试照片，第二张无照片。逐项记录见 ROADMAP.md。
- 未验证：照片源文件删除或授权撤销后的设备回退、真机及真实 GPS。正式媒体资产登记、归属校验和用途授权仍需 B 提供接口实现；现有演示适配只随本机 Debug 行程保存 URI。

## 2026-12-02 · A 端 Android 模拟器验收

- 本轮只更新验收记录，无应用源码变更。临时安装 Android Emulator 37.4.2 与 API 35 x86_64 镜像，启动 `emulator-5554`，安装 e43f6ca 的现有 Debug APK，`adb install -r` 返回 `Success`。
- 设备实测：柳影行程在强制停止且不清数据后恢复清河坊，摊主对白含柳影；重新体验后旧选择清空，湖光行程对白改为湖光。两张 PNG 经系统文件选择器导出、图片查看器打开且内容可读。无坐标时 GPS 提示与手动到站回退通过。逐项证据见 ROADMAP.md。
- 真实 GPS 到站、真实照片/音频和真机验收未测，仍需 B 的正式坐标、坐标系和触发半径。上一轮 4 项 JVM 测试与 Debug 构建结果独立于本轮设备实测。

## 2026-12-02 · A 端改动保存与设备检查

- 审查上一轮 P0 集成测试、P1 到站、P2 故事卡及阶段计划；仅修正粗略定位授权时的位置提供方选择，并补齐旧 Android 版本的位置监听回调。
- 验证：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain` 成功，4 项 JVM 测试通过；`git diff --check` 通过。
- `adb devices -l` 无设备，本机未发现可用 AVD 或模拟器命令。APK 安装、Room 退出重开、PNG 实际导出与打开、GPS 实地到站仍未验证。详见 ROADMAP.md。

## 2026-12-01 · A 分支同步及 P0/P1/P2 推进

- 同步：本地 `dev-a-android` 快进纳入 `origin/main` 的 8905dd7；从另一份本地仓库核实并接回旧 P0 的 c46489a（本地新提交 ddc3168）。未合并 B 的整条开发分支，未推送。
- P0：补充直接运行 PersistedTripService 的 Android JVM 测试，覆盖柳影/湖光、无效提交、重建服务后的恢复、结局和新行程清空。AppGraph 继续装配 B 的 TripService 与 Room。
- P1：新增手动/GPS 到站入口、Android 定位权限与一次性定位获取；仅当已核实 WGS84 坐标和半径存在且当前位置在范围内才上报 GPS 到站。当前样例缺坐标，提示使用手动/演示到站。
- P2：从完成快照提取故事卡内容，预览并通过系统文件选择器导出 PNG；模拟照片不进入卡片。
- 验证：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` 成功，4 项测试通过；`adb devices` 无设备。仍需 Android 设备点按、Room 实际落盘、GPS 实地触发与 PNG 文件打开验收。

## 2026-12-01 · A 端 P0 跨模块接入

- 以 main 8905dd7 为基线。Debug 页面经 AppGraph 接入 RoomTripStore、PersistedTripService 和两个主题的备用剧本，读取公共快照；最近的 tripId 单独保存在本地。
- 用项目指定的 Kotlin 2.0.21 复现并修复 PersistedTripService.startTrip 表达式函数体中的提前 return 编译错误。公共签名、数据格式与事件存储语义保持兼容。
- JDK 17 + Kotlin 2.0.21 编译核心代码通过。利用仓库现有四个验收入口、JSON-java 20240303 和真实样例运行，四组均 PASS（模拟存储与本地服务）。git diff --check 通过。
- 初始化 Wrapper 下载受限；此次未验证 APK、Compose 点按和 Room 真机恢复。Debug 演示素材及模拟播放仅供联调。阶段出口与责任分配见 ROADMAP.md。


## 2026-11-29 · B 分支按任务 ID 校验对白上下文

### 修改范围与主要改动

- `StoryScript` 增加可选序列化字段 `taskIdsByStopId`。`parseScript` 按绑定路线与内容包生成并校验该映射；`getDialogue` 只读取首站 `taskId` 下的照片标签和末站 `taskId` 下的方言结果，错误任务键、缺失或歧义分支返回 `INVALID_SCRIPT`。`FixtureTripService` 在开始时核对映射。
- 同步更新 `contracts.md`、两份备用剧本、样例说明及 `B-to-A-handoff.md`。旧剧本 JSON 未带此字段时，从已绑定内容包推导；公共方法签名与既有游览事件不变，A 的页面及工程依赖版本未改。
- 验收新增错误任务键、剧本映射冲突和旧剧本 JSON 恢复用例。

### 实际验证及结果

- 在 B 分支运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，两主题、`willow`/`water`、在线回退与恢复等四套验收全部输出 `PASS`。
- 运行 `git diff --check`，通过（仅 Git 提示工作区 LF 将按配置转为 CRLF）。
- 尝试 `.\gradlew.bat :app:compileDebugKotlin --no-daemon` 及 `--offline --no-daemon`；两次均停留在 Wrapper 下载 Gradle 8.7，等待后仍无发行包而中止。**Gradle 项目配置、Android SDK 检查和 Kotlin 源码编译均未启动**，不能归类为代码编译失败。本机未配置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，仓库无 `local.properties`，常见 SDK 路径未发现安装。

### 尚未验证

- Android 工程与 Room 的联合编译、设备落盘、A 页面接线和真实在线模型仍待具备 Gradle 发行包、Android SDK 与依赖缓存的环境验证。此次验证使用本地 Kotlin 编译器、样例、DEMO 到站和本机 HTTP 替身。

## 2026-11-29 · B 分支 getDialogue 上下文校验修正

### 修改范围与主要改动

- `ValidatingStoryService` 与 `FixtureStoryService` 的 `getDialogue` 统一校验 `currentNodeId`、已保存的 `selectedChoiceIds`、照片与方言 `taskResults`。第二站按已有 `arrivalBranches` 与 `sceneryTagId` 匹配；缺失、重复或与当前节点冲突的分支返回 `INVALID_SCRIPT`。
- `LocalArrivalScript` 与 `FixtureTripService` 复用同一分支查询；TripService 在到站及结局写入前核对 StoryService 结果。公共签名、持久化格式与旧存档均未改变；现有调用方继续传原 `DialogueContext`。
- 验收覆盖两个主题的 `willow`/`water`、错误选择、错误节点或标签、缺失与歧义分支，并断言错误码为 `INVALID_SCRIPT`。

### 实际验证及结果

- 运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，四套离线验收均输出 `PASS`；运行 `git diff --check`，无空白错误。
- 尝试 `.\gradlew.bat :app:compileDebugKotlin --offline --no-daemon`，Gradle Wrapper 下载 8.7 发行包连接超时，**未进入 Android/Kotlin 源码编译**。本机 Wrapper 缓存只有 `.zip.part` 与锁文件，未发现 `ANDROID_HOME`、`ANDROID_SDK_ROOT`、`local.properties` 或常见位置的 Android SDK。

### 尚未验证

- Android/Room 编译与真机、真实在线模型仍待 Gradle 发行包、Android SDK 和依赖可用后验证。此次使用离线样例、DEMO 到站及本机 HTTP 模型替身。

## 2026-11-29 · B 分支在线剧本校验与同主题回退

### 修改范围与主要改动

- 新增 `ScriptModelClient` 和 `HttpScriptModelClient`：在线地址与可选凭据由调用方注入；请求仅含身份、主题、路线及内容包，仓库不保存密钥或游客媒体。网关返回原始剧本 JSON，由 `ValidatingStoryService` 校验。
- 在线响应最多尝试两次；无效 JSON、未知 NPC、断开的站点或选项引用、标签分支缺失、错误任务顺序及缺失结局均被拒绝，再按原 `themeId` 选用备用剧本。已采用剧本的 `scriptSource` 为 `ONLINE` 或 `FALLBACK`。
- TripService 的到站对白改从已校验 `StoryScript` 读取。`PersistedTripService` 在数据库事务外请求模型，只保存校验通过的剧本；同一 `tripId` 重试及恢复读取已绑定内容，不再次调用模型。旧存档格式未变，仍按已存的内容包和剧本读取；调用方继续使用原 `StoryService`、`TripService` 公共签名。

### 实际验证及结果

- 运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`：旧到站、契约、存储恢复和在线剧本四套验收均输出 `PASS`。在线验收使用可替换模型替身，覆盖有效剧本、无效 JSON、未知 NPC、站点/选项/标签错误、服务失败、同主题回退、两主题差异及恢复不重生剧本。
- HTTP 客户端用本机回环服务器验证 POST 请求与原始 JSON 响应；未向真实模型服务发送请求。

### 尚未验证

- 真实在线模型的鉴权、响应格式、时延和重试表现尚未验证；Android/Room 编译受本机缺少 Gradle 8.7 发行包影响，仍待可用构建环境验证。A 页面与媒体实现未改。

## 2026-11-29 · B 分支 Room 游览记录与恢复准备

### 修改范围与主要改动

- 新增 `TripStore` 与 `PersistedTripService`，保持既有 `TripService` 签名。开始时保存原始内容包、选定备用剧本、内容版与路线；成功命令按顺序保存为事件，恢复时重放出站点进度、选择、照片标签、方言结果和结局。恢复旧照片任务时不因素材后来删除而撤销已完成进度。
- 新增 Android `TripDatabase`、`TripRecordDao`、`RoomTripStore`，通过 Room 事务写入同一行程的事件与绑定内容。`tripId` 为主键；同一 `commandId` 重试按命令内容判定，业务重复仍由 TripService 规则处理。A 的页面和媒体代码未改，现有 UI 尚未接入此服务。
- 增加 Kotlin kapt 和 Room 2.6.1 依赖；新增存储恢复验收。旧内存游览没有磁盘数据可迁移；新库从版本 1 开始，未来改表需显式迁移。影响的调用方继续使用 `TripService` 和原 `tripId`。

### 实际验证及结果

- 运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`：旧到站、正式接口及存储恢复三套验收均输出 `PASS`。存储验收用内存 `TripStore` 模拟事务边界，在服务重建且当前剧本目录为空后验证两主题、`willow`/`water` 的第二站对白、结局和重复命令。
- 尝试 `./gradlew.bat :app:compileDebugKotlin --offline`：Wrapper 本机缺少 Gradle 8.7 发行包，开始下载后因无法完成而中断；Android/Room 编译未通过验证。

### 尚未验证

- Room 真正落盘、进程重启和多实例并发、Android 编译、真机流程尚未验证；需可用 Gradle 8.7、Room 依赖和 Android SDK。当前实现使用本地备用剧本，在线生成剧本与 A 页面接线仍待后续集成。

## 2026-11-29 · B 分支清河坊方言结局校验

### 修改范围与主要改动

- `FixtureScenePackRepository` 校验方言任务允许的短句确实属于内容包；`FixtureTripService` 明确只由末站有效 `DialectResult` 触发结局。TripService 在同一次快照更新中写入结果、站点完成状态、`endingNodeId` 与 `COMPLETED`。
- 扩展正式接口验收：两份备用剧本各用两种照片标签，检查无效短句、未播毕、错误结果类型均不推进；检查无录音提交、主题对应结局、重复命令和不同命令 ID 双击只生效一次，以及覆盖已提交结果失败。调用方仍通过 `TripService` 提交并观察快照；内存记录不涉及旧存档迁移。

### 实际验证及结果

- 运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，Kotlin 编译及旧到站验收通过；新增契约验收输出 `PASS: contract two-theme endings, dialect validation, replay, and observeTrip; 4 fixture routes`。
- 运行 `git diff --check`，无空白差异错误。

### 尚未验证

- 方言播放完成回调、录音真实素材、Room 事务与进程重启恢复、真机及在线服务仍未验证；本次验收使用 DEMO 到站和 FALLBACK 剧本。

## 2026-11-29 · B 分支共享契约与两站正式入口

### 修改

- 新增 `everlogue.contracts` 共享类型及 ScenePackRepository、StoryService、TaskRules、TripService 接口，保留契约的参数名、`Outcome` 与 `Flow` 返回约定。
- 新增样例专用的内容包、备用剧本、任务规则和内存 TripService 实现。通过既有 `LocalPhotoTrip` 处理到站、照片提交及第二站标签分支，并补上方言提交、结局、快照观察和命令去重。
- 扩展离线验收脚本，使用正式接口跑两个主题、两种景物标签的完整两站流程；未修改 A 成员页面。

### 验证

- 运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，Kotlin 编译成功，旧验收和新契约验收均输出 `PASS`。使用 DEMO 到站、西湖 v1 样例和 FALLBACK 剧本。

### 尚未验证及实现

- 仅在内存保存游览；尚无 Room 持久化、进程重启恢复、在线剧本生成、真实媒体校验、地图定位和真机验证。
- `getDialogue` 目前仅按节点 ID 查询；复杂选择与任务条件分支尚未实现。RouteService、MediaService、StoryCardService 和对应的成果导出不在本轮实现范围。

## 2026-11-28 · B 分支首项两站剧情流程

### 修改

- 新增 `app/src/main/kotlin/everlogue/trip/ArrivalModels.kt`，定义本地到站与照片任务所需的数据类型。
- 新增 `LocalArrivalScript.kt`，读取并校验西湖场景与两份备用剧本，按第一站景物标签选择清河坊对白。
- 新增 `LocalPhotoTrip.kt`，处理到站、照片任务提交、重复命令与状态推进。
- 新增 `tools/acceptance/ArrivalAcceptance.kt` 和 `tools/verify-arrival.ps1`，提供离线验收入口。

### 验证

- 在 B 分支运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`。
- 结果为 `PASS: 4 fixture routes, arrival and task guards, replay, and ambiguous branches`。故人重逢与江湖送信两个主题分别在 `willow`、`water` 标签下输出预期对白。
- 验证覆盖提前到站、重复上报、无效素材和标签、已提交结果覆盖、重复分支配置。

### 当前范围

本次为可独立验证的本地 Kotlin 流程，尚未接入 Android 页面、Room 数据库和在线模型。


## 2026-12-09 · A 路线与前台到站接线

范围：route、页面、装配、共享 RouteService 类型及契约。补齐路线规划入口、起终点校验、坐标转换与连续定位过滤；保留内置剧本和本地音频。首次构建因 Gradle Properties 名称冲突失败，已修正并继续验证。实地 GPS 与真实地图尚未验证。


验证与结果（本轮实际执行）：

- 基线为本地 `B@e004fe8`，开始时工作区干净；未切分支、未提交。B 的 trip/task/story/Room 实现无差异。
- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 最终通过；16 项 JVM 测试、0 失败。新增覆盖固定站序、无效及自选起终点、共享 JSON 请求样例、WGS84/GCJ02 参考值与往返、精度/过期/未来时间/跳点/边界、50 米默认与显式半径、单目标单次候选、切换与取消释放。首次离线运行因 JUnit/JSON 缓存缺失失败，在线获取项目既定依赖后通过，随后 Wrapper 离线复验通过；首次 Gradle Properties 名称冲突已修复。
- `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'` 六组 PASS：到站/任务规则、完整剧情、持久化与旧记录、模型替身/备用剧本、媒体归属、v2 八组合。在线模型仅替身测试，没有接真实 AI。
- 模拟器为 `Medium_Phone_API_37.0` / API 37、emulator-5554。原应用 `adb install -r` 成功并恢复原行程，显示原两站和时长。额外使用 build 目录中的源码副本，仅将 applicationId 改为 `com.everlogue.app.routecheck` 构建独立测试安装；正式源码的 applicationId 未变，原会话、Room 和媒体未清除。该副本设备检查通过：路线列表/起终点/20 与 45 分钟参考值、缺地图配置提示、倒序起点拒绝并保留原路线、拒权回退、系统定位关闭仍可手动到站并进入照片任务。最初定位关闭检查被系统提示弹窗及过于具体的文案断言打断，处理弹窗、按实际两种错误提示复验后通过。
- 模拟定位：`adb emu geo fix 120.15 30.25` 后独立测试安装显示测试坐标和约 5 米精度；B 的待核实地点未自动到站。`dumpsys location` 前台有注册，Home 后出现 `-registration` 且无活跃 Request；回前台可重建。系统定位开关最终恢复为原来的 true，测试应用已停止，回到原应用。服务规则中的 GPS 候选使用合成位置测试，不等同于真实 GPS 到站验收。
- 自动审批拒绝过临时覆盖原 debug-session.xml 的方案，原因是失败可能丢失会话；该命令未执行，改用独立应用完成相关检查。
- `git diff --check` 通过。契约、架构、状态说明、route-requests.json 与 B-to-A-handoff 已同步；完整可复制步骤在 `tools/ROUTE-CHECKS.md`。

未验证：真实高德 Key/安全码、授权来源与联网绘制/步行道路服务失败；实地 GPS 到站、实地半径/漂移参数、实地 GCJ02 对齐；最终内容加载失败补强仅编译和单测复验，未重跑独立副本设备操作。站点切换/完成释放由合成流测试覆盖，本轮设备只核对 Home 释放。默认资料无已核实坐标，不能把模拟坐标显示或手动到站记作实地通过。继续使用 v1 内置剧本、本地提示音；未扩展 v2 双短句 UI。


## 2026-12-09 · A 现场拍照、双短句与自愿录音

在上一轮未提交路线改动上增量实现，保留原工作区。复用 MediaService 登记照片/录音，切新行程到 v2；旧行程仍读绑定内容。经用户同意，两条本地音频使用明确标注的普通话开发试音。验证结果与未验证项将在本轮完成时补记。

## 2026-12-29 · A10-2 首页封面与一级导航

Core、Lake 及七项 cover_ 素材。分层绘制西湖封面，按目的页绑定行囊、入景和行迹，保留设置与旅程确认。Android 单测 75/75、assembleDebug、git diff --check 通过。A0 原包覆盖安装，实测冷启、三入口、主题返回、设置、小屏与大字。独立包冷启继续和取消替换通过。未测完整结局、确认覆盖、云端鉴权、真机手势及定位。见[截图和复核](docs/A10-2-cover.md)。

## 2026-12-29 · A10-3 行囊总览

新增 BagLanding 与五项素材，Core 区分业务调用与独立工具，Bag 复用工具内容。单测 75/75、assembleDebug、git diff --check 通过。A0 覆盖安装，三工具、底栏、离线 4 条收藏、A7 返回、听景重建及小屏大字已验。A8 继续入口在验收期间消失，未恢复，原因未确认。未测上传、付费问答、真机朗读及正式任务证据。见[验收和截图](docs/A10-3-bag.md)。

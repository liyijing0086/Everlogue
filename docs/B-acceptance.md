# B 方开发验收记录

## 2026-12-28 · P7.3 B 方收尾 P73-02

B 799db1a 加本地 P7 工作区。输入、分类、预期及待签见 [复测单](B-P73.md) 和 [正式库实测](P73-ab3.json)。首轮三个新反例失败，修正方向、任务关联与分类后 `python -m pytest backend/tests/test_content.py backend/tests/agents/test_joint_api.py -q -W error` 41 通过。按复测单全量回归 487 通过、10 子测试通过，在线意图和设备两项跳过。隔离目录启动 4812.22 ms，98 次请求符合预期，10 项复测通过。旧指纹对照仅 backend 不同，新指纹一致。旧 90 条重新统计与原文相同，输入及算法未改，未重做求解。正式预检退出 1，238 项阻断及 61 项核权提示。未接真机，A/B 交接见根目录说明。

## 2026-12-28 · P7.3 最终复测与演示

B 799db1a 加 P7.1、P7.2 工作区。见 [四路径输入、实测、命令、首次失败与七项自查](B-P73.md) 及 [候选指纹](P73-candidate.json)。同机新环境及模拟器复测通过，正式发布和 A 异机签收待验。

## 2026-12-28 · P7.2 服务稳定性与数据复核

B 799db1a 加工作区 P7.1。Windows、CPython 3.12.7，仓库根执行两次 `python -X utf8 -m backend.evaluation.stability`。新进程单实例 Uvicorn 回环随机端口，进程内覆盖 /plan 使用 a6 合成库，真实求解，无模型调用。见 [首轮](p72/run-1.json) 和 [复跑](p72/run-2.json)。启动从模块开始至服务就绪，HTTP 含客户端，分位向上取整，最大值见 JSON。

| 每轮负载 | 首轮 ms | 复跑 ms |
|---|---:|---:|
| 冷启动 | 3853.08 | 3905.49 |
| 首次 /plan | 101.41 | 111.86 |
| 90 分钟连续 30 次 P50 / P95 | 52.65 / 60.10 | 54.10 / 59.61 |
| 求解预算压至 1 ns 后恢复 5 秒，超时 / 原请求重试 | 21.51 / 51.86 | 27.47 / 55.32 |
| 4 并发建 16 个旅程 P50 / P95 | 237.94 / 265.55 | 237.25 / 285.26 |
| 倒序恢复三轮共 48 次 P50 / P95 | 11.50 / 15.28 | 11.41 / 14.45 |

每轮 98 次。预期一次 504 TIMEOUT 可重试和一次强制过期后 409，其余 200。检查候选 base、36/90 分钟预览的三/四站及预算、trip 和恢复完整响应。两轮 failures 均为空，无异常 HTTP、传输或响应校验失败。退出码只判服务负载，发布另看 audit.releasePassed。

连续规划线程维持 3，首请求至连续 30 次结束 GC 后 Python 分配块净增 771 / 760。恢复阶段线程维持 10，会话维持 16，分配块增长 205 / 175。关闭执行池并触发过期清理后会话归零，仍有 6 线程，分配块高于首请求。统计含同进程客户端，未测原生内存、长时泄漏或真实 24 小时到期。

正式库只读复核未通过，release 共 299 项。十站入口、坐标、触发半径、开放窗口及停留时间缺口按 ID 见 missing。90 个方向全部 pending，可用 0。与 P35-A-review/02-substitution-review.json 按任务方向、事实、条件、增时及 requiresAny 比对，15 条无增删改，全部 pending。未改内容、算法或契约。用 backend.evaluation.report.generate 读取 docs/p62/run-001 的 90 条，汇总与 docs/p63/summary.md 全文一致，未重新求解。后续输入变更须另建版本重跑。

`python -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -rs` 通过 484 项及 10 个子测试，真实意图和 Android 目标两项跳过。adb devices 为空。真机网络、可接受耗时及正式数据待 A/B 联验，见根目录交接说明。

## 2026-12-27 · P7.1 结果真实性回归

B 799db1a。按 [P6.4](B-P64.md) 联合环境和 API 37 模拟器操作。先跑失败输入再改实现。[后端用例](../backend/tests/test_p71.py) 首轮 8 项均失败，后补末站超时也失败。另有无提案拒绝的保护测试。[归档用例](../app/src/androidTest/java/com/everlogue/app/trip/DynamicRoomAcceptance.kt) 使用隔离偏好库。

| 输入 | 修复前 | 同输入复测 |
|---|---|---|
| 同 ID 损坏归档 broken | damaged archive overwritten | 原文保留，正常写入与重复归档一致 |
| 提前结束时回顾超时 | 错误后读到结束 | 保持原页，重试完成 |
| 末站 NEXT 回顾超时 | cursor 4→5，version 10→11 | 保留第 4 项索引及原回执，重试才结束 |
| 拒绝后再预览，旧 accept 到达 | 接受了新候选 | 409，最新预览不变，新确认重放一次生效 |
| 仅 HINT 后结束 | 站点进入回顾 | 尚未互动 |
| 分别删选择后果、改 31 分钟、替换 tripId | 均可预览 | 均 409，保留提交与原路线 |
| 调整抛 TimeoutError | 503 混同一般失败 | 504，快照不变 |
| 持锁 1 秒，测试等待限额 10 ms | 等待释放后仍返回成功 | 503，释放后恢复，实际会话锁等待限额 5 秒 |

```powershell
python -X utf8 -m pytest backend/tests/test_p71.py -q --tb=short -W error
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -rs
.\gradlew.bat --offline -PdynamicRoomAcceptance=true :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1
```

实测专项 10 通过。全量 484 通过，10 子测试通过，在线意图、指定设备两项跳过。含 test_p64 两路 HTTP、重复确认、P6 手算与原始记录复查。Android 74 项通过，Debug 与测试包安装成功，到站脚本退出 0。按 P6.4 安装和指定设备后复跑 test_p51.py 3 项通过，trace 0c5197cdf86b4c0181e67f9fb013c637。用同一 instrumentation 依次运行 archive、journeys、faultStart、faultConfirm、faultSubmit、faultRestore、prepare、write、read 均 PASS。旧两站、动态重放、重复命令与图文导出通过。

范围限合成体验、离线叙事、演示到站。会话锁等待上限不等于整个模型调用上限。未模拟真实磁盘写满、真机 GPS、在线模型及 A 的手动验收。服务重启后 A8 在途会话仍失效，损坏归档保留待恢复。P6 的 11 条联合无解和对照失败保留原义，不补造证据或改写实验。上轮正式内容 299 项发布问题与缺少 90 个方向仍阻断正式规划，本卡未重测发布或改变准入。

## 2026-12-27 · P6.4 主线整合与交叉复测

基线 B 991d0d6，整合 main 0c0ceb7。[复测单及证据](B-P64.md)含启动阻断修复、两路输入及实测、责任分工和剩余门槛。B 侧已执行 A8.5 交叉检查，AB6-1、2、6 保留双方复测、正式阻断处理及签收。

## 2026-12-27 · P6.3 统计与失败复盘

基线 B ae9ca14，沿用同工作区 P6.2 合成数据 p62_synthetic@1。预期原始 90 条全部可复核、按方法及扰动分组、零分母显示不适用。执行 [P6.3 复现命令](p63/README.md) 后生成 12 行汇总和 90 行明细。固定、贪心、联合分别修复 0、13、19 条。手算联合拒绝组与脚本一致，失败案例 trip_01_refuse 缺 witness。未改写原始输入和输出。

专项 9 项通过。全量 419 项及 10 子测试通过，2 跳过。无在线模型、设备网络、实体机或正式数据验收。A 无接口改动，下一卡按复现说明交叉检查环境与样例。

## 2026-12-27 · P6.2 批量对照实验

基线 B ae9ca14，含本地未提交的 P5.2 至 P6.2。环境文件记录 HEAD 及工作区 backend 下 Python 文件、p53.json 和 p62-pack.json 的联合摘要。Windows 11、Python 3.12.7、OR-Tools 9.15.6755，种子 42、单工作线程。使用 [冻结合成包](../backend/tests/fixtures/p62-pack.json) p62_synthetic@1，基于 P6.1 的普通替代样例增加地点和身份绑定。未采用正式景点或游客数据。

[批量入口](../backend/evaluation/batch.py) 从 p53 模板构造 10 种不同的站序，含两次回访案例。role0 可用访谈替代，role3 不可用。believe 保留 trusted 与 link，verify 在已有信任基础上要求 witness 与 link。总预算 70 至 88 分钟，观察时距出发 35 分钟。先检查整条路线和未扰动余程，再分别跳过 s2、拒绝 item_3、缩时至 18 至 27 分钟。三个输入共享同一行程快照，每种方法重新解析独立副本。三组统一 5 秒，包含校验的总用时超限后标记 TIME_LIMIT，外层按返回时间判定，不强制终止进程。求解器另有 5 秒内限。

- [场景清单及初始校验](p62/run-001/scenarios.json)、[环境](p62/run-001/environment.json)、[逐次结果](p62/run-001/results.jsonl)。每行含运行号、场景、方法、输入、输出、耗时与校验或失败原因。无候选时 validation 为 null。随机新实例 ID 和用时可能变化。
- 预期 10 × 3 × 3。实测 run-001 磁盘复读通过，30 个唯一场景，固定、贪心、联合各 30 条，共 90 个唯一组合。原始输出保留 11 条联合无解，无超时或服务错误。最长调用含校验 78.71 ms。固定组保留跳站、拒绝和超预算失败。贪心组保留缺结局、缺选择后果和超预算失败。专项抽查及 P5.3 试跑未计入。
- 联合 Python 环境从仓库根执行下列命令。第一条预期 7 passed，第二条检查现有证据应输出 90。第三条仅用于重跑，预期 run-002 30 90 service errors 0。每次选新目录，已有目录拒绝覆盖。本次实际运行号为 run-001。

```powershell
python -X utf8 -m pytest backend/tests/test_p62.py backend/tests/test_p61.py -q --tb=short -W error
python -X utf8 -c "from pathlib import Path; from backend.evaluation.batch import audit; print(len(audit(Path('docs/p62/run-001'))))"
python -X utf8 -m backend.evaluation.batch docs/p62/run-002
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -rs
```

全量 417 通过，10 子测试通过，在线模型和 P5.1 指定设备测试跳过。A3 随机用例本次通过，P6.1 交接的波动风险仍在。A 无需调整接口，可按上述命令独立复核。未验真机、在线模型、正式地理数据。指标汇总与失败复盘留给 P6.3。

## 2026-12-27 · P6.1 固定路线与贪心对照

基线 B ae9ca14，沿用工作区未提交的 P5.2、P5.3。输入为 [p53.json](../backend/tests/fixtures/p53.json) 和 P3.4 合成内容 fixture_lake@1。手算用例额外设置 event_2 与 testimony 互斥。仅离线核验算法，未计入正式 90 次。见 [运行入口](../backend/evaluation/compare.py) 和 [验收用例](../backend/tests/test_p61.py)。

### 三组规则与公平性

- 三组各自从同一份序列化输入还原原计划、已提交结果、已有事实、选择、当前位置、时间与扰动。逐组 normalize 并核对不可变历史。未来事实只作顺序推演。每条返回路线均由新 RouteChecker 从原观察点完整重放，复核时窗、预算、终点步行、结局和必要选择后果，并核对任务来源、拒绝和替代绑定。未返回路线保留求解状态。候选和失败前缀均不写旅程。
- fixed 只剔除已经完成的工作。保留原站序、未完成实例和空的未来站。跳站或拒绝与原安排冲突时如实失败。
- greedy 和 joint 共用合法动作目录，支持保留、移站及内容包明确允许的替代。每个来源和事件最多使用一次。贪心逐次重放前缀，以新增的步行、等待、驻足、任务及替代附加分钟排序。相邻同地点共用驻足。并列依次按地点、事件、任务、来源实例、替代规则 JSON 升序。无回溯。每步先检查能否带齐后果并抵达终点，成功即停。无合法动作记 DEAD_END，超时记 UNKNOWN。前缀耗时不含尚未发生的终点步行，不能单独判成功。
- joint 调用 repair_plan，使用 T1 JointModel 与 T2 RepairModel 共同求解余程，保留原结局。默认单线程、种子 42、top_k=1、求解上限 5 秒。贪心用 5 秒循环截止，固定组直接回放。elapsedMs 是方法调用时间，不含最终共用检查，不用于本卡性能排名。随机生成的新实例 ID 不作路线比较依据。

### 手算与实测

已在 p1，持有 seen、trusted，跳 s2，余 30 分钟，终点 p4。后续产生 link 必须有 trusted 加 witness 或 heard。原 witness 来源在被跳站，唯一可用补偿是 testimony。

| 方法 | 手算预期 | 实测 |
|---|---|---|
| 固定 | 原安排仍有 s2 | UNCHANGED，SKIPPED_STOP |
| 贪心 | p1 驻足 5 加任务 2，比赴 p3 的 13 便宜。选择 event_2 后互斥阻断 testimony | 7 分钟后 DEAD_END，NO_LEGAL_ENDING |
| 联合 | 直接到 p3 步行 3、驻足 5、补证 3 加附加 2、后续两任务各 2、终点步行 3 | OPTIMAL，20 分钟，依次 testimony、event_4、event_5 |

去除互斥时贪心与联合均为 27 分钟。两动作同为 13 分钟时贪心先取 p1。断开所有通往 p4 的边后三组均未通过。无扰动且预算 32 分钟时三组均通过。

### 复查

在联合 Python 3.12 环境从根目录执行。首条命令自动生成合成内容并运行 CLI，预期 P61 行与上表一致。单独复用时将 CLI 第二个参数指向此次 pytest 临时目录下 test_clue_before_commitment0/content。

```powershell
python -X utf8 -m pytest backend/tests/test_p61.py backend/tests/test_p53.py backend/tests/test_route_checker.py backend/tests/test_repair_solver.py -q -s --tb=short -W error
python -X utf8 -m backend.evaluation.compare backend/tests/fixtures/p53.json <合成内容目录>
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -rs
```

专项 29 通过。全量两次均 414 通过、10 子测试通过、1 失败、2 跳过。test_android_confirm_resume_and_review 单跑通过，A3 首站 PHOTO 与 EXPLORE 随种子变化，复现和待办见 [A 交接](../B-to-A-handoff.md)。跳过在线模型与指定 Android 设备联网。未测真机、定位或正式内容。后续 P6.2 再生成 30 场景。

## 2026-12-27 · P5.3 故障恢复与实验准备

B 基线 ae9ca14，保留同工作区 P5.2。Android 17 API 37 模拟器，Debug，sample@1，独立 Room 文件，DEMO 到站，测试素材读取器。预期失败不写入、重试回放首次回执、旧版本不覆盖现态。实测 [DynamicRoomAcceptance](../app/src/androidTest/java/com/everlogue/app/trip/DynamicRoomAcceptance.kt) 四次独立启动全部 PASS。各阶段对比故障前后完整存档和恢复快照。

| 断点 | 断开和延迟 | 重复与异常输入 | 新进程恢复 |
|---|---|---|---|
| 提案返回前 faultStart，PID 3779 | 回环断开、150 ms 超时，无进度 | 重启同计划无变化，坏 JSON 预览及确认被拒 | 3817 读到 (1,1)，目标 s，无改路 |
| 确认后 faultConfirm，3817 | 同上，迟到预览与新命令确认均 STALE_VERSION | 原确认返回 (2,2)，坏载荷不写入 | 3849 恢复目标 n，任务未完成 |
| 任务后 faultSubmit，3849 | 同上，旧版本失效 | 同命令同结果重放，改素材报 COMMAND_CONFLICT | 3885 恢复 (2,4)，一次变更、一个结果、seen 和 done |
| faultRestore，3885 | 重测断开、超时和旧版本 | 旧确认回执 (2,2) 不覆盖 (2,4)，离线重试不重查素材 | 终态与存档保持不变 |

断网用本机 socket 对端关闭和挂起模拟，单独核对无回调时的存档。进程退出采用正常结束后重新启动 instrumentation。模型异常在各阶段注入无效提案，另以 [联合入口测试](../backend/tests/test_adjustment.py) 验证传输替身超时、空值、非法结构、有限重试、规则回退和无解不写。未测真实模型、强杀事务、真机切网、GPS 与页面。A 待验项见[交接](../B-to-A-handoff.md)。

按下方 P5.2 命令构建并安装两个 APK，在 PowerShell 运行以下命令。检查五次 PASS 和不同 PID。Android 单测 64 项零失败零跳过，journeys 和到站脚本退出成功。

```powershell
foreach ($stage in 'faultStart','faultConfirm','faultSubmit','faultRestore','journeys') {
    & $adb -s emulator-5554 shell am instrument -w -e stage $stage com.everlogue.app.test/com.everlogue.app.trip.DynamicRoomAcceptance
}
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1
```

### P5.3 单场景试跑

Python 3.12 联合环境安装 backend/requirements.txt 和 backend/requirements-a.txt。在仓库根运行。专项调用 P3.4 同一合成内容构造器，在 pytest 临时目录生成 test_pilot0/content，输出路径须未占用。

```powershell
python -X utf8 -m pytest backend/tests/test_p53.py backend/tests/test_adjustment.py -q -s -W error --tb=short
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short
python -X utf8 -m backend.evaluation.pilot backend/tests/fixtures/p53.json <本次生成的content目录> <新输出文件.json>
```

专项 12 通过，在线测试跳过。全量 410 通过、10 子测试通过，在线模型及需指定设备的 P5.1 网络测试跳过。首次直接沿用 P3.1 快照缺 event_5 的 item_5，返回 INFEASIBLE。对齐 P3.4 后以 [输入](../backend/tests/fixtures/p53.json) 固定原路线、快照、已提交结果、选择后果与扰动。缺末任务保留为失败用例，篡改总分钟由独立 RouteChecker 拒绝。

[试跑入口](../backend/evaluation/pilot.py) 只调用真实 T2，fixture_lake@1，跳 s2，剩余 30 分钟。预期 OPTIMAL 且独立重放通过。[落盘结果](B-P53-pilot.json) 实测求解调用 57.603 ms，27 分钟到 p4，必要选择后果保留 1/1，历史不变。输出含输入、设置、状态、原因、候选、重放、返回数、恢复数和超时数。pilot=true、formal=false，不计入正式 90 次。未执行 P6 对照及统计。

## 2026-12-27 · P5.2 动态旅程与故事卡

基线 B ae9ca14。Medium_Phone_API_37.0，Android 17，Debug，Room 内存数据库，DEMO 到站。输入见 [JourneyProbe.kt](../app/src/androidTest/java/com/everlogue/app/trip/JourneyProbe.kt)。合成 p52-sample@1，寻信、信使、渡口到小楼、30 分钟。初始路线与修复核验器用固定样例，NPC 用本地短句，方言播放证明由测试提供。主题、角色为测试输入，未走实际选角和后端求解。原快照 route 在确认后只含余程，直接用于故事卡会遗漏起点。现从已验证的到站事件恢复当时绑定。

| 操作 | 期望 | 实测 |
|---|---|---|
| 两路预览、确认、到站、选择相信、提交照片、行囊看图再返回、提交听信 | 预览无记录，首站两实例依次完成，行囊不推进 | (1,1) → (1,5)，返回前后存档相等，下一站石桥 |
| 正常到石桥寻迹，再到小楼交信 | 同一 voice 模板按实例分开，结局保留信任 | (1,9)，渡口 → 石桥 → 小楼，四结果，信已送达 |
| 放弃首次预览，再预览并确认 12 分钟余程，发送旧预览和旧到站 | 拒绝不写，接受切目标，拒绝旧版本 | 原记录相等，(2,6) 指向 d/relay，二次旧请求均 STALE_VERSION |
| 直接到小楼交信 | 保留相信，无石桥及寻迹 | (2,8)，渡口 → 小楼，三结果，信已送达 |
| 每路授权、撤权、恢复授权但移除测试图后重导 | 仅首次含洋红标记，后两份文字卡一致 | 1080×1440 PNG 临时文件解码通过，正常 50054/50016/50016 字节，跳站 46087/46038/46038 字节，文字卡逐字节一致 |

在仓库根运行，使用专用模拟器。预期 BUILD SUCCESSFUL、PASS journeys 和两行 P52。实测 64 项单测零失败零跳过，设备两路通过，到站脚本退出 0，旧档和在线替身回归通过。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest -PdynamicRoomAcceptance=true
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb -s emulator-5554 install -r -t app/build/outputs/apk/debug/app-debug.apk
& $adb -s emulator-5554 install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
& $adb -s emulator-5554 shell am instrument -w -e stage journeys com.everlogue.app.test/com.everlogue.app.trip.DynamicRoomAcceptance
& $adb -s emulator-5554 logcat -d -s P52:I
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1
```

B5-3、4、7 仅签模拟器服务层。行囊以读取已选图模拟，使用实际 TripPhotoStore、cardLines 和 drawJourney。待 A 按 [交接](../B-to-A-handoff.md) 接入动态页面后复测全程点击、真实内容、定位、模型、播放、相册和分享。AB5 保持未签。

## 2026-12-27 · P5.1 设备连通与协议核对

基线 2c1efd7。输入、连接命令和关联 ID 见 [实测表](B-P51-connectivity.md)。预期一个 ID 关联六次成功与三次协议错误。首次 /fixture 未带回关联头，给测试宿主补齐。首次错端口检测未触发网络读取，修正后实际读取连接结果。最终 API 37 模拟器安装 Debug 和 androidTest 成功，`python -X utf8 -m pytest backend/tests/test_p51.py -q -s --tb=short -W error` 指定设备时 3 项通过，错误地址、版本、空值和缺字段均定位。模拟器反向转发已清理。

联合环境 `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 409 项和 10 子测试通过，1 跳过。离线意图与备用对白。未验实体机、在线模型、GPS、模拟到站和正式数据。B5-1 保留真机验收，B5-2 仅签模拟器协议。

## 2026-12-27 · P4.5 联合入口与故障回退

基线 3b49dfc。使用 [复现输入和调用证据](B-joint-adjustment.md)。真实 LangGraph 与 CP-SAT，合成包，模型传输替身和本地规则。首次构造过期包和冲突修正分别通过，重复失败保留原记录。

- `python -X utf8 -m pytest backend/tests/test_adjustment.py -s -q -W error` 10 通过，在线意图 1 跳过。当前环境无模型凭据。已覆盖非法输入、超时、空输出、错误结构、修正、无回退、版本漂移和缺可信记录。
- `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 406 项及 10 子测试通过，1 跳过。`.\gradlew.bat :app:testDebugUnitTest --tests "*ConfirmationTest"` 5 项通过。跨端使用共同合成样例分段核验。
- 未验游客真机到站、GPS、正式数据、真实在线模型与端到端 UI。A 需用真实模型复核反馈重提与确认，AB4 保留待签。

## 2026-12-27 · P4.4 智能体工具与冲突反馈

B 3b49dfc。输入及预期见 [工具签名和样例](B-agent-tools.md)。在联合环境运行 `python -X utf8 -m pytest backend/tests/test_agent_tools.py -q -W error`，联合回归包含 6 项专项。[专项断言](../backend/tests/test_agent_tools.py)使用 A 适配器和离线调度替身，调用真实求解与路线重放。

- 只留尾站时定位 event12 缺证据，补回后 27 分钟通过。越权、伪造历史、缺授权、错误引用、超预算、旧版本和复核失败均被拦截。30 分钟跳站得到 27 分钟修复，文件字节未变。首次失败暴露新实例 ID 随求解变化，已按历史 ID 与新增实例的完整绑定比较并验证伪造引用。另一条虚构到访输入被请求模型提前拦截，改为同时测试越权字段和可通过结构检查的伪造事实。
- `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 396 项和 10 子测试通过。未接入在线模型、真实服务、正式 T1/T2、真机 GPS 或到站、备用剧本。A 按交接执行真实调度与有限重提，AB4 待联合验收。

## 2026-12-26 · P4.3 Room 原子保存与恢复（B4-7）

基线 B e3ad8a5。沿用 Room trip_records 与数据库版本 1，无表变更、清库或迁移。动态行程 startJson 保存 dynamic-trip、saveVersion=1 和完整性校验值，sceneJson 保存首次确认的计划、模板及约束，eventsJson 保存带版本的成功命令及确认后的可信绑定，scriptJson 保存当前快照。历史回放重建去重回执、选择、结果、事实、排斥条件、路线、下一目标及变化记录。重放后校验快照和记录，损坏或未知版本保留原行。校验值仅用于发现数据损坏。读写成本随历史长度增加。

### JVM 与旧档

- `.\gradlew.bat :app:testDebugUnitTest --tests "*DynamicArchiveTest"` 通过 4 项。[测试](../app/src/test/java/com/everlogue/app/trip/DynamicArchiveTest.kt)采用 P0.4 confirm 成功样例，按实际到站、选择和提交调整状态版本。六个服务实例竞争仅一次成功。模拟事务中断、损坏、未来格式、提前结束、停止媒体读取和关闭提案核验器后重放均通过。离线测试使用不可用依赖。
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` 通过 63 项，零跳过。运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 退出 0，模拟到站、旧两站恢复、备用剧本与在线替身通过。旧档样例来自 west-lake-team-specs-v0.1.1/fixtures/west_lake/v1。

### Android 模拟器上的 Room

Medium_Phone_API_37.0，emulator-5554，独立 p43-room-acceptance.db。首次默认 Runner 未注册自定义入口，改为仅通过 Gradle 参数选择后通过。[设备用例](../app/src/androidTest/java/com/everlogue/app/trip/DynamicRoomAcceptance.kt)使用构造的计划和本地测试核验器。以下命令从仓库根执行，指定 SDK 中的 adb。请仅在测试模拟器运行，prepare 会重建专用验收库，每个阶段都会启动应用进程。

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest -PdynamicRoomAcceptance=true
adb -s emulator-5554 install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
$runner = 'com.everlogue.app.test/com.everlogue.app.trip.DynamicRoomAcceptance'
adb -s emulator-5554 shell am instrument -w -e stage prepare $runner
adb -s emulator-5554 shell am force-stop com.everlogue.app
adb -s emulator-5554 shell am instrument -w -e stage write $runner
adb -s emulator-5554 shell am force-stop com.everlogue.app
adb -s emulator-5554 shell am instrument -w -e stage read $runner
```

实测 PASS prepare（5158）、PASS write（5201）、PASS read（5238）。确认前重启仍指向 i，版本 (1,1)。在实际 Room 写入之后、事务返回之前注入异常，原行逐字节保留。再次确认并重启后目标 j，版本 (2,2)，变更一条。重放同命令未写新记录，可继续到站。旧行程恢复 accept 选择。未验物理真机、系统断电、真实 GPS、在线服务、正式路线及页面端到端。

## 2026-12-26 · P4.2 版本、确认与并发幂等

B 69368ba。输入为 [P0.4 本地确认](../backend/tests/fixtures/p04/confirm.json)、[P3.4 修复交换](../backend/tests/fixtures/p34/exchange.json)。[五项专项测试](../app/src/test/java/com/everlogue/app/trip/ConfirmationTest.kt)通过，使用真实内存服务与测试提供的可信绑定、预算复核、媒体登记。版本和职责见 [交接表](../B-to-A-handoff.md)。

- `.\gradlew.bat :app:testDebugUnitTest --tests "*ConfirmationTest" --tests "*DynamicTripServiceTest"` 通过。12 次同命令并发仅一次变更，8 个不同命令竞争仅一个成功。重试返回首次快照，观察流维持最新状态。异载荷复用 ID、伪造地点、前置不满足、单独计划过期、任务提交导致状态过期、旧定位和旧选择均拦截。
- 丢弃预览时快照不变。修复样例以四站旅程完成两项任务及一次选择，预算由 30 降至 26 时 27 分钟候选确认失败，恢复预算后从 (2,7) 到 (3,8)。旧到访、结果、选择和事实保留，预计事实未获授，跳过 s2 无到访。
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` 显示 BUILD SUCCESSFUL，59 项通过且无跳过。`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 首次因旧版 JSON 键类型编译失败，修正后退出 0。旧档、模拟到站、备用剧本和在线替身回归通过。
- 当前覆盖单进程、单行程会话、有任务的剩余路线。仅终点接驳标记不具备任务，动态入口拒绝。未验证生产核验器、页面刷新、真实 Room 重启与 GPS、付费模型、正式 P3.5 数据。

## 2026-12-26 · P4.1 动态任务与旧版隔离

基线 B f058f5c 与 main 05e1fb2 合为 ce9082e。实现见 [DynamicTripService.kt](../app/src/main/kotlin/everlogue/trip/DynamicTripService.kt)，样例与断言见 [DynamicTripServiceTest.kt](../app/src/test/java/com/everlogue/app/trip/DynamicTripServiceTest.kt)。A 接入顺序见 [交接表](../B-to-A-handoff.md)。

- 仓库根在实现前后执行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 均退出 0。旧两站使用 west-lake-team-specs-v0.1.1/fixtures/west_lake 和归档样例，覆盖模拟到站、照片、无录音方言、旧档恢复、备用剧本和在线替身。
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` 显示 BUILD SUCCESSFUL。54 项通过，含 5 项动态测试。单站成功，双站同站两任务按序完成，模板跨站复用。P3.4 exchange.request.snapshot.route 四站按 1、2、1、2 顺序推进，6 条结果分别保存。此次取路线作为新行程样例，绑定由测试提供。错站、未到站、错事件、缺选择、串旅程照片、未完整播放、互斥、暂停及冲突重提均被拦截。相同结果重放，提前结束、缺事实或欠回执时 endingId 为空。观察快照无写入，导航与收藏不具备任务提交入口。
- 联合 Python 环境 `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 通过 390 项与 10 个子测试。运行 `python -X utf8 -m backend.content.ab3` 预期正式就绪时退出 0，实测退出 1，两端 14 对均 503 DATA_NOT_READY。十站实测、90 方向成本、扩展任务正式判定、可信回执和 AB 签收待补。
- 仅验证本地内存动态推进和测试媒体登记。未验真机 Room、定位、在线模型和正式 T1/T2。P4.2 的版本确认与 P4.3 的动态持久化另卡处理。

## 2026-12-26 · P1.2～P1.4 规则候选

十站 90 方向待核，45 事件、53 事实、12 结局与 15 条定向替代已录入。替代仅补同源摘记。37 项 CONTENT_ONLY 仅供编审，A 请按 taskLinks 核实组件与判定，再由 B 接入。旧档沿用原契约。requiredConfirmations 仅在内容层使用，回执接入前禁止选取对应结局。先验 /plan，再验 A4 预览及已确认行程 /replan。

联合环境 python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error 通过 381 项及 10 子测试。python -X utf8 -m backend.content.ab3 退出 1，299 项诊断，14 对均 503。逻辑可达 12 项。未验真机、真实模型、正式路线与签收。候选清单旧问题列表以当前预检为准。


## 2026-12-26 · PR #21 合入 B 后复验

基线 B 084f2b4 与 origin/main bcadd33。保留 A 测试互动隔离，未以测试候选执行正式规划。以下从仓库根运行，Python 使用 A/B 联合环境。

- `python -X utf8 -m pytest backend/tests/agents/test_joint_api.py -q -W error --tb=short` 3 项通过。合成输入真实求解，A4 与 /plan 同站序、同耗时，错误请求分路处理，校验器接受共享规则并拒绝残缺事件。
- `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 381 项及 10 个子测试通过。
- `python -X utf8 -m backend.content.ab3` 以断桥到清波门 120 分钟、14 组主题身份对照 /plan 和 /a4/v2/preview。14 对均为 503 DATA_NOT_READY，consistent=true 仅表示结果一致，预检退出 1。新主线未提供核验入口、方向成本及正式任务、事件和结局规则。正式 T1、T2 与 AB 签收待补。
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` 显示 BUILD SUCCESSFUL。`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 退出 0，旧流程模拟到站、备用剧本和归档恢复通过。未调用计费模型或验证真机定位、Room。

## 2026-12-26 · P1～P3.5 十站候选整合复验

B 4e33d26 工作区。origin/feat/a4-5-narrative 在 c022d37 的 docs/A4-AB-handoff.md 指定 bridge_meeting 作为首个联调故事，task_token、task_trust、task_wish 仅开放测试。未并入后续阶段代码，未将意愿当作送达，未获正式 AB 签收。以下结果取代早前空 places 的快照。

- 按 A 的 patches(data) 和 placeId 合并 10 站、60 条文化资料，按 taskId 对齐 3 条 PHOTO 角色。A 目录校验通过。七表无 error，101 条诊断含 61 条素材待核、30 条地点待核、3 条依赖待核、7 条数量缺口。较此前新增逐站诊断，已消除三条悬空引用。[370 条记录及结局与任务联审表](B-P35-candidate.md)。
- 联合环境运行 `python -X utf8 -m backend.content.ab3`。预期正式库退出 0，实际退出 1。10 站均未核验，90 个方向无成本，37 个玩法缺模板，3 个缺正式判定，45 个事件与 12 个结局缺可执行绑定。14 组 /plan 全部 503。A 核实判定与披露权限，AB 确认地点依据、替代条件和选择后果后才能复验正式 T1/T2。
- `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 344 项及 10 个子测试通过。未重跑 Android，未验真实 GPS、模型、正式主线或冻结。

## 2026-12-26 · P0.1～P3.5 联合复查

git fetch origin 后 B、origin/B 和 origin/main 均为 4e33d26，已含 origin/dev-a-android 的 b1ad8fc。以下包含工作区改动。未达到双分支推送条件。

| 卡片 | 可复查结果 | 剩余条件 |
|---|---|---|
| P0.1～P0.3 | 旧链路、服务及求解器回归通过 | 环境重建沿用原卡证据 |
| P0.4 | 契约回归通过 | AB 复签、主线与跳站选择待定 |
| P1.1 | 读取器可定位正式库缺口 | 发布检查失败 |
| P1.2～P1.4 | 通用工具、十站上限与方向检查通过 | 缺正式地理、事实、判定和替代规则 |
| P2.1～P2.4 | 合成建图、重放、求解和接口通过 | 正式规划未就绪，预算与身份对照待跑 |
| P3.1～P3.4 | 合成历史、缺口、修复与预览通过 | 无正式已确认主线用于重放 |
| P3.5 | 候选清单见下节 | 正式 T2 与 AB 联审未完成 |

仓库根执行，Python 使用 AB 联合环境。

- `python -X utf8 -m backend.content.ab3` 复用 A 目录和 B 发布规则，按下节参数探测。实测 preflightPassed=false，72 项问题、十站缺 90 个方向、14 个 503。预期补齐后退出 0，仍须按 ID 联审结局、替代与实际主线。
- `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 通过 342 项及 10 个子测试。
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` 显示 BUILD SUCCESSFUL。`powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1` 退出 0，旧版模拟到站、归档恢复、在线替身与备用剧本回归通过。未验真机 GPS、真实模型、正式路线与真机 Room。

## 2026-12-26 · P3.5 数据冻结复核与 T2 验收（AB3）

B `4e33d26` 加工作区 P3.1～3.4。**保留 V1.0 候选，正式主线阻塞，未获双方签收。** [逐条状态、限制、17 份文件校验值与缺口](B-P35-candidate.md)覆盖 west-lake-content 顶层 360 行数据，含关联表。服务默认 demo_west_lake 版本 1 只用于请求匹配。未修改内容、接口、页面或存档。

### 复验

在仓库根使用已安装 backend 两份 requirements 的联合环境。实测解释器为 `$env:TEMP\everlogue-p11-31846\Scripts\python.exe`。首次用 B 的 .venv 收集联合测试因缺 langgraph 及 Starlette 弃用警告失败，改用联合环境通过。story_check 不接受 --mode，按其独立入口复验。

```powershell
python -X utf8 -m backend.services.knowledge.check_content
foreach ($mode in 'dev','release') {
  python -X utf8 -m backend.content --mode $mode --json
  python -X utf8 -m backend.content.matrix --mode $mode
  python -X utf8 -m backend.content.task_check --mode $mode
}
python -X utf8 -m backend.content.story_check
python -X utf8 -m pytest backend/tests/test_repair_solver.py backend/tests/test_replan_api.py -q -W error --tb=short
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short
git diff --check
```

### AB3-1、2 正式数据

- 预期引用有效、地理可用、每个结局有可执行路径。A 目录检查通过，3 主题、6 身份、10 NPC（3 人兼任）、15 原型、60 条文化和 8 条方言文字，均按来源标记核对。方言无授权音频。七表和任务检查两种模式均退出 1，同一批 72 项含 61 项素材待核、3 条摄影任务缺地点、8 项数量缺口。37 条扩展玩法仅有内容，40 条判定待补。七表文化投影为空。
- 按周清单十站需 90 个非自环方向，当前 10 个站点均 PENDING，正式地点和步行边均 0。旧检查器最低 6 站、30 边不能充当十站目标。矩阵开发检查退出 0 但 ready=false，发布退出 1。禁用未核坐标和成本，摄影 3 分钟为估计。
- 45 条叙事事件均 AWAITING_B。可执行事实 0/30、事件 0/40、替代 0/15、结局规则 0/12。故事检查退出 0 附 3 条数量缺口，时间 NOT_CHECKED。67 条结局文案无法证明 12 个结局可达。正式替代合法性与可达性均未知。
- P2 通过 HTTPX ASGI 调 backend.main:app 的 POST /plan。取 backend/tests/fixtures/p04/plan.json 的 success.request，仅替换 base.scenePackId 为 demo_west_lake，遍历 themes.json 全部 themeId 与 playableCharacterIds 配对赋给 themeId、roleId，起终点 startPlaceId、endPlaceId 取 duanqiao、qingbo_gate，budgetMinutes=120。此为就绪探测。14/14 返回 503 DATA_NOT_READY，缺核验地点、机器事件或结局规则。未进入求解，无法建立已确认的正式 T2 输入。

### AB3-3～5 合成主案例

专项 16 项、联合回归 341 项及 10 个子测试通过。使用临时七表、可信文件和真实 CP-SAT，预期及实测如下。

- [求解断言](../backend/tests/test_repair_solver.py)与[交换样例](../backend/tests/fixtures/p34/exchange.json)中跳过 s2，余程仅 p1、p3 两个任务点，补 testimony 后 32 → 27 分钟，含终点步行 3 分钟。heard 仅为预计事实。亲见限制排除听闻，授权移址可用 24 分钟。保留 believe 的 trusted 和 link，强制不可满足的后果时无解。
- 绕行预算 30 分钟恰好可行，29 分钟无解，返回重考虑跳站等建议。[接口测试](../backend/tests/test_replan_api.py)中 19 分钟返回 409 CAUSAL_GAP。重复预览、丢弃及失败后可信文件逐字节不变，未增加跳站到访。未验证真实拒绝按钮、确认落库、模拟到站、备用剧本、GPS、在线模型或 Android。

### 解除阻塞

B 按 station ID 核实入口、开放、驻留和方向成本，补齐机器条件、事实来源、实例、替代和结局规则。A 对照 [交接](west-lake-v1/03-ab-handoff.md)复核文化出处、可展示范围、互动完成证据和拒绝语义。双方逐条确认 taskLinks 判定和 endings 的 preserve、forbid，选定主线与关键跳站，再复跑正式 T1、T2 并签收。例行联审需确认 event_gate 不把现址当已见城楼，event_guard 不突破选择的披露范围。未代 A 确认。


## 2026-12-26 · P3.4 重规划接口与可恢复性

基线 B 4e33d26 加工作区 P3.1～3.3 和已有修复响应草案。输入、预期、实测、A 端读取与限制见 [P3.4 记录](B-replan-api.md)。

- `python -X utf8 -m pytest backend/tests/test_replan_api.py -q -s -W error` 通过 5 项。合成库预览从 32 分钟降到 27 分钟，A 适配器读取并要求确认。重复预览、丢弃、超时、伪造事实和无解均未改写可信文件。四类扰动对照结果为 4/4 和 1/4，超时单列。
- 联合环境 `python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short` 通过 341 项及 10 个子测试。/replan 使用进程内 ASGI，未验线上、Android、真实 TripService、GPS 或模型。下一卡 P3.5 由 AB 核对正式数据。

## 2026-12-22 · P3.3 检索补偿并只重算后半程（B3-5～7）

基线 B `4e33d26` 加工作区 P3.1、P3.2。使用 P3.1 已到访和未完成实例、P3.2 临时故事及显式替代规则。[实测断言](../backend/tests/test_repair_solver.py) 和 [手算与排序](B-repair-solver.md)。

```powershell
python -X utf8 -m pytest backend/tests/test_repair_solver.py backend/tests/test_repair_inputs.py backend/tests/test_repair_gaps.py -q -W error --tb=short
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short
```

专项 35 项通过，含 11 项新测试。联合环境通过 336 项与 10 个子测试。允许证词时用时 27 分钟，要求亲见时拒绝冒用听闻，增设授权现场后用时 24 分钟。单向断路可绕行时 30 分钟恰好可行，29 分钟无解。拒绝实例、选择后果、证据权限、闭馆时间、历史不变和极短限时均已核对。无解提供调整方向，超时不推断无解。

未验证正式故事和实际步行、TripService 写入、真机或在线模型。A/B 后续需核定替代权限、选择后果及剩余驻留时间。下一卡 P3.4 再接 /replan 和可恢复性模拟。

## 2026-12-22 · P3.2 找出真正缺失的事实（B3-3、B3-4）

基线 B `4e33d26` 加本地 P3.1。输入为 [P3.1 冻结样本](../backend/tests/fixtures/p31/disturbances.json) 和 [测试中临时生成的七表故事](../backend/tests/test_repair_gaps.py)。测试沿用真实读取器、双图、任务绑定与前置组判断。仓库根运行以下命令，第二条使用 A/B 联合环境。

```powershell
python -X utf8 -m pytest backend/tests/test_repair_gaps.py backend/tests/test_repair_inputs.py -q -W error --tb=short
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short
```

专项 24 项通过，其中 P3.2 新增 8 项。联合回归 325 项和 10 个子测试通过。

| 输入 | 预期与实测一致 |
|---|---|
| 跳过 s2，已持有 witness | 不产生冲突，也不重复授予 witness |
| 跳过 s2，另有完整前置组 | item_4 改用 trusted 和 item_2 提供的 heard。witness 的预计产出消失，后续仍成立 |
| 跳过 s2，要求亲见 | item_4、item_5、believe 对应的 preserve_trust 和 end 均新增阻断。heard 不能自动替代 witness |
| 跳过 s2 并拒绝 item_2 | 两个前置组分别缺 witness 和 heard，来源分别为 item_3 和 item_2，保留两条路径 |

### 如何读报告

调用 [analyze_gaps](../backend/repair/gaps.py) 时传入 normalize 的结果、已选结局 ID、对应版本的可信内容目录 root 和 consequence_rules。后者将选择后果 ID 映射为组内全满足、组间任选的事实条件，如 `{"preserve_trust": [["trusted", "link"]]}`。后果 ID 本身不会授予事实。缺少规则或事实跨故事时拒绝推演。

1. original 和 remaining 分别从同一份历史重放。已完成任务不重演，只承认已得事实及故事初始事实。按原站序和任务顺序计算，保留已到访站未完成任务。satisfiedBy 和 sources 记录成立的一组及其所有可用先前实例。
2. conflicts 中 target 指向任务实例、选择后果或结局。newlyBlocked 区分新增和既有阻断。missingByGroup 保持原组序，不能把不同备选组的缺口合并为必须全部补齐的清单。originalProviders 记录此前原计划能提供该事实的实例，completedWithoutAward 单列已完成但快照未授予事实的实例。instances 可查回站点、任务与事件。
3. paths 从每个根因各取一条最短依赖路径。例如 `item_3 → fact:witness → item_4 → fact:link → item_5 → fact:answer → ending:end`。lostFactIds 仅比较两次重放结束时的事实集合。后续实例即使能再产生 witness，也不能补足更早的 item_4。

当前仅分析固定顺序下的因果影响。冲突不证明所有改路都无解。A/B 后续需核对正式故事的后果规则和确认记录，A4 预览不充当已得事实。未联调真实存档、在线模型、模拟到站或真机 GPS。下一卡 P3.3 检索补偿并只重算后半程。

## 2026-12-22 · P3.1 冻结历史与归一化扰动（B3-1、B3-2）

基线 B `4e33d26`。见 [内部模型](../backend/repair/inputs.py)、[合成样本](../backend/tests/fixtures/p31/disturbances.json) 和 [专项测试](../backend/tests/test_repair_inputs.py)。

```powershell
python -X utf8 -m pytest backend/tests/test_repair_inputs.py -q -W error --tb=short
python -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short
```

专项 16 项通过，联合环境 317 项与 10 个子测试通过。实现复用 A 的 replan 参数适配器做输入测试，未调用修复服务。

### 输入和运行边界

受信任的进度读取方在同一版本下组装 CommittedState。snapshot 保存确认路线和实际进度，results 仅含已验收的任务实例结果，consequencesByChoice 逐项列出选择对应的后果 ID，无后果时显式给空列表。结果按 tripId、站、实例和模板核对。未提供完整记录时拒绝输入，不从提案或模型文案推断。

调用 `normalize(state, change)`，change 为 ReplanRequest。核对全套版本、快照、地点和观测时刻，使用扰动前的当前剩余分钟作为缩时基准。history.read() 每次返回独立副本，history.matches(state) 对比完整字段。remaining.request 继承终点、角色、偏好和版本，起点与出发时刻改用当前观测。已到访站的未完成任务在 pendingAtVisited 中单列，futureStops 保持原顺序。拒绝后无剩余任务的任务站退出候选，允许空余程。后果 ID 与已得事实分开保存。

| 样本 | 预期与实测一致 |
|---|---|
| 跳过 s2 | 余程保留 s3，不增加到访，剩余 55 分钟 |
| 拒绝 item_3 | s2 不再有任务。同模板 item_2 仍在已到访的 s1 待办，item_4 在 s3 保留 |
| 缩时 | 09:35 从 p1 出发，55 分钟缩至 30，保留 s2、s3，不重复扣除已用 35 分钟 |
| 跳站加缩时 | 只保留未来 s3，剩余 30 分钟，原选择及其后果不变 |

另测跨旅程、旧版本、伪造事实、错绑结果、回改历史副本和 P2.4 实测提案中预计事实隔离。需 A/B 后续联调真实进度读取，A4 预览不可当作已完成记录。公共契约、页面及存档未改。未测真机、在线模型或真实进度写入。下一卡 P3.2 分析事实缺口。

## 2026-12-22 · P2.4 发布 /plan（B2-8、AB2 部分）

基线为 B `a49bc54` 加本地 P2.1～P2.3。完整输入、命令、预期、限制及 A 下一步见 [P2.4 复现说明](B-plan-api.md)，[请求与实测响应](../backend/tests/fixtures/p24/exchange.json) 可由严格模型再次读取。

- `python -X utf8 -m pytest backend/tests/test_plan_api.py backend/tests/plan_http_smoke.py -q -s -W error` 通过 9 项。合成库真实 CP-SAT、预算放宽诊断、身份切换、无解、极短时限和 A 端原文读取通过。服务模型错误用替身触发。A 的 check 只输出 2 站 27 分钟待确认预览。
- 联合环境 `python -X utf8 -m pytest backend/tests -q -W error --tb=short` 通过 245 项及 10 个子测试。显式本机网络测试单独运行。
- 默认库基础、缩时、换身份和极低预算四次请求均为 503，缺核验地点与机器条件。待双方补齐并冻结正式包后复验 AB2-1～3。未运行完整智能体、线上模型、Android、模拟到站或真机 GPS。下一卡 P3.1。

## 2026-12-21 · P2.3 CP-SAT 联合规划（B2-5～7）

基线 B `a49bc54` 加工作区 P2.1、P2.2。输入、公式、边界、命令、手算与证据见 [联合规划算法与复现实验](B-joint-planner.md) 和 [测试](../backend/tests/test_joint.py)。

- `python -m pytest backend/tests/test_joint.py -q -s -W error --tb=short` 通过 20 项。8 组固定参数的全部名次和 20 组非对称路网的前三名均与穷举的分数、耗时一致。40 事件合成库前两名达到目标上界，候选均经独立重放。
- 联合环境 `python -m pytest backend/tests -q -W error --tb=short` 通过 237 项与 10 个子测试。限时、无解和最优检查走真实求解入口，仅可行及模型错误另用替身验证分支。
- 用测试中的 PlanRequest 调用 solve 默认根目录，实测 DATA_NOT_READY。正式地点为空，三个摄影任务缺地点引用，故事缺机器事件和结局。A 待共同核对身份、主题、任务标签及权重含义，B 待补机器数据。正式案例逐条复核、模型、模拟到站、Android、真机 GPS 和 AB2 联调仍未验。下一步 P2.4。

## 2026-12-21 · P2.2 独立路线检查（B2-4、B2-6 检查部分）

基线 B `a49bc54` 加工作区 P2.1。输入为 [临时合成库与路线](../backend/tests/test_route_checker.py)，沿用 P0.4 请求、快照、提案和 P1 数据结构。仓库根执行以下命令。联合环境安装 B 和 A 两套依赖。

```powershell
python -m pytest backend/tests/test_route_checker.py -q -W error --tb=short
python -m pytest backend/tests -q -W error --tb=short
```

专项 11 项通过，联合 217 项与 10 个子测试通过。

| 手算与负例 | 实测 |
|---|---|
| 10:00 从 p2 出发，经 p0、p1 到 p3 | 首段 3，等开门 2，驻留 5，任务 2，10:12 恰好闭馆。步行 3，驻留 5，任务 2，第 22 分钟结束末站。接驳 3，共 25 分钟。预算 25 通过，24 报 BUDGET_EXCEEDED，overMinutes 为 1 |
| p0 改为 10:11 闭馆 | NO_WINDOW 定位 s0。明确 task0 包含在驻留时间内时消除 2 分钟重叠，总计 23 分钟 |
| 删除 p1 到终点的方向边，或提案漏算末段 | 分别报 NO_END_WALK 和 TOTAL_MISMATCH。相同地点零接驳，不以反向、未知或估计值补边 |
| 先执行 event6，或仅执行 event0 | 前者报 CAUSAL_GAP，两组分别缺 fact18、fact0。后者报 NO_LEGAL_ENDING，缺 fact6 |
| 其他边界 | 同站逐任务重放，驻留一次。正反向互斥及历史互斥均阻断。拒绝不适用身份、地点、重复已完成实例和伪造预计事实。成功与失败后请求和快照序列化内容不变 |

### 内部复用

从 [checker.py](../backend/planner/checker.py) 导入 RouteChecker。按可信 PlanRequest 或 ReplanRequest 建立 `checker = RouteChecker(request, root)`，同一请求可多次调用 `checker.check(route, ending_id)` 或 `checker.check_proposal(proposal)`。更换请求或内容后重建。通过时读取 stops、endWalkMinutes、totalMinutes 和 projectedFactIds。失败返回首个冲突 code 与定位字段。内部诊断未注册为 HTTP 错误码。

- 初次使用故事初始事实，重规划额外读取真实已得事实及已完成事件，按当前位置、当前时刻和剩余分钟检查。每次只在临时集合推演。路线末站可与请求终点不同，终点只接驳时不重复驻留。
- 使用西湖当地 UTC+8 同日窗口，整段活动须落在单一窗口，秒级等待向上计整分钟。默认驻留加串行任务。仅由可信调用方传入 `included_tasks=frozenset({("p0", "task0")})` 标记包含在驻留内的活动，最多扣掉本站驻留时长。当前素材无自动重叠标记。
- 正式库仍缺地理和机器剧情。A 待核对活动重叠口径与内容绑定，当前页面、路由、旧档和公共契约无变化。未验证正式旅程、求解器、在线模型、模拟到站及真机 GPS。下一卡 P2.3。

## 2026-12-21 · P2.1 双图、映射与主案例摘要（B2-1～3）

基线为本地 B 与 GitHub main 同一提交 `a49bc54`。输入为 west-lake-content 及 test_content 的临时合成库。证据见 [建图实现](../backend/planner/graphs.py) 和 [专项测试](../backend/tests/test_graphs.py)。仓库根使用安装后端依赖的 Python，联合回归另需 requirements-a.txt。

```powershell
python -m backend.planner --event event_lake_frame
python -m backend.planner --theme friendship --role painter --event event_lake_frame --capabilities PHOTO
python -m pytest backend/tests/test_graphs.py -q -W error --tb=short
python -m pytest backend/tests -q -W error --tb=short
```

| 核对项 | 预期与实测 |
|---|---|
| 当前西湖库 | Catalogue 10 站、45 事件、37 个内容交互、12 个文字结局。未筛选可追溯 45 个事件。按上述组合筛选剩 4 个，示例事件的候选地点为 sudi，任务为 task_lake_frame。该例仅用于核对 ID。 |
| P1 机器数据 | 3 个模板节点。places 为空，地理节点和边均为 0。15 条故事未嵌入机器事件、事实和结局规则，这三类节点及正式映射均为 0。task_silhouette、task_reflection、task_lake_frame 分别缺 leifeng_pagoda、long_bridge、sudi 正式地点引用。 |
| 合成库 | 6 地点、40 任务、40 事件、30 事实、12 结局与读取器一致。验证双向索引、角色主题和能力、单向不可达与绕行、前置组、初始事实豁免、无生产者和坏文件。专项 5 项通过。 |
| 后端联合回归 | 206 项与 10 个子测试通过。 |

调用 `build_graphs(root, theme=..., role=..., capabilities={"PHOTO"}, start=...)`。geography 按地点 ID 查 openingWindows、visitMinutes 和方向边 minutes、evidence。省略 start 时不判断起点连通性。causality 按 (类型, ID) 定位，all 节点保留组内全满足、组间任选语义。by_event 与 by_place 的第二层分别按地点与事件索引任务 ID。无扩展表的 P1 库按主题可玩身份过滤，有扩展表时再求同故事、事件、地点、任务和身份的交集。设备能力空集排除所有任务。

missingProducers 查非初始事实的直接来源，unavailableFacts 查过滤后从初始事实正向推导仍缺失的事实。候选映射不保证互斥条件与开放时间可同时满足。A 核对扩展表，双方确认结果语义，B 待补地理和机器条件。未做正式排程、模型调用、模拟到站、真机 GPS 或旧档验证。下一卡为 P2.2 独立计划检查。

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

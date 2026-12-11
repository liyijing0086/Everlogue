# 入景｜双人阶段计划（2026-12-01）

### 2026-12-11 内容包与恢复可靠性

`B@e004fe8` 加当前本地未提交工作区，西湖新内容为 `west_lake@3 / schema 1`。已校对两主题委托、跨站回应和结局，复核来源并保留方言/坐标缺口；`v1/` 与原 `v2/` 归档可读。新增 `dev_workshop@1` 虚构开发样例，使用独立 ID 验证相同两站核心流程，未新增正式景区。

本轮离线九组 PASS，含西湖八组合、开发包八组合、v2 八条半途升级恢复、v1 回归、重复/断引用/未知格式/漏分支拒绝，以及恢复失败不改原行。Android Debug、Release Kotlin 编译与 JVM 单测通过。版本、输入哈希、APK 和结果见 `tools/CONTENT-CHECKS.md` 及 `tools/content-baseline-20261211.json`。

新增公共恢复错误分类已交接 A；当前页面仍是统一失败提示，需显示内容缺失、未知格式、损坏历史和存储失败并保留 tripId。本轮未设备复验、未实施新 Room 表版本迁移；原表不变且无 destructive fallback。真机媒体、实地 GPS、地图配置和正式方言仍待完成，P1 维持未全项通过。

### 2026-12-10 P1 联调进展

基线为 `B@e004fe8` 加本轮开始前已有的 A 媒体、路线与工程工作区改动。本轮补入 PNG 系统分享，扩展 B 八组合验收。最终 Debug APK SHA-256 为 `B73B625B856B564CB0B56A46145AA1F64A8CC987AF789AF208092F4C6F0D53C2`。保留原数据安装到 `emulator-5554`，AVD 为 `Medium_Phone_API_37.0`、API 37、`sdk_gphone64_x86_64`，无真机连接。模拟器以 `-no-audio` 启动，播放只核对本地文件和回调。

**P1 尚未全部完成。** 分享实现、构建、B 的八组合与部分模拟器媒体路径已通过。真机拍照/录音/听感、模拟 GPS 的有效到站和两站实地定位尚待完成。当前地点坐标与正式方言仍待核实，地图凭据也未配置。

| 类别 | 输入、观测结果与范围 |
|---|---|
| 构建与单测 | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 成功。6 个 suite 共 16 项测试，0 失败、0 错误。包含 9 项路线测试。 |
| B 八组合 | `tools/verify-arrival.ps1` 六组 PASS。两主题 × 柳影/湖光 × 两短句均完成，正式素材只读接口替身拒绝跨行程照片与录音。重复到站不推进，删除已提交照片及可选录音后，重建服务仍返回同一进度和成果。授权变化不改历史记录。此结果属于自动化服务验收。 |
| 模拟器选图和恢复 | 使用系统文件选择器选入本轮绿底黄圆合成 PNG，登记 `c29fa7fc-20a0-4cb6-8f8a-f1dbdd020312`。原版本 1 行程 `5a3ed09e-e967-40d5-8ff9-52b7d20b73b4` 在首站提交后 force-stop，不清数据重开仍为原行程、清河坊待到站。随后手动到站，本地试音播毕，无录音完成。Room 只读核对为 5 个事件，照片标签 willow，短句 phrase_01，结局 ending。 |
| 模拟器系统分享 | 点击“分享 PNG”后系统分享面板显示图像预览。每次从 StoryCardDataReader 重读成果、经 decodeForCard 重查授权，再生成新的独立缓存 PNG；FileProvider 仅授予临时读取。授权 true 的图含本趟合成照片，撤销用途授权后新图为文字卡。旧图保留原样。分享面板返回结局页，无重复任务提交。未向外部收件人发送。 |
| 模拟器素材缺失 | 仅删除上述本轮合成照片登记的私有副本，保留素材登记与 Room。强停重开仍显示已完成结局；重新允许用图并核对授权 true 后，生成仍为文字卡，原历史素材引用保留。导入实现会复制源图，图库原文件删除不等于私有副本删除，核验须区分两种来源。 |
| 模拟器定位拒绝 | 在系统权限对话框选择拒绝，页面提示未授予定位、可手动或演示到站，手动清河坊仍能继续。 |
| 模拟定位 | 执行 `adb emu geo fix 0 0` 注入合成位置；因本次拒绝定位及场景无已核实坐标，未验证自动到站。路线过滤的低精度、过期与重复等规则由 JVM 用例覆盖，不能记为实地通过。 |
| 模拟弱网 | 模拟器设置 `network speed gsm`、`network delay gprs` 后，本地成果重新生成与分享面板仍可用，随后恢复 full/none。地图未配置、剧本和媒体均本地，地图弱网加载/超时路径尚未设备验证。 |
| 真机媒体 | 本轮无真机，拍照、相册提供方、麦克风允许/拒绝、录音保存/试听/删除及真实听感均未实测。普通话 WAV 仅为开发试音，正式方言待核实。 |
| 实地定位 | 未测。待 B 核实任务点坐标、坐标系和半径，A 配置地图服务后，再在两站验证入圈稳定触发、重复到站及前后台取消监听。 |

本轮截图、合成照片、三份分享 PNG 及用于只读核验的模拟器数据库副本保留在系统临时目录 `everlogue-p1-20261210`。设备恢复只读结果与 PNG 已检查，八组合手机逐趟、真机媒体、真实地图弱网及实地 GPS 仍是待验收项。已有工作区中的 `tools/MEDIA-CHECKS.md` 引用 `verify-media-device.ps1`，但当前未提供该脚本，本轮未运行该设备测试入口。

复查时先执行上表 Gradle 命令与 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，应见 BUILD SUCCESSFUL 和六组 PASS。手机完成一趟后点“分享 PNG”，应打开带预览的系统面板；返回并撤销用图授权，再次分享应是文字卡。删除测试素材后保留数据重开，应保留结局与文字卡。当前复查所需真机和地图内容依赖按上表留待完成。

### 2026-12-06 P0 合并版本验收结论（B 复核）

验收基线为本地 `B@a25a952998650e3ef4206ca5b21110a1af0f8c9f`，开始时工作区干净。本轮核对 `git diff --exit-code 0d74e5a HEAD -- app build.gradle.kts settings.gradle.kts gradle gradlew gradlew.bat tools` 返回 0，合并版本的应用、构建配置和工具与 A 的交付提交相同。下列设备结果复用本文件原有 AB0-1 记录，其 APK SHA-256 为 `A0214BBB3EAAF94D260615206420CDD484E18330583C44AE4B1B69402AFF0825`。本机未取得该 APK、原设备或原始 Room 数据，未独立重现那四趟设备操作。

**P0 当前结论为自动化检查通过，合并版本重新构建及设备复验待完成。** A 已记录同源码的四趟设备通过，当前环境无法重新确认安装包、设备数据与操作结果。正式方言音频仍待核实，现有真实本地播放资源为开发 WAV 提示音。

| 检查 | 本轮实际执行与结果 |
|---|---|
| Android 构建及 Gradle 单测 | 执行 `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain`，Wrapper 仍尝试下载 Gradle 8.7。等待后仅取得部分发行包，主动中止，退出码 1。未进入 Android 项目配置、编译或 Gradle 单测。 |
| 相关 JVM 单测 | 复用现有 5 个测试类，以 JDK 17、IDE 内 Kotlin 编译器及 JUnit 4.13.2 直接编译执行，结果 `OK (7 tests)`。覆盖 DemoTrip、播放门、定位规则、绑定剧本恢复、持久化标签/故事卡。此结果单列为 JVM 执行。 |
| B 离线验收 | 首次运行通过第一组后在 `ContractAcceptance.kt` 的旧显示断言失败。A 已将 `phrase_01` 改为“开发提示音（非正式方言）”，同步该断言并增加 `StoryCardContent.fromData` 的主题、地点、标签、短句说明和结局检查后，重跑五组全部 `PASS`。覆盖四条新路线、八条新旧记录的成果隔离、提前到站、幂等、覆盖拒绝、事务失败回滚及恢复。 |
| 差异检查 | `git diff --check` 通过。应用源码沿用合并基线，本轮只更新 B 验收断言和验收文档。 |

本机环境为 Windows、JDK `17.0.20`。A 记录使用的 `C:\Users\z1033\AppData\Local\Temp\everlogue-sdk` 在本机不存在；未设置 SDK 环境变量，无 `local.properties`、完整 Gradle 发行包或 Android 依赖缓存，PATH 无 `adb` / `emulator`，也无 `app/build/outputs/apk/debug/app-debug.apk`。当前用户为 huawei。设备安装与点按受到这些具体环境条件阻塞。

下表复用 A 的 API 35 `Everlogue_API_35` 模拟器记录。输入是真实系统选图、真实素材登记、内置剧本和 `demo_dialect_tone.wav`；模拟器 `-no-audio`，播放完成回调及门禁有记录，声音听感未验证。

| 输入路线 / tripId 前缀 | A 既有设备观测与输出 | B 本轮复验状态 |
|---|---|---|
| 故人重逢 × willow / `eb2a7aaa` | 真实照片、授权 true；首站后强停且不清数据，重开同 tripId、assetId，继续清河坊；柳影回信结局；`入景-eb2a7aaa.png` 经系统图库打开，有本趟照片。 | 未在当前设备重跑，沿用 A 记录。 |
| 故人重逢 × water / `a85206ae` | 首次取消选图无素材且不推进；再选竖图、授权 false，得到湖光回信结局；`入景-a85206ae.png` 在图库打开为文字卡。 | 未在当前设备重跑，沿用 A 记录。 |
| 江湖送信 × willow / `80636f3b` | 本趟竖图、授权 true；播放中离页和 Debug 注入失败均不推进，重播毕才进入指路结局；`入景-80636f3b.png` 在图库打开。 | 未在当前设备重跑，沿用 A 记录。 |
| 江湖送信 × water / `c445118f` | 新行程无上一趟状态；确认连点后两项任务各一条事件；本趟照片与湖光指路结局；`入景-c445118f.png` 在图库打开。 | 未在当前设备重跑，沿用 A 记录。 |

尚未完成的本轮项目包括合并提交的 Android 构建、Gradle 任务下的单测、当前 APK 四趟设备流程、真实选图/本地播放、首站强停恢复、系统图库打开 PNG、新行程清空、取消选图、播放失败及连点的独立设备复验。A 的故障记录使用 Debug 注入，真实音频解码故障和真机声音听感均未验证。上述缺口不以服务或存储替身的 PASS 抵销。

本机自动化复查在仓库根目录运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`，预期五行 `PASS`。JVM 测试的依赖和编译结果仅保留在 `%TEMP%\everlogue-p0-jvm-20261206`，使用原有测试源码、Kotlin 编译器和 JUnitCore 执行。Android 环境可用后，先运行上表构建命令并确认 `BUILD SUCCESSFUL`，保留应用数据安装生成的 APK，再按下文四趟步骤逐项核验；APK 签名须与原安装兼容以保留旧行程。

### 2026-12-06 AB0-1 · P0 联合验收 A 端设备记录

固定版本：本地 `dev-a-android@8172732` 加 A0-1～A0-3 未暂存改动；使用同一 Debug APK，SHA-256 `A0214BBB3EAAF94D260615206420CDD484E18330583C44AE4B1B69402AFF0825`，`adb install -r` 保留数据。设备为 `Android SDK built for x86_64`、API 35、`Everlogue_API_35` 模拟器，启动参数含 `-no-audio`。因此只核对本地 `demo_dialect_tone.wav` 的 `MediaPlayer` 回调和页面状态，不评价扬声器听感；剧本均为内置示例，非在线模型。整合版已强制重跑 Debug 构建、Release Kotlin 编译和 7 项 JVM 测试，均通过；本轮未重建 APK。

| 本轮新行程 | 设备实际通过 | PNG（系统文件选择器保存、系统图库打开） |
|---|---|---|
| 故人重逢 × 柳影 `eb2a7aaa…` | 真实照片 `cf3d07b0…`、用图授权 true；第一站后 force-stop 不清数据，重开同一 tripId、assetId，仍待清河坊到站；摊主说柳影是她认得出的岸，播毕后进入柳影故人结局 | `入景-eb2a7aaa.png`：红底 `PHOTO A`、柳影、开发提示音说明和故人结局可读 |
| 故人重逢 × 湖光 `a85206ae…` | 首次取消系统选图后仍在任务页、无有效素材；再次选竖图 `08695289…`、授权 false 仍可提交；摊主说她从前画水，结局写先给她看水面 | `入景-a85206ae.png`：湖光文字卡，无上一趟照片 |
| 江湖送信 × 柳影 `80636f3b…` | 竖图 `64b220c9…`、授权 true；摊主说先找垂枝再对岸边；播放中回桌面再返回后确认不能推进，Debug 注入一次失败显示重试，重播毕才完成柳影指路结局 | `入景-80636f3b.png`：本趟竖图、柳影、指路结局可读 |
| 江湖送信 × 湖光 `c445118f…` | 新行程开始时无照片，另选红底 `PHOTO A` 的 `a7c394f0…`、授权 true；摊主说先看开阔水面再沿岸线对图；照片及方言确认各连点两次，Room 仍各只有一条任务事件，进入湖光指路结局 | `入景-c445118f.png`：本趟红底照片、湖光、指路结局可读，无上一趟竖图 |

四趟的 Room 事件均为接受委托、两次到站、两次任务提交，共 5 条；方言事件均记录 `phrase_01`、`samplePlayed=true`，客户端以 `recordingAssetId=null` 提交。四张 PNG 均由系统图库以 `content://media/external/downloads/<id>` 打开并目视核对。`StoryCardDataReader.readStoryCardData(tripId)` 是结局页预览及保存的正式入口；A 已核对页面、Room 事件和素材记录，B 需复核该接口返回的完整字段及旧行程处理，精确 ID 和步骤见 `B-to-A-handoff.md`。

旧数据单列：安装前 Room 已有 20 条行程；保留应用数据安装后，按旧 tripId 分别恢复 `669c4a30…`（故人柳影、旧 `demo-photo`，可读旧映射但无用途授权，文字卡）、`4ea10c7f…`（故人湖光、文字卡）、`d2cb04dc…`（江湖柳影、文字卡）、`cdbf7d07…`（江湖湖光、授权照片预览）。四条均显示已完成结局及故事卡预览；这是旧记录恢复检查，不计入本轮新行程的强停恢复。检查后恢复当前会话到 `c445118f…`。B 的 `tools/verify-arrival.ps1` 本轮执行仍在编译前报 `Set -KotlinHome to the Kotlin compiler distribution directory.`，未取得离线脚本 PASS。尚待 B 复核正式成果查询和旧 `phrase_01` 兼容；真机声音、正式音频、在线模型与实地 GPS 未测。

### 2026-12-06 A0-3 简版故事卡（HEAD `c59535d` + 未提交工作区）

B0-3 已交付 `PersistedTripService.readStoryCardData(tripId)`，返回本趟已完成行程绑定的 `StoryCardData`（主题、按站顺序的地点、已提交 photoAssetId / sceneryTagId / phraseId、结局 ID 与原文）。A 的结局预览与系统文件选择器导出现在均从此入口重新组装，照片由 `TripPhotoStore.findReadableAsset` 核对当前 tripId、类型、可读性和用途授权后解码。`StoryCardRenderer` 共用排版，竖横图等比例放入卡片，长结局通过 `StaticLayout` 换行并增加卡片高度。`phrase_01` 固定标成“开发提示音（非正式方言）”，未当作已核实杭州方言。历史 `demo-photo/<tripId>` 仍保留 B 的结果引用，无明确授权时用文字卡，无 Room 或公共字段迁移。

| 检查项 | 结果 | API 35 模拟器实际观察 |
|---|---|---|
| 授权照片的保存与打开 | 通过 | `old_friend` + willow，新登记的纵向 `a03-portrait.png` 获本趟用图授权；最终工作区 APK 导出 `入景-177ca3e1.png`（85,858 B），系统图片应用打开：竖图方向、柳浪闻莺 → 清河坊、柳影、开发提示音说明和故人结局可读，照片与大字标签间距正常。上一版同一逻辑导出的 `入景-d0a0c173 (1).png` 也已打开对照。 |
| 拒绝用图的另一趟 | 通过 | 新 `jianghu_letter` + water 行程登记横图 `a03-landscape.png`，保持授权 false；游览仍完成。`入景-cdbf7d07.png`（79,174 B）在系统图片应用打开，仅有湖光、开发提示音说明、江湖送信结局，没有上一趟照片。 |
| 横图比例与撤回授权 | 通过 | 第二趟完成后暂时同意用图，结局预览显示横图按比例居中；第一趟完成后撤回授权，当前预览立即变为文字卡。授权不改写已提交任务或此前导出的 PNG。 |
| 取消保存、失败重试 | 通过 | 在系统选择器按返回，仍在结局页并提示已取消；Debug 一次写入失败注入显示“保存失败，请重试”，没有“已保存”，最终 APK 清理了选择器创建的空文件；再次保存成功才提示已保存。外部提供方真实写入故障未测。 |
| 源图丢失 | 通过 | 仅删除本轮放入模拟器的横向测试图，force-stop 后不清数据重开，同一 tripId、已完成结局和授权记录保留，预览自动回退文字卡；再次保存的 `入景-cdbf7d07 (1).png` 无照片。 |
| 构建与自动化 | 通过／阻塞 | `:app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 成功，7 项 JVM 测试通过；`git diff --check` 通过。B 的 `.\tools\verify-arrival.ps1` 仍因缺独立 KotlinHome 在编译前报 `Set -KotlinHome to the Kotlin compiler distribution directory.` |

仍待验收：真机、带 EXIF 旋转的 JPEG、长于内置结局的在线生成文案及其他文档提供方真实写入失败；本轮仍使用内置剧本和无声模拟器上的 Debug 提示音。A0-2 的四主题×标签路线已验收；本轮未改变分支规则或进度状态，AB0-1 四趟联合验收待双方代码整合。

### 2026-12-05 A0-2 本地验收（HEAD `c59535d` + 未提交工作区）

`origin/main@8172732` 已包含 B 的 `42f5871`（B0-2）和 `7c5a3ee` 剧本修正；本工作区仅取入相应团队文件，没有合并 main。AppGraph 装配 `PersistedTripService`、Room、同一 `TripPhotoStore`；页面从正式快照显示站点、任务和结局，第一站提交真实 assetId。短句由本趟绑定场景的末站任务给出，目前仅 `phrase_01` 占位。A 的播放门按 tripId、stopId、phraseId 和请求 ID 校验完成回调，暂停、离页、失败均不能解锁，确认提交正式 `DialectResult(phrase_01, true, null)`。

| API 35 模拟器路线 | 第一站与清河坊 | 本地音频与结局 | 结果 |
|---|---|---|---|
| 故人重逢 × 柳影 | 真实照片 `4ad38026-cfe5-4d42-9a20-b6b8713598dd` + willow；摊主说“她从前一眼就能从画里认出那段岸” | 播毕后结局从柳影那段岸写回信 | 通过；第一站后 force-stop，不清数据重开仍为 tripId `62261f44-1cf8-4f15-a5b2-027c89a98507`、同一 assetId、下一站清河坊 |
| 故人重逢 × 湖光 | 本趟新登记照片 + water；摊主说“她从前画水，画到收摊还舍不得走” | 播毕后结局先给她看水面 | 通过 |
| 江湖送信 × 柳影 | 本趟新登记照片 + willow；摊主要求“先找垂枝，再对岸边” | 播毕后结局按柳影指路 | 通过 |
| 江湖送信 × 湖光 | 本趟新登记照片 + water；摊主要求“先看哪边开阔，再沿岸线对图” | 播毕后结局按湖光指路 | 通过 |

每趟都从系统选图器选取模拟器 Downloads 的 `everlogue-photo-a.png`，首次照片登记来自 A0-1 的正式 assetId 流程。清河坊使用 APK 内 `app/src/debug/assets/demo_dialect_tone.wav`（2.5 秒提示音），模拟器以 `-no-audio` 启动，验证的是 `MediaPlayer` 实际完成回调与页面状态，不代表扬声器听感。柳影首趟播放中回桌面再返回，确认未解锁；Debug 一次失败注入显示重试，重播毕才可确认；连续点击确认只推进一次。旧 `phrase_01` 行程继续用原绑定场景恢复，无公共字段、事件或 Room 迁移。

构建：`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 成功，7 项 JVM 测试通过；`git diff --check` 通过。B 的 `.\tools\verify-arrival.ps1` 在本机执行后因缺独立 Kotlin 编译器发行目录于编译前报 `Set -KotlinHome to the Kotlin compiler distribution directory.`。待验收：正式短句及音频映射（B）、真机声音输出；真实 AI 和 GPS 本轮不接入。测试脚本滚动后偶尔点不到标签，经检查确认按钮仍禁用，定点点选并提交后四趟均正常推进。

团队基线为 main 的 8905dd7，A 分支已接入旧 P0。A 负责 Android 页面、地图、媒体、故事卡与设备验证；B 负责场景、剧本、业务状态与 Room。以下阶段按验收依赖排序。

| 优先级 | A 的交付 | B 的交付与交接 | 阶段出口 |
|---|---|---|---|
| P0 可恢复的两站流程 | Debug 页面接入 TripService，从快照渲染对白。两主题、两标签、演示到站；记录最近一次 tripId，重开时订阅原记录 | 复核已有 Room 存储与事件重放、重复提交和无效分支处理；协助定位联调问题 | 合并版本编译及单测通过；两主题 × 两标签四次体验均走到对应结局。第一站提交后强制停止并重开，仍显示原行程和第二站，Demo 素材明确标注 |
| P1 实景体验 | 接真实选图、拍照、用途授权和方言播放完成回调；手动与 GPS 到站复用同一入口；先测手动再测 GPS | 提供已核实的坐标、坐标系、触发半径、方言资料，校验素材归属；对接在线生成与同主题备用剧本 | 同站重复触发只启动一次；取消选图、播放失败均可恢复；拒绝麦克风仍能完成；模型不可用时走备用剧本；真机与实地测试分别记录 |
| P2 比赛交付 | 根据完成记录导出、保存、分享 PNG，打包可安装版本并记录演示步骤 | 核对分支文化表达、素材引用与结局，补齐异常和迁移样例；整理测试结果 | 两种主题分别导出与真实选择一致的故事卡，撤销授权后新图无对应素材。全流程完成一次干净安装验收 |

## 本轮落点

A 在 AppGraph 装配 B 的 PersistedTripService、RoomTripStore 与备用剧本，页面只提交命令和读取快照。Debug 演示使用当前行程专属的合成照片编号和模拟播放。旧版内存会话没有可迁移记录。核验时让应用进程退出再重开，不要清除应用数据。两人的联调记录应注明构建提交、设备、主题、标签、剧本来源和实际观察结果。

### 2026-12-01 进度

| 阶段 | 已完成的 A 端工作 | 仍需验收或 B 交付 |
|---|---|---|
| P0 | 旧 P0 已接回；Debug APK、单元测试通过。测试直接使用 PersistedTripService 覆盖柳影/湖光、无效提交、重建服务后的恢复和新行程清空 | 无设备，Room 在 Android 上的退出重开与屏幕点按仍需实测 |
| P1 | 手动、演示、GPS 三个入口复用 reportArrival；位置权限、超时/不可用、半径与坐标系判断及拒权回退已实现 | B 需提供已核实坐标、坐标系、半径，并让 ScenePackRepository 填充 Place 字段；GCJ02 场景还需明确转换规则。当前样例无坐标，GPS 不会虚报到站 |
| P2 | 完成快照生成故事卡预览，系统文件选择器导出 PNG；标签对照单测通过 | 无设备，PNG 实际打开、照片授权与分享尚未实测；B 核对故事卡所需正式内容与素材引用 |

### 2026-12-02 A 端验收记录

- 本地执行 `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain`，结果 `BUILD SUCCESSFUL`；4 项 JVM 单元测试通过。APK 为 `app/build/outputs/apk/debug/app-debug.apk`。
- `adb devices -l` 没有列出设备；本机没有可用的 AVD 目录或模拟器命令。因此没有安装 APK，也没有完成屏幕点按、Room 强制停止后恢复、PNG 导出及打开的设备验收。不能把单元测试结果记作设备通过。
- 审查时修正了仅授予粗略定位时仍优先选择 GPS 提供方的问题。GPS 真实到站仍需 B 提供已核实坐标、坐标系、半径并填充 `Place`；当前样例不含坐标，不执行虚假到站。
- 有设备后按下文 P0 复验步骤走完柳影与湖光两趟：首站提交后强制停止并从桌面重开；结局页分别导出 PNG 并用系统图片应用打开；无坐标时检查 GPS 提示及手动/演示到站回退。不要清除应用数据。

### 2026-12-02 Android 模拟器复验（覆盖上面的“无设备”记录）

本机临时 SDK 安装 Android Emulator 37.4.2 和 API 35 x86_64 AOSP 镜像；`emulator -accel-check` 报告 WHPX 可用。命令行工具未识别手动安装的 emulator 包，`avdmanager create avd` 报 `"emulator" package must be installed`，遂在临时目录建立 AVD 配置并以无窗口模式启动。`adb devices -l` 显示 `emulator-5554 device`，`sys.boot_completed=1`。`adb install -r app/build/outputs/apk/debug/app-debug.apk` 返回 `Success`。使用上一轮已构建的 e43f6ca Debug APK，SHA-256 为 `ADBD54A81DD0E703B8F296FB59837E403CE69B3A609F38F516B77B6876D97038`。所有脚本和镜像留在系统临时目录，未入库。

| 检查项 | 结果 | 模拟器上实际观察 |
|---|---|---|
| 安装、启动、师傅委托 | 通过 | 首页选择“故人重逢”后显示师傅开场，接受后目标为柳浪闻莺 |
| 样例无坐标的 GPS 入口 | 通过 | 授予定位权限后提示“本站尚无已核实的 WGS84 坐标和到站半径，可使用手动或演示到站”，没有推进站点 |
| 手动到站及未选标签 | 通过 | 手动到站显示花匠对白；未选择时“确认景物并提交任务”禁用，选择柳影后启用 |
| 柳影提交、强制停止和恢复 | 通过 | 提交后目标为清河坊；执行 `adb shell am force-stop com.everlogue.app`，不清数据，从系统应用抽屉重开仍为清河坊。Room 数据库文件存在 |
| 柳影对白、结局与 PNG | 通过 | 清河坊演示到站后摊主说“你带来了柳影”；完成方言模拟后通过系统文件选择器保存 `入景-04aa36fd.png`，在系统图片查看器打开，900×1200，文字和柳影可读 |
| 重新体验、湖光对白 | 通过 | 新 `tripId` 为 `6004a178-950e-44c0-803c-68be2e51ac45`，第一站未选时按钮再次禁用；改选湖光后摊主说“你带来了湖光” |
| 湖光 PNG 与两张卡对照 | 通过 | 导出并在图片查看器打开 `入景-6004a178.png`，显示“湖光”。两张 PNG 均可打开且 SHA-256 不同 |
| 真实 GPS、真实照片与音频 | 未测 | 样例缺坐标与半径；照片素材和方言播放仍是演示输入。需 B 提供已核实内容后另做实地/真机验收 |

模拟器两趟均为 `old_friend` 主题，备用剧本、DEMO/手动到站及模拟媒体。此次未重新运行单元测试；上一轮 4 项 JVM 测试通过的记录仍见上文。导出的图片和屏幕截图仅保留在模拟器及系统临时目录，不作为代码提交。

### 2026-12-02 A 端本地选图与故事卡复验

Debug 演示在柳浪闻莺用系统 `OpenDocument` 选择单张图片，取得持久读取授权；A 端私有 `TripPhotoStore` 按 `tripId` 记录 URI 并按需降采样。照片暂存不等于任务提交，仍由游客选择 `willow` / `water` 并确认；照片不可读时用文字卡继续。预览和 PNG 共用 `StoryCardRenderer` 的同一张已解码照片。公共契约已有 `PhotoResult.assetId` 和 `MediaAsset`，但目前没有可调用的 `MediaService` 实现来登记真实资产、归属及故事卡用途授权；正式接入时应由 B 提供或明确这部分服务与 `TaskRules` 的归属校验，替换 `AppGraph` 中的演示素材判断和 A 端私有 URI 存储。本轮不改变公共契约、Room 事件格式或旧行程；旧行程无照片映射时继续生成文字卡。

| 检查项 | 结果 | API 35 模拟器实际观察 |
|---|---|---|
| 构建及 JVM 测试 | 通过 | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain` 成功，4 项 JVM 测试通过；Debug APK 位于 `app/build/outputs/apk/debug/app-debug.apk` |
| 选图、缩略图、取消替换 | 通过 | 系统文件选择器选入仅在模拟器 Downloads 中的红底黄圆 `PHOTO A` 图片；柳浪闻莺显示缩略图和“替换照片”。打开替换选择器后取消，旧缩略图保留 |
| 柳影提交及重启恢复 | 通过 | 选择柳影并确认，`am force-stop` 后保留数据重开，仍在清河坊；摊主说“你带来了柳影”。新 APK 覆盖安装及模拟器重启后也能读取该照片 |
| 柳影预览及导出 | 通过 | 预览包含完整 `PHOTO A` 图片；系统文件选择器保存 `入景-669c4a30.png`，在系统图片查看器打开，柳影和照片均清楚可读，900×1200 |
| 重新体验、跳过选图、湖光分支 | 通过 | 新 `tripId` 为 `5ef920ea-3973-4f9b-8e5b-0abaa43ce77c`；首站显示“本次行程尚无照片”。跳过选图选湖光后摊主说“你带来了湖光” |
| 湖光预览及导出 | 通过 | 预览与系统图片查看器打开的 `入景-5ef920ea.png` 均显示湖光，且不含上一趟照片；两张 PNG 的 SHA-256 不同 |
| 照片丢失/授权撤销、真机与真实 GPS | 未测 | 代码会在读取失败时回退文字卡；尚未在设备上人为撤销授权或删除源文件。GPS 仍缺 B 的正式坐标、坐标系和半径；真机未测 |

这轮因本机调试签名位置变化，旧 APK 与新 APK 签名不兼容，先卸载旧模拟器安装再安装新 APK；上述强制停止恢复验证发生在新 APK 的第一趟行程中，未清除该趟数据。测试图片与导出 PNG 均只在模拟器/系统临时目录，未进入仓库。

### 2026-12-02 A 端剧本入口与主题对照

`git fetch origin` 后，`origin/main` 仍为 `8905dd7`，`origin/B` 为 `8f191ff`；没有尚未合入 main 的 B 模型接入提交。计划书要求出发前一次生成完整剧本，游览中由程序管理分支。当前调用链为：主题选择 → A 端路线确认 → `TripViewModel.startPrepared` → `TripService.startTrip(StartTripCommand)` → B 的 `ValidatingStoryService.generateScript(ScriptRequest)` → `PersistedTripService` 将校验通过的剧本 JSON 与 tripId 写入 Room → `observeTrip` 将绑定剧本中的对白送到 NPC 页面。恢复和到站不会再次请求模型。A 的 `AppGraph.demoTrip(context, model)` 已留 `ScriptModelClient` 注入点；当前传 `null`，明确使用内置示例剧本。失败时路线页保留同一 `StartTripCommand` 供重试，并提供显式内置剧本入口。在线失败且同主题备用剧本可用时，B 的 `ValidatingStoryService` 会自动降级。

| 验收项 | 结果 | 实际观察 |
|---|---|---|
| Debug 构建与 JVM 测试 | 通过 | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain` 成功；5 项测试通过，新增用例用测试 `ScriptModelClient` 返回不同柳影对白，验证保存的 `scriptSource=ONLINE`、屏幕所依赖的服务快照读取到该对白，重建服务后模型调用次数仍为 1 |
| A 端路线确认 | 通过 | API 35 模拟器显示画坊学徒、所选主题、柳浪闻莺 → 清河坊及“当前未配置在线模型”提示；确认后开场绑定 `old_friend_demo` 或 `jianghu_letter_demo` |
| 固定柳影，对照两主题 | 通过（内置示例） | 故人重逢的师傅说“捎一眼故乡的春色”，摊主说“你带来了柳影”；江湖送信的师傅要求“会合标记”，摊主说“你选了柳影作记号” |
| 同一剧本的柳影/湖光分支 | 通过（内置示例） | 两趟 `jianghu_letter_demo` 分别选柳影、湖光；清河坊对应“柳影作记号”和“水面作记号”两句，不由页面判断中文文案 |
| 强制停止与绑定剧本恢复 | 通过（内置示例） | 故人线 tripId `c7a13d66-c045-4c20-ad01-1583a2a08e6f` 在 `am force-stop` 后重开，仍显示 `old_friend_demo` 和清河坊；到站后仍读出柳影对白 |
| 带照片导出 | 通过（内置示例） | 同一故人行程选择模拟器内的 `PHOTO A` 图片，系统文件选择器保存 `入景-c7a13d66.png`；系统图片查看器打开，900×1200，柳影、结局和照片可读 |
| 真实模型调用、在线对白上屏 | 未测 | 当前没有正式模型网关地址、凭据配置或可注入的在线客户端实例；测试模型的 JVM 用例不能算真实模型或模拟器在线验收 |
| 生成失败时重试/显式备用按钮 | 未测设备异常路径 | 页面入口已实现；当前两份内置剧本有效，模拟器未制造双重失败。B 需提供可控网关失败样例联调 |

B 对接：沿用 `ScriptModelClient.generate(ScriptRequest): Outcome<String>`、`ValidatingStoryService` 与 `PersistedTripService`，由 B 提供安全配置的模型网关客户端并在 A 的 `AppGraph.demoTrip` 首次装配时注入；输入含 roleId、themeId、RoutePlan 和 ScenePack（NPC ID、景点与任务配置），输出为符合当前 `StoryScript` JSON 契约的完整两站剧本，含开场、柳影/湖光分支和结局。B 的服务负责结构校验、有限重试、同主题备用剧本与 Room 绑定保存。当前 `scene.json` 只有景点名、NPC ID 和任务标签，缺正式景区文化资料与 NPC 设定；需 B 补入已核实内容并维护输入结构。客户端不保存供应商密钥。若在线/备用来源需在重启后准确展示，B 还需提供只读的本次 `scriptSource` 元数据；现有 `TripSnapshot` 只含 `scriptId`。

## P0 复验（仓库根目录，PowerShell）

1. 执行 `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest`。使用项目 Wrapper、JDK 17 和 Android SDK 35。
2. 在满足脚本所列 Kotlin 编译器及 JSON 库依赖的开发机执行 `.\tools\verify-arrival.ps1`，检查 B 的四组离线验收。
3. 安装 Debug APK。选择故人重逢、确认柳影；到清河坊前执行 `adb shell am force-stop com.everlogue.app`，从桌面重开并演示到站，观察摊主提到柳影。
4. 播放本地联调提示音，等待播毕后确认方言体验；在结局开始新行程，检查先前选择已清除。再分别覆盖另一主题和标签，核对各自剧本。

### 2026-12-05 A 端本地音频播放验收

本轮继续使用内置剧本，真实 AI 服务未接入。`phrase_01` 仍是联调占位 ID。A 在 Debug assets 中加入 2.5 秒提示音，经 `DemoDialectPlayer` 的 `MediaPlayer` 完成回调才允许页面提交 `DialectResult(phrase_01, true)`；播放失败显示重试提示，离开当前行程或站点时释放播放器。没有修改公共字段、Room 事件、样例剧本或旧数据格式；已完成的旧行程照常恢复。

| 检查项 | 结果 | 实际观察 |
|---|---|---|
| Debug 构建和 JVM 测试 | 通过 | `:app:assembleDebug :app:testDebugUnitTest --offline --no-daemon --console=plain` 成功，原有 5 项 JVM 测试通过；`:app:compileReleaseKotlin` 成功；APK 含 Debug 专用提示音 |
| 本地音频与提交门禁 | 通过（API 35 模拟器） | 安装新 APK，使用内置 `old_friend_demo` 走柳影路线到清河坊；播放前和播放中的“确认方言体验”均不可用，播毕显示提示且按钮启用，确认后进入结局 |
| 播放失败重试、真实方言录音、真机听感 | 未测 | 未在设备上制造媒体解码失败，也未取得经核实的方言短句及音频；模拟器以 `-no-audio` 启动，只验证播放完成事件与页面状态，不代表扬声器听感 |
| 真实 AI 与 GPS 到站 | 未测 | 本轮按要求使用内置剧本；真实 GPS 仍缺已核实坐标、坐标系和半径 |

B 需确认 `phrase_01` 后续正式短句 ID、内容和可用的音频文件或媒体映射。A 的替换点是 `app/src/main/java/com/everlogue/app/media/DemoDialectPlayer.kt` 与 Debug assets；正式资源接入后仍应由播放完成回调触发 `samplePlayed=true`。具体交接见 `B-to-A-handoff.md`。

### 2026-12-05 A0-1 照片登记、归属与故事卡授权

本地 `dev-a-android` 保留上一轮未提交音频改动。`git fetch origin --prune` 后，`origin/main` 为 `4d5de60`，其中 B 的 A0-0 提交 `4c301c2` 已定义 `PhotoInput`、`MediaService`、`MediaAssetReader` 与按 tripId 校验的持久化任务规则。A 将这些已合并文件原样取入工作区，未合并 main。新照片由 A 的 `TripPhotoStore` 登记真实 assetId 与持久 URI；B 的 `PersistedTripService(mediaAssets=...)` 负责新任务的素材核验，故事卡只读取已提交的 assetId，并在预览、导出时重查用途授权。旧 `demo-photo/<tripId>` 已提交事件仍可恢复；旧 URI 映射即使可读，因缺明确用途授权，重新导出为文字卡；映射缺失或不可读时同样保留行程、回退文字卡。

| 检查项 | 结果 | API 35 模拟器与测试实际观察 |
|---|---|---|
| 构建与单测 | 通过 | `:app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain` 成功；6 项 JVM 测试通过，新增用例对 B 的正式任务规则验证未知、跨行程、非照片素材被拒绝，旧事件在素材消失后仍可恢复 |
| 首次取消、标签门禁 | 通过（模拟器） | 行程 `96e2bdbb-9dc9-4d39-857b-9d3ad9e870cd` 首次打开系统选图器后取消；无新 asset 登记，仍在柳浪闻莺，未选标签时确认禁用 |
| 登记、取消替换、重启 | 通过（模拟器） | 选模拟器 Downloads 的 `everlogue-photo-a.png`，得到 `f61b8a8b-f48c-4ac6-814d-e72d2f2b2da3`，默认授权 false；开启授权并取消替换后编号及授权不变。提交柳影，强制停止且不清数据后重开，保留相同 tripId、assetId 和 true 授权，恢复清河坊 |
| 同意用图的故事卡 | 通过（模拟器） | 柳影结局预览显示红底黄圆 `PHOTO A`；系统文件选择器导出 `入景-96e2bdbb.png`，系统图片查看器打开，照片、柳影和结局可读。首次预览曾因状态更新条件遗漏显示文字卡，补入结局内容依赖后重新构建并复验通过 |
| 拒绝用图的故事卡 | 通过（模拟器） | 新行程 `4ea10c7f-6a58-489c-991d-f953b22f0a40` 开始时无照片；选图后保持授权 false，选湖光仍能提交，清河坊对白改为湖光。结局预览与导出 `入景-4ea10c7f.png` 在系统查看器均为湖光文字卡，没有上一趟照片 |
| 失败替换与成功切换 | 通过（模拟器，损坏图片注入） | 第三趟先登记 `2c25b662-85b7-4845-9732-5655c32123c0` 并同意用图；从系统选择器选入仅在模拟器 Downloads 的无效 PNG，页面报 `ASSET_UNAVAILABLE`，原 assetId、授权和选中索引不变。随后选有效新图才切换到 `63efd7e2-a3b3-4237-b066-95490f72b383`，新素材授权从 false 开始，旧登记仍在 |
| 完成后更改用途授权 | 通过（模拟器） | 第三趟完成后，在结局页打开“同意故事卡用图”，预览出现本趟已提交的照片；关闭后预览立即回到文字版。导出时另行重查授权，不复用旧预览位图 |
| 权限撤销、源文件删除、旧 `demo-photo` 页面及真机 | 未测 | 代码在故事卡读取失败时回退文字卡；尚未在设备上删除源文件、撤销系统授权或打开旧 `demo-photo` 行程。正式媒体录音、真实 AI 和 GPS 不在本轮范围 |

B 的离线 `tools/verify-arrival.ps1` 本机尝试执行，但缺独立 `KotlinHome` 编译器发行目录，脚本在编译前提示 `Set -KotlinHome`；项目 Wrapper 的 Debug 编译和 JVM 测试已成功。双方交接、查询入口和旧数据处理见 `B-to-A-handoff.md`。


### 2026-12-09 · A 路线与前台定位接线

本地 B@e004fe8 上未提交交付：RouteService、开始前起终点调整及必做站序校验、高德 JS 可选地图、列表/时长/位置展示、连续定位精度与漂移过滤。GPS/手动/演示仍统一 reportArrival，默认半径 50 米可配置且显式地点半径优先；B 未提供已核实坐标时继续手动回退。无 Room 迁移或 B 业务实现改动。

| 验收层次 | 本轮结果 |
|---|---|
| 构建与 JVM | Wrapper Debug、Release Kotlin、16 项单测通过；六组 B 离线验收 PASS |
| 合成位置 | 单目标候选、时效/精度/漂移/半径、订阅取消测试通过 |
| API 37 模拟器 | 独立应用安装检查路线/时长、倒序拒绝、缺地图配置、拒权/定位关闭回退、手动到站；模拟位置显示约 5 米精度，待核实站点不触发；Home 后移除定位注册 |
| 实地定位 | 未验证；B 的正式坐标与半径仍待核实 |
| 真实地图服务 | 未配置 Key/安全码，联网绘制及实际步行路线未验证 |

设备副本只改变 applicationId，正式 APK 保留原应用 ID，原应用数据未清除。最终内容加载失败补强只做构建和 JVM 复验。原系统定位开关已恢复，独立测试应用已停止。详细事实、首次失败及范围见 CHANGELOG；复查命令与手机步骤见 `tools/ROUTE-CHECKS.md`。代码保留本地等待 A 检查。

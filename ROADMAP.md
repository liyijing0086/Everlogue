# 入景｜双人阶段计划（2026-12-01）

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
4. 完成方言模拟操作，在结局开始新行程，检查先前选择已清除。再分别覆盖另一主题和标签，核对各自剧本。

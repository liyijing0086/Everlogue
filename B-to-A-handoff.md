# Everlogue B 到 A 对接说明

更新日期：2026-11-29。本文供 A 接入 B 的游览流程时使用。公共签名以 `west-lake-team-specs-v0.1.1/docs/contracts.md` 为准，状态变化以 `docs/state-machine.md` 为准。B 每次修改影响 A 的接口、字段、状态或调用顺序时，应先更新本文，再交付改动。

## 当前交付状态

- 2026-11-29 本轮在 `StoryScript` 增加可选 `taskIdsByStopId`，由 B 在解析已绑定内容包时校验并填充。`getDialogue` 只接受首站 `taskId` 下的 `PhotoResult`、末站 `taskId` 下的 `DialectResult`；错误键、缺失或歧义分支返回 `INVALID_SCRIPT`。两份西湖样例已同步。旧剧本 JSON 缺失此字段时，B 从该游览绑定的场景版本重建，无需 A 迁移旧记录。

- B 分支已有 `everlogue.contracts` 类型与 `TripService`、`StoryService`、`TaskRules`、`ScenePackRepository` 接口。
- `FixtureTripService` 用西湖样例和备用剧本完成离线流程。`PersistedTripService` 与 `RoomTripStore` 已写入 B 工作区，尚未完成 Android 构建和真机落盘验证。
- 在线剧本客户端及校验器已写入 B 工作区，使用替身通过离线验收，真实模型服务未验证。
- A 当前 `AppGraph`、`TripViewModel` 仍使用 `DemoTrip`。正式接口尚未接入 A 页面。本文件描述接入目标，不表示当前 App 已实现这些行为。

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
   `AppGraph` 目前仍返回 `DemoTrip`，A 接入正式接口时需改为把上述依赖交给 `TripViewModel`；B 本轮未改 A 的这两个文件。
2. **媒体归属**：A 的 media 模块负责照片和可选录音的持久化、归属及成果授权。传给 B 的 `assetId` 必须属于当前 `tripId`。未取得有效素材时不要提交 `PhotoResult`。
3. **播放完成**：点击播放按钮不等于播毕。A 仅在示范音频完成回调后允许以 `samplePlayed=true` 提交方言结果；播放失败时提供重试。
4. **错误处理**：一次性调用返回 `Outcome.Success` 或 `Outcome.Failure(code)`。A 按错误码提示并允许重试，不凭按钮点击自行推进剧情。重复点击使用稳定 `commandId` 重试；新动作使用新 ID。
   如果 A 直接调用 `StoryService.getDialogue`，必须传当前快照的 `currentNodeId`、按发生顺序保存的 `selectedChoiceIds`，以及以真实 `taskId` 为键的 `taskResults`。不要以 `stopId` 或界面标签作结果键；`INVALID_SCRIPT` 表示上下文与绑定剧本不匹配，应停止推进并提示恢复或排查。
5. **恢复**：保存或查询正在进行的 `tripId`。重开 App 后订阅原行程，显示已保存的剧本、标签、站点与结局。不要在恢复时重新生成剧本或创建新行程。
6. **在线模型**：若 A 接入 HTTP 客户端，Android Manifest 需配置网络权限；地址与凭据由运行环境提供。无网络时使用同主题备用剧本。正式上线前核对模型服务的真实响应格式。
7. **依赖和构建**：Room、Kotlin kapt 与 Gradle 修改涉及双方共用的 `app/build.gradle.kts`。合并时检查依赖冲突，并实际运行 Android 编译。
   本轮没有调整依赖版本。B 尝试 `:app:compileDebugKotlin` 时 Wrapper 未取得 Gradle 8.7，且本机未检测到 Android SDK，尚未进入源码编译；A 在可用 SDK 的开发机上需看到 `BUILD SUCCESSFUL` 后再接页面。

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

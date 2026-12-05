# Everlogue B 到 A 对接说明

更新日期：2026-12-05。本文供 A 接入 B 的游览流程时使用。公共签名以 `west-lake-team-specs-v0.1.1/docs/contracts.md` 为准，状态变化以 `docs/state-machine.md` 为准。B 每次修改影响 A 的接口、字段、状态或调用顺序时，应先更新本文，再交付改动。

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

## 2026-11-29 · 初始交付状态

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

# Everlogue B 到 A 对接说明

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

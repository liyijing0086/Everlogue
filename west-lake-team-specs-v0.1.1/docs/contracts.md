# 接口、字段与命名契约

本文约定模块交界处的 Kotlin 签名与 JSON 含义。表内返回类型按成功值简写。

## 公共方法

下表冻结方法、参数名、成功返回类型和职责。一次性 I/O 方法使用 suspend，表内写出成功值；可能失败的一次性入口统一返回 Outcome<T>（Success(value) 或 Failure(code)）。observe 方法直接返回 Flow<T>。纯规则方法同步执行。接口背后的类名、私有函数和页面布局由各成员决定。

| 所属接口 | 方法签名简写 | 调用时机及结果 |
|---|---|---|
| ScenePackRepository | loadScenePack(scenePackId: String, scenePackVersion: Int): ScenePack | 首页或恢复时加载指定版本，校验 ID 唯一和引用有效 |
| RouteService | planRoute(request: RouteRequest): RoutePlan | 游客预览路线，返回起终点、有序任务站、步行与游览总时长 |
| RouteService | observeArrivals(target: RouteStop): Flow<ArrivalCandidate> | 地图页前台订阅当前目标范围；切换站点取消旧订阅。权限拒绝显示手动入口 |
| TripService | startTrip(command: StartTripCommand): TripSnapshot | 路线确认时准备剧本。P0 将路线、内容包版本和采用的剧本一起保存，再返回开场。相同 tripId 和请求读取已绑定行程，使用相同 tripId 更改请求返回 INVALID_INPUT |
| StoryService | generateScript(request: ScriptRequest): StoryScript | 输入身份、主题、有序站点和固定文化资料；校验分支和引用；在线失败走同主题备用剧本 |
| TripService | observeTrip(tripId: String): Flow<TripSnapshot> | 页面共享同一持久化状态；重启按该 ID 恢复 |
| TripService | reportArrival(command: ArrivalCommand): TripSnapshot | GPS、手动、演示共用。接受委托后才能上报首站，提交首站任务后才能上报末站。重复到站复用已有记录 |
| TripService | selectChoice(command: ChoiceCommand): TripSnapshot | 验证当前节点允许此选项，记录 choiceId 并前往既定后继；遇到任务节点必须等待真实提交 |
| StoryService | getDialogue(script: StoryScript, context: DialogueContext): DialogueNode | 纯查询。按节点、已记录选择和任务标签匹配本地分支；trip 将结果暴露在快照中 |
| MediaService | importPhoto(input: PhotoInput): MediaAsset | 将拍照或相册结果转换为可持续读取的素材，分配 assetId；暂存照片不代表任务完成 |
| MediaService | playDialectSample(phraseId: String): Unit | 播放对应短句的示范音频；成功值表示播毕，失败可重试 |
| MediaService | saveRecording(input: RecordingInput): MediaAsset | 游客自愿录制后保存；没有录音也可提交方言任务 |
| MediaService | setCardConsent(assetId: String, allowed: Boolean): Unit | 记录单项素材能否用于成果；渲染前重新读取 |
| TaskRules | validateTaskResult(definition: TaskDefinition, result: TaskResult): Unit | 检查结果类型、必填项、标签或短句归属和素材有效性。B 的持久化实现按命令的 tripId 装配规则，签名保持原样 |
| TripService | submitTaskResult(command: TaskCommand): TripSnapshot | 调用规则校验，在同一数据库事务中写任务结果、更新节点及站点进度 |
| StoryCardService | generateStoryCard(tripId: String): StoryCard | 从已结束的游览读取结局与获准素材，生成 PNG，返回成果引用 |

对接网络时，由各服务内部使用 Retrofit/OkHttp。以上方法属于 Android 模块间接口，无需为每个方法搭建 HTTP 路由。

P0 增补一个只读接口 `MediaAssetReader`，供 B 在任务提交时查询 A 登记的素材。A 可以让同一个实现同时提供 `MediaService` 和 `MediaAssetReader`。`suspend fun findReadableAsset(assetId: String): Outcome<MediaAsset>` 只在素材已登记且当前位置可读时返回 `Success`。未知编号、文件丢失或读取授权失效返回 `ASSET_UNAVAILABLE`，读取登记库失败返回 `STORAGE_FAILURE`。探测应短时、可取消，且不写媒体或游览数据。该入口只返回素材元数据。

P0 使用 `StoryCardDataReader` 向 A 的成果模块读取已完成游览。`suspend fun readStoryCardData(tripId: String): Outcome<StoryCardData>` 读取该 ID 对应的单条持久化记录，通过绑定内容和事件重建完成快照。空白 ID 返回 `INVALID_INPUT`，未找到记录返回 `NOT_FOUND`，行程未完成返回 `INVALID_STATE`，记录读取失败或损坏返回 `STORAGE_FAILURE`。查询不写游览、不重新生成剧本，`StoryCardService.generateStoryCard(tripId)` 的公共签名保持原样。


## 共享数据字典

ID 首版均用 String；跨模块调用保留具体参数名。下列字段为最低契约，问号表示可空。版本为 Int。静态配置的 ID 在所属内容包版本内唯一；tripId、assetId、commandId 由客户端生成，不能用界面文字或数组下标代替。

| 对象 | 公共字段及语义 |
|---|---|
| ScenePack | scenePackId、scenePackVersion、schemaVersion、places、npcs、taskDefinitions、storyThemes、dialectPhrases。资料与人物风格由内容配置维护 |
| Place / RouteStop | Place 使用 placeId、displayName、latitude、longitude、coordinateSystem、triggerRadiusMeters；RouteStop 使用 stopId、placeId、taskId。stopId 标识路线上的一次停靠，placeId 标识现实地点 |
| RouteRequest / RoutePlan | 请求含 scenePackId、scenePackVersion、startPoint、endPoint；结果含 startPoint、endPoint、stops（有序）、walkingDurationMinutes、estimatedTotalMinutes。首版故事要求两站顺序有效，调整起终点仍需校验 |
| StartTripCommand | tripId、scenePackId、scenePackVersion、roleId、themeId、routePlan。开始请求重试沿用同一 tripId |
| ScriptRequest / StoryScript | 请求含 roleId、themeId、routePlan、scenePack。返回 scriptId、schemaVersion、scriptSource、openingNodeId、nodes、endingNodeIds，以及从已校验路线绑定的 taskIdsByStopId（stopId → taskId）。可选 `endingBranches` 按照片标签和短句 ID 选择结局节点；旧 `endingTextBySceneryTagId` 提供按照片标签的单节点台词。scriptSource 取 ONLINE 或 FALLBACK |
| DialogueNode / DialogueContext | 节点含 nodeId、npcId、text、choices，各选项含 choiceId 和后继节点引用；上下文含 currentNodeId、selectedChoiceIds、taskResults。剧本分支须覆盖每个合法标签及任务结果 |
| ArrivalCandidate / ArrivalCommand | 候选只给 stopId。命令含 commandId、tripId、stopId、arrivalSource；来源取 GPS、MANUAL、DEMO |
| ChoiceCommand / TaskCommand | 选择命令含 commandId、tripId、nodeId、choiceId；任务命令含 commandId、tripId、stopId、taskId、result |
| TaskDefinition / TaskResult | 定义含 taskId、taskType 和允许的选项。结果使用有类型的变体。PhotoResult 含 assetId、sceneryTagId；DialectResult 含 phraseId、samplePlayed、recordingAssetId?。提交动作本身表示游客确认 |
| MediaAsset | assetId、tripId、mediaType、allowStoryCardUse。P0 的 `mediaType` 为 `PHOTO` 或 `RECORDING`。`PhotoInput` 和 `RecordingInput` 均含 `tripId`、`sourceRef`，例如系统选图返回的 URI 字符串。media 负责解析来源和持久化读取位置 |
| TripSnapshot | tripId、roleId、themeId、scenePackId、scenePackVersion、routePlan、scriptId?、tripStatus、currentStopId?、currentNodeId?、activeDialogue?、stopStates、taskResults、selectedChoiceIds、endingNodeId? |
| StoryCardData | tripId、themeId、places（绑定场景中的地点，按任务站顺序）、photoAssetId、sceneryTagId、phraseId、phraseDisplayName?（绑定场景可选显示名）、endingNodeId、endingText。标签与短句取自该行程已提交任务，结局取自该行程绑定剧本。照片编号保留历史引用。 |
| StoryCard | cardId、tripId、imageUri、createdAtEpochMillis。imageUri 供预览、保存和分享；录音不嵌入 PNG |
| 错误 | code 使用稳定枚举，例如 INVALID_INPUT、INVALID_STATE、NOT_FOUND、PERMISSION_DENIED、SERVICE_UNAVAILABLE、INVALID_SCRIPT、ASSET_UNAVAILABLE、STORAGE_FAILURE。页面按 code 决定提示和重试方式 |

布尔值用 is/has 或含义明确的过去分词，时长、半径、时间戳带单位。Kotlin 类型用 PascalCase，属性、方法和 JSON 字段用 lowerCamelCase；内容 ID 和 Android 资源名用小写下划线。配置坐标须声明坐标系并在 route 边界统一。只有内容包和测试样例使用 west_lake 等具体景区标识。


## Kotlin 调用约定

| 方法种类 | 实际返回约定 | 调用方处理 |
|---|---|---|
| startTrip 等一次性读写、媒体播放及成果生成 | suspend，返回 Outcome<T> | Success 后刷新或观察快照；Failure 按错误码提供动作 |
| validateTaskResult | suspend，返回 Outcome<Unit> | 允许检查本地素材，失败时不得提交进度 |
| getDialogue | 同步返回 Outcome<DialogueNode> | 无匹配分支按 INVALID_SCRIPT 处理；不得临场编造分支 |
| observeTrip、observeArrivals | 返回表中 Flow<T> | 取消订阅释放资源；读取异常由调用方捕获并显示错误。空流不会构造“已到站”事件 |

失败返回 code；可追加用于排查的非敏感说明。协程取消继续向上传播。观察已有行程时，tripId 不存在应显式报告 NOT_FOUND，不能创建空行程。加载内容包时按 schemaVersion 识别格式，若指定内容版缺失应报告 NOT_FOUND 并保留旧记录。

## 字段与兼容性

- 西湖内容版本 2 的 `endingBranches` 是可选新增字段，元素含 `sceneryTagId`、`phraseId`、`nodeId`。提供时必须完整且唯一地覆盖首站 `allowedTagIds` × 末站 `allowedPhraseIds`，分支的节点集合须等于 `endingNodeIds`。所有结局必须存在且无普通选项后继，开场或任务节点不能通过选项直达结局。此模式与 `endingTextBySceneryTagId` 互斥。`TripService` 在末站提交事务中以真实照片标签和短句 ID 选结局，并将 `endingNodeId` 随事件保存。
- 未提供 `endingBranches` 的历史剧本仍要求单一 `endingNodeIds`，继续支持原节点文字和可选 `endingTextBySceneryTagId`。新行程绑定西湖版本 2，旧行程按保存的版本、场景 JSON 和剧本回放，Room 表结构及命令签名继续使用。
- `ScenePack.phraseDetails` 是可选补充列表，元素含 phraseId、displayName、mandarinMeaning?、dialectText?、verificationStatus、sourceUrls、sourceGap?。旧 JSON 缺核验数据时默认 PENDING，原 `dialectPhrases` ID 列表继续使用。候选内容不得展示为已核实方言。
- 场景源 JSON 的 NPC 设定和 `cultureNotes` 保存在绑定内容中。地点 `coordinateStatus=VERIFIED` 时必须提供有效经纬度、WGS84/GCJ02 坐标系和正数触发半径；PENDING 时公开 `Place` 的定位字段为空。`initialTriggerRadiusMeters` 为待实测建议，不用于 GPS 到站。来源细目见西湖 `CONTENT-SOURCES.md`。
- 文本使用 UTF-8。必填数组允许为空的时机按业务状态决定，例如 PREPARING 时还没有任务结果。未知必填枚举、重复稳定 ID、断开的跨表引用均视为无效输入。
- sceneryTagId 来自游客选择；用作剧情条件时按 ID 匹配。游客素材必须属于本次 tripId。samplePlayed 由播放完成回调提供，页面点击播放时尚不能标记为 true。
- `recordingAssetId` 可省略或传 `null`，提供时必须是非空白素材 ID。新任务提交在存储事务成功后返回快照。末站完成时在事件中一并保存 `endingNodeId`，恢复时核对它与绑定剧本计算出的结局一致。旧末站事件无该字段时使用绑定剧本推导的结局，事件和 Room 表无需迁移。
- `getDialogue` 必须按 `taskIdsByStopId` 读取 `DialogueContext.taskResults`：照片结果只能位于首站任务 ID，方言结果只能位于末站任务 ID。错误任务键、缺失或歧义的到站标签分支返回 `INVALID_SCRIPT`。`taskIdsByStopId` 是从绑定内容包和路线推导的可选序列化字段；旧剧本 JSON 缺失时由已绑定内容包重建，若提供则必须与路线一致。无需提升 schemaVersion；原公共方法签名和旧游览事件无需迁移。
- `endingTextBySceneryTagId` 是可选序列化对象。提供时必须恰好覆盖绑定照片任务的全部 `allowedTagIds`，每一项都是非空白字符串。末站任务校验通过后，`getDialogue` 依据已提交的 `PhotoResult.sceneryTagId` 解析结局台词。结局 `nodeId`、`npcId` 和选项沿用原节点。缺少此字段时使用原结局节点的 `text`。所采用的台词映射随剧本保存，恢复时只读本行程的绑定剧本。原方法签名、快照、游览事件和 `schemaVersion` 继续使用现有格式。
- schemaVersion 表示格式，scenePackVersion 表示具体内容修订。恢复游览须能读取开始时绑定的资料和剧本，或给出明确的恢复失败状态。新增可选字段须提供旧数据默认行为，改变必填字段或枚举语义须更新格式版本与迁移说明。
- 线上生成请求仅包含创作所需的配置和路线。服务商密钥、完整定位轨迹及游客原始媒体不属于 ScriptRequest。返回后检查字段、场景引用、选项后继、任务顺序、可达结局和可用标签的分支覆盖。
- 方言示范使用已核实的 phraseId。占位短句与示范音频只用于开发，内容负责人核实前不得用于正式场景。

## P0 媒体登记、任务与故事卡

1. A 在导入照片或保存录音时生成全局唯一、稳定的 `assetId`，持久保存 `assetId`、归属 `tripId`、`mediaType`、可持续读取的位置和 `allowStoryCardUse`。位置为 A 私有文件引用或已获持久读权限的 URI。先取得可重开的来源并校验可读，再持久保存登记，全部成功后才返回 `MediaAsset`。取消或导入失败时保留原有选择，替换素材使用新的 `assetId`。位置、访问权限和文件均由 A 管理。
2. A 默认将 `allowStoryCardUse` 保存为 `false`，经游客明确授权后用 `setCardConsent` 按 `assetId` 更新。授权只影响成果渲染。A 通过 `StoryCardDataReader` 取得已提交的 `photoAssetId`，在每次生成预览或导出前通过 `MediaAssetReader` 重新检查编号、行程归属、类型、可读性及当前授权，然后通过自己的存储读取文件。素材不可用时用文字卡，保留景物标签、短句和结局；已导出的 PNG 保持原样。
3. A 待游客确认后提交 `PhotoResult(assetId, sceneryTagId)`。末站继续用 `DialectResult(phraseId, samplePlayed, recordingAssetId?)`，由本地音频完整播毕后设置 `samplePlayed=true`，录音可空。B 先检查当前站、任务和结果字段，再查询本次结果引用的素材，核对返回的 `assetId`、当前 `tripId` 和 `mediaType`。未知、不可读、跨行程或类型不符均返回 `ASSET_UNAVAILABLE`，游览进度不写入。B 只写通过校验的结果和进度，游览记录只保存素材编号。
4. 已成功提交的结果以游览事件为准。恢复、重放及同一已提交结果的重试均无需重新读取媒体。旧 `demo-photo/<tripId>` 继续从历史记录恢复；没有真实素材登记时故事卡使用文字版式。切换后还未提交照片的行程按新规则登记并确认真实素材。无需迁移游览数据库或样例剧本 JSON。

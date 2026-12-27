# 接口、字段与命名契约

本文约定模块交界处的 Kotlin 签名与 JSON 含义。表内返回类型按成功值简写。

2026-12-12 合并装配：公共 Kotlin 签名、schemaVersion=1、Room version=1 不变。AppGraph 以 v3 开始新行程，版本目录同时提供 v1/v2/v3；旧游览继续按已保存的场景、剧本和事件恢复。媒体兼容 A 旧 `.photos` URI 与新 `.media` 私有副本；旧逐行程录音索引只兼容 phrase_01，新索引按 tripId+phraseId 保存。新分享每次重查当前授权并生成独立 PNG，不因旧导出仍可读而绕过授权。显式测距/确认与连续定位分别启用，route 将 WGS84/GCJ02 统一后判断，待核实半径不启用，Debug 测试点不写入正式内容包。旧条目的 v2/单音频限制为历史记录，当前接入以 2026-12-12 交接为准。

2026-12-11 AI 准备说明：公共接口本轮不变。`ScriptRequest.scenePack.npcs` 只有 ID；NPC 完整设定及 cultureNotes 未投影到请求。未来网关按指定内容版本补齐受控资料的方案、完整响应示例和 A 装配点见根目录 `AI-INTEGRATION.md`。固定短句 TTS 尚无接口实现，沿用 `MediaService.playDialectSample` 的真实播毕语义，任何未来合成链均保留本地备用。此说明不表示已接入服务端或供应商。

## 2026-12-11 · 场景包校验与恢复错误

格式版本继续为 1，Room 数据库继续为 1。内容包独立编号：西湖当前为 `west_lake@3`，`fixtures/west_lake/v1`、`v2` 保留旧版；`dev_workshop@1` 为明确标注的开发样例。内容修订保留稳定业务 ID，已开始游览仍使用记录中的完整场景 JSON、采用剧本 JSON、开始命令及事件，不按最新文件替换。

`everlogue.trip.validateSceneBundle(sceneJson: String, scriptsByTheme: Map<String, String>): Outcome<ScenePack>` 是内容发布和离线检查入口，复用运行时的场景、剧本解析器。map 的键必须恰好等于内容包主题 ID，每份剧本须为对应主题的 FALLBACK。场景结构错误返回 `INVALID_INPUT`，缺主题剧本或剧情错误返回 `INVALID_SCRIPT`。校验不读取游客媒体，不调用在线模型。

- 格式与内容版本必须为正整数，当前格式只接收 `schemaVersion=1`。场景的 places、npcs、storyThemes、dialectPhrases、taskDefinitions、stops 非空，所属集合内 ID 为非空字符串且唯一；任务允许选项不可重复，不自动去重。
- 站点须引用存在的地点和任务，格式 1 要求两站按 PHOTO → DIALECT 排列且使用不同任务。方言任务的短句须在包内定义，照片任务至少一个标签。核验状态必须是已知值；VERIFIED 坐标/短句必须有相应必填资料。cultureNotes 的地点引用必须存在。
- 剧本 ID 在同一内容包内唯一；节点 ID、choiceId 在各自剧本内唯一。NPC、后继节点、站点、任务映射、开场与结局引用均须有效。节点须能从开场或两次合法任务提交到达，任务节点与结局不得经普通选项跳过。
- 第一站到站分支唯一；末站按每个合法景物标签完整覆盖。多短句剧本的结局分支须完整、唯一地覆盖标签 × 短句，不得用一个无分支结局代替。结构校验只保证引用和覆盖，动机、事实与对白仍由内容审读负责。

公共增补 `TripReadProblem`、`TripReadException(tripId, problem)`。`observeTrip` 在恢复错误时抛出该异常；`startTrip`、任务命令及 `readStoryCardData` 返回 `Outcome.Failure(code, detail=problem.name)`。不存在整条行程仍使用原 `TripNotFoundException` / `NOT_FOUND`，detail 为空。存储底层直接失败时 Outcome 的 detail 也可为空，按 `STORAGE_FAILURE` 处理。

| problem | code | 含义及 A 提示 |
|---|---|---|
| MISSING_CONTENT | NOT_FOUND | 绑定 JSON 为空或内容标识/版本不匹配；“该行程绑定的内容缺失，请恢复原内容包” |
| UNSUPPORTED_FORMAT | INVALID_INPUT | 场景/剧本格式、事件种类或结果类型不支持；“当前版本不支持此行程格式” |
| INVALID_CONTENT | INVALID_SCRIPT | 绑定场景或剧本损坏、引用/覆盖无效；“该行程内容无法读取” |
| INVALID_HISTORY | INVALID_STATE | 开始记录、任务结果或事件顺序损坏，结局核对失败；“行程记录无法恢复，原数据已保留” |
| STORAGE_FAILURE | STORAGE_FAILURE | 数据库读取、打开或迁移异常；“本地记录暂时无法读取，请重试” |

任何上述失败均不创建替代行程、不修改旧行进度、不自动使用当前备用剧本覆盖旧内容。A 在 `TripViewModel.watch` 的异常分支保留 tripId、提供重试和返回操作；内容缺失与存储失败应分别显示。页面不得自行读 DAO 或清库。新建行程需游客显式操作。

旧字段兼容：旧场景缺核验元数据默认 PENDING；旧剧本缺 taskIdsByStopId 时从绑定路线推导；版本 1 单短句和 endingTextBySceneryTagId 保持有效；旧末站事件缺 endingNodeId 仍由绑定剧本与真实结果推导。未知格式拒绝读取。Room 表和字段本轮不变，无需新增迁移；后续改表必须提供显式 Migration，未提供时返回存储失败并保留文件，禁止 destructive fallback。

此前宽松解析可能容忍的重复选项、孤立节点或坏引用不再自动忽略；此类旧记录返回 INVALID_CONTENT 并保留原行，需恢复正确的原绑定内容后重试，不自动去重或换用新版剧本。已验证的 v1/v2 基准内容均符合本次规则。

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

P0 使用 `StoryCardDataReader` 向 A 的成果模块读取已完成游览。`suspend fun readStoryCardData(tripId: String): Outcome<StoryCardData>` 读取该 ID 对应的单条持久化记录，通过绑定内容和事件重建完成快照。空白 ID 返回 `INVALID_INPUT`，未找到记录返回 `NOT_FOUND`，行程未完成返回 `INVALID_STATE`。存储读取异常返回 `STORAGE_FAILURE`；绑定内容和历史记录的错误按下方 `TripReadProblem` 区分。查询不写游览、不重新生成剧本，`StoryCardService.generateStoryCard(tripId)` 的公共签名保持原样。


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
- 未提供 `endingBranches` 的历史剧本要求单一 `endingNodeIds` 且绑定任务只允许一个短句，继续支持原节点文字和可选 `endingTextBySceneryTagId`。多短句必须完整声明组合分支。当前新行程绑定西湖版本 3；版本 1、2 的旧行程按保存的版本、场景 JSON 和剧本回放，Room 表结构及命令签名继续使用。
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


## 2026-12-09 · A 的 RouteService 接线与兼容

Kotlin 契约补齐 `RouteRequest(scenePackId, scenePackVersion, startPoint, endPoint)`、`RouteService.planRoute: Outcome<RoutePlan>` 与 `observeArrivals: Flow<ArrivalCandidate>`，签名与上表一致。调用方为 A 的 TripViewModel、DefaultRouteService、AppGraph；B 的 TripService/Room 状态入口保持原样。

`startPoint/endPoint` 原有地点 ID 继续有效，新增可选字符串表示 `wgs84:纬度,经度`，只接受有限且范围合法的数值。该形式仅用于游客自选起终点，不能代替必做任务站；规划必须保留内容包中 PHOTO → DIALECT 的两个 RouteStop，拒绝把末站地点选作起点或把首站地点选作终点。开始后路线随 StartTripCommand 固化，调整只发生在开始前。样例见 `fixtures/west_lake/route-requests.json`，纯规则测试见 `RouteServiceTest`。

RoutePlan 的两个时长继续以分钟计。当前离线估算以完整坐标的分段距离 × 1.3 / 每分钟 75 米，向上取整；另加 25 分钟任务时间。坐标缺失时使用步行 20 / 总计 45 分钟开发参考值，页面明确标注估算。高德 JS 地图提供底图与逐段步行路线，在线结果不会改写已绑定 RoutePlan 或游览进度。

route 内部将 WGS84/GCJ02 统一为 WGS84 后计算距离，地图展示再转换 GCJ02；未知坐标系与空坐标不触发。地点已提供有效触发半径时优先采用，否则初始可配置值 50 米（ArrivalConfig），不把内容 JSON 的待核实建议当作可用坐标。候选需精度 ≤35 米、位置年龄 ≤15 秒，距离加精度在半径内持续至少 2 秒；超过每秒 12 米加测量误差的跳点被过滤。上述均为初始工程参数，实地校准另记。

前台且用户启用定位后才订阅系统位置；只观察当前 PENDING 且已接受委托的目标站。切站、离开前台、准备新行程或完成时取消旧观察，最后一个位置订阅取消后释放 Android listener。候选、手动与演示统一进入 reportArrival，TripService 仍决定是否允许到站。权限拒绝、服务异常、无坐标和无地图配置均保留列表及手动入口。

旧数据无需迁移：原地点 ID、RoutePlan、内容版本和 Room 事件照常恢复，不重新规划或重写旧时长。新自选起终点由现有字符串序列化保存；旧页面如不识别该字符串只能原样显示，合入 A 页面后显示“自选位置”。B 无需增加状态或表结构。


## 2026-12-09 · A 拍照、双短句与录音接线

公共 MediaService、MediaAsset、PhotoInput、RecordingInput、DialectResult 签名不变。新相册输入与系统相机 TakePicture 输出都调用 importPhoto(PhotoInput(tripId, sourceRef))：A 复制 content URI 到应用私有目录，校验照片后原子登记并更新本行程选中索引，才返回稳定 assetId。新照片/录音上限为 32 MiB，复制或解码失败保持原选择。新素材不依赖外部来源长期读权限；旧登记中的外部 URI 仍按原引用读取，不自动复制或改写。

录音使用私有 MediaRecorder，停止成功后调用 saveRecording(RecordingInput)，有有效音频轨且时长大于零才登记 RECORDING。A 的私有索引使用 tripId + phraseId，注册成功再替换旧录音；失败/取消保留旧项。重录后的新 assetId 默认 allowStoryCardUse=false，不继承照片或旧录音的授权；setCardConsent 按单项编号更新。该授权只记录素材用途许可，当前 PNG 始终不嵌入录音。

确认时，只有当前 tripId/stopId/phraseId 的示范播毕请求才能提交 samplePlayed=true；切短句、离页、进程重启重置播放证明，试听游客录音不能替代示范播毕。可附本条已登记录音，也可显式以 recordingAssetId=null 提交；拒绝 RECORD_AUDIO 或没有麦克风不阻塞无录音完成。B 继续校验编号、归属和 RECORDING 类型。

删除录音只移除 A 的选中索引、该素材登记和私有文件；不改 B 已保存的任务事件。历史结果可保留已删除的 recordingAssetId，恢复不重新校验历史媒体。暂存录音尚未登记时，离页或切短句取消；进程重启清理未完成草稿，已保存录音/逐项授权/所选短句继续恢复。相机待返回的 tripId 与输出 URI 单独持久化，恢复后仅在成功回调时导入，可显式放弃未完成拍照。

新行程绑定西湖 v2，AppGraph 为页面同时提供 v1/v2 ScenePackRepository；旧游览仍由 B 读取绑定资料和事件。v2 phrase_01/phrase_02 分别映射 A 的本地 mandarin_greeting.wav / mandarin_farewell.wav，经 A 同意使用离线普通话开发试音，页面/新 PNG 标注非正式方言，内容资料 PENDING 保持不变。旧 PNG 文案映射保持原开发提示音说明。音频来源见 app/src/debug/assets/AUDIO-SOURCES.md；不接真实 AI。

## 2026-12-26 · 动态行程 P4.2

动态入口通过 PackIdentity 绑定内容，TripRevision 标识计划与状态。CommandToken 携带命令 ID 和操作依据。confirm 接收 P0.4 的 commandId 和 proposal JSON，P3.4 对应 response.candidate。成功返回含 revision、changes 和 route 的快照。旧两站仍按原契约回放。见 [动态入口交接](../../B-to-A-handoff.md)。

## 2026-12-26 · P4.3 动态存档

动态持久化入口为 PersistedDynamicTrips。绑定 pack 和 revision 的计划通过 startTrip 创建。resumeTrip 按 tripId 读档，观察通过 observeTrip。动态格式 dynamic-trip 的 saveVersion 为 1，独立于数据库和内容版本。旧两站仍走 PersistedTripService。见 [接入说明](../../B-to-A-handoff.md)。

## P4.4 只读规划与反馈

智能体通过 [工具契约](../../docs/B-agent-tools.md) 提交版本、授权操作和可选路线与引用。A 仅展示预览或冲突。B 复核可信内容和快照。游客确认后由 TripService 处理。旧档与公共 HTTP 类型沿用原格式。

## P4.5 联合预览

联合服务接收 text 与 base，按可信行程绑定下一站。候选仅供确认，拒绝与失败保持原状态，采用时由 TripService 核验并去重。旧两站沿用原签名。见 [调用样例](../../docs/B-joint-adjustment.md)。

## P5.1 联合服务请求关联

调试端可携带 X-Request-ID，联合入口对 32 位小写十六进制值原样回传，缺失或无效时分配新值。A 读取回包，B 按关联号定位请求。旧客户端可省略，原存档与业务版本继续适用。详见 [设备协议](../../docs/B-P51-connectivity.md)。

## P5.2 动态故事卡

PersistedDynamicTrips.readStoryCardData(tripId) 返回 Outcome<DynamicStoryCardData>。包含 tripId、pack、按实际到站排序的 visits 和 endingId。CardVisit 含 stopId、placeId、按 taskInstanceId 索引的 results 与 choices。素材引用不代表授权。无记录为 NOT_FOUND，未完成或无结局为 INVALID_STATE。动态旧档重放，无需迁移。原两站入口不变。见 [共享验收样例](../../app/src/androidTest/java/com/everlogue/app/trip/JourneyProbe.kt)。

## P7.1 体验会话

A8 测试 /a4/tour/action 的 version 是会话版本，成功预览调整和拒绝也返回新版本。后续指令使用当前 version 和 card.binding，旧版本 409。锁等待失败 503，调整超时 504。正式双版本接口和已有 Room 存档不变。见[共享用例](../../backend/tests/test_p71.py)。

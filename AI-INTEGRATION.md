# AI 接入准备

核对日期：2026-12-11。基线为 `B@e004fe8` 加当前本地未提交工作区；西湖内容 `west_lake@3`、场景/剧本格式 1、Room 1。本轮只整理接入方案并用测试替身验证现有接口，不调用真实模型或 TTS，不添加供应商依赖、凭据或生产开关。以下分别标明现有行为与待实现事项。

## 两处待接入

| 位置 | 现有入口 | 待接入职责 |
|---|---|---|
| **① 出发前完整剧本生成** | `TripService.startTrip` → `ValidatingStoryService.generateScript` → `ScriptModelClient.generate` | 可信服务端调用模型，一次返回开场、两站引导、景物分支和全部组合结局。客户端校验通过后采用并保存。游览途中不再生成或改写已绑定对白。 |
| **② 固定短句方言语音合成** | A 的 `MediaService.playDialectSample(phraseId)`；当前实际调用本地 `DemoDialectPlayer` | 对已审核的固定短句请求服务端合成，A 验证和缓存音频后播放；合成不可用时播放随包本地备用。当前没有 TTS 客户端、请求 DTO 或远端音频下载实现。 |

第一处接口已存在，但 `MainActivity.onCreate` 仍调用 `AppGraph.demoTrip(this)`，没有注入模型。第二处只有播放接口，不能把它描述为已经接通合成。当前 `phrase_01/phrase_02` 均为 PENDING；Debug 普通话试音不能替代正式杭州话及许可核验。

## 输入：现有字段与服务端需要的资料

现有 Kotlin 请求为 `ScriptRequest(roleId, themeId, routePlan, scenePack)`，成功输出为完整剧本 JSON 字符串。`HttpScriptModelClient` 向配置的网关 POST UTF-8 JSON，接收原始 JSON 对象；目前没有供应商适配或消息封装。该请求不是源 `scene.json` 的原样上传。

| 内容 | 当前实际发送 | 创作约束与缺口 |
|---|---|---|
| 身份 | `roleId=painter_apprentice` | 画坊学徒。请求没有身份简介，服务端需用受控配置解释该 ID，不向游客索取自由身份文本。 |
| 主题 | `themeId=old_friend` 或 `jianghu_letter` | 故人线：替写不出具体近况的师傅组织旧画友回信；送信线：为初来者补会合认路线索。服务端按主题取设计资料，不能互换动机或失败后跳主题。 |
| 路线 | `startPoint`、`endPoint`、两项有序 `stops`、步行/预计游览分钟数 | `stop_willow/liulang_wenying/photo_01` → `stop_hefang/qinghefang/dialect_01`，必做站序不随起终点改变。模型不能添加、删除任务站或宣布已到站。 |
| 内容标识 | `scenePackId`、`scenePackVersion`、`schemaVersion` | 当前为 west_lake / 3 / 1。服务端需持有同版本资料，缺失时返回失败，让客户端采用同主题本地包。不得用“最新资料”替代指定版本。 |
| 地点 | ID、显示名与公开 Place 的定位字段 | 当前坐标、坐标系及有效半径为空。JSON 的可空字段可能被省略，不保证显式 null。PENDING 数据不能被模型补成事实或真实导航。 |
| NPC | `npcs=["master","gardener","merchant"]`，只有 ID | **人物性格、背景、显示名、isFictional 没进入公共 ScenePack 投影和 HTTP 请求。** 完整设定在版本化源 scene.json。 |
| 文化资料 | **未发送 cultureNotes** | 来源 URL、发布日期、核验范围保存在源 scene.json 和 CONTENT-SOURCES.md；当前 HTTP DTO 没有这些字段。 |
| 任务与分支选项 | taskDefinitions：PHOTO 的 willow/water、DIALECT 的 phrase_01/phrase_02 | 所有合法组合在出发前生成完毕。照片标签是游客确认的选择，不代表自动识图。 |
| 短句资料 | dialectPhrases ID 列表；phraseDetails 的显示名、释义、候选原句、核验状态、sourceUrls、sourceGap | 两项仍待核实。phrase_01 释义为创作意图“你来啦”；phrase_02 拟用“再见”，“期待再会”为剧情引申。模型不能生成新 phraseId 或提升核验状态。 |

**输入资料补齐方案（待服务端实现）**：网关按 `scenePackId + scenePackVersion` 从受控内容目录读取原始 NPC 设定、cultureNotes、身份和主题设计，校验请求中的稳定 ID/允许选项后再组装提示词。服务端内容目录需由 B 交付并保留旧版本，目前仓库没有该服务端。这样可沿用 ScriptRequest，不必本轮增加公共字段。若将来选择客户端携带完整资料，需要另行更新契约、序列化、调用方及兼容测试，不能假定现有请求已携带。

三位 NPC 设定：师傅寡言认真，委托学徒补具体内容；花匠耐心，给可操作的取景建议；摊主爽朗简短，将已选景物承接到招呼或告别。三人、画坊、旧友和信件均为虚构。文化事实只采用版本化资料支持的基本景点介绍。出处与缺口见 [CONTENT-SOURCES.md](west-lake-team-specs-v0.1.1/fixtures/west_lake/CONTENT-SOURCES.md)，对白设计见 [STORY-DESIGN.md](STORY-DESIGN.md) 及当前 [内容审读](tools/CONTENT-CHECKS.md)。

服务端受控资料目录应逐项保留以下文化输入及核验范围，不能仅把“参考西湖知识”当作资料输入。本轮沿用版本 3 已记录的来源核验，不重新检索文化资料。

| placeId | 可用的基本介绍 | 版本 3 的来源及限制 |
|---|---|---|
| liulang_wenying | 柳浪闻莺是西湖十景之一，位于南山路一侧。 | [杭州网，文内来源水域管理处，2022-01-18](https://z.hangzhou.com.cn/2021/syjy/content/content_8148543.html)。只支持基本介绍，不支持任务点坐标、人物往事或当前景况。 |
| qinghefang | 清河坊街区以河坊街和南宋御街交叉处为核心骨架。 | [杭州网，文内来源上城发布，2022-01-30](https://z.hangzhou.com.cn/2021/syjy/content/content_8159571.html)。不支持摊主身份、信件习俗或可启用的触发点。 |

模型提示词需同时保留 SOURCE_CHECKED 的范围和 sourceGap；方言文字报道只支持“再会”候选用例，不作为读音或音频许可。供应商文本也不能改写源资料的 PENDING/VERIFIED 标记。

请求不含 tripId、assetId、游客照片、录音、任务历史或连续位置轨迹。注意：现有 `routePlan.startPoint/endPoint` 会原样序列化，允许 `wgs84:纬度,经度` 的自选位置，并非天然不含个人位置；正式接入前需明确必要性和脱敏策略。供应商只得到创作必需的资料。测试均使用固定景点 ID，不发送真实位置或媒体。

## 完整输出示例

以下是可被当前解析器接收的 `old_friend` 完整响应，基于版本 3 备用剧本，仅将 scriptId 改为示例 ID、scriptSource 改为 ONLINE。它是团队手写的协议样例，**不是模型实测输出**。响应体直接为该 JSON，不包裹 Markdown、`script` 或供应商 `choices` 等外层对象。JSON 中的 text 可换写，稳定 ID、引用、任务顺序与分支覆盖须符合绑定包。

<!-- ai-script-example:start -->
```json
{
  "schemaVersion": 1,
  "scriptId": "old_friend_ai_example_v3",
  "themeId": "old_friend",
  "scriptSource": "ONLINE",
  "openingNodeId": "opening",
  "endingNodeIds": [
    "ending_willow_phrase_01",
    "ending_willow_phrase_02",
    "ending_water_phrase_01",
    "ending_water_phrase_02"
  ],
  "taskIdsByStopId": {
    "stop_willow": "photo_01",
    "stop_hefang": "dialect_01"
  },
  "nodes": [
    {
      "nodeId": "opening",
      "npcId": "master",
      "text": "从前和我共用一张画案的朋友来信，问湖边如今是什么样。我写了三回，纸上还是只有「一切都好」。\n\n替我去柳浪闻莺挑一景，再到清河坊找摊主。他记得我们见面与告别时说过的话。",
      "choices": [
        {
          "choiceId": "accept",
          "nextNodeId": "willow_task"
        }
      ]
    },
    {
      "nodeId": "willow_task",
      "npcId": "gardener",
      "text": "他们以前一起来画，你师傅爱看柳枝，他朋友常盯着水面。今天轮到你选。拍下让她认得出的柳影，或留一张你想给她看的湖光。",
      "choices": []
    },
    {
      "nodeId": "market_willow",
      "npcId": "merchant",
      "text": "你选了柳影。她从前一眼就能从画里认出那段岸。回信就从这张图说起，再挑一句招呼或告别的话，替信定个语气。\n\n两项短句均待核实，开发试音听完后再确认。",
      "choices": []
    },
    {
      "nodeId": "market_water",
      "npcId": "merchant",
      "text": "你选了湖光。她从前画水，画到收摊还舍不得走。这回给她看看你今天留意到的样子。从招呼与告别里挑一句，让今天的风景带上一份心意。\n\n两项短句均待核实，开发试音听完后再确认。",
      "choices": []
    },
    {
      "nodeId": "ending_willow_phrase_01",
      "choices": [],
      "npcId": "master",
      "text": "你挑了她认得出的柳影，回信就从那段岸写起。你听了招呼这一句，信也有了开头。等她回来，咱们还去湖边坐坐。"
    },
    {
      "nodeId": "ending_willow_phrase_02",
      "choices": [],
      "npcId": "master",
      "text": "你挑了她认得出的柳影，回信就从那段岸写起。你听了告别这一句，我想把“再会”的心意留在信末，盼下回同游。"
    },
    {
      "nodeId": "ending_water_phrase_01",
      "choices": [],
      "npcId": "master",
      "text": "你挑了湖光，我先给她看看水面如今的样子。你听了招呼这一句，信也有了开头。等她回来，咱们还去湖边坐坐。"
    },
    {
      "nodeId": "ending_water_phrase_02",
      "choices": [],
      "npcId": "master",
      "text": "你挑了湖光，我先给她看看水面如今的样子。你听了告别这一句，我想把“再会”的心意留在信末，盼下回同游。"
    }
  ],
  "arrivalBranches": [
    {
      "stopId": "stop_willow",
      "nodeId": "willow_task"
    },
    {
      "stopId": "stop_hefang",
      "sceneryTagId": "willow",
      "nodeId": "market_willow"
    },
    {
      "stopId": "stop_hefang",
      "sceneryTagId": "water",
      "nodeId": "market_water"
    }
  ],
  "endingBranches": [
    {
      "phraseId": "phrase_01",
      "sceneryTagId": "willow",
      "nodeId": "ending_willow_phrase_01"
    },
    {
      "phraseId": "phrase_02",
      "sceneryTagId": "willow",
      "nodeId": "ending_willow_phrase_02"
    },
    {
      "phraseId": "phrase_01",
      "sceneryTagId": "water",
      "nodeId": "ending_water_phrase_01"
    },
    {
      "phraseId": "phrase_02",
      "sceneryTagId": "water",
      "nodeId": "ending_water_phrase_02"
    }
  ]
}
```
<!-- ai-script-example:end -->

`jianghu_letter` 同样需要两标签 × 两短句的四个组合，使用其自身 themeId、scriptId 与送信动机，参考 [当前备用剧本](west-lake-team-specs-v0.1.1/fixtures/west_lake/jianghu_letter.json)。响应不是先猜游客会选择哪条路线；两站的真实结果由 TripService 在游玩时匹配已生成分支。

## 当前校验规则与能力边界

`ValidatingStoryService` 对在线和备用输出调用同一个 `parseScript`。场景加载复用 `ScenePackValidation`；`validateSceneBundle` 用于整包检查所有 FALLBACK 主题，不能直接拿 ONLINE 响应当备用包检验。

| 检查 | 当前必须满足 |
|---|---|
| 格式/主题/来源 | 格式为数值正整数 1；themeId 等于请求主题；在线响应 scriptSource 必须为 ONLINE，备用必须为 FALLBACK。scriptId 非空，节点文本非空。 |
| 路线/任务 | route.stops 等于绑定包 stops，恰好 PHOTO → DIALECT 两站，任务 ID 各异；主题在包内。taskIdsByStopId 若提供必须准确，缺省时从绑定路线推导。 |
| ID/引用 | 场景各实体 ID 和允许选项不得重复；剧本节点、choiceId 各自唯一，NPC、后继、开场、结局、站点与任务引用存在。整包检查额外要求各主题 scriptId 不重复。 |
| 委托与到站 | 开场有选项，可到首站任务节点；开场选项的各后继均能到首站。首站到站分支唯一且无标签，末站分支逐标签完整、唯一覆盖 willow/water。 |
| 结局 | endingBranches 恰好覆盖标签 × 短句，每个组合唯一，引用的结局集合等于 endingNodeIds；当前每主题四组合。不能与 endingTextBySceneryTagId 混用。 |
| 流程门槛 | 开场普通选择不能直接到末站/结局；两站任务节点和结局无普通选项后继；节点均能经开场或两次合法任务提交触达，拒绝孤立节点。任务是否完成由 TripService 决定。 |
| 运行时上下文 | 按绑定的 taskIdsByStopId 读取已提交 PhotoResult/DialectResult；错误任务键、缺分支、未知标签/短句不能临时编造对白。samplePlayed 必须为真实播毕后的提交结果。 |
| 历史格式 | 单短句历史包允许单结局和可选 endingTextBySceneryTagId；多短句包必须声明组合分支。旧字段默认和恢复错误按 contracts 执行。 |

结构校验不证明文化真实性、语音准确性、文本质量或游客已经完成经历，也没有通用的循环消除、字数上限及全套内容审核。服务端需控制手机可读长度、用语与资料边界；模型不可编造已拍摄的画面、已录音、已说出方言、朋友已到场或信件已实际送达。上述资料审核与输出体积限制目前不是已实现的客户端能力。

## 超时、有限重试和同主题回退

现有调用顺序：先检查是否已有同 tripId 的绑定记录；新行程在数据库事务外请求/校验剧本；成功采用后，在事务内保存开始命令、场景及采用剧本，才返回开场。

| 情况 | 当前实现行为 |
|---|---|
| `model=null` | 不尝试远端，立即加载 fallbackByTheme[request.themeId]。 |
| 合法在线响应 | 第一次通过校验即返回 ONLINE；不会为同一轮继续请求。 |
| 请求返回 Failure、抛普通异常或响应校验失败 | 使用同一个请求继续有限尝试，耗尽后读取同主题备用。 |
| 尝试次数 | maxOnlineAttempts 默认 2，允许 1..3；**这是总尝试次数，默认最多一次重试**，不是失败后额外重试两次。目前没有退避，也没有按 HTTP 状态区分重试。 |
| HTTP 超时 | HttpScriptModelClient 的 connectTimeout=10,000 ms、readTimeout=20,000 ms；超时/非 2xx 等映射为 SERVICE_UNAVAILABLE，交由上层尝试/回退。 |
| 取消 | CancellationException 向上传播，不继续重试或擅自改用备用；开始事务尚未成功时没有行程记录。 |
| 同主题备用缺失/损坏 | 分别 NOT_FOUND / INVALID_SCRIPT；不能换主题、返回空白故事或写入伪造完成状态。 |
| 保存失败 | STORAGE_FAILURE；UI 保留原 StartTripCommand 和 tripId 供重试。没有保存成功的首次生成可能在重试时重新生成，不能声称跨失败提交“只调用一次”。并发开始也可能产生多个外部请求，但只采用事务内获胜的一份。 |

**总超时仍是接入缺口**：连接/读取超时不是完整生成时限；当前没有总截止、响应大小上限、供应商 SDK 重试预算或退避策略。HttpURLConnection 是阻塞 I/O，取消协程不保证立即打断读取；不能声称 `withTimeout` 已给现有客户端提供硬截止。后续接入须实现可取消的传输、取消时断开连接，限制响应体，并由一个层级统筹总预算，避免客户端/网关/供应商各重试三次叠加。具体时限待服务端与 A 联调确认，本轮不改变现有数值。

超时应由请求适配层转换为 SERVICE_UNAVAILABLE，让 ValidatingStoryService 按有限次数回退；用户离页/取消继续作为协程取消传播。测试用 SocketTimeoutException 替身验证前一条路径，另用可挂起替身和外部短截止验证后一条路径；它们不等于真实网络超时实测。

当前 UI 在准备失败后可重试，或显式 `startPrepared(useBuiltIn=true)` 通过 `fallbackTrips` 使用同一开始命令。自动的模型失败回退在 ValidatingStoryService 内；“使用内置”按钮不能修复损坏的已绑定旧行程，也不能绕过存储失败。

## 来源记录和旧行程恢复

`StoryScript.scriptSource` 取 ONLINE/FALLBACK。PersistedTripService 将采用后的完整剧本（含来源、四组合、实际文字和 scriptId）序列化到本行程 scriptJson，与完整 sceneJson、开始命令及事件一起保存。在线正文不会只保存一个供应商 ID 后靠再次请求重建。

按原 tripId 重开/observe 或重复同一 startTrip 时，读取旧记录重放选择、任务和 endingNodeId，不调用新模型、不用当前备用正文覆盖旧内容。版本 1/2/3 均按各自绑定资料恢复，当前媒体丢失也不改已完成进度。内容缺失、未知格式、内容/历史损坏、存储失败按 TripReadProblem 明确报错并保留原行，不能通过重新生成“修复”。Room 表与版本本轮不变。

`TripSnapshot` 仅有 scriptId，当前没有公开 scriptSource；A 的 hasOnlineModel 只表示是否装配了 client，不能证明本趟采用 ONLINE。若页面要显示“本趟来源”，需再约定只读投影并同步旧数据默认值；本轮不新增接口，页面不得直接读 DAO。当前日志/服务替身通过绑定剧本验证来源即可。

## 固定短句语音：始终保留本地备用

当前 `TripPhotoStore.playDialectSample` → `DemoDialectPlayer.play` 映射为 phrase_01 → mandarin_greeting.wav、phrase_02 → mandarin_farewell.wav。两文件在 Debug assets；Release 没有可用正式方言音频，旧提示音也只是开发资源。文件来源、普通话文本与许可缺口见 [AUDIO-SOURCES.md](app/src/debug/assets/AUDIO-SOURCES.md)。本轮不合成、不下载、不更换文件。

未来 A 在播放实现内部增加“已验证缓存 → 有界合成/下载 → 本地备用”的解析链，**随包本地音频始终保留，合成结果不能覆盖或删除它**。本地备用本身也须经核实及获许可后才能用于正式版本；现阶段离线演示仍明确标为普通话试音。

1. B 先确认固定 phraseId、原句、释义、语种/方言、核验状态和许可范围。PENDING 不能仅因合成出声音而转为 VERIFIED；不让剧情模型自由生成教学短句。
2. 服务端从受控短句目录选文本/声音，管理供应商 TTS 凭据并返回有版本的音频信息。只合成固定短句，不上传游客录音进行克隆，也不把剧本对白自动当方言资料。
3. A 在应用私有存储校验音频格式、可解码性、完整性及短句/版本匹配后原子缓存。缓存键至少区分内容版本、phraseId、已审核文本版本与声音版本；旧游览仍能取得原短句的对应示范。`playDialectSample` 只有 phraseId，版本上下文与映射尚需 A 设计，不能假定当前接口已经携带版本。
4. 合成失败、超时、弱网、缓存损坏或播放源不可用时尝试相应的本地备用；若两者均不能实际播毕则返回 Failure，游客可重试，不能提交 samplePlayed=true。合成成功/下载完成本身不表示播毕。切换短句、离页、取消与旧回调隔离沿用播放门，录音保持自愿。
5. 合成链应有独立总预算和有限尝试，耗尽即本地，避免每次点击无限请求。当前没有 TTS 接口、预算、缓存清单或此回退实现；待实际接入再确定 DTO 和数值，本轮不虚设公共方法。

## 凭据与 A 的装配点

模型和 TTS 的供应商密钥由可信服务端的秘密配置管理，不放 Android APK、BuildConfig、assets、local.properties、示例 JSON、日志或仓库。客户端只访问团队网关；HttpScriptModelClient 的 bearerToken 应为网关的短期会话凭证，不能填供应商 API key。有 token 时当前实现拒绝 HTTP；无 token 的 HTTP 只用于本机测试替身，正式网关仍须 HTTPS。认证、限流、供应商调用和受控资料目录属于待交付的服务端能力，本轮没有配置凭据。

| A 文件/入口 | 未来装配工作；本轮均未启用 |
|---|---|
| `MainActivity.onCreate`、`AppGraph.demoTrip(context, model)` | 在首次创建 graph 时注入访问可信网关的 ScriptModelClient；现有 singleton 已创建后再传 model 不会替换实例。当前 demoTrip 只在 DEBUG 可用，Release 入口需另行设计。 |
| `AppGraph` 内 service(client) | 保留 ValidatingStoryService(client, scripts)、同 Room store 的 fallbackTrips=service(null)，沿用 B 的持久化服务。网络调用在事务外，页面不直接调用模型。 |
| `TripViewModel.prepare/startPrepared`、`MainActivity` 准备页 | 保留路线确认、准备中、错误重试/内置继续；取消需真实传播；是否展示采用来源需先补只读契约。离线成功不标为模型实测成功。 |
| `TripPhotoStore.playDialectSample`、`DemoDialectPlayer` | 装配固定短句音频解析/缓存/本地备用，保持 MediaService 签名和实际播毕语义。当前 photos 是具体实现，暂无 TTS 注入参数。 |
| `TripViewModel.playDialectSample`、`DialectPlaybackGate` | 沿用 tripId/stopId/phraseId/播放请求校验；只接收真正播放完成，错误和过期回调不推进。 |

B 交付版本化场景/NPC/文化来源、两主题备用包、输出校验和恢复规则；A 负责 AppGraph、页面和音频实现。尚缺可信服务端负责人/部署、认证约定、总超时/取消/体积限制、正式短句/声音/授权、本地正式备用音频及来源只读显示方案，不能标记 AI 已接入。

## 本轮替身验证与复制命令

`tools/acceptance/AiPreparationAcceptance.kt` 直接提取本文件完整 JSON，经真实 ValidatingStoryService 解析；另一主题用同版本备用 JSON 转换为 ONLINE 测试响应。ScriptModelClient 使用内存替身，TripStore 复用既有内存实现，媒体与播毕为测试输入。验证当前八组合、来源保存、重启不重生成、有限次数、同主题回退、坏响应/超时替身与取消；不执行合成或真实播放。既有 StoryAcceptance 的 HTTP 用例仅访问 127.0.0.1 的本机服务替身，无供应商请求。

```powershell
$env:JAVA_HOME = 'D:/soft/JDK17/jdk17.0.20_10'
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
.\tools\verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'
.\gradlew.bat :app:testDebugUnitTest --tests '*GeneratedScriptJourneyTest' --tests '*DialectPlaybackGateTest' --offline --no-daemon --console=plain
git diff --check
```

2026-12-11 实际执行：完整离线验收 **十组 PASS**，最后一组包含文档完整 JSON、当前八条 ONLINE 替身路线、来源保存、重启、有限次数、同主题回退、超时替身与取消。相关 Gradle 单测 **BUILD SUCCESSFUL**（18 秒，28 项任务，2 执行/26 最新）；两项测试、0 失败/错误/跳过。测试输入为固定身份、两个主题、版本 3 的固定两站、willow/water 和 phrase_01/phrase_02，没有游客媒体或真实坐标。

本轮不改应用源码、公共签名、内容版本、Room 或音频文件；复用上一轮 APK 构建，不将其记作本轮新 APK 构建。实际命令也记入 CHANGELOG 和 B-to-A-handoff。真实模型质量/成本/时延、真实网络超时与取消、TTS 音质/方言准确性、供应商许可和手机验证均未执行。

补充核对：前轮记录中的 28 项内容/音频及实现文件哈希均保持一致（本轮扩展的 verify-arrival.ps1 除外）；`git diff --check` 通过。原内容版本与绑定样例没有因编写 AI 示例而变化。

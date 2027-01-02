# 素材库规模、字段与写作边界

本文件是生成任务的规格说明。数量以周表为准，字段以填写手册和公共契约为准；冲突时以正式契约为准。

## 1. 周表规模（A1 / B1）

### A1 · 人物、文化与叙事
- 3 个主题及其体验差异、适用身份。
- 6 个可选身份的性格、动机和背景。
- 6～8 个 NPC 的人设、关系及知识边界。
- 60 条文化素材，区分史实、传说、文学与原创，附来源与核验状态。
- 6 个剧情母题，写清核心冲突与发展方向。
- 12 个结局的内容、主题及人物回应。
- 8 条方言短句、含义和使用语境。

### B1 · 地理与因果数据
- 6～8 个景点的位置、开放条件、入口与驻留时间。
- 覆盖全部点位的双向步行时间矩阵，区分实测、估算与待核实。
- 30 个剧情事实与线索，标明取得方式。
- 40 个剧情事件，配置前置条件、结果及互斥关系。
- 40 个互动任务，配置适用地点、执行条件及判定方式。
- 15 组任务替代关系，标明不可替代的条件。
- 12 个结局的触发条件。


## 2. 正式数据集 V1.0（素材库文档 §3）

12 月 21 日确定字段和名单，22 日集中填充，23 日核对关联，24 日校验并冻结。后续修正保留版本记录。开发、测试和演示从同一套数据筛选，不维护第二套精简库。

| 内容 | 目标 | 数据交接 |
|---|---|---|
| 主题、可选身份、NPC | 3 个、6 个、6～8 个 | A 定义关系与认知范围，兼任角色使用同一人物 ID |
| 景点与步行时间矩阵 | 6～8 个景点，覆盖所有有向点对 | B 核对地点、时间与来源，估算值仅用于明确标注的调试 |
| 文化素材、方言短句 | 60 条、8 条 | A 记录出处、性质和核验状态 |
| 剧情母题、结局 | 6 个、12 个 | A 写内容，B 绑定结局条件 |
| 剧情事件、互动任务 | 各 40 个 | A 写动机、玩法、文化含义，B 补任务判定、前置事实与产出 |
| 剧情事实与线索、替代组 | 30 个、15 组 | B 定义可计算规则，A 复核补偿在故事中是否成立 |

现有七份 JSON 是字段设计起点。新增事实、事件、替代与步行时间的存放位置由 AB0-3 确定。数量按唯一记录统计，待核实数据单列，未核实的历史信息、坐标和音频不作为正式依据。


## 3. 数据结构增量（架构 §5）

沿用 [七份 JSON 素材及 AB 分工](west-lake-database.md)。主题和人物控制身份入口，地点保存文化资料与来源，任务描述现场行为，故事描述分支和结局，方言与资源按需引用。拍照和方言都可选，站数、任务数与顺序由方案决定。

| 设计增量 | 归属与调用方 | 接入要求 |
|---|---|---|
| 事件前置组、产生事实、互斥关系、可替代范围、结局条件 | stories.json 与 tasks.json，内容读取器与规划服务共同使用 | 以稳定 ID 关联，发布前检查悬空引用、无起点的依赖环、无合法地点的事件和不可达结局 |
| 动态停靠与任务实例 | RouteService、ScenePackValidation、StoryService、任务页 | 区分 placeId、stopId 和任务实例。同一模板在不同站点复用时分别记录结果 |
| 计划版本与状态版本 | TripViewModel、TripService、Room、规划服务 | 计划版本区分路线，状态版本随真实操作变化。提案返回时任一版本已过期就重新计算 |
| 计划变更记录 | TripService、恢复与故事卡读取方 | 同一命令只生效一次。原子保存变更事件、剩余计划、当前目标和版本，刷新定位订阅并使过期对白失效 |

**旧版兼容**　保留已有两站样例、剧本和存档的原格式回放。新旅程使用显式区分的新格式。未知版本或损坏数据保留原记录并提示，禁止静默重建。实现时同步更新契约、状态机、共享样例和调用方。本文不改变现有 Kotlin 公共签名。


## 4. B 端规划契约字段（节选）

UTF-8、lowerCamelCase。默认字段必填，不接受额外字段。静态 ID 及新增实例 ID 按小写字母开头、其余小写字母数字下划线，ID 列表去重。tripId、commandId 为不透明非空字符串，兼容 UUID 和既有命令格式。时间用带时区 ISO 8601，时长为正整数分钟，半径为米，版本为整数。未知值只在声明可空处用 null，空列表表示已知没有记录。没有成本数据不能按零分钟计算。

### 内容与映射

[catalog.json](../backend/tests/fixtures/p04/catalog.json) 仅示范规划所需字段，是从[素材手册](../west-lake-content/README.md)对应记录选取的字段及约束扩展。不要把完整素材行直接传给严格模型，也不要将测试数据写回正式库。

| 模型 | 字段及规则 |
|---|---|
| Place | placeId 是稳定景点 ID。displayName 为名称，entrance、openingHours 未知可空。coordinateStatus=PENDING 时 latitude、longitude、coordinateSystem、triggerRadiusMeters 全为 null。VERIFIED 需入口、来源 sourceUrls、数值坐标、WGS84 或 GCJ02 和正半径。visitMinutes 只计驻足 |
| WalkEdge | fromPlaceId → toPlaceId 是单向边，反向独立。source 为 MEASURED、ESTIMATED 或 PENDING。前两者提供 minutes、evidence，待核实时 minutes=null。测试估算值不作实测 |
| Character | characterId 在请求中作为 roleId，兼任 NPC 时沿用该 ID。displayName、characterType、isPlayable、canBeNpc 继承手册。至少一种身份可用，玩家不能同时扮演自己的 NPC。原创 verificationStatus 可空，其余需核验状态。已核验需 sourceUrls |
| Catalog | places、edges、characters、facts、events、tasks、endings 为对应对象数组。themeIds、storyIds、phraseIds 是为本次测试抽出的静态索引。正式库的核验缺口和来源继续按手册保存 |
| Fact | factId、description、acquisition 分别表示事实 ID、含义和取得方式。WITNESSED 亲见、HEARD 听闻、CHOICE 选择必须分开记录 |
| Event | eventId 通过 placeIds、taskIds、roleIds 绑定地点、任务、身份。roleIds 为空表示无额外身份限制。requiresAny 是事实 ID 二维数组，组内全部满足、组间任选一组，空外层表示无前置。producesFactIds 表示预计产出，excludesEventIds 表示互斥事件 |
| Ending | endingId 关联 storyId，requiresAny 沿用事件前置语义。原 stories.json 的 endings 仍是文字数组，新增规则独立表达，正式映射待 AB 确认，不能靠数组位置生成稳定 ID |
| TaskTemplate | taskId 标识可复用模板。placeIds、estimatedMinutes、completion 给出地点、耗时及判定。PHOTO 对应 PhotoResult，allowedTagIds 与 tagLabels 键一致。DIALECT 对应 DialectResult，allowedPhraseIds 非空且录音可选。另一组选项留空，tagLabels 默认 {} |
| Route / Stop / TaskInstance | stops 有序且非空。stopId 标识本趟停靠，允许多次引用同一 placeId。每站 tasks 内含 taskInstanceId、taskId、eventId。模板可复用，实例 ID 在本趟唯一。保留的实例沿用 ID，改路新增实例不复用历史 ID |

### 请求、快照与提案

| 模型 | 字段及规则 |
|---|---|
| Versions | schemaVersion 固定 p0.4-draft，与旧内容 schemaVersion 隔离。scenePackId、scenePackVersion 绑定内容包及正版本。tripId 关联旅程，planVersion 标识已采纳路线，stateVersion 标识已提交状态。预览初值均为 0。实际操作推进状态，采纳新计划同时推进两个版本 |
| PlanRequest | base 为 Versions，themeId、roleId、startPlaceId、endPlaceId、startTime、budgetMinutes、preferences 表示旅程需求。预算含接驳、步行、等待、驻足与任务，不重复计费 |
| Snapshot | request 保存初始需求及当前 base。route 为已确认路线。currentStopId 为活动目标，visitedStopIds 为实际到访，completedTaskInstanceIds 只能来自已到访站。acquiredFactIds、selectedChoiceIds 仅含真实取得内容。只用于活动中的规划，不替代完整 Android 存档 |
| ReplanRequest | snapshot 加 currentPlaceId、currentTime、remainingMinutes。skipStopIds 指向尚未到访的站，refusedTaskInstanceIds 指向未完成实例；两者可同时为空表示只调时长。保留历史，预算从当前位置起算 |
| Proposal | proposalId、base、operation（PLAN 或 REPLAN）与原请求关联。remainingRoute 是待执行部分，初次为整程。reason 供内部解释，projectedFactIds 和 endingId 只用于推演。preview 是游客预览 |
| Preview | 只向游客传递审核后的 summary、totalMinutes、placeIdsInOrder，地点 ID 由页面映射为名称。文字需另行检查剧透。禁止直接展示内部事实、结局、原始错误、版本、命令和个人数据 |
| Conflict | code、field、message、retryable 指明类型、相对字段路径、原因和是否允许同输入重试。闭集为 INVALID_REFERENCE、BUDGET_EXCEEDED、CAUSAL_GAP、TIMEOUT、STALE_VERSION。引用或预算错误先修改输入；CAUSAL_GAP 表示确定性无解，与 TIMEOUT 分开判定；过期版本重新读取；超时不允许伪造成功 |
| ConfirmCommand / Confirmed | commandId 和选定 proposal 由本地发起，matches_base 比较全部版本及旅程身份。成功回传同一 commandId 和 committed 版本。后续以 TripService 发布的真实快照为准 |

### 写入边界与旧数据

1. 页面读取同一旅程快照，A 的智能体只用只读工具。预览和拒绝均无写命令。切换候选不增加版本或获得预计事实。
2. 用户接受后才向本地 TripService 交确认命令。未来写入方先按 tripId、commandId 查重，同内容重试复用结果，异内容冲突。新命令复核 base、引用和可执行性，原子保存并发布快照。当前只有模型及版本比较，未实现事务或 Android 调用。
3. 旧档仍按原内容、剧本和 taskId 回放。禁止把旧结果直接当成新实例或重建覆盖旧档。运行时校验、数据全量引用校验、求解和恢复测试另行实施。


## 5. 七个 JSON 的字段手册（west-lake-content/README.md）

# 西湖素材填写手册

> 先读[三主题融合方案](../docs/content-restart.md)。沿用前期研究，开放景点与人物选择。美术后期统一重制，缺图不影响候选资格。

[本周任务与字段交接](../docs/week-2026-12-21.md#day1) · [正式库规模与分工](../docs/west-lake-database.md) · [旧版生成示例](ai-rules.md)

七个 JSON 文件都用 UTF-8，每个文件是一层对象数组。六个内容文件从 `[]` 开始，`assets.json` 已登记工作区实物。下面的数组可复制到临时文件，往已有数组追加时只取其中的对象。**所有 ex_ 标识只供示例联读**。资源样例摘自索引，复用时直接引用，避免重复登记。

## 填写约定

- 主键按文件唯一且稳定，使用小写英文、数字和下划线，首字符为字母。名称可改。JSON 字段用 lowerCamelCase。所有 ID 列表去重，按目标文件的主键查找，禁止悬空引用。
- 下表列出全部顶层字段。除特别说明外，单值为非空字符串。以 Ids 结尾的字段及 styles、directions、limits、tags、abilities、observables、restrictions、sourceUrls、observe、plotUses、turns、endings 都是字符串数组。布尔用 true / false，分钟取正整数。可选字段可省略，缺少可选列表按 [] 处理，未核实的事实字段按下文留 null。
- tags 用少量可复用的语义词做推荐。任务选项另用 allowedTagIds，只在对应任务内判断。角色、地点与任务分别追加，反向查询通过筛选完成。先录入可独立存在的记录，再给引用方补 ID。缺少可选关联时可先留空。
- 资料的 verificationStatus 取 PENDING 或 VERIFIED。PENDING 写明 sourceGap，排除出正式事实与正式音频。VERIFIED 需有可追溯的 sourceUrls。真实人物、史实、诗词、传说均保留出处，传说核验的是流传文本。创作设定与故事转折按虚构处理。

| 文件 | 必填键 | 可选键 |
|---|---|---|
| themes.json | themeId, displayName, intro, experience, emotion, styles, playableCharacterIds, culture, directions, limits, tags | assetIds |
| characters.json | characterId, displayName, characterType, isPlayable, canBeNpc, era, background, personality, abilities, behavior, speechStyle, visual, tags | relationships, placeIds, culture, assetIds, verificationStatus, sourceUrls, sourceGap |
| places.json | placeId, displayName, area, intro, entrance, latitude, longitude, coordinateSystem, triggerRadiusMeters, coordinateStatus, openingHours, visitMinutes, observables, cultureNotes, meaning, restrictions, tags, sourceUrls | assetIds, sourceGap |
| tasks.json | taskId, displayName, placeIds, taskType, action, observe, cultureLink, meaning, plotUses, tags, restrictions, completion, estimatedMinutes, resultType, allowedTagIds, allowedPhraseIds | tagLabels, assetIds |
| dialects.json | phraseId, displayName, dialectText, mandarinMeaning, context, culture, placeIds, audioAssetId, verificationStatus, sourceUrls | sourceGap |
| stories.json | storyId, motif, conflict, emotion, goal, turns, endings, culture, tags | assetIds |
| assets.json | assetId, type, scope, path, purpose, usage | sourceUrls |

## themes.json · 主题

intro 给游客看，experience 写游客做什么决定，emotion 写变化，styles 至少一项。playableCharacterIds 指向 isPlayable 为真的人物，上线至少一人。culture、directions 和 limits 分别描述文化方向、可创作空间和限制。以下两个主题共用人物，一个由取景决定题名，另一个要求比对证词。

```json
[
  {
    "themeId": "ex_margin",
    "displayName": "留白之约",
    "intro": "为一册没有题名的湖景找回最后一页。",
    "experience": "用取景决定画册留给谁",
    "emotion": "从犹疑到释然",
    "styles": ["写意","温情"],
    "playableCharacterIds": ["ex_editor","ex_binder"],
    "culture": "借景寄情",
    "directions": ["让游客选的景物改变题名"],
    "limits": ["画册及委托均属虚构"],
    "tags": ["framing","memory"],
    "assetIds": ["home_west_lake"]
  },
  {
    "themeId": "ex_trace",
    "displayName": "辨景手记",
    "intro": "辨认两份观察笔记为何不同。",
    "experience": "比较视角，找出记录分歧",
    "emotion": "从好奇到理解",
    "styles": ["推理"],
    "playableCharacterIds": ["ex_editor","ex_binder"],
    "culture": "同景异观",
    "directions": ["让两份证词随实景选择互相印证"],
    "limits": ["虚构手记不得当作史料"],
    "tags": ["framing","contrast"]
  }
]
```

## characters.json · 人物与 NPC

characterType 取 HISTORICAL 历史、FOLKLORE 民间传说、LITERARY 文学或 ORIGINAL 原创。前三类须补核验状态和来源。isPlayable 与 canBeNpc 至少一个为真，同一趟排除玩家本人充当 NPC。relationships 每项含对方 characterId 与 relation，placeIds 表达关联地点，可反查景点人物。visual 描述造型，assetIds 按资源 type 区分立绘、头像与题签。

```json
[
  {
    "characterId": "ex_editor",
    "displayName": "小砚",
    "characterType": "ORIGINAL",
    "isPlayable": true,
    "canBeNpc": true,
    "era": "当代",
    "background": "临时接手一本无题画册的编辑。",
    "personality": "认真，怕替人做决定",
    "abilities": ["拟题"],
    "behavior": "先看画面边缘再看中心",
    "speechStyle": "喜欢用问句",
    "relationships": [
      {"characterId":"ex_binder","relation":"合作装订画册"}
    ],
    "placeIds": ["ex_su"],
    "culture": "为风景拟题",
    "visual": "背布包，手持纸签",
    "assetIds": [],
    "tags": ["memory"]
  },
  {
    "characterId": "ex_binder",
    "displayName": "阿页",
    "characterType": "ORIGINAL",
    "isPlayable": true,
    "canBeNpc": true,
    "era": "当代",
    "background": "负责把散页装成游览册。",
    "personality": "耐心",
    "abilities": ["装订"],
    "behavior": "常用手指比出画框",
    "speechStyle": "短句，常用纸页作比",
    "placeIds": ["ex_su","ex_pond"],
    "visual": "袖口夹着书签",
    "tags": ["framing"]
  }
]
```

## places.json · 景点

entrance 为景点到站入口说明，同一入口可服务多项任务。openingHours 为已核实的开放说明，未知留 null。coordinateStatus 为 PENDING 时四项定位字段留 null，可用 sourceGap 记缺口。VERIFIED 需入口、来源、数值经纬度、WGS84 或 GCJ02 及实测正数半径（米）。visitMinutes 只含驻足观察时间，另加任务和交通时间。

cultureNotes 每项含 kind、text、verificationStatus、sourceUrls，可补 sourceGap。kind 取 HISTORY 史事、LEGEND 传说、POETRY 诗词典故或 LOCAL 地方文化。示例景观资料来自 [ICOMOS 西湖评估](https://whc.unesco.org/document/152404#page=2) 和 [西湖申遗文本，图 2a-67 至 2a-71](https://whc.unesco.org/uploads/nominations/1334.pdf#page=120)。时间为演算值，restrictions 为任务设计要求，实地条件待查。

```json
[
  {
    "placeId": "ex_su",
    "displayName": "苏堤",
    "area": "西湖西部",
    "intro": "跨水长堤，可从桥与水面的关系取景。",
    "entrance": null,
    "latitude": null,
    "longitude": null,
    "coordinateSystem": null,
    "triggerRadiusMeters": null,
    "coordinateStatus": "PENDING",
    "openingHours": null,
    "visitMinutes": 6,
    "observables": ["桥拱","水面","堤岸"],
    "cultureNotes": [
      {
        "kind": "HISTORY",
        "text": "北宋苏轼主持疏浚西湖，苏堤与此次疏浚有关。",
        "verificationStatus": "VERIFIED",
        "sourceUrls": ["https://whc.unesco.org/document/152404#page=2"]
      }
    ],
    "meaning": "从湖面看治水与造景的关系",
    "restrictions": ["在可停留处观察，不堵桥面"],
    "tags": ["framing"],
    "sourceUrls": ["https://whc.unesco.org/document/152404#page=2"],
    "assetIds": []
  },
  {
    "placeId": "ex_pond",
    "displayName": "花港观鱼",
    "area": "西湖景区",
    "intro": "从池水与游鱼的动静变化寻找画面。",
    "entrance": null,
    "latitude": null,
    "longitude": null,
    "coordinateSystem": null,
    "triggerRadiusMeters": null,
    "coordinateStatus": "PENDING",
    "openingHours": null,
    "visitMinutes": 5,
    "observables": ["池水","游鱼","水纹"],
    "cultureNotes": [
      {
        "kind": "LOCAL",
        "text": "花港观鱼是西湖十景之一，历代绘画中可见这一题材。",
        "verificationStatus": "VERIFIED",
        "sourceUrls": ["https://whc.unesco.org/document/152404#page=2","https://whc.unesco.org/uploads/nominations/1334.pdf#page=120"]
      }
    ],
    "meaning": "感受同一景题的不同画面",
    "restrictions": ["岸上观察，不投喂"],
    "tags": ["framing","contrast"],
    "sourceUrls": ["https://whc.unesco.org/document/152404#page=2","https://whc.unesco.org/uploads/nominations/1334.pdf#page=120"]
  }
]
```

## tasks.json · 现场任务

每条记录定义一个可复用的候选任务。多个任务可指向同一景点，同一任务也可用于多个景点。数组顺序不决定游览顺序。下表列出 Demo 已实现的两种组件，正式行程可按需选用，拍照和方言均为可选项。

placeIds 至少一处。action 写游客动作，observe 写可观察对象，cultureLink 和 meaning 说明为什么在这里做，plotUses 写可用的剧情作用。任务定义只写判定条件与返回类型，真实结果由客户端产生。同一取景动作可帮助编辑拟题，也可让装订人辨认不同视角。

| taskType | 选项与条件 | 提交给 TripService 的结果 |
|---|---|---|
| PHOTO | allowedTagIds 非空，tagLabels 必填，键恰好覆盖这些 ID，值为展示文字。allowedPhraseIds 为空。拍照或相册导入后由游客选标签 | PhotoResult(assetId, sceneryTagId)，assetId 属于本趟且可读。组件无法证明取景内容 |
| DIALECT | allowedPhraseIds 非空且指向方言库，allowedTagIds 为空。切换短句清除播毕状态，播毕后本人确认 | DialectResult(phraseId, samplePlayed, recordingAssetId?)，录音自愿，提供时须属本趟且可读 |

下例第三项用于演示短句引用，待核实期间不能下发。新类型须先补组件、结果校验与存档回放。

```json
[
  {
    "taskId": "ex_frame",
    "displayName": "给水面留一页",
    "placeIds": ["ex_su","ex_pond"],
    "taskType": "PHOTO",
    "action": "替装订人取一幅横景，让岸线入画或把画面留给水纹，导入照片并选主景。",
    "observe": ["岸线","水纹"],
    "cultureLink": "以取景和留白回应西湖的诗画传统",
    "meaning": "体会构图如何改变同一片水的意味",
    "plotUses": ["决定题名","辨别观察者的视角"],
    "tags": ["framing"],
    "restrictions": ["只在允许停留和拍摄处取景"],
    "completion": "确认本趟可读照片及一个允许的主景标签",
    "estimatedMinutes": 3,
    "resultType": "PhotoResult",
    "allowedTagIds": ["ex_bank","ex_ripple"],
    "tagLabels": {"ex_bank":"岸线","ex_ripple":"水纹"},
    "allowedPhraseIds": [],
    "assetIds": []
  },
  {
    "taskId": "ex_pause",
    "displayName": "等一圈水纹",
    "placeIds": ["ex_pond"],
    "taskType": "PHOTO",
    "action": "为画册选尾页。等池面起伏或平静时取景，导入照片并选择刚才的水面状态。",
    "observe": ["池面波纹的变化"],
    "cultureLink": "借花港观鱼的景题尝试表现动静",
    "meaning": "即使未见游鱼也能记录等待的时刻",
    "plotUses": ["为画册收尾"],
    "tags": ["framing"],
    "restrictions": ["不投石扰鱼"],
    "completion": "确认本趟可读照片及一个允许的水面状态",
    "estimatedMinutes": 2,
    "resultType": "PhotoResult",
    "allowedTagIds": ["ex_still","ex_wave"],
    "tagLabels": {"ex_still":"平静","ex_wave":"起伏"},
    "allowedPhraseIds": []
  },
  {
    "taskId": "ex_farewell",
    "displayName": "合上册子再道别",
    "placeIds": ["ex_pond"],
    "taskType": "DIALECT",
    "action": "看过池边最后一处景物，选择告别语，听完示范后确认，可自愿跟读录音。",
    "observe": ["池边最后入眼的景物"],
    "cultureLink": "把本地告别用语放进赏景结束的情境",
    "meaning": "感受日常招呼里的地方语感",
    "plotUses": ["道别"],
    "tags": ["memory"],
    "restrictions": ["仅限核实短句和可播音频"],
    "completion": "所选短句播毕且游客确认",
    "estimatedMinutes": 2,
    "resultType": "DialectResult",
    "allowedTagIds": [],
    "allowedPhraseIds": ["ex_bye"]
  }
]
```

## dialects.json · 方言

用 phraseId 贯通任务和播放。dialectText 存核实原文，mandarinMeaning 存释义，未取得原文时只写意图并标 PENDING。context 写语境，placeIds 可为空表示通用。audioAssetId 指向可用的 DIALECT_AUDIO，缺失填 null。仅选读时可展示核实文字，播音任务还需可播、获许可的录音。

```json
[
  {
    "phraseId": "ex_bye",
    "displayName": "告别语候选",
    "dialectText": null,
    "mandarinMeaning": "再见",
    "context": "同行者在池边分别",
    "culture": "日常送别用语待访谈",
    "placeIds": ["ex_pond"],
    "audioAssetId": null,
    "verificationStatus": "PENDING",
    "sourceUrls": [],
    "sourceGap": "待核实本地说法、语境、读音和录音许可"
  }
]
```

## stories.json · 灵感

motif、conflict、goal 描述想解决的问题，turns 与 endings 提供可替换的转折和收束。通过 tags 匹配，多条路线可共用一个母题。

```json
[
  {
    "storyId": "ex_blank",
    "motif": "无题的尾页",
    "conflict": "题名能保存记忆，也可能替读者限定看法",
    "emotion": "释然",
    "goal": "决定如何完成尾页",
    "turns": ["装订人留下空页是为下一位读者留位置"],
    "endings": ["把景物写进题签","留白等人续写"],
    "culture": "借景寄情",
    "tags": ["framing","memory"]
  }
]
```

## assets.json · 图片与声音

当前 Demo 使用的图片沿用 Android 原路径，补充的候选位图放在 [art/](art/)，由 A 选用后再接入 Android 并更新路径。所有人物与主题图片仅供选材，文件名和图中文字不决定正式名单。静态首页背景 west_lake_boat 已含小舟，bg_theme_lake 已含页头，使用时避免重复叠图。

A 维护。path 以仓库根为起点，使用正斜线和真实文件名。一个文件登记一次，各表用 assetIds 关联。scope 取 COMMON、THEME、CHARACTER、PLACE、TASK，表示设计用途，具体对象由引用方决定。usage 为 LOCAL（已有本地资源，发布前核权）、DEBUG_ONLY（仅调试）或 CLEARED（已核对使用许可）。资源索引中的 assetId 与游客媒体编号分开解析。

type 可用 BACKGROUND、UI、THEME_COVER、PORTRAIT、AVATAR、NAME_ART、NPC_ART、PLACE_IMAGE、TASK_IMAGE、PROP、CLUE、MAP_ICON、DIALECT_AUDIO、SAMPLE_AUDIO、AMBIENT、SOUND_EFFECT、STORY_CARD。图片可由 Compose 原生文字、控件或已有背景补位。试音用途见 [开发录音说明](../app/src/debug/assets/AUDIO-SOURCES.md)。

```json
[
  {
    "assetId": "home_west_lake",
    "type": "BACKGROUND",
    "scope": "COMMON",
    "path": "app/src/main/res/drawable-nodpi/home_west_lake.jpg",
    "purpose": "首页山水背景",
    "usage": "LOCAL"
  }
]
```

## 继续填充

可把以下指令连同已选资料交给 AI，每次只追加一小批。

> 阅读本手册、目标 JSON 和被引用的文件。按指定素材类别输出可追加的 JSON 对象数组，复用已有 ID，新增 ID 先查重。只使用给定或可核实的来源，区分事实、传说与原创。未知入口、坐标、开放时间和音频留空，注明核验缺口。每个任务写现场动作、文化联系、组件和判定。缺引用时单列缺口，避免捏造 ID。禁止把示例名单写入正式文件。

合入前检查数组可解析、主键与选项唯一、引用可达、资源路径存在。再按 [生成示例](ai-rules.md) 换角色、换任务或缩短时间，检查哪些候选应被排除。



## 6. 写作与核验边界

- 史实、传说、文学、原创必须分开标注；传说只能写“流传/传说”，不能写成史实。

- 每条文化素材必须给来源（调研 K/S 编号或 URL）与核验状态；调研中没有的，标 `PENDING`，不得编造 URL、引文或页码。

- 真实历史人物不补内心独白和对白；红色场馆只写展签、公开文献和可核版本。

- 角色、地点、任务、事件、结局用稳定 ID；小写字母开头，snake_case；同一 ID 不重复，引用必须可解。

- 地点坐标、开放时间、步行时间、现场可达性未实测的一律标 `PENDING` / `AWAITING_B`，不得填示例值冒充实测。

- 生成物是草稿；入正式库前需 A/B 双方按 AB0 决议复核。

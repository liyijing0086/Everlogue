# 西湖素材填写手册

> 现行规模与扩展字段见[经典原型版总览](../docs/west-lake-v1/01-overview.md)及[AB 交接](../docs/west-lake-v1/03-ab-handoff.md)。以下为公共字段及示例。

[本周任务与字段交接](../docs/week-2026-12-21.md#day1) · [正式库规模与分工](../docs/west-lake-database.md) · [旧版生成示例](ai-rules.md)

七个公共 JSON 文件和十个扩展文件都用 UTF-8，每个文件是一层对象数组。`assets.json` 已登记工作区实物。下面的数组可复制到临时文件，往已有数组追加时只取其中的对象。**所有 ex_ 标识只供示例联读**。资源样例摘自索引，复用时直接引用，避免重复登记。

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

# 西湖故事 · 一次生成与本地推进（历史示例）

> 本页保留旧版样例供联读与回归。新版按 [项目总体架构](../docs/architecture.md) 采用约束求解、分站创作与中途修复，模型不直接决定站序或提交旅程变更。

本页是 AB2 的输入输出约定草案。首轮让程序算出少量可行路线，让模型一次选出一条并写完开场、各站对白、任务引导、分支和结局。确认后客户端按事件推进。示例用 [填写手册](README.md) 的独立数据，供接口联读。

## 正式行程的创作要求

- 固定人物、内置剧情和两站先拍照后方言仅用于当前 Demo 验证流程。正式行程按用户选择、时间预算和实际可达性确定景点数量，AI 在可行路线中选择适合故事的景点和顺序。
- AI 可自由创作动机、对白和转折，实地行程只使用本次筛出的真实可游景点与可执行任务。用上一站留下的问题、线索或约定解释前往下一站的原因。
- 让游客之前的选择或观察结果影响后续对白和结局。例如在苏堤选择岸线，后续可追问画面的边界，结尾再回应游客想为谁留白。
- 同一景点和任务要随身份改变意义。例如在花港选取水纹，编辑可借此拟题，装订人可据此决定画册如何收尾。现场动作与完成条件仍以任务定义为准。

## 调用前

1. 按 themeId 读主题，检查 style 属于 styles。按 playableCharacterIds 保序查人物，过滤 isPlayable，所选 characterId 原值作为 roleId。查关联人物、关系和地点，筛选 canBeNpc 并排除玩家，按标签选一条合适的故事灵感。
2. A 的地图模块解析起点、终点、出发时间和预算，在本机统一坐标系。正式路线只取核实入口及到站范围、通行和开放条件明确的景点。核对预计到访时段、预约、临时关闭及每段步行可达性。资料不足先换点，无法规划就请用户换起终点或时间。定位拒权时可手动到站。
3. B 按 placeIds 联查任务与短句，和 A 提供的组件能力、现场限制、媒体可用性取交集。每站从候选中按需安排任务类型、数量和顺序。拍照和方言均可省略。选用 PHOTO 时要有选项，选用 DIALECT 时要有已核验原文和可用录音。不同景点可复用同一 taskId，按 stopId 和 taskId 区分结果。
4. 程序计算起点到首站、站间、末站到终点的步行时间，加各站 visitMinutes、任务 estimatedMinutes 和必要等待。超预算路线直接剔除，起终点可以只经过。给剩余方案分配 routeId。筛选和排序先满足可达性，再考虑主题契合度。
5. 只传选定风格、身份、NPC 摘要、候选方案和涉及的景点、任务、母题。PHOTO 用 tagLabels 的键给出允许标签，DIALECT 给出允许的 phraseId、原文和释义。按 kind 区分史实、诗词、传说和地方文化，限已核验条目，出处留在同版资料内。只发地点 ID 或匿名端点代号，真实轨迹、坐标、游客照片、录音、媒体 URI 和凭据留在模型输入之外。

## 完整输入示例

**仅用于 DEMO 演算。** 两处入口和开放时间尚未核实，12 分钟是测试参数。正式筛选会排除这两条候选。长线为 12 + 6 + 5 + 3 + 2 = 28 分钟，短线从苏堤出发，只在花港做任务，共 12 + 5 + 2 = 19 分钟。预算 35 分钟，方言候选尚无录音，已剔除。

```json
{
  "mode": "DEMO",
  "selection": {
    "themeId": "ex_margin",
    "style": "写意",
    "roleId": "ex_editor",
    "startPoint": "ex_su",
    "endPoint": "ex_pond",
    "budgetMinutes": 35
  },
  "theme": {
    "themeId": "ex_margin",
    "experience": "用取景决定画册留给谁",
    "emotion": "从犹疑到释然",
    "culture": "借景寄情",
    "directions": ["让游客选的景物改变题名"],
    "limits": ["画册及委托均属虚构"]
  },
  "player": {
    "characterId": "ex_editor",
    "displayName": "小砚",
    "background": "临时接手一本无题画册的编辑。",
    "abilities": ["拟题"],
    "relationships": [
      {"characterId":"ex_binder","relation":"合作装订画册"}
    ]
  },
  "npcs": [
    {"characterId":"ex_binder","displayName":"阿页","background":"负责把散页装成游览册。","speechStyle":"短句，常用纸页作比"}
  ],
  "routeOptions": [
    {
      "routeId": "ex_pair",
      "stops": [
        {"stopId":"ex_first","placeId":"ex_su","taskId":"ex_frame"},
        {"stopId":"ex_last","placeId":"ex_pond","taskId":"ex_pause"}
      ],
      "walkingDurationMinutes": 12,
      "estimatedTotalMinutes": 28
    },
    {
      "routeId": "ex_short",
      "stops": [
        {"stopId":"ex_last","placeId":"ex_pond","taskId":"ex_pause"}
      ],
      "walkingDurationMinutes": 12,
      "estimatedTotalMinutes": 19
    }
  ],
  "places": [
    {
      "placeId": "ex_su",
      "displayName": "苏堤",
      "visitMinutes": 6,
      "observables": ["桥拱","水面","堤岸"],
      "restrictions": ["在可停留处观察，不堵桥面"],
      "cultureNotes": [
        {"kind":"HISTORY","text":"北宋苏轼主持疏浚西湖，苏堤与此次疏浚有关。"}
      ]
    },
    {
      "placeId": "ex_pond",
      "displayName": "花港观鱼",
      "visitMinutes": 5,
      "observables": ["池水","游鱼","水纹"],
      "restrictions": ["岸上观察，不投喂"],
      "cultureNotes": [
        {"kind":"LOCAL","text":"花港观鱼是西湖十景之一，历代绘画中可见这一题材。"}
      ]
    }
  ],
  "tasks": [
    {
      "taskId": "ex_frame",
      "taskType": "PHOTO",
      "placeIds": ["ex_su","ex_pond"],
      "action": "替装订人取一幅横景，让岸线入画或把画面留给水纹，导入照片并选主景。",
      "cultureLink": "以取景和留白回应西湖的诗画传统",
      "estimatedMinutes": 3,
      "tagLabels": {"ex_bank":"岸线","ex_ripple":"水纹"}
    },
    {
      "taskId": "ex_pause",
      "taskType": "PHOTO",
      "placeIds": ["ex_pond"],
      "action": "为画册选尾页。等池面起伏或平静时取景，导入照片并选择刚才的水面状态。",
      "cultureLink": "借花港观鱼的景题尝试表现动静",
      "estimatedMinutes": 2,
      "tagLabels": {"ex_still":"平静","ex_wave":"起伏"}
    }
  ],
  "story": {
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
}
```

## 完整输出示例

要求只返回一个 JSON 对象。选择能表现母题的 routeId，依序回传对应的 stopId、placeId、taskId。title、synopsis 供预览，opening 供出发后接受委托。arrival 为到站对白，taskPrompt 包装原动作，responses 为本次任务提交后的 NPC 回应，沿用该站 arrival.npcId。本例为方便演算，每站展示一项任务，用末站结果选择结局和旅行总结。示例中的画册、角色、对白均属原创虚构。事实说明由客户端引用景点原文单独展示。

```json
{
  "themeId": "ex_margin",
  "roleId": "ex_editor",
  "style": "写意",
  "storyId": "ex_blank",
  "routeId": "ex_pair",
  "title": "水面留给谁",
  "synopsis": "小砚想替无题画册补上最后一页。装订人阿页请你挑两幅水景，看看题签上还该不该落字。",
  "opening": {
    "npcId": "ex_binder",
    "text": "小砚，你带了笔，我带了线。等看过两幅水景，我们再合上册子，好吗？",
    "choiceId": "ex_accept",
    "choiceText": "一起去取景"
  },
  "stops": [
    {
      "stopId": "ex_first",
      "placeId": "ex_su",
      "taskId": "ex_frame",
      "arrival": {"npcId":"ex_binder","text":"把纸边想成画框。你想让岸线领着眼睛走，还是只留下水纹？"},
      "taskPrompt": "为扉页取一幅横景，导入照片后选主景。",
      "responses": {"ex_bank":"岸线给第一页画了边。去花港看看，池水会不会越过这道线。","ex_ripple":"第一页没了边框。去花港等等看，水纹会怎样收笔。"}
    },
    {
      "stopId": "ex_last",
      "placeId": "ex_pond",
      "taskId": "ex_pause",
      "arrival": {"npcId":"ex_binder","text":"这页纸是我特意留空的。先别写字，等一等池面。"},
      "taskPrompt": "在岸上等一个想留住的瞬间，取景、导入照片并选水面状态。",
      "responses": {"ex_still":"这一刻，纸和水一样平。","ex_wave":"一圈水纹，倒像有人刚落了一笔。"}
    }
  ],
  "endings": [
    {
      "sceneryTagId": "ex_still",
      "npcId": "ex_binder",
      "text": "你把笔收了起来。那页空白，刚好让下一位读者看见自己的湖。",
      "summary": "你用一池静水作尾页，把题名留给下一位读者。"
    },
    {
      "sceneryTagId": "ex_wave",
      "npcId": "ex_binder",
      "text": "你把《一圈》写在题签上。书合上了，水纹还在往外走。",
      "summary": "你以水纹为画册题名，给这趟取景留下一圈回响。"
    }
  ]
}
```

## 校验、确认与推进

| 时机 | 程序动作与失败处理 |
|---|---|
| 解析响应 | 限定 JSON 结构、必填字段和类型。核对主题、风格、玩家与 storyId，所有 npcId 必须来自本次 NPC。拒收模型填入的到站、任务结果、照片编号、播毕标志、已选结局及执行指令 |
| 核对路线 | 按选中的 routeId 比对站序和任务安排，拒绝缺站、增站、重复 stopId 和擅自换序。按本地资料复查地点、任务归属、组件、选项、开放条件和预算。耗时由程序展示。DEMO 数据禁止进入实地导航 |
| 核对分支 | 按本趟实际选项检查 responses 和 endings 的覆盖与唯一性。照片用 sceneryTagId，方言用 phraseId。引用之前的选择时核对相应站点和已提交记录。完成当前任务后按计划继续本站、前往下一站或进入结局 |
| 内容审读 | 提示词限定 NPC 只用给定材料，传说保留“相传”等标识，创作对白不得伪造史料、引文或开放承诺。事实卡从原始资料显示来源。B 抽查生成文本，结构校验无法判断所有史实 |
| 失败 | 网络异常、超时、解析或校验失败共最多尝试两次，取消即停止。仅用适配同版内容、主题、角色、路线和任务的已校验备用剧本。缺少匹配时返回重试或改选，禁止直接套用另一条路线。可行性变化或回退改变预览时重新确认 |
| 预览与绑定 | 本地将通过校验的路线、剧本、选择及来源组成待确认数据。先展示标题、简介、站点、任务、预计总时长及来源，隐藏结局。改选使预览失效。确认后由 TripService.startTrip 绑定同一份内容，稳定 tripId 供重试，防止二次生成。来源 ONLINE / FALLBACK 由服务判定 |
| 行程中 | 页面通过 observeTrip 渲染，selectChoice 提交接受，GPS、手动、演示统一 reportArrival。按当前 taskType 唤起拍照或相册导入，或播音和可选录音。TaskRules 校验真实操作后由 submitTaskResult 提交，TripService 在事务中写事件并更新站点。重复命令只生效一次，失败留在原站 |
| 行程后 | 由已提交结果命中 responses 和 ending，读绑定的 summary。StoryCardDataReader 提供成果，渲染与分享前复查照片授权和可读性，缺图用文字卡。恢复按原场景、剧本和事件回放 |

**走一趟示例**　预览《水面留给谁》、苏堤 → 花港观鱼、28 分钟。确认后提交 ex_accept，首站演示到站后导入本趟照片并选 ex_bank，看到“岸线给第一页画了边”。第二站到达才显示阿页的提问，再导入另一张照片并选 ex_wave，出现“一圈水纹”和《一圈》的结局。改选 ex_still 应得到留白结局。取消导入时停在该站。把预算改成 20 分钟，程序应在生成前只保留 ex_short，并要求按单站重新生成。

## Android 接入边界

- 当前 [ScriptRequest 和 StoryScript](../app/src/main/kotlin/everlogue/contracts/Contracts.kt) 使用已确定的 routePlan。HttpScriptModelClient 投影的 NPC 只有 ID，缺人物设定、cultureNotes、风格、预算和路线候选。当前在线响应要求 schemaVersion=1、scriptSource、nodes、arrivalBranches、endingNodeIds 等，固定 PHOTO → DIALECT，多短句结局依赖标签与短句组合。现有格式详见 [接口示例](../AI-INTEGRATION.md)。
- AB2 由 B 在生成边界补充候选输入、解析和适配，把预览结果转换为可持久化的版本化剧本，程序分配 scriptId、节点 ID 与任务映射，校验后交给行程服务。上面的双 PHOTO 样例依赖新版站序、结果回放和成果读取能力，直接传给现有 parseScript 会被拒绝。
- A 在 AppGraph 装配可用服务，页面按快照和本地资源表展示。当前 startTrip 内触发生成，AB2 需支持确认前准备、确认后复用。B 负责网关调用和凭据隔离，A 与 B 共测断网、越站、强停恢复和备用剧本。

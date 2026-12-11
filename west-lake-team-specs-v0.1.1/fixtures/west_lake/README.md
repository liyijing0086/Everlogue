# 西湖共享样例

当前根目录为版本 3，格式仍为 1，含两景物标签 × 两短句候选，每主题四个结局。版本 3 修正第二站对招呼/告别的引导并区分候选释义与剧情引申。数据出处、坐标与短句缺口见 [CONTENT-SOURCES.md](CONTENT-SOURCES.md)。`v1/`、`v2/` 保留原版回归样例，旧行程继续使用自己的绑定内容。当前 Android 新行程绑定 v3，旧行程可按原版本恢复。

同一组输入供地图、任务、剧本和成果模块联调使用。scene.json 包含 NPC 设定、基本文化资料出处及短句缺口，真实任务点坐标和正式音频仍为空；expected-record.json 省略只供 UI 的派生字段。两份剧本用于离线联调，人物和对白均为虚构创作。样例不适合作为正式景区内容包发布。

1. 加载 [场景定义](scene.json)，选用 [故人重逢](old_friend.json) 或 [江湖送信](jianghu_letter.json)。按 `openingNodeId` 显示开场。先提交 `accept`，再上报首站到达。提前上报应返回 `INVALID_STATE`，站点仍待到达。

两份剧本的 `taskIdsByStopId` 与场景 `stops` 一致：`stop_willow` 对应 `photo_01`，`stop_hefang` 对应 `dialect_01`。对白查询只读取这些任务 ID 下已提交的结果；把照片标签写到其他任务 ID 不得命中清河坊分支。
2. 以 DEMO 上报 stop_willow，提交 asset_01 与标签 willow。上报 stop_hefang 后，arrivalBranches 中的 stopId 和 sceneryTagId 应合取匹配到 market_willow；标签换为 water 应命中 market_water。
3. 选择 `phrase_01` 或 `phrase_02`，对应示范播毕、确认后提交，`recordingAssetId` 可为 null。用 [预期记录](expected-record.json) 核对故人柳影招呼组合；江湖线保留其自身的 `themeId` 和 `scriptId`。Debug 使用普通话开发试音，正式杭州方言与可发布音频仍待核实；服务验收的播毕输入不能当作手机播放通过。
4. 两主题 × 两标签 × 两短句分别跑八条。固定景物改变短句，结局应改变信头/信末或碰头/再会的收束；固定短句改变景物，摊主与师傅均应回应对应景物。

`arrivalBranches` 按到站及标签派发对白，`nextNodeId` 指向的现场节点需满足到站门槛。当前两份剧本使用 `endingBranches` 完整匹配景物标签 × 短句，并保存对应 endingNodeId。`v1/` 的单结局和 `endingTextBySceneryTagId` 继续作为历史格式读取。`expected-record.json` 核对两项任务完成后的稳定 ID 和任务结果，结局正文在完成快照的 `activeDialogue.text` 中。

`asset_01` 是固定的联调用素材编号。P0 媒体验收复用同一场景和剧本，由内存 `MediaService` 动态登记素材并通过 `MediaAssetReader` 模拟可读、已丢失和跨行程等情况。正式提交时使用 A 的登记结果，样例不包含游客照片、录音或系统位置引用。

离线持久化验收对四条路线注入事务提交失败，核对原行程快照保持不变，随后用同一命令重试。末站任务与 `endingNodeId` 同事务保存。兼容用例覆盖旧版已到站但缺少接受委托事件，以及末站事件缺少结局 ID 的记录。旧记录仍用原绑定内容恢复；`expected-record.json` 的快照结构保持兼容。

完成后用相同 `tripId` 读取 `StoryCardData`。成果验收核对主题、地点顺序、素材编号、景物标签、实际短句及绑定剧本的结局。旧演示编号与已丢失照片仍作为历史引用返回，A 找不到可用照片或未获许可时用文字版式。

整包校验入口为 `everlogue.trip.validateSceneBundle(sceneJson, scriptsByTheme)`，复用加载/恢复解析器。运行根目录 `tools/verify-arrival.ps1`，当前应见十组 PASS，包含独立 [dev_workshop 开发样例](../dev_workshop/README.md) 八条、v2 升级八条及 AI 准备替身组。内容验收当时的输入、版本与九组结果见根目录 `tools/CONTENT-CHECKS.md`；新增 AI 组说明见根目录 `AI-INTEGRATION.md`。恢复失败不清库；未知格式、内容缺失及历史损坏的错误分类见 contracts 与 B-to-A 交接。

# 西湖共享样例

同一组输入供地图、任务、剧本和成果模块联调使用。这里给出契约投影，只列本用例用到的字段。scene.json 省略真实坐标、音频和文化资料；expected-record.json 省略只供 UI 的派生字段。两份剧本用于离线联调，示范对白属于虚构任务文本。样例不适合作为正式景区内容包发布。

1. 加载 [场景定义](scene.json)，选用 [故人重逢](old_friend.json) 或 [江湖送信](jianghu_letter.json)。按 openingNodeId 显示开场。接受委托后仍须到站才可展示第一站任务。

两份剧本的 `taskIdsByStopId` 与场景 `stops` 一致：`stop_willow` 对应 `photo_01`，`stop_hefang` 对应 `dialect_01`。对白查询只读取这些任务 ID 下已提交的结果；把照片标签写到其他任务 ID 不得命中清河坊分支。
2. 以 DEMO 上报 stop_willow，提交 asset_01 与标签 willow。上报 stop_hefang 后，arrivalBranches 中的 stopId 和 sceneryTagId 应合取匹配到 market_willow；标签换为 water 应命中 market_water。
3. 示范播毕、确认后提交 `phrase_01`，`recordingAssetId` 可为 null。用 [预期记录](expected-record.json) 核对故人线结果；江湖线保留其自身的 `themeId` 和 `scriptId`。Debug 的模拟播毕仅用于联调，正式杭州方言与本地示范音频仍待核实。
4. 只改第一站标签再跑一次，然后只改主题再跑一次。两次对照分别核验“游客前一站的行为”和“游客出发前的主题选择”怎样改变同一站的回应。

`arrivalBranches` 表达按到站及标签派发对白，`nextNodeId` 指向的现场节点需满足到站门槛。两份基准剧本都用 `endingTextBySceneryTagId` 为同一个 `ending` 节点提供柳影、湖光两条回话。末站有效提交后，从已保存的照片标签取对应回话。旧绑定剧本若没有该字段，仍用其 `ending` 节点原有文字。`expected-record.json` 核对两项任务完成后的稳定 ID 和任务结果，结局正文在完成快照的 `activeDialogue.text` 中。

`asset_01` 是固定的联调用素材编号。P0 媒体验收复用同一场景和剧本，由内存 `MediaService` 动态登记素材并通过 `MediaAssetReader` 模拟可读、已丢失和跨行程等情况。正式提交时使用 A 的登记结果，样例不包含游客照片、录音或系统位置引用。

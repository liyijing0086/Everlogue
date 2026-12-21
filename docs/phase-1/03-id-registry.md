> **已撤回 · 仅供历史核查**　本稿及其命令、名单与交接要求已停用。请见[重建说明](../content-restart.md)。

# A1.1 标识登记

小写字母开头，仅用小写英文、数字和下划线。已有协议中的 draft_ 保留为稳定键，成熟度单独记录在文档。以下箭头指内容承接，禁止批量改写旧存档。

|空间|旧稿、界面与样例|当前候选或处理|
|---|---|---|
|themeId|love / friendship / red|draft_romance / friendship / heritage|
|themeId|old_friend / jianghu_letter / delivery / landscape / civic|故人重逢可参考知己，送信可作动作。无自动映射|
|characterId|painter_apprentice / painter|painter，旧存档另行迁移|
|characterId|embroiderer / traveler / florist|原键保留|
|characterId|draft_xu / draft_bai / draft_qing|原键保留，request.roleId 取可玩 characterId|
|characterId|shen / liu / gui / du / wen|原键保留。master / gardener / merchant 仅职责近似前三位，不指同一人|
|未选|he / lu，square / qiu / lotus / arch / tower / temple|不登记正式键|
|填写例|ex_editor / ex_binder / ex_margin / ex_trace / ex_pond|全排除。ex_su 仅在历史演示按苏堤理解|
|旧站与任务|stop_willow / photo_01，stop_hefang / dialect_01|地点可对照 liulang_wenying、qinghefang，旧任务、实例和站点不迁移|
|endingId|shouxin_zaihui|守信再会沿用，不能当 taskId 或地名|

## 景点候选（待 B 确认）

|placeId|显示名|来源与承载条件|
|---|---|---|
| `draft_duanqiao` |断桥|broken，主线相遇。避开桥面人流，用屏内伞框|
| `draft_baidi` |白堤|A0.5，岸线比对，承载可失去的亲见机会|
| `sudi` |苏堤|A0.5，转述与复核，具体安全停留点待定|
| `pinghu_qiuyue` |平湖秋月|moon，湖面与画框，不依赖月夜|
| `liulang_wenying` |柳浪闻莺|willow，取线和留白，不要求鸟鸣|
| `qinghefang` |清河坊|street，街巷交付，使用虚构摊位，不打扰商户|
| `hangzhou_party_history` |中国共产党杭州历史馆|北山街纪实阅读，待核展项及使用许可|
| `constitution_1954` |五四宪法历史资料陈列馆北山街馆区|文献题署，待核具体材料及馆内规范|

建议断桥、白堤、平湖秋月构成湖滨观察组，柳浪与老街作另一组，两馆可独立静读。苏堤跨区只在 B 判定可达时接续。组别不代表距离或推荐顺序。

## AB0.5 实例空间

|stopId|placeId|eventId|taskId|taskInstanceId|
|---|---|---|---|---|
|s1|draft_duanqiao|meet_bai|meet|item_1|
|s2|draft_baidi|see_doubt|observe|item_2|
|s3|sudi|verify_doubt|verify|item_3|
|s4|sudi|qing_testimony|ask_qing|item_4|

s4 是重排后的新站，s3 仅留在原计划历史。eventId 描述情节，taskId 指动作模板，taskInstanceId 指本次执行。stopId 不能用 placeId 代替。assetId 仅查 assets.json，详见[矩阵](04-combination-matrix.md)。met_bai、trust_bai、doubt、heard_doubt 为事实语义，trust_bai 同时标识选择，不能据此合并两种列表。

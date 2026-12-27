# A6 联合验收

正式案例均以 romance、书生（03 为画师）、断桥出发、清波门为目的地、90 分钟请求规划。界面请求不强制故事 ID 或途经点。bridge_meeting、雷峰塔与 task_token / task_trust / task_wish 未取得正式实例。共发出 20 个真实 HTTP 请求，只有两种输入组合。每项在第一步停止，未执行 20 种下游动作。空值代表未到达，详见[原始记录](A6-westlake.json)。20 返回的是数据缺失解释，不能当成算法已证明无解。

|编号|目标|正式入口|后续验收|
|---|---|---|---|
|01|正常完成|503 DATA_NOT_READY|阻断|
|02|更换信物|503 DATA_NOT_READY|阻断|
|03|改为画师|503 DATA_NOT_READY|阻断|
|04|拒绝断桥任务|503 DATA_NOT_READY|阻断|
|05|跳过断桥|503 DATA_NOT_READY|阻断|
|06|暂不转达|503 DATA_NOT_READY|阻断|
|07|愿意但未送达|503 DATA_NOT_READY|阻断|
|08|确认送达|503 DATA_NOT_READY|阻断|
|09|拒绝清波门任务|503 DATA_NOT_READY|阻断|
|10|跳过清波门|503 DATA_NOT_READY|阻断|
|11|跳过雷峰塔|503 DATA_NOT_READY|阻断|
|12|拒绝创作|503 DATA_NOT_READY|阻断|
|13|愿望不授权|503 DATA_NOT_READY|阻断|
|14|途中缩时|503 DATA_NOT_READY|阻断|
|15|提前结束|503 DATA_NOT_READY|阻断|
|16|旧任务提交|503 DATA_NOT_READY|阻断|
|17|重复确认|503 DATA_NOT_READY|阻断|
|18|重开历史|503 DATA_NOT_READY|阻断|
|19|修复失败保留原路|503 DATA_NOT_READY|阻断|
|20|无路线解释|503 DATA_NOT_READY|阻断|

## A0 合成演示

[初始序章](A6-opening.png) → [T2 候选](A6-preview.png) → [取消保留](A6-decline.png) → [再次请求后确认](A6-confirmed.png) → [终态](A6-card.png)。[调用与边界](A6-algorithm-trace.md)

Android 版本测试覆盖重复命令、同号变载荷、旧任务与照片、旧候选、并发确认。超时重发依赖原命令号，未做设备断网注入。重规划中的回执、晚到旧 NPC 回复及重放晚于新快照未逐项完成跨端竞态验收。当前不宣称正式业务通过。

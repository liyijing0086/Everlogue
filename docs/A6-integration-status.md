# A6 联调记录 · 2026-12-27

基线 feat/a5-core-modules、main、origin/main 均为 861fe3f，origin/B 为 ae9ca14。PR #24 已在基线上。同步前后的本地工作保留，未进行远程写入。git 无未合并项，diff 空白检查通过。原有临时目录 tmp4jox750k 无读取权限，未清理。下列结果只覆盖可读取项目。

## 调用关系与边界

- A5 首页 → 入景 → /a4/preview → agents.t1.resolve → B plan → 独立检查 → 可信 Skeleton。正式包检查失败时停止。A5 旧体验和独立票据不会转成正式旅程。
- PR #24 已包含 P4.3 Room 事件重放、P4.4 只读工具和冲突复核、P4.5 adjust 调度与限定重试、P5.1 脱敏 HTTP 追踪和 Android 协议验收。原接入准备文档关于仅内存的说法已过期。DynamicTripService 本身仍为内存对象，PersistedDynamicTrips 在事务中重放命令。
- 正式界面 FormalPanel 可在注入服务与 PackIdentity 后，以原版本请求 /a4/v2/adjust，复核后才显示候选。提前结束走 endEarly。生产 bindConfirmed 仍无可信包提供者。服务端 read_context 只支持本地单旅程，缺按旅程鉴权、同步和重新开始的正式链。当前组合指令仅支持跳过下一站并缩至 30 分钟继续，不宣称任意拒绝、跳当前站或单独缩时已接入。
- 调试页 Lab → 独立 Room 库 → PersistedDynamicTrips.startTrip / observeTrip / resumeTrip → reportArrival / selectChoice / submitTaskResult → /a4/a6/adjust → 原 P4.5 adjust → T2 → 复核 → previewRepair → 用户决定 → confirm → 快照 → 本地行迹。Debug 资源来自独立合成包，照片为合成回执，验证器只接受对应分支。服务使用显式开关、请求级 ContextVar 和固定夹具，未改求解器或默认数据源。
- [算法轨迹与复现](A6-algorithm-trace.md) · [实测矩阵](A6-joint-acceptance.md) · [任务与分工](A6-task-receipts.md)

## P3.5

按最新代码重算后，[五组逐 ID 审核](P35-A-review/README.md)的校验值及 40/15/12/53/18 行记录一致，仍为 A 侧意见，待共同签收。前后发布检查均未通过。发布统计按 actual / usable 读取。

|数据|候选|正式可用|
|---|---:|---:|
|地点|10|0|
|有向边|90|0|
|任务|40|0|
|事实|53|53|
|剧情事件|45|0|
|替代|15|0|
|结局|12|0|

事实定义可读不表示游客获得了事实。断桥、清波门、雷峰塔次序须由正式求解决定。

## 验证

开发前 Python 447 通过、10 子测试通过、2 跳过。Android 72 通过，Debug 完整构建成功。18+1 的跳过项为 test_live_intent_only，默认关闭在线计费。另一个全量跳过是需要指定设备的 test_device。在线测试首次触发规则回退，补充 replacePlace 语义后单项通过。规则与模型都必须经约束检查。设备测试需 -PdynamicRoomAcceptance=true，默认测试运行器不适用。

最终 Python 449 通过、10 个子测试通过、2 项条件跳过。两项单独启用后各通过，包括 A0 协议验收。Android 73 通过，assembleDebug 和 assembleDebugAndroidTest 成功。使用 adb install -r 后验证[恢复画面](A6-restored.png)和[行迹旧卡](A6-history.png)。git diff --check 通过。A5 原旅程没有清除。仅设备模拟器验证，没有真机或真实西湖行走。

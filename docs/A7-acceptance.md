# A7 · A0 模拟器验收

2026-12-27。基线 4262786。后端 python -m pytest backend/tests -q -W error 共 453 通过、10 子测试通过、2 跳过。跳过为 test_live_intent_only、test_device，本轮未重新启用。Android 73 通过，assembleDebug、assembleDebugAndroidTest 成功。A3 摄影测试曾随机选到 EXPLORE，固定该测试的 PHOTO 种子为 0，生产随机选择不变。西湖 release 仍有 299 项问题，地点、边、任务、事件、替代、结局规则可用数均为零。没有真机现场验收。

|场景|结果和证据|
|---|---|
|01 实时规划|通过。[大纲](A7-plan.png)和[序章](A7-opening.png)，友情书生 90 分钟|
|02 互动|构图枚举实时获得[信使反馈](A7-reply.png)，摄影提交是测试替身。书生全程验证早于新增构图反馈，最新版另行验证反馈|
|03 行囊|[听景资料](A7-bag.png)返回[草稿](A7-draft.png)仍在同一实例|
|04 重规划|[30 → 25 分钟](A7-preview.png)，组合扰动，真实求解|
|05 拒绝|[取消预览](A7-declined.png)，保留 2/7 及两项回执|
|06 确认|3/8 后才请求[实时修复](A7-repaired.png)，两项已完成任务保留|
|07 故事卡|[留白](A7-card.png)，3/13、五项测试回执，足迹水岸、柳湾、湖亭|
|08 重启|强制停止应用重开，[归档列表](A7-archive.png)、[卡片重读](A7-archive-open.png)|
|09 身份|爱情画师 75 分钟[新开场](A7-painter.png)、[提前结束](A7-early.png)。家国信使 90 分钟[新开场](A7-courier.png)|
|10 异常|临时断开模拟器端口映射，[失败](A7-network.png)后恢复重试。初次反馈有字段名泄漏，改中文输入及检查后复测通过。超时为单测注入，旧版本与串旅程为自动化反例，未逐项模拟所有网络乱序或撤权竞态|

## 脱敏调用

[结构化计量](A7-live-trace.json)。书生开场 3 次 3659 Token，确认后修复 3 次 3163 Token，卡片 1 次 165 Token。画师开场 3 次 3657 Token，反馈 1 次 190 Token。信使开场 3 次 3593 Token，反馈 1 次 162 Token。模拟器合计 15 次 14589 Token。另有 A4-7B 小样本 6 次 3815 Token。未将离线替身计入真实模型。

最新一键启动 tools/start-a7.cmd，使用 A0 可在 PowerShell 执行 .\\tools\\start-a7.cmd -Serial emulator-5570。A7 服务端口 8007。界面显示 A6 回放时，T2 仍然走实时服务。最新版保留信使首站供继续。

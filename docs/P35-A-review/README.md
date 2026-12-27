# P3.5 A 方逐 ID 联审

2026-12-27 · 西湖 V1.0 候选 · main c8f9a74 · B e3ad8a5。A 方工作区评审，未签收、未冻结。审核结论针对文化与证据语义，不授权发布。

|内容|供成员阅读|供程序读取|
|---|---|---|
|40 个任务|[01](01-task-review.md)|[JSON](01-task-review.json)|
|15 条有向关系|[02](02-substitution-review.md)|[JSON](02-substitution-review.json)|
|12 个结局|[03](03-ending-review.md)|[JSON](03-ending-review.json)|
|53 个事实|[04](04-fact-permissions.md)|[JSON](04-fact-permissions.json)|
|白蛇传 18 个案例|[05](05-bridge-meeting.md)|[JSON](05-bridge-meeting.json)|
|业务接入|[接口对照](06-AB-interface-mapping.md)|[A6](../A6-formal-integration.md)|
|协作|[验收记录](07-joint-acceptance.md)|[B 待办](08-B-action-items.md)|

在仓库根目录运行 python -B -m backend.agents.p35_review。意见源为 task-notes.txt、direction-notes.txt、ending-notes.txt、scene-notes.txt，程序只重建 01–05。其他判定政策在 backend/agents/p35_review.py。A/C/R 分别为认可、有条件认可、修订。meta 保留基线、原字节和 LF 摘要、意见源摘要。数据变更后须重新审核基线，不能仅重跑赋予新版本签收。

各 JSON 顶层为 meta、rows。任务字段 conditionalEffects 按事件拆分，只有当前实例满足前提并正式通过才考虑相应效果；禁止一项任务同时授予所有关联事件。B 未提供独立替代编号，以 taskId->substituteTaskId 标识方向。故事归属按 stories.json 机器事件，文学允许范围另看 storyLinks。材料原文与出处据现有库，未联网重新核史或审版权。

A 为可听闻背景，B 为现场见证，C 为亲自行为，D 为正式确认，E 为私人授权。可并列。可转述背景不等于授予核读事实。知道、相信、亲见、执行、角色知晓、送达、正式确认分别核验。E 需拆分本机、AI、指定 NPC、卡片和分享。未列 E 的个人记录仍不得默认公开。

03 的 proof 来自 B causality.analyze。tests 为 A 结合 requiresAny 和 requiredConfirmations 的合成检查。contraryWithOldFlags 演示旧标记未撤销的风险，contraryAfterVeto 是建议否决策略，不代表 B 已执行。05 的 fixture ID 为本地构造，事件与任务 ID 为真实候选 ID。available 表示情景模拟结束时的事实，remainingAfterOperation 表示操作发生后建议安排，不是求解结果。

2026-12-27 复核 origin/main 861fe3f。重新运行 review()，五组 40、15、12、53、18 条记录及元数据分别与原 JSON 完全一致。保留原始基线，仍待联合签收。

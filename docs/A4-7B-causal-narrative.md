# A4-7B 连续叙事验收

从 tools/start-a4.cmd 进入湖上有情、书生或画师、独立体验断桥故事，生成开场后点进入互动测试。仅测试候选有此入口。生成下一站时保持页面打开。网络错误可重试，原候选过期需重新生成。

1. [断桥](A4-7B-bridge.png) 选伞并提交英文测试解释。英文不映射为中文关注词，后续仅保留选项。
2. [清波门](A4-7B-gate.png) 前情和旁白延续伞，许仙没有直接获得选择。截图中“方才选读”和“既辨过”超前，之后补了专门检查。
3. [雷峰塔](A4-7B-tower.png) 游客理解路近并暂不转达。前情显示意向，白素贞没有收到消息。
4. [回顾](A4-7B-recap.png) 测试创作未授权，仅显示个人互动。截图使用公开占位文字。最终后台重启后需重新开局。

A4-7A 的 NEXT 在候选锁内只生成目标任务所在章。导演和角色分别调用原 Chat，沿用 T3 章节、文化、历史和 risks。角色不读导演文本。成功或安全降级均缓存，重复提交复用回执。导演和角色每个独立重试最多两次。失败仅替换该节点，不修改原始路线、依赖或已播放内容。会话绑定检查先于模型调用，调用间再次核对。页面沿用原重试，响应回写需匹配当前候选。

独立检查对引用 ID 校验可见集合，按撤回、异旅程、未来、角色、非法引用分类。自然语言检查 HISTORY_CONTRADICTION、UNKNOWN_FACT、NPC_KNOWLEDGE_LEAK、FUTURE_DISCLOSURE、ACTION_FABRICATION、PRIVATE_CONTENT_LEAK、TASK_STATE_ERROR、ROLE_INCONSISTENCY、INVALID_CAUSAL_REFERENCE、STALE_MEMORY。审计有节点、序号、冲突码、许可依据和修正范围。结构授权可确定，隐含语义、史实和符合人物口吻无法保证。测试回执不是正式状态。

新增 backend/agents/continuity.py、a47_metrics.py、backend/tests/agents/test_a47b.py 及本轮文档、实测记录与截图。修改 a45_api.py、a47.py、A3ViewModel.kt、ExercisePane.kt 和 CHANGELOG.md。B 的正式地点为零，release 未通过。尚未验证真实路线、跨进程、现场到访、正式送达或撤回。参见[记忆](A4-7B-memory.md)和[评测](A4-7B-evaluation.md)。

# A4-9A 验证口径

后端运行 python -B -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error。包含 40 项逐项接口检查、多主题和角色、非法引用、超时、撤回、过期与测试会话隔离。故障注入只用替身，不算真实模型。Android 离线运行 :app:assembleDebug :app:testDebugUnitTest，49 项通过。

[首轮](A4-9A-live.json) 使用构造的测试记录和真实 DeepSeek，不包含私人原文。A 书生选金钗且暂不转达，B 书生选伞且愿意转达，C 画师选金钗，D 拒绝，E 第二站提交前提前结束，另取友情及家国合法拒绝样例。用 python -m backend.tests.agents.test_closing 可复测，会计费且更新记录。首轮 15 次，4880 输入、3152 输出，70.170 秒。E 两次局部修正，7 次重复读取命中。首轮把断桥残雪写作真实天气，有语义误判，后来增加检查。

[复测](A4-9A-recheck.json) A/B/C 8 次，2736 输入、1719 输出。A 两次局部修正。3 次缓存命中。一个请求记录 12890414 ms，与运行环境的时间跳变同时出现，不能当作正常服务延迟；其余 7 次共 49.375 秒。十次回顾均未触发最终降级。J 由 Offline 超时替身验证。早期一次回归未获任务回执，未改过期规则，原样复跑成功。

F/G 同为画师友情摄影练习的不同运行，模拟器拍摄后分别保存隐藏和公开照片的卡片。H 后端撤回记录失效测试与本地内容开关独立验证，未实现服务端已披露创作的跨设备撤销。I 无照片无创作的岳王庙阅读卡片已导出。相册读回五份 1080×1440 PNG。分享面板只打开并返回，未选择接收者。

另有 [视觉](A4-7C-live.json)、[两轮对话](A4-7C-dialogue.json)及[只重测追问](A4-7C-followup.json)。28 次有计量调用共 11848 输入、5276 输出，27 次记录合计 132.994 秒，另一次计时异常。未包含首次 503 无计量对话及模拟器请求。没有实付价格。小样本无法证明普遍质量。

新增 JourneyResult.kt、CardPrivacyTest.kt、closing.py、test_closing.py、报告与验收文件。修改 ExercisePane.kt、PracticeMenu.kt、A3ViewModel.kt、a47.py、a45_api.py、CHANGELOG.md。保留先前未提交的 7C 文件。

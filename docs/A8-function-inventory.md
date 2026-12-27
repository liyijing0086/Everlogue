# 合并前盘点 · 8d503dd

每行依次标出功能与阶段、入口、实现、服务、素材、执行、回放、合成、独立能力、原旅程、重叠点、接入选择和验收索引。验收结果见 A8-acceptance.md。

功能|入口|实现|服务|素材|实调|回放|合成|独立|原接入|重复|选择|验收
---|---|---|---|---|---|---|---|---|---|---|---|---
A3.5 旧游览|入景|A3Screen、A3ViewModel、TaskPane|/a3/session|旧旅程|是|否|开发规则|是|是|会话|调试保留|旧版回归
A4 正式预览|入景|T1Preview、t1|/a4/preview|发布包|是|否|否|是|预览|候选|正式入口|1
A4 剧情|练习|t3、t3_context、t3_check|/a4/outline|目录或骨架|是|否|可选|是|局部|A7|共享生成器|1
A4 九类任务|练习|PracticeMenu、ExercisePane、a47c、a47|/a4/test-task|40项|是|否|测试|是|否|早期任务|共享表单和回执|3
A4 摄影|练习|PracticePhoto、Bag|test-task、bag|授权图片|是|否|可用测试图|是|局部|识景|同一图片授权|4
A4 对话|任务|feedback、continuity|test-task|角色、文化|是|否|否|否|对话任务|旧聊天|抽离自由问答|2
A4 行程记忆|任务|Journal、Record|test-task|试验记录|是|否|测试|否|局部|A7 投影|绑定实例|6
A4 回顾|结束|closing、JourneyResult|test-task|许可摘要|是|否|测试|否|局部|A7 卡片|复用 finish|7
A5 三模块|首页|MainActivity、Core|本地|页面|是|否|否|是|是|多入口|单一普通入口|1
A5 行囊|首页|Bag、bag|/a4/bag|知识库|是|否|否|是|部分|返回绑定|共享调用|5、10
A5 行迹|首页|Shelf、JourneyResult|本地|归档|是|否|否|是|部分|多来源|保留来源|8
A6 演示|首页|Lab、PersistedDynamicTrips|/a4/a6/adjust|夹具|部分|是|是|是|否|A7|调试保留|回归
A6 正式|无生产注入|FormalTrip、DynamicTripService|/a4/v2/adjust|正式包|未通|否|否|否|否|无|不伪造状态|阻断
A7 实时|首页|Live、Lab、a7|/a4/a7|夹具|是|否|是|是|否|会话|复用求解与调整，旧档保留|1、6

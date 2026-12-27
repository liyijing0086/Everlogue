# 游客页面台账

按可独立进入的顶层 Compose 容器统计为 4 个，首页 Core、入景 Tour、行囊 Bag、行迹 History。按视觉工作量拆成 A 到 I 共 9 套设计稿。其余为复用模板、内嵌组件或状态。系统相机、文件选择与分享由系统全屏或底部面板承载，当前无需自制底部弹窗。VM 指 A3ViewModel。编号表示设计对象，非新路由。前后列和入口合读，返回列描述实际行为。

编号|名称|模块|入口|目的|数据|操作|前|后|返回|Kotlin|Compose|状态|美术|设计或复用|限制|优先级
---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---
01 | 首页 | 全局 | 启动 | 进入模块 | 湖景、继续标识 | 选模块 | 系统 | 02 | 系统退出 | Core.kt | Core | page、caller、VM | 首页背景 | A | 无 | P0
02 | 模块导航与标题 | 全局 | 首页或页首 | 路由 | 模块名、调用方 | 打开、回首页 | 01 | 03/18/29 | 按调用方 | Core.kt | Core | page、caller、VM | 无 | 共用 | 无 | P0
03 | 主题 | 入景 | 首页 | 设定方向 | 主题目录 | 单选 | 01 | 04 | 首页 | Tour.kt | Tour | VM.tour、tourMenu、busy | 缺主题图 | B | 无 | P0
04 | 身份 | 入景 | 选主题 | 限定可用地点 | 对应角色 | 单选 | 03 | 05 | 同屏 | Tour.kt | Tour | VM.tour、tourMenu、busy | 旧头像待核 | 共用 | 少数身份站数不足 | P0
05 | 游玩需求 | 入景 | 选身份 | 配置预算 | 时长、整点、偏好 | 选值、规划 | 04 | 06/07 | 同屏 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 共用 | 无 | P0
06 | 起终点 | 入景 | 选身份 | 确定首尾 | 可用地点 | 选不同站点 | 04 | 05 | 同屏 | Tour.kt | Tour | VM.tour、tourMenu、busy | 缺地点图 | 共用 | 无 | P0
07 | 规划等待 | 入景 | 点击规划 | 防止重复 | 忙碌、提示 | 等待 | 05 | 08/33 | 首页 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 状态 | 正式数据未发布 | P0
08 | 路线预览 | 入景 | 规划返回 | 评估行程 | 站序、任务、时间 | 确认、修改 | 07 | 09/03 | 首页 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | C | 仅测试路线 | P0
09 | 序章 | 入景 | 确认 | 引入动机 | 开场、人物 | 阅读 | 08 | 11 | 首页 | ExercisePane.kt | ExercisePane | VM.tour.card、testDrafts | 缺场景 | 共用 | 生成可能失败 | P0
10 | 当前进度 | 入景 | 游玩中 | 定位进度 | 当前站、序号、下一站 | 调用工具 | 09 | 11/18 | 首页 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 共用 | 无独立地图 | P0
11 | 景点剧情 | 入景 | 开始或继续 | 阅读与行动 | 前情、场景、NPC | 交流、任务、结束 | 09/15 | 12/13/25 | 首页 | ExercisePane.kt | ExercisePane | VM.tour.card、testDrafts | 缺立绘 | D | 无 | P0
12 | 自由对话 | 入景 | 与角色聊聊 | 交流 | 最近对话、草稿 | 发送、提示、撤回 | 11 | 13 | 收起 | Tour.kt | Tour | VM.tour、tourMenu、busy | 缺头像 | 共用 | 需联网 | P0
13 | 任务详情 | 入景 | 入站 | 理解要求 | 说明、限制、材料 | 阅读、输入 | 11 | 14 | 同屏 | ExercisePane.kt | ExercisePane | VM.tour.card、testDrafts | 无 | 共用 | 无 | P0
14 | 互动表单 | 入景 | 任务内 | 采集证据 | 选项、文本、照片、授权 | 提交、拒绝、取消 | 13 | 15 | 同屏 | ExercisePane.kt | ExercisePane | VM.tour.card、testDrafts | 相机图 | 共用 | 正式证据待接 | P0
15 | 任务回执 | 入景 | 提交 | 反馈 | 状态、回复 | 继续、重试 | 14 | 11/16/26 | 同屏 | ExercisePane.kt | ExercisePane | VM.tour.card、testDrafts | 无 | 共用 | 仅测试 | P0
16 | 调整入口 | 入景 | 检查点 | 申请缩时跳站 | 剩余时间 | 请求调整 | 15 | 17 | 同屏 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 共用 | 限定检查点 | P1
17 | 路线对比 | 入景 | 候选就绪 | 审核替换 | 删增任务、时间 | 确认、保留 | 16 | 11/33 | 首页保留候选 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 复用C | 非任意重排 | P1
18 | 行囊 | 行囊 | 首页或旅程 | 选择工具 | 地点、调用来源 | 切换工具 | 01/11 | 19/21/23 | 首页或剧情 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 无 | 共用 | 无 | P1
19 | 听景 | 行囊 | 听景标签 | 了解地点 | 知识、语音状态 | 朗读、问答 | 18 | 20 | 调用方 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 无 | E | 依赖系统语音 | P1
20 | 文化条目 | 行囊 | 听景列表 | 核对出处 | 类型、文字、来源 | 收藏、查看来源 | 19 | 23 | 同屏 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 无 | 共用 | 无 | P1
21 | 识景 | 行囊 | 识景标签 | 采集图像 | 预览、授权 | 拍摄、选图、分析 | 18 | 22 | 调用方 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 用户图 | F | 需相机或选图 | P1
22 | 分析结果 | 行囊 | 识别返回 | 说明可见内容 | 结果、限制 | 收藏、返回 | 21 | 23/14 | 调用方 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 用户图 | 共用 | 需联网 | P1
23 | 拾遗 | 行囊 | 拾遗标签 | 筛选收藏 | 本机条目 | 筛选、记录 | 18 | 24 | 调用方 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 收藏图 | G | 无 | P1
24 | 收藏详情 | 行囊 | 条目内 | 阅读内容 | 来源、文字、图片 | 管理条目 | 23 | 23 | 同屏 | Bag.kt | Bag | ToolCall、Shelf、局部状态 | 收藏图 | 共用 | 无独立路由 | P2
25 | 结束确认 | 入景 | 提前结束 | 避免误触 | 结束说明 | 确认、取消 | 11 | 26/11 | 取消 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 对话框 | 无 | P0
26 | 个性化回顾 | 入景 | 结束 | 回看经历 | 标题、站点、摘记、尾声 | 开新旅程、看卡 | 25/15 | 27 | 首页 | JourneyResult.kt | JourneyResult | card、局部预览 | 无 | H | 非正式结局 | P0
27 | 故事卡预览 | 入景 | 回顾 | 导出作品 | 位图、摘要 | 保存、分享 | 26 | 28 | 收起 | JourneyResult.kt | JourneyResult | card、局部预览 | 程序绘制 | I | 无 | P1
28 | 卡片隐私 | 入景 | 预览 | 控制展示 | 可用作品、开关 | 选择纳入内容 | 27 | 27 | 收起 | JourneyResult.kt | JourneyResult | card、局部预览 | 可选图片 | 共用 | 已导出不可撤回 | P1
29 | 行迹 | 行迹 | 首页 | 查找旅程 | 日期、标题、类型 | 筛选、进入 | 01 | 30 | 首页 | Shelf.kt | History | VM.shelf | 无 | 复用G | 无 | P1
30 | 历史详情 | 行迹 | 选记录 | 重读回顾 | 归档、来源 | 预览、管理 | 29 | 31 | 列表或首页 | Shelf.kt | History | VM.shelf | 无 | 复用H | 旧记录字段有限 | P1
31 | 历史故事卡 | 行迹 | 历史详情 | 重新导出 | 归档卡片 | 保存、分享 | 30 | 30 | 收起 | JourneyResult.kt | JourneyResult | card、局部预览 | 程序绘制 | 复用I | 无 | P1
32 | 继续旅程 | 入景 | 首页继续 | 恢复进度 | 会话标识、版本 | 重读、重规划 | 01 | 11/33 | 首页 | Tour.kt | Tour | VM.tour、tourMenu、busy | 无 | 状态 | 服务器重启失效 | P0
33 | 通用提示 | 全局 | 请求或空列表 | 解释当前状态 | 进度、空数据、错误 | 重试或返回 | 任意 | 原页 | 调用方 | Core.kt | Core | page、caller、VM | 无 | 状态 | 无 | P0

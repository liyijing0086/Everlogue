# A10 第一版界面

[视觉规范](A10-design-system.md) · [验收范围](A10-ui-acceptance.md)

|场景|改造与实机画面（A0 模拟器）|
|---|---|
|入景|[旧入口](A8-home.png) → [首次开局](A10-ui-v1/00-start.png) / [继续清波门](A10-ui-v1/home-final.png)。工具和历史移至底栏，右上角保留服务器设置与调试入口|
|创建|[旧表单](A8-setup.png) → [主题](A10-ui-v1/02-theme.png)、[身份](A10-ui-v1/03-role.png)、[需求](A10-ui-v1/04-config.png)。菜单决定可选角色和站点|
|规划|[四站预览](A10-ui-v1/05-preview.png)分列顺序和互动。[途中路线](A10-ui-v1/09-route.png)保留调整条件与确认分支|
|阅读|[序章](A10-ui-v1/06-start.png)、[清波门](A10-ui-v1/story-final.png)、[小青对话](A10-ui-v1/chat-response.png)。正文、对话、任务、路线分开，文化资料按需展开|
|任务|[辨识](A10-ui-v1/task-choice.png)、[研读](A10-ui-v1/08-task.png)。九类共用题签、操作描述、限制、回执，按原类型提供选择、解释、追问、观察、静听计时、写作、方言或照片等控件。授权与证据仍走原流程|
|行囊|[听景](A10-ui-v1/bag-final.png)、[识景](A10-ui-v1/12-photo.png)、[拾遗](A10-ui-v1/13-note.png)独立切换。本站和种类筛选沿用原收藏数据|
|行迹|[日期索引](A10-ui-v1/history-final.png) → [旅程详情](A10-ui-v1/15-detail.png) → [故事卡](A10-ui-v1/17-export.png)。预览与导出共用位图，默认简版，选择披露后显示更多内容|

## 实现

Android 的 app/src/main/java/com/everlogue/app/a3/ 下新增 Lake.kt、Leaves.kt。Core.kt 负责一级导航与返回，Tour.kt 组织旅程，A3ViewModel.kt 增加操作提示及按服务隔离的本地显示摘要。摘要不参与业务判定。ExercisePane.kt、PracticeMenu.kt 处理任务呈现，Bag.kt、Shelf.kt、JourneyResult.kt 对应工具、归档与画布。

复用 home_west_lake、home_title、home_seal、home_boat、home_location、role_west_lake、role_painter、role_traveler。图标使用 Canvas 绘制，未导入参考图、外部字体或新位图。信使暂借旅人图，其余缺画角色以舟景题签表现。建议补齐六身份统一比例立绘、三幅独立主题画、分站景色和 NPC 肖像，再决定历史人物采用写意肖像还是文物意象。

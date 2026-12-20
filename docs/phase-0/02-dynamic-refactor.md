# 客户端动态化改造清单

定位基线 f614792。J = app/src/main/java/com/everlogue/app，K = app/src/main/kotlin/everlogue。P0 阻断动态主链，P1 阻断可靠展示。以下是改造建议，不变更本次两站实现。

|路径、符号与行号|现状及影响|建议|主责 / 优先级|前置|
|---|---|---|---|---|
|J/ui/HomeScreen.kt EverlogueHome 68；J/MainActivity.kt TripScreen 229–246、333–334|身份在先，入口只传 old_friend、jianghu_letter，重玩也固定|先读主题、风格，再过滤人物|A P0|themes.playableCharacterIds|
|J/ui/RoleSelectionScreen.kt roles 63–76、224；J/MainActivity.kt 234–238；J/ui/TripViewModel.kt prepare 205–232|四个人物展示 ID 回传后被丢弃，提交 painter_apprentice|确认回调保存 characterId，按原值传 roleId，隔离旧 UI 别名|A P0|角色表与旧 ID 映射|
|J/MainActivity.kt TripScreen 265–285；J/ui/TripViewModel.kt prepare 223、changeEndpoints 282|身份标题写死，非故人均显示送信，首尾取固定站|从候选展示摘要，编辑后作废旧预览|A P0|候选 ID、来源和版本|
|K/contracts/Contracts.kt RouteRequest 29；J/route/DefaultRouteService.kt planRoute 17–34|无预算输入，距离缺失按20分钟，任务加25分钟，无120分钟预算字段|设置页收集分钟、偏好和限制，交 B 校验，未知时长标明|A/B P0|规划 DTO、分段耗时|
|J/route/DefaultRouteService.kt planRoute 22–29|恰好两站且 PHOTO 后 DIALECT，拒绝首尾倒置|旧包保留，新版渲染 B 返回的有序实例|A P0|T1|
|J/route/DebugArrivalTargets.kt 16–17；J/MainActivity.kt TripScreen 343–352|两个调试坐标，非首站一概清河坊，地图目标可能错|按 placeId 查名称与核验坐标，换版重订阅，调试值仅限模拟|A P0|地点表、定位版本|
|J/di/AppGraph.kt demoTrip 26–52|仅 Debug，读 scene 和两剧本、固定 v3，直接组装 RoomTripStore|增加按版本选内容和服务的入口，保留旧仓储|A P0|B 内容读取器与服务|
|K/trip/ScenePackValidation.kt parseScenePack 50、validateSceneBundle 74–82|要求两项不同任务，用学徒校验|按格式分派验证器，区分模板和实例|B P0|新包 schema|
|K/trip/LocalArrivalScript.kt parse 38–46；K/trip/ValidatingStoryService.kt parseScript 113–168|固定双站、标签和短句组合，NPC 与对白来自绑定剧本，无法插入补偿|按事件、可见事实和 NPC 白名单校验，旧剧本原版回放|B/A P0|事件前置、角色知识|
|J/MainActivity.kt TripScreen 344 起；J/ui/TripViewModel.kt submitPhoto 673、submitDialect 739|按站序分媒体，拒绝任务缺修复入口|按任务实例渲染组件，跳站、拒绝和缩时发提案，清理旧播放状态|A P0|T2、能力清单|
|K/trip/FixtureTripService.kt submitTaskResult 193–218|照片后直达末站，末站方言结算|从当前计划读下个实例，拒绝不产生成功事实|B P0|任务实例与事实表|
|K/contracts/Contracts.kt TripSnapshot 66；J/trip/RoomTripStore.kt 53；K/trip/PersistedTripService.kt 102、140–142|快照无计划及状态双版本，恢复无法判别过期提案|命令幂等，原子记录变更事件和版本，重放保留旧包|B P0|迁移与恢复样例|
|J/ui/TripViewModel.kt startPrepared 254、arrive 276、resolveArrivalPlace 313|沿用现有快照与待启动命令，无中途确认和重算|确认前比双版本，观察新快照刷新目标，拒绝仅清预览|A P0|B 提交命令|
|K/trip/FixtureTripService.kt readStoryCardData 125–132；J/recap/StoryCardContent.kt fromData 17、themeName 27、sceneryName 33|取首照片末方言，固定标签映射，缺任务无法总结|依已完成实例和合法结局生成，导出复核媒体授权|B/A P1|StoryCardData 扩展|

回归矩阵包括旧 v1–v3、单站无媒体、三站复用模板、同地多任务、跳站后迟到的 GPS/音频、拒绝提案、确认重放和重启恢复。demo/DemoTrip.kt 仅历史测试，避免将其当作生产入口。

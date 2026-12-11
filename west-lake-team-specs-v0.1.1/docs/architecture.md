# 系统架构与模块边界

**阅读目标**　确定一项功能应放在哪里，以及它能读取或修改哪些数据。


箭头表示左端调用右端的公开接口。返回值和状态订阅的通知沿原接口返回。模块之间传稳定 ID 或不可变对象。

```mermaid
flowchart TD
  UI["Compose 页面"] --> VM["页面 ViewModel"]
  VM --> TR["trip · TripService"]
  VM --> ROUTE["route · RouteService"]
  VM --> MEDIA["media · MediaService"]
  VM --> RECAP["recap · StoryCardService"]
  VM --> SCENE["scene · ScenePackRepository"]
  ROUTE --> MAP["高德地图与定位"]
  TR --> SCENE
  TR --> STORY["story · StoryService"]
  TR --> TASK["task · TaskRules"]
  TR --> STORE["游览存储 · Room"]
  TASK --> MEDIA
  RECAP -->|StoryCardDataReader| TR
  RECAP --> MEDIA
  STORY --> MODEL["在线模型或本地备用剧本"]
  MEDIA --> DEVICE["系统媒体与方言音频"]
```

- 页面只向 ViewModel 发动作并渲染 UiState。ViewModel 负责把 GPS、手动、演示产生的到站动作交给同一个 reportArrival。
- route 提供路线和到站候选事件。trip 判断该站是否可进入。story 提供已校验的剧本和对白查询。task 提供任务校验。游览进度、选择和已提交结果统一由 trip 写入。
- recap 通过 trip 提供的 `StoryCardDataReader` 读取已完成游览的成果数据，通过 media 获取当前可用于故事卡的素材。Room DAO、媒体 URI、HTTP DTO 和第三方 SDK 类型留在各实现内部。
- scene 维护静态内容。生成剧本、生成故事卡和恢复游览均使用本次绑定的内容包版本。公共 ID 与不可变消息类型放在共享契约包 contracts，避免模块循环依赖。

2026-12-11：`ScenePackValidation` 统一场景加载、整包发布检查和旧记录恢复的结构校验；整包检查逐主题调用同一个剧本解析器。`dev_workshop@1` 在服务层复用全部两站流程，不进入 A 的正式景区入口。`PersistedTripService` 对损坏内容、未知格式和历史回放失败给出公共恢复原因；A 的异常显示仍需按交接接入。媒体授权与可读性仍由 A 管理，旧任务只核对结构和包内归属，不重读历史媒体。


## 写入所有权

| 业务对象 | 写入入口 | 允许读取的一方 |
|---|---|---|
| 景区资料与地方文化 | 内容维护者发布带版本号的 ScenePack | scene 校验后提供给路线、剧本与界面 |
| 候选路线 | route 计算；游客确认后由 trip 固化 | 剧本生成、导航和恢复流程 |
| 已采用剧本与游览记录 | trip 接收 story 的有效输出并保存 | 页面订阅快照；成果模块读取已结束记录 |
| 原始照片、录音、用途授权 | media 保存文件、记录归属和授权 | task 检查归属，recap 在渲染时重新读取授权 |
| 成果图 | recap 生成，成功后再发布图片引用 | 页面预览、保存、分享 |

### Android 实现的边界

Compose 页面展示 UiState，ViewModel 持有业务接口；Repository 组织本地或远端数据访问。Room 保存进度和已采用剧本，DataStore 用于轻量设置。Retrofit/OkHttp、高德 SDK、系统媒体 API、Canvas/Bitmap 封装在各自实现中。首版按 Kotlin 包划分职责即可。

加载内容包 → 确认路线 → 准备并绑定剧本，是开始游览的依赖顺序。游览期间读取已保存的剧本；定位、地图路线、在线合成音频的可用性分别处理。备用剧本随包提供。


2026-12-09 A 接线：`DefaultRouteService` 实现公共路线接口；`AndroidLocationSource` 将前台订阅共享为单个系统 listener。`RouteMap` 使用可选高德 JS API 2.0 WebView 展示地图和逐段步行线路，不使用网页定位、不暴露 native bridge。缺配置时不创建 WebView。列表、离线时长、手动 reportArrival 均独立可用。JS key 与安全码从被忽略的 local.properties 读取，真实 AI 服务仍不接入。


2026-12-09 A 媒体扩展：TripPhotoStore 同时实现照片和录音登记/读取，FileProvider 只暴露 files/media 子目录，系统相机使用临时 URI 授权，无需声明本应用 CAMERA 权限；麦克风只在自愿录音时申请 RECORD_AUDIO。LocalRecordingController 封装录制，媒体和页面临时状态不写 Room。双短句与录音试听使用独立播放器，前台退出统一停止并释放；进度与完成记录仍仅由 TripService 写入。

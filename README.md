# 入景 Android 演示工程

当前为成员 A 的第一轮 Debug 演示。项目从仓库根目录以单 `app` 模块打开；现有团队规范与样例保留在 `west-lake-team-specs-v0.1.1/`。

## 环境与构建

需要 JDK 17、Android SDK Platform 35、Android SDK Build-Tools 35.x 与可访问 Google Maven、Maven Central、Gradle distributions 的网络。Android Studio 用 JDK 17 同步。Windows PowerShell：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

APK 路径：`app/build/outputs/apk/debug/app-debug.apk`。namespace 与 applicationId 暂用 `com.everlogue.app`，待团队确认。

## 演示路径

开始西湖演示 → 接受师傅委托 → 柳浪闻莺“演示到站” → 选择演示景物“柳影”或“湖光”并确认 → 清河坊“演示到站” → 阅读摊主回应 → 模拟播放方言示范 → 确认方言体验 → 结局 → 重新体验。重新走一遍并更换景物，摊主对白随样例 `arrivalBranches` 改变。

样例 `scene.json`、`old_friend.json` 只作为 Debug assets 和单元测试资源，不进入 release assets。演示进度仅在内存中，杀进程后不可恢复；到站、景物素材和播放均为模拟，未使用定位、相机、麦克风或真实音频。

## A/B 对接

`app/src/main/java/com/everlogue/app/di/AppGraph.kt` 是替换演示实现的装配点。`demo/DemoTrip.kt` 为 A 端私有适配层，承接 `startTrip`、`observeTrip`、`reportArrival`、`selectChoice`、`submitTaskResult` 对应动作；不定义公共 TripService 或 TripSnapshot。成员 B 提供 `TripService` 与命令/快照/Outcome 类型、剧本和任务规则、Room 持久化后，A 在装配层及 ViewModel 映射正式快照，保留 Compose 页面动作。真实媒体与地图后续由 A 接入。共享契约详见 `west-lake-team-specs-v0.1.1/docs/contracts.md`。

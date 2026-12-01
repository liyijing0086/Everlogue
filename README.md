# 入景 Android 演示工程

当前为成员 A 的第一轮 Debug 演示。项目从仓库根目录以单 `app` 模块打开；现有团队规范与样例保留在 `west-lake-team-specs-v0.1.1/`。

## 环境与构建

需要 JDK 17、Android SDK Platform 35、Android SDK Build-Tools 35.x 与可访问 Google Maven、Maven Central、Gradle distributions 的网络。Android Studio 用 JDK 17 同步。Windows PowerShell：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

APK 路径：`app/build/outputs/apk/debug/app-debug.apk`。namespace 与 applicationId 暂用 `com.everlogue.app`，待团队确认。

## 演示与联调

Debug 版支持两个西湖主题，页面通过 AppGraph 调用 B 的 TripService，Room 保存进度。重新打开时读取最近一次行程。到站、景物素材、方言播放均使用演示输入。原 DemoTrip 仅用于历史回归测试。

两人分工、P0/P1/P2 出口条件与设备验收步骤见 [阶段计划](ROADMAP.md)。

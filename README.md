# 入景 Android 演示工程

成员 A 的 Android 工程从仓库根目录以单 `app` 模块打开；团队规范与样例位于 `west-lake-team-specs-v0.1.1/`。

## 环境与构建

需要 JDK 17、Android SDK Platform 35、Android SDK Build-Tools 35.x 与可访问 Google Maven、Maven Central、Gradle distributions 的网络。Android Studio 用 JDK 17 同步。Windows PowerShell：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

APK 路径：`app/build/outputs/apk/debug/app-debug.apk`。namespace 与 applicationId 暂用 `com.everlogue.app`，待团队确认。

## 演示与联调

Debug 版支持两个西湖主题。页面通过 AppGraph 调用 B 的 TripService，Room 保存进度；重新打开时读取最近一次行程。依次选择主题、接受委托、柳浪闻莺到站、确认柳影或湖光、清河坊到站、播放本地联调提示音并确认，即可看到结局。确认按钮仅在音频播放完成后启用，提示音不是方言录音。结局页根据本次快照预览故事卡，并可通过系统文件选择器导出 PNG。重新体验会创建新行程。原 DemoTrip 仅用于历史回归测试。

到站提供演示、手动和 GPS 入口，三者都调用 `reportArrival`。GPS 需授予位置权限，且场景 Place 须提供已核实的 WGS84 坐标和触发半径。当前共享样例缺少这些字段，GPS 会提示改用手动或演示到站。柳浪闻莺须从系统文件选择器选一张有效本地照片，再选择柳影或湖光并确认。照片登记到当前行程，默认不用于故事卡；打开独立的故事卡授权开关后，预览和导出 PNG 才包含照片。拒绝授权仍可完成任务并导出文字卡。方言联调提示音只打包在 Debug APK 中。

两人分工、P0/P1/P2 出口条件与设备验收步骤见 [阶段计划](ROADMAP.md)。

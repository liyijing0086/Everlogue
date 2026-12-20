# Android 工程审查 · A0-1

2026-12-20，dev-a-android，基线 f614792。单 app 模块，Gradle 8.7、AGP 8.6.1、Kotlin 与 Compose 插件 2.0.21、Compose BOM 2024.10.00、Room 2.6.1、JVM 17、min 26、compile/target 35。app/src/main/java/com/everlogue/app 放 Compose、ViewModel、媒体、路由和装配，app/src/main/kotlin/everlogue 放契约与旅程服务，app/src/test 为 JVM 测试。Debug 资源从 west-lake-team-specs-v0.1.1/fixtures/west_lake 加载，当前包 v3，旧 v1/v2 仍在。正式素材尚未接入。

|级别|结果|
|---|---|
|编译和打包|英文路径联接下 47 个任务执行，BUILD SUCCESSFUL。Kapt 回落至语言 1.9，MediaRecorder 构造器弃用，libandroidx.graphics.path.so 未剥离，均未阻塞|
|JVM 自动化|12 个套件 40 项通过，失败、错误、跳过均为 0。报告 app/build/reports/tests/testDebugUnitTest/index.html|
|模拟器|自建 A0，API 35 x86_64，1080×1920，测试密度 300，emulator-5570。ADB 安装成功，冷启动 Status ok，1757 ms。用 UIAutomator 读取控件，ADB 点击|
|真机|adb devices 未见真机。未验证真实 GPS、相机、录音、分享目标、正式方言与在线 Android 剧本|

APK 位于 app/build/outputs/apk/debug/app-debug.apk，23,811,904 B，安装时和最终重编译 SHA-256 均为 4B25C685C51DC381BD8EE5BD85B0812A67B81E6059F76A3929234D425C8EA6D9。旧包备份保留在本机 EverlogueA0/previous-debug.apk。首次失败、环境和命令见 [测试报告](07-test-report.md)。

## 逐步复验

1. 首页进入身份页，确认默认画坊学徒，再选故人重逢。设计中的先主题再身份尚未落地，身份回调未传入命令。
2. 直接预览柳浪闻莺 → 清河坊，步行约20分钟、总计45分钟。可调整起终点，缺独立行程设置页、预算输入、动态路线生成与候选比较。确认后显示内置 old_friend_demo 的师傅委托，序章与任务共用旅程页。
3. 接受委托 → 演示到站柳浪闻莺 → 从设备选图。使用 adb push west-lake-content/art/avatar_bai.png /sdcard/Download/a0.png 作为测试图片，系统文件选择器选 a0.png，不授权故事卡用图。选择柳影并提交。自动化首轮误点了含“从设备选图”的说明，改为精确匹配按钮后继续。
4. 演示到站清河坊 → 招呼候选 → 播放本地试音 → 播毕后确认方言体验（不录音）。看到画坊师傅结局提到柳影和招呼、委托已完成、故事卡预览。
5. 导出 PNG → Downloads → SAVE。读取到 98,373 B、900×1200、PNG 文件头与 IEND 尾标，未做像素比对。强停并冷启动后，同一结局和故事卡仍在。
6. 不清数据，从结局页选江湖送信，确认路线并接受委托。仍用演示到站与同一测试图，改选湖光和告别候选，播毕后不录音完成。jianghu_letter_demo 结局提到湖光、告别和转交，显示本次行程故事卡。第二趟未重复导出。

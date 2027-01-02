# A10-2 入景封面与共用底栏 · 2026-12-29

| 素材包 HTML 预览 | A0 约 390 × 781 dp | A0 默认 1080 × 1920 px |
| --- | --- | --- |
| ![预览](A10-2-cover/reference.png) | ![参考比例](A10-2-cover/portrait.png) | ![最终封面](A10-2-cover/final.png) |

[旧版](A10-2-cover/before.png) · [新版冷启动](A10-2-cover/after.png) · [600 × 1280，字体 1.3](A10-2-cover/small.png)

未找到单独设计稿。以 preview.html 的 390 × 780 画面与本轮文字要求为准。首轮 A0 宽度 576 dp，英文和诗句偏小，复核后随题字调整字距、字号，略放大底栏图标。书法自带印章，细线右侧逐字排诗。右上增加设置省略号。背景等比居中裁剪，默认屏上下少量裁切，柳枝、塔、断桥、红伞、舟、荷叶可见。系统三键区单独占高，按钮比预览更靠近荷叶。系统 Serif 中文字形随设备回退。

## 改动

- app/src/main/java/com/everlogue/app/a3/Core.kt 在安全区外绘制首页背景，保留现有路由和草稿。
- 同目录 Lake.kt 的 LakeHome、CoverBrand、LakeNav 负责分层排版、继续与新建确认、等宽选项和选中语义。继续仍由 Tour 恢复，只有确认替换才放弃进行中的旅程。结束态沿用 phase=end 和原归档逻辑。地点是静态文字。
- app/src/main/res/drawable-nodpi 下为 cover_west_lake.png、cover_title.png。drawable 下为 cover_pin.xml、cover_arrow.xml、cover_bag.xml、cover_home.xml、cover_history.xml。旧资源保留。
- CHANGELOG.md、本页及 A10-2-cover 目录记录实测。未改变业务页设计、存档结构、工程配置和后端。

## A0 检查

1. 原包 adb install -r 后冷启。依次点[行囊](A10-2-cover/bag.png)、[行迹](A10-2-cover/history.png)、[中间入景](A10-2-cover/returned.png)，对应页面和选中色正确。新建进入[主题选择](A10-2-cover/theme.png)，系统返回[首页](A10-2-cover/back.png)。
2. 右上[设置](A10-2-cover/settings.png)可展开[后端连接](A10-2-cover/connection.png)。A8 本地服务 8008 通过 adb reverse 对接设备 8001，未更改云端配置。
3. 正式包没有未完成旅程。使用临时 Gradle 初始化脚本和独立包 com.everlogue.app.a102preview，以实时体验模拟路程完成[四站规划](A10-2-cover/plan.png)和[第一折](A10-2-cover/story.png)。冷启[继续封面](A10-2-cover/live.png)，新建弹出[替换确认](A10-2-cover/replace.png)，选择[保留当前旅程](A10-2-cover/cancel.png)。tour-v1.xml 前后字节一致，[继续后](A10-2-cover/resume.png)仍为断桥残雪第一折、小青、两件信物。已卸载临时包。正式包数据保留。
4. 使用 EverlogueA0 的 jdk、sdk、gradle 缓存及 project 联接，在 PowerShell 运行以下命令。首次参数拆分及切回正式构建时 kapt 重复类问题已通过参数加引号和禁用增量处理解决。最终 47 个任务成功，75 项单测通过，失败、错误、跳过均为零。

```powershell
$kit="$env:LOCALAPPDATA\EverlogueA0"
$env:JAVA_HOME="$kit\jdk"
$env:ANDROID_HOME="$kit\sdk"
$env:GRADLE_USER_HOME="$kit\gradle"
Set-Location "$kit\project"
& "$kit\gradle87/bin\gradle.bat" --offline :app:testDebugUnitTest :app:assembleDebug -PdynamicRoomAcceptance=true '-Pkotlin.incremental=false' --max-workers=4 '-Pkapt.incremental.apt=false' --rerun-tasks
git diff --check
```

APK 位于 app/build/outputs/apk/debug/app-debug.apk。A0 已恢复原尺寸与字号。未实测完整结局归档、确认覆盖、真机刘海与手势、云端凭据、真实定位和正式任务。未判定在线模型或备用剧本来源。

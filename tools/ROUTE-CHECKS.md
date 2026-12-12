# A 路线检查（2026-12-09）

在仓库根目录运行：

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'
& "$env:ANDROID_HOME/platform-tools/adb.exe" install -r .\app\build\outputs\apk\debug\app-debug.apk
```

成功应见 BUILD SUCCESSFUL、六组 PASS、安装 Success。不清除数据。

手机检查：选择委托，路线页看起终点、两站顺序和时长；展开调整起点选择清河坊，应拒绝并保留原路线。自选合法纬经度可更新起点，两站仍为柳浪闻莺、清河坊。确认进入委托、接受后，拒绝定位应仍可手动到站；允许定位但坐标未核实时不自动推进。手动或演示到站后沿原本地照片及本地音频流程完成。

地图可选配置：在被 git 忽略的 local.properties 中填写 `amap.js.key` 和 `amap.js.securityCode`，使用高德 JS API 类型配置，允许 WebView 使用的来源 `https://everlogue.invalid/`。不要把凭据放进共享文档。配置方式参照 [高德 JS API 加载](https://lbs.amap.com/api/javascript-api-v2/guide/abc/load)。当前工程使用 WebView 并限制外部跳转，不申请网页定位。缺配置时不发地图请求；加载错误或 15 秒超时显示失败，列表与手动入口继续可用。真实配置、授权域名及联网绘制需要另行设备验收。

有已核实坐标后再测实地 GPS：精确定位、进入半径并稳定至少两秒，应仅当前目标到站；低精度、过期、跳点不触发；提交首站后旧站停止观察；按 Home、关屏或完成后用 `adb shell dumpsys location` 检查本包不再有有效 listener，回前台可重建。测试坐标只留测试代码，不能写入正式地点；不要记录真实轨迹。

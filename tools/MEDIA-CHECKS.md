# A 媒体检查（2026-12-09）

仓库根目录构建和回归：

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin --offline --no-daemon --console=plain
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-media-device.ps1
```

首次缺 Android 测试传递依赖缓存时，后一个命令加 `-Online`。需要 adb 已连接且只有一个目标设备。预期 BUILD SUCCESSFUL、媒体 PASS 和 INSTRUMENTATION_CODE: -1。脚本构建 .mediasmoke 独立包，拒绝在原应用执行；不清除原应用数据。测试图片/音频是合成输入，不能视为现场采集或麦克风听感通过。

保留原数据安装正式 Debug APK：

```powershell
& "$env:ANDROID_HOME/platform-tools/adb.exe" install -r .\app\build\outputs\apk\debug\app-debug.apk
```

手机操作与预期：

1. 新建委托、接受、手动到柳浪闻莺。点现场拍照后取消，原图不变；重新拍照并确认，返回见照片预览和编号，任务尚未提交。也可相册选图，走同样登记。无相机应用、相机拒绝或导入无效文件时可相册重选。
2. 确认照片后到清河坊。应看到招呼/告别两条待核实候选与普通话释义；本地声音分别为“你来啦”“再见，期待再会”。明确为普通话试音、非正式方言。
3. 播放中切短句、按 Home 或关屏，确认不能沿用旧播放结果；回来完整播放当前短句后才能确认。进程重启同样要重听。试听自己的录音不能替代示范。
4. 自愿录音时拒绝麦克风，仍能听完示范后不录音完成；有旧录音时可明确选“不附录音完成”。允许麦克风后录制、停止保存、试听，重录前旧项保留，成功后换新编号且授权默认关闭。点删除后本条录音不可再试听。
5. 开启录音用途授权，照片授权不变；切短句不会把上一条录音附到新短句。重开应用应恢复所选短句、已保存录音和各自授权，但不会恢复已播毕状态。录制中离页/强停只丢未完成草稿，不丢旧录音。
6. 开发测试“下次录音失败”后录音应报错，仍可不录音完成。实际硬件错误、无声/系统静音和过短录音也需真机实测。录音中断不推进任务。
7. 完成后导出 PNG，仅显示获授权照片、当前候选说明与所选结局，不嵌入录音；删除已完成行程的录音后，旧结局仍可恢复。

系统相机通过 [TakePicture](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicture) 与 [FileProvider](https://developer.android.com/reference/androidx/core/content/FileProvider) 写入临时输出；录音基于 [MediaRecorder](https://developer.android.com/media/platform/mediarecorder)。真实硬件录音和听感须单列验收。

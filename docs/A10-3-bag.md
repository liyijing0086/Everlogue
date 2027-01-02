# A10-3 行囊首页 · 2026-12-29

| 素材包 HTML | A0 参考比例 | A0 最终画面 |
| --- | --- | --- |
| ![参考](A10-3-bag/reference.png) | ![732 × 1464](A10-3-bag/portrait.png) | ![行囊](A10-3-bag/back-restored.png) |

[原入口](A10-3-bag/before.png) · [听景](A10-3-bag/listen.png) · [识景](A10-3-bag/vision.png) · [拾遗](A10-3-bag/collect.png)

## 改动与复核

- app/src/main/java/com/everlogue/app/a3/BagLanding.kt 以可用高度分配页头和三行，原生整行点击，使用系统衬线字、透明图按目标宽度后台采样、保留宽高比。复用 cover_pin、cover_arrow、LakeNav。总览不创建工具或发起请求。
- Core.kt 在 A7 的调用参数转换前分流。独立工具分别保存状态，返回总览再回封面。业务调用保留绑定和正式版本信息。Bag.kt 独立工具复用原内容，业务调用保留原切换和证据校验。没有变更 Lake.kt、行迹、后端或数据结构。
- app/src/main/res/drawable-nodpi/ 下 bag_title、bag_listen、bag_vision、bag_collect 四张 PNG 和 drawable/bag_swallows.xml，均与素材包一致。
- 无独立设计稿附件，以 preview.html 和文字规范比对。首轮窄屏大字存在孤字换行，第二轮缩紧字距、调整手札和箭头比例。默认三行完整，飞檐贴右，红伞、倒影、书签与桂花可见。系统栏额外占高，系统中文字形有差异。[320dp 宽、1.3 倍字号](A10-3-bag/small.png)需[轻滚查看末行](A10-3-bag/small-end.png)，底栏固定。

## 验收

1. A0 emulator-5570 覆盖安装 adb install -r，未清数据。冷启[封面](A10-3-bag/cover.png)，左侧进总览。三行进入对应工具。系统返回及可见返回按钮均回总览，总览返回封面。行迹、入景往返正常。
2. 飞行模式、关闭 Wi-Fi、暂时移除设备 8001 反向映射后，冷启可打开[总览](A10-3-bag/offline.png)和[拾遗](A10-3-bag/offline-collect.png)。资料离线提示不阻断 4 条收藏。网络、端口、1080 × 1920 和字号 1.0 已恢复。
3. A7 既有记录可[直达工具](A10-3-bag/a7-tool.png)并返回实时旅程。收藏与 A7 本地文件摘要前后一致。听景退到后台，用 am kill 回收进程，从最近任务恢复，进程 3142 → 3219，[仍在听景](A10-3-bag/restored.png)，返回行囊。新开 Activity 则进入封面。
4. **未通过：A8 未完成旅程保留。** 首次安装前及第二次安装前 tour-v1.xml 存在 active，第二次安装、尺寸切换和断网测试后该文件为空映射，[继续入口消失](A10-3-bag/check.png)。期间有并行人工操作，用户确认未主动结束。无法确定触发动作。未发现对应偏好备份。A8 sessions 在服务内存中，摘要无法恢复原始 ID。未新建替代旅程，未修改存档或后端代码。未能验收该旅程的草稿和跨任务证据回传。
5. 模拟器提示中文朗读不可用。未实际上传图片、付费问答、删除收藏或提交任务，未验证真机拍摄、相册授权与正式任务全链路。

## 构建

使用 EverlogueA0 的 project 联接、JDK、SDK 和 Gradle 缓存。两轮构建成功，最终 75 项测试全部通过，git diff --check 通过。APK 为 app/build/outputs/apk/debug/app-debug.apk。

```powershell
$kit="$env:LOCALAPPDATA/EverlogueA0"
$env:JAVA_HOME="$kit/jdk"
$env:ANDROID_HOME="$kit/sdk"
$env:GRADLE_USER_HOME="$kit/gradle"
Set-Location "$kit/project"
& "$kit/gradle87/bin/gradle.bat" --offline :app:testDebugUnitTest :app:assembleDebug -PdynamicRoomAcceptance=true '-Pkotlin.incremental=false' --max-workers=4 '-Pkapt.incremental.apt=false'
git diff --check
```

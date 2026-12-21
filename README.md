# 入景 Everlogue

> [经典原型版交接](docs/west-lake-v1/03-ab-handoff.md)　友情、爱情、家国情怀。十处驻点已定，路线动态生成，美术后续制作。

**[项目总体架构 · 西湖篇](docs/architecture.md)**　新版开发从这里开始。入景负责景剧联合规划与途中修复，行囊保留听景、识景、拾遗，行迹仅输出故事卡。需要导航时跳转外部应用。

**[12 月 21–27 日任务清单与 AB 分工](docs/week-2026-12-21.md)**　A 负责多智能体、内容生成与 Android 交互，B 负责联合规划、因果修复、服务与旅程状态。12 月 27 日验收原型，1 月 10 日交付稳定基础版。

参赛队伍为「游点东西」队。[项目 Logo 与队伍 Logo 定稿](docs/design/brand.md)

## 西湖篇协作入口

- [素材库设计与 AB 分工](docs/west-lake-database.md) · [JSON 填写手册](west-lake-content/README.md) · [旧版 AI 输入输出示例](west-lake-content/ai-rules.md) · [资源索引](west-lake-content/assets.json)
- [UI 设计与分层素材](docs/design/assets/README.md) · [主题和人物预览](docs/design/assets/theme-role/overview.jpg) · [设计组件清单](docs/design/assets/catalog.csv)

[01 首页](docs/design/01-home.md) · [02 选择主题风格](docs/design/02-theme.md) · [03 选择人物](docs/design/03-role.md) · [04 行程设置](docs/design/04-trip-settings.md) · [05 地图选点](docs/design/05-map-picker.md) · [06 生成行程](docs/design/06-generating.md) · [07 行程预览](docs/design/07-trip-preview.md) · [08 故事序章与画坊师傅](docs/design/08-prologue.md)

当前 Android Demo 已包含首页与身份选择页，仍按身份、主题的顺序进入固定两站体验。设计稿采用先主题、后人物的流程，动态路线和正式内容包的接入按本周清单推进。西湖 V1.0 正式素材（3 主题、6 身份、10 驻点、13 人物）已写入 `west-lake-content/`，候选图保存在 `west-lake-content/art/`。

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

P0/P1/P2 演示记录与旧版设备验收步骤见 [阶段计划](ROADMAP.md)。

### P2 演示候选包（2026-12-11）

**包信息：** Debug 构建（方言提示音只打包在 Debug），提交 `2c55988`，文件 `app/build/outputs/apk/debug/app-debug.apk`，大小 10,266,217 B，SHA-256 `E002BEF4180E4AE6A8A71C4DA4785050767E43FC2D1EE294B23A49617C8AF949`。

**干净安装：** 先卸载旧包再安装，避免沿用旧行程；完成第一趟后不要清除应用数据，第二趟直接在同一进程内开始。

```powershell
adb uninstall com.everlogue.app
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.everlogue.app/.MainActivity
```

**第一趟（故人重逢 × 柳影，含照片卡）：**

1. 首页点“开始西湖演示 · 故人重逢” → “确认路线并开始” → “接受委托”。
2. 到站页点“演示到站 · 柳浪闻莺”。
3. 点“从设备选图”，选一张本地图片（本机演示用 Downloads 里的 `p2-photo-a.png`）；打开“同意用于本趟故事卡”开关。
4. 选“柳影” → “确认景物并提交任务”。
5. 到站页点“演示到站 · 清河坊” → “播放本地提示音”，等“本次提示音已播毕”后点“确认方言体验”。
6. 结局页应显示“西湖 · 故人重逢”、柳影相关结局与“同意故事卡用图”；依次点故事卡预览、“导出 PNG”、“分享故事卡”。

**第二趟（江湖送信 × 湖光，文字卡）：**

1. 仍在结局页，点“江湖送信”（不要点“故人重逢”）；“确认路线并开始” → “接受委托”。
2. 到站页点“演示到站 · 柳浪闻莺”。
3. 点“拍一张照片”，用系统相机拍照后点“Done”；保持“不用于故事卡（可随时同意）”开关关闭。
4. 选“湖光” → “确认景物并提交任务”。
5. 点“演示到站 · 清河坊” → 播放提示音 → “确认方言体验”。
6. 结局页应显示“西湖 · 江湖送信”、湖光相关结局与“故事卡不使用照片”；预览/导出/分享得到 900×1200 文字卡。

**预期对照：**

| 项目 | 第一趟 | 第二趟 |
|---|---|---|
| 主题 / 剧本 | 故人重逢 / `old_friend_demo` | 江湖送信 / `jianghu_letter_demo` |
| 照片来源 | 相册选图，允许故事卡用图 | 系统相机，默认不用于故事卡 |
| 结局 | 柳影，`ending_willow_phrase_01` | 湖光，`ending_water_phrase_01` |
| 故事卡 | 900×1223，含照片，92,849 B | 900×1200，文字卡，89,159 B |

**演示素材说明：** 两套剧本均为内置示例（`*_demo`）；到站使用演示入口；方言“提示音”是 Debug 联调音，不是正式方言录音；相册测试图与模拟器相机画面为演示素材；GPS 使用 Debug 测试坐标且仅模拟器验证；外部地图当前按“杭州 + 站名”搜索。真机第三方分享与景区实地 GPS 仍未验证。

# A10-5 一卷三境与主题选择 · 2026-12-31

> 2026-12-31 后续修订：启动图标已换成红舟山水图；应用退到后台后再打开会回到首页（旋转仍保留当前页）；最终模拟器停在首页。以下主体验收记录保留当时的主题页状态。

[统一动效系统](A10-motion-system.md)

| 湖上有情 | 山水知音 | 山河有志 |
| --- | --- | --- |
| ![湖上有情](A10-5-theme/theme-romance.png) | ![山水知音](A10-5-theme/theme-friendship.png) | ![山河有志](A10-5-theme/theme-patriotism.png) |

三景初始左中右固定，选中 57.5%，其余各 21.25%。主题页最终停在“湖上有情”：

![最终停在主题页](A10-5-theme/final.png)

## 录屏与验收素材

- [主录屏（约 25.5 秒）](A10-5-theme/A10-5-acceptance.mp4)：冷启动 → 封面渐显 → 新建旅程 → 三个主题 → 滑动切换 → 进入身份 → 返回主题 → 返回封面 → 行囊 → 行迹。
- [完整原始录屏（约 41.7 秒，含启动前等待）](A10-5-theme/A10-5-acceptance-full.mp4)。
- [封面入场抽样帧](A10-5-theme/recording-intro2.png)、[全流程抽样帧](A10-5-theme/recording-overview.png)。
- [系统关闭动画的冷启动](A10-5-theme/animations-off-coldstart.mp4)、[关闭动画后的主题切换](A10-5-theme/animations-off-theme-switch.png)、[关闭动画抽样帧](A10-5-theme/animations-off-contact.png)。
- [行囊](A10-5-theme/bag.png)、[行迹](A10-5-theme/history.png)、[身份选择](A10-5-theme/theme-identity.png)、[返回主题页](A10-5-theme/theme-returned.png)、[返回封面](A10-5-theme/cover.png)。
- [小屏 320 dp / 字体 1.3](A10-5-theme/small.png)、[横屏主题页](A10-5-theme/landscape.png)、[横屏封面](A10-5-theme/cover-landscape.png)、[后台恢复后的封面](A10-5-theme/cover-resumed.png)。
- 动效证据：[主题下一步按压](A10-5-theme/button-pressed.png)、[行囊入口按压](A10-5-theme/bag-pressed.png)、[行囊识景按压](A10-5-theme/bag-pressed-vision.png)、[行囊拾遗按压](A10-5-theme/bag-pressed-collect.png)、[底栏按压](A10-5-theme/nav-pressed.png)。

录屏为 A0 可变帧率录制：静止段帧少，主题展开和封面入场段有连续的 15–30 ms 帧间隔；逐帧抽查未见图片闪烁、人物被横向压扁或云雾硬边。主录屏已从启动前等待处裁到冷启动附近。

## 实现

### 主题页

- `Leaves.kt` 的 `SetupLeaves` 是正式入口。step 0 为“一卷三境”，step 1 身份选择、step 2 需求设置的原有控件和提交绑定保留；顶部统一为一个返回箭头、“新建旅程”、`01 / 03`，删掉旧的 4 段进度和重复标题。`Core.kt` 在 setup 期间隐藏原一级返回栏，避免双返回栏。
- 三套主题按稳定 ID 读取：`romance → 湖上有情 / theme_romance / theme_umbrella`，`friendship → 山水知音 / theme_friendship / theme_qin`，`patriotism → 山河有志 / theme_patriotism / theme_letter`。显示次序固定，但只渲染 `menu.rows("themes")` 中实际存在的主题；没有主题、身份或景点时走空态与返回，不取空列表的 `first()`。
- `ThemeSpread` 用连续位置参数 `slot` 插值三景宽度，选中 57.5%、其余均分；任何插值位置宽度和恒为 1。快速连续点击时 `Animatable` 从当前值继续到最新目标，没有“动画结束再写回旧值”的回调。
- `ThemeScroll` 用 Compose Canvas 绘制：三幅 ImageBitmap 以相同纵横比绘制，再按两条随宽度移动的正弦曲线 `clipPath` 裁剪；收拢横向裁剪 50% / 72% / 82%，纵向焦点 0.50 / 0.64 / 0.60，图像不横向挤压。云雾用五层宣纸色描边由宽到窄叠加，上下 14% 渐隐到页面纸色。
- 竖排标题以宽度和展开程度连续调整字号，按 10.75% 锚点移动；高度不足时按画卷高度收缩（系统字体倍率最高按 1.25 倍生效）。选中显示朱印，未选中显示箭头。
- 直接点击用 `selectable`；左右滑动用 `pointerInput` + `detectHorizontalDragGestures`，滑动结束后 350 ms 内屏蔽误触点击。滑动不抢纵向滚动。
- 故事引子与信物由同一选中 ID 驱动，`AnimatedContent` 约 320 ms 淡入淡出并上移 8 dp。
- 主题选择只改 `themeId`，不调用 AI、规划或创建正式旅程；`plan` 请求仍使用菜单里的主题/身份/地点 ID。切换主题后，原身份不适用则清空，进入身份页时回落到该主题首个身份；返回主题页时保留有效身份。新旅程从封面进入时通过 `setupGeneration` 重置旧表单状态。

### 动效

- 新增 `EverlogueMotion.kt`、`MotionModifiers.kt`、`EverlogueImages.kt`。封面题字 1100 ms / 上移 6 dp，诗句延迟 480 ms / 700 ms，英文延迟 640 ms / 650 ms；按下 80 ms 缩到 0.975，松开或取消 160 ms 恢复；箭头前移 3 dp；主题展开 480 ms。首页入场只在冷启动首次进入播放，状态 `coverIntroDone` 放在 `Core` 的 `key(page)` 外。
- 复用 `Primary`、`LakeNav`、`CoverBrand`、`LakeHome`、`BagLanding`、返回按钮和主题标题；不延迟业务回调，不叠加第二个点击层，不缩小点击区，禁用态无反馈。
- 图像按目标像素选择 2 的幂次采样，32 MiB LRU 缓存；动画帧不重新解码。封面与底栏只动 `graphicsLayer` 或图标。
- 系统关闭动画时，封面直接呈现终态，主题切到点击后 150 ms 已是最终宽度、引子和信物；其余标准 Compose 动画遵守 `MotionDurationScale`。

## 验收

- `git diff --check`：通过（仅保留仓库原有 `backend/services/llm/chat.py` 的换行警告）。
- Android 单测：80 项通过，失败 0、错误 0、跳过 0；新增 `ThemeSpreadTest` 5 项，覆盖任意插值位置宽度和为 1、57.5/21.25、部分主题和稳定 ID 绑定。
- `:app:assembleDebug` 成功，APK：`app/build/outputs/apk/debug/app-debug.apk`。
- A0 emulator-5570 以 `adb install -r` 覆盖安装，未清应用数据；最终 1080×1920、300 dpi 覆盖密度、字体 1.0、竖屏。
- 16 项验收：
  1. 冷启动封面题字渐显：原始录屏 17.0–18.3 s 抽样帧可见背景先显示、题字/诗句/英文依次出现；通过。
  2. 按钮缩放与恢复：主题“下一步”按压截图按钮缩至 97.5%、箭头前移，松开进入身份页；封面、返回、下一步复用同一 `PressVisual`，通过。
  3. 行囊三个入口：听景、识景、拾遗均做按压后移出取消，页面仍留在行囊总览；通过。
  4. 底部导航：行囊/入景/行迹选中色与图标缩放 180 ms 过渡，录制中往返正常；通过。
  5. 新建旅程进入主题选择：通过。
  6. 湖上有情展开：通过（初始及再次选中）。
  7. 山水知音展开：通过。
  8. 山河有志展开：通过。
  9. 连续快速切换：A0 上快速点三项后停在最后目标，宽度和始终为 1，无崩溃；通过。
  10. 左右滑动切换：录制中 patriotism ↔ friendship 双向滑动；通过。
  11. 信物和故事引子更新：三套引子与伞/琴/信分别对应，320 ms 切换；通过。
  12. 进入身份选择：通过（主题与身份来自后端菜单）。
  13. 返回主题页保留选择：通过；返回后选中主题保持。
  14. 返回封面不重复播放入场：180 ms 截图为终态；后台恢复、旋转、进程恢复同样不重播；通过。
  15. 已有旅程继续：用新规划的一趟“山河有志 · 书生”预览验证继续、返回封面、再继续；通过。**此前原有进行中旅程“湖上有情 · 书生 / 雷峰塔”的 A8 服务会话已过期，继续时显示“体验会话已过期”，无法恢复。** 为完成最后停在主题页的要求，走“新建旅程”确认替换流程清除了该入口；行迹 10 段历史、行囊收藏和本地数据保留。
  16. 原有行囊、行迹可使用：通过。
- 补充：旋转竖→横→竖后主题选择与封面不重播；320 dp + 1.3 倍字号完整显示；横屏内容宽度上限 600 dp、画卷全宽、可滚动；系统 `animator_duration_scale = 0` 时封面/主题切换直接终态。
- 本轮主体完成时模拟器停留在主题选择页（湖上有情）；`tour-v1.xml` 无活动旅程；应用数据与历史保留。后续修订后最终停在首页，见下节。

## 文件

- 新增：`app/src/main/java/com/everlogue/app/a3/EverlogueMotion.kt`、`MotionModifiers.kt`、`EverlogueImages.kt`，`app/src/test/java/com/everlogue/app/a3/ThemeSpreadTest.kt`，`app/src/main/res/drawable-nodpi/theme_*.png`，`app/src/main/res/drawable/theme_*.xml`，`docs/A10-5-theme.md`、`docs/A10-motion-system.md` 及本目录素材。
- 修改：`Core.kt`、`Lake.kt`、`Leaves.kt`、`Tour.kt`、`BagLanding.kt`、`CHANGELOG.md`。
- 保留原有未提交改动、封面与行囊原布局、正式存储和公共契约；未修改 T1/T2/T3 算法、后端服务或数据契约。

## 未完成 / 未验证

- 完整九类任务提交、故事卡导出、生成序章与完整旅程链路本轮未重跑；只验证了规划预览、继续和返回。
- 正式景区/测试模式切换后的 `DATA_NOT_READY` 与后端连接未重测；AI 服务和公共契约未修改。
- 真机、TalkBack 真机朗读、0.5 倍系统动画倍率下的逐帧时长未测。
- 页面级退出动画未接入全局导航；本轮提供的是页面进入、内容级进出和主题内容切换，避免为出场动画延迟业务导航。
- 未执行 Git 提交、推送或合并。

## 后续修订：启动图标与主页启动 · 2026-12-31

- 启动图标替换为提供的红舟山水图：`res/mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml`（自适应，宣纸色 `#FAF8EF` 背景 + `drawable-nodpi/ic_launcher_foreground.png`），并生成 `mipmap-mdpi` 至 `mipmap-xxxhdpi` 的传统方形图标；`AndroidManifest.xml` 增加 `android:icon` 与 `android:roundIcon`。A0 应用抽屉中已看到新图标：

  ![应用抽屉中的新图标](A10-5-theme/launcher-drawer.png)

- 首页启动：`Core.kt` 用 `LifecycleEventEffect(ON_STOP)` 在 Activity 非旋转、非结束时把 `page` 归位“首页”。因此退到后台后从桌面、最近任务或图标重新打开，都会回到首页；旋转（`isChangingConfigurations`）仍保留当前页面。进行中的旅程入口、行迹、收藏和本地数据不变；封面入场标记也不重置，不会因重新打开重播。
- 验证：主题页→按 Home→从图标/最近任务重开，进入首页；主题页旋转到横屏再回竖屏，仍保留主题页；应用抽屉显示新图标；最终停在首页。最终截图：

  ![最终首页](A10-5-theme/final-home.png)

- 重新执行 `:app:testDebugUnitTest :app:assembleDebug`，80 项单测通过，Debug APK 更新并在 A0 覆盖安装；`git diff --check` 通过。

## 后续修订：行囊图片与界面过渡 · 2026-12-31

- 行囊 `BagLanding.kt` 的标题和三幅插画改用 `rememberSampledImage` 的 32 MiB LRU 采样缓存，位图就绪后 220 ms 淡入；不再是解码完成瞬间直接跳出。复用已有主题图片缓存和 IO 解码，不在动画帧里解码。
- 页面切换：`Core.kt` 的背景用 `AnimatedContent` 230 ms 交叉淡入淡出，页面内容 230 ms 从透明淡入并上移 8 dp。返回首页时只播页面进入，封面书法/诗句/英文不重播。设置步骤在 `SetupLeaves` 里 220 ms 淡入上移。
- A0 录屏 [transitions.mp4](A10-5-theme/transitions.mp4) 与 [抽样帧](A10-5-theme/transitions-contact.png)：首页→行囊（图片淡入）→行迹→首页→主题→身份→返回主题→返回首页。抽查未见黑帧、图片闪烁或明显卡顿。
- 最终仍停在首页；新图标、后台重开回首页、行囊图片淡入和页面过渡均保留。`git diff --check` 通过，80 项单测通过，Debug APK 已在 A0 覆盖安装。

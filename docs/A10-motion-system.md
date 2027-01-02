# A10 统一动效系统 · 2026-12-31

本轮把封面入场、轻按反馈、底栏切换、行囊图文入口和主题卷动效接到同一套参数和辅助函数上。全部使用现有 Jetpack Compose Animation API（`Animatable`、`animateFloatAsState`、`animateDpAsState`、`AnimatedContent`、`graphicsLayer`、`MutableInteractionSource` / `collectIsPressedAsState`），没有新增动画依赖、视频或 WebView。

## 入口

| 文件 | 职责 |
| --- | --- |
| `app/src/main/java/com/everlogue/app/a3/EverlogueMotion.kt` | 时长、缓动、封面/按钮/主题参数；系统减少动画检测；页面进入；内容切换 `ContentTransform`。 |
| `app/src/main/java/com/everlogue/app/a3/MotionModifiers.kt` | `PressVisual`、`rememberPressVisual`、`pressFeedback`、`pressArrow`、`PressTextButton`、`PressIconButton`。同一个 `MutableInteractionSource` 驱动按下缩放和箭头前移。 |
| `app/src/main/java/com/everlogue/app/a3/EverlogueImages.kt` | 32 MiB LRU 图片缓存、按目标像素尺寸的 2 次幂采样、主题页和题签的 `rememberSampledImage`；图片只在进入页面或尺寸变化时解码，动画帧只读 `ImageBitmap`。 |
| `Core.kt` | 一级页面进入淡入、首页入场一次性标记（`coverIntroDone`，位于 `key(page)` 外）、新旅程表单代次 `setupGeneration`、返回按钮反馈。 |
| `Lake.kt` | `Primary`、`LakeNav`、`CoverBrand` 三层入场、`LakeHome` 按钮。 |
| `BagLanding.kt` | 行囊三行的插画缩放、名称颜色、箭头反馈。 |
| `Leaves.kt` | 主题选择页展开/收拢、云雾、选中印、引子与信物切换。 |

## 参数

| 项目 | 取值 | 说明 |
| --- | --- | --- |
| 页面进入 | 230 ms，0 → 1，上移 8 dp，FastOutSlowIn | 非首页使用；首页首次由封面自身入场，返回首页也走页面进入。 |
| 页面背景 | 230 ms 交叉淡入淡出 | 首页山水/行囊纸/普通纸色在切页时交叉切换。 |
| 设置步骤 | 220 ms，0 → 1，上移 8 dp | 主题→身份→需求及返回时的新内容进入。 |
| 叙事翻页 | 260 ms 淡入 | 单屏互动小说每句手动推进；上一句小字、当前句大字，回看可查。 |
| 行囊图片 | 220 ms 透明度淡入 | 标题和三个插画使用采样缓存，缓存命中或首次解码后淡入。 |
| 内容切换 | 320 ms，淡入 + 8 dp 上移，淡出 320 ms | `everlogueContentSwap`，用于主题引子/信物；`SizeTransform(clip = false)`。 |
| 封面书法 | 1100 ms，0 → 1，上移 6 dp | 起始帧即标记已播放。 |
| 封面诗句 | 延迟 480 ms，700 ms，上移 4 dp | 与书法分层独立。 |
| 封面英文 | 延迟 640 ms，650 ms，上移 3 dp | 与上两层独立。 |
| 封面上移缓动 | `CubicBezierEasing(0.22, 0.61, 0.36, 1)` | 墨色显现；不弹跳。 |
| 按下 | 80 ms，缩至 0.975 | `pressFeedback`，围绕中心；只缩放绘制层。 |
| 松开/取消 | 160 ms 回到 1 | 取消按压同样恢复；禁用态不注册响应。 |
| 箭头前移 | 3 dp，80 / 160 ms | `pressArrow`，只作用于箭头图标。 |
| 底栏切换 | 180 ms | 图标缩放 0.94 → 1、颜色和字重过渡。 |
| 行囊入口 | 按压 80 / 160 ms；颜色 160 ms | 仅插画缩放 0.975、名称 `Ink` → `Cinnabar`、箭头前移 3 dp；行点击区不变。 |
| 主题展开 | 480 ms，`CubicBezierEasing(0.22, 0.61, 0.36, 1)` | 三景共享连续位置参数；宽度和恒为 1。 |
| 主题选中 | 57.5% | 其余均分；三景时为 21.25%；只有两个主题时另一个为 42.5%；只有一个时为 100%。 |
| 主题裁剪 | 收拢 50% / 72% / 82%；纵向焦点 0.50 / 0.64 / 0.60 | 横向裁剪只改变可见范围，底图保持原比例；纵向焦点用于宽高比变化。 |
| 竖排标题 | 4.7% → 6.3% 屏宽；锚点 10.75%；高度上限 80% | 字号随宽度连续变化，并受画卷高度约束；系统字体倍率最高按 1.25 倍生效。 |
| 选中印 | 220 ms 交叉切换 | 朱印和箭头互斥出现。 |
| 画卷高度 | 屏高 54% 为上限，同时不超过固定内容的剩余空间 | 正常屏完整显示；窄屏/大字号保留纵向滚动兜底。 |
| 返回/下一步 | 与普通按钮同一套 80 / 160 ms、0.975 | 主题“下一步”额外有 3 dp 箭头前移。 |

## 使用约束

- 只用同一个 `MutableInteractionSource` 和原组件已有的单个 `onClick` / `selectable`；不额外叠加点击层，不缩小触摸区。
- 缩放与位移动画只读布局/绘制阶段状态；不改写业务状态，不在动画结束回调里回写选择。
- 按钮在动画期间始终可点；不在入场、切换或按压期间延迟、重复提交业务请求。
- 禁用按钮传入 `enabled = false`，不触发按压视觉和点击。
- 无循环动画、无音效、无强震动；主题切换仅更新当前设置状态，不调用 AI 或规划接口。

## 减少动画模式

- `rememberReducedMotion()` 读取 `Settings.Global.ANIMATOR_DURATION_SCALE == 0`，用于封面三层的终态、主题宽度 `snapTo` 和内容切换的 0 时长。
- 其余使用 Compose 标准动画 API，会遵守系统 `MotionDurationScale`。系统关闭动画时直接呈现终态；降低倍率时由系统缩放时长。
- 实测 `animator_duration_scale = 0`：冷启动首帧封面题字即为终态；主题点击后 150 ms 已显示最终选中态、最终宽度、引子和信物（见 [主题开关截图](A10-5-theme/animations-off-theme-switch.png)、[冷启动关动画录屏](A10-5-theme/animations-off-coldstart.mp4)）。未单独测量 0.5 等中间倍率的逐帧时长；该路径由 Compose `MotionDurationScale` 处理。

## 页面进入与退出

- 页面级进入：一级页面 230 ms 从透明淡入并上移 8 dp；背景用 `AnimatedContent` 230 ms 交叉淡入淡出。首页首次由封面三层入场负责，返回首页时页面进入仍播放（封面层不重播）。
- 页面切换仍立即替换内容，不为整页出场动画延迟导航、返回栈或业务请求；背景交叉淡入 + 新页面淡入上移承接切换。
- 设置步骤：`SetupLeaves` 在 step 变化时让新内容 220 ms 淡入上移；顶部步骤号和“上一步”立即更新。
- 内容级退出：`AnimatedContent` + `everlogueContentSwap` 同时提供进入、退出、8 dp 上移和尺寸不裁剪；当前用于“一卷三境”的引子/信物。整页退出尚未接入。
- 行囊：`BagArt` 使用 `rememberSampledImage`（32 MiB LRU + 目标尺寸采样）并在位图就绪后 220 ms 淡入；标题与三个入口统一处理，首次解码与再次进入都更平顺。

## 性能与实测

- 动画只改变需要变化的图层：封面三层 `graphicsLayer`；按钮用 `graphicsLayer` 缩放；底栏仅图标；行囊仅插画和文字颜色。
- 主题页只在 480 ms 展开期间重组三幅标题和 Canvas；三张底图在进入页面时按 `frameWidth × frameHeight` 采样，动画帧不重新解码。按目标尺寸的回退采样使用 2 的幂次 `inSampleSize`。
- 主题展开时 A0 日志记录到连续约 16–22 ms 的动画位置更新；录屏为可变帧率，静止段帧少、动画段可到约 50 fps，因此平均帧率不代表动画段帧率。
- 320 dp 宽、字体 1.3 倍的主题页完整显示；横屏和宽屏使用 600 dp 内容最大宽度、画卷全宽、纵向滚动兜底。验证截图见 [小屏](A10-5-theme/small.png)、[横屏](A10-5-theme/landscape.png)、[横屏封面](A10-5-theme/cover-landscape.png)。
- 未在真机 TalkBack、真机录制和 0.5 倍系统动画下逐帧测量；未把动画系统扩展到所有导航和内容切换。

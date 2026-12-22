# A3 Android 开发体验

## A3.5 一键启动与体验

双击仓库内的 [tools/start-a35.cmd](../tools/start-a35.cmd)。脚本会检查模型配置与本地依赖，复用或启动回环服务，优先选择已授权真机，否则打开 A0 模拟器，再配置端口映射、安装并启动 APK。

~~~powershell
.\tools\start-a35.cmd
.\tools\start-a35.cmd -Serial emulator-5570
.\tools\start-a35.cmd -Build
.\tools\start-a35.cmd -SkipInstall
.\tools\start-a35.cmd -Stop
~~~

- 默认使用已有 Debug APK。需要从源码重建时传入 -Build，保留正在运行的 App 时传入 -SkipInstall。
- 真机连接 USB 后开启开发者选项和 USB 调试，解锁手机并在弹窗允许本机调试。重新运行脚本。多台设备可用 -Serial 指定。
- -Stop 只停止本机匹配入口的 A3 服务。重新启动可再次双击脚本。未授权或离线的设备不会被当作联调真机。
- 首页重新选主题和角色即可开新旅程。确认后的旅程会保留在“打开其他旅程存档”下，旧版记录的最近一趟会迁入列表。更早的服务端存档文件仍留在原处。
- 预告页可重新生成，序章和站间页可点击“模拟到达”，站内可在“行程”查看并调整进度。任务卡提供接受、拒绝和可用替代方案。遇到连接或模型失败时选择“重试本次操作”，进度冲突时选择“恢复最新进度”。

## 手动启动本地服务与安装

用已有的 DeepSeek 配置运行服务。仅监听本机回环地址。手机通过 USB 调试使用 adb reverse，设备无需配置密钥或加入局域网。

~~~powershell
# 在仓库根目录执行
$d = Join-Path $env:LOCALAPPDATA 'EverlogueA0'
& "$d/ab05/Scripts/python.exe" -m uvicorn backend.a3_api:app --host 127.0.0.1 --port 8001 --no-access-log
~~~

在另一个 PowerShell 窗口执行，若有多台设备则给 adb 加 -s 和序列号。

~~~powershell
# 在仓库根目录执行
$d = Join-Path $env:LOCALAPPDATA 'EverlogueA0'
$adb = "$d/sdk/platform-tools/adb.exe"
& $adb devices
& $adb reverse tcp:8001 tcp:8001
& $adb install -r .\app\build\outputs\apk\debug\app-debug.apk
& $adb shell am start -n com.everlogue.app/.MainActivity
~~~

打开后选择主题、身份、时长、模拟起点。确认预告后生成序章并进入首站。故事、任务和行程三个页签分别用于对话、提交和调整。照片及录音单独确认后才上传，定位坐标不会上传。重新打开 App 后选“继续上次旅程”恢复服务端进度。A3 会话留在用户目录 .everlogue/a3，旧版 Room 数据独立保留。开发应用允许到 127.0.0.1 的明文 HTTP，服务只开放回环，adb 是设备连接入口。

## AB 接入边界

| 领域 | A3 当前调用 | B 接入需要 |
|---|---|---|
| 路线 | 正式素材筛选与开发顺序。1～3 个站点，按内容预算估计时长 | 真实地点坐标、开放时段、有效有向边、可调用 T1 路线与停靠实例 |
| 调整 | 先预览再确认，使用 A3 会话版本屏蔽并发修改。保留已访问站和任务结果 | 正式快照、重规划候选、无解解释、确认版本和因果补偿 |
| 任务 | 保留 A1 事件和任务 ID。模型观察和审阅只更新开发记录 | 绑定正式任务实例、照片及录音本地资产、验收条件、替代规则 |
| 事实 | 游客明确选入游记后，可以被下一站的模型引用 | 由 B 的结果和正式事件赋予事实、奖励及后继状态 |
| 结局 | 从已发生的开发体验生成回顾与故事卡，正式结局 ID 为空 | 校验可达结局并由 TripService 写入正式结局 |

有可靠的示范音频后再绑定方言播放。当前支持录音转写和文字理解，不评杭州话发音。涉及设备定位、真实景区照片与现场可达性的部分需实地验证。

## 验证入口

运行后端回归：$python -m pytest backend/tests -q -W error。安卓用已有 JDK 17、SDK 35 与 Gradle 8.7 执行 :app:testDebugUnitTest 和 :app:assembleDebug。中文工作目录下本机使用 EverlogueA0/project 目录联接。

## A → B 联调交接（A2 至 A3.5）

新电脑用 Python 3.12 执行以下命令。将 backend/.env.example 复制为本机 backend/.env（已有则保留），只在服务端填写自己的 DeepSeek 配置。Android Studio 用 JDK 17 和 SDK 35 构建 Debug，先启动任意模拟器或授权 USB 真机，再运行 tools/start-a35.cmd。脚本的 -Build 仅适用于已配好 EverlogueA0 下 jdk、gradle87、gradle 缓存和指向本仓库的 project 联接的机器。

~~~powershell
py -3.12 -m venv "$env:LOCALAPPDATA\EverlogueA0\ab05"
& "$env:LOCALAPPDATA\EverlogueA0\ab05\Scripts\python.exe" -m pip install -r backend/requirements.txt -r backend/requirements-a.txt
~~~

A 维护内容引用、生成大纲、序章、NPC 对话记忆、媒体理解与故事卡。Debug 调用 backend/a3_api.py 的独立开发会话。GET /a3/catalog 选项 → POST /a3/preview 提交 theme、role、start、minutes → POST /a3/session/{token} 发送 rev 和 action。依次 confirm、arrive、chat、accept、submit、close，末尾 finish。文字用 text，照片和录音经确认后用 channel=photo 或 audio 与 encoded（Base64，原始上限 8 MiB）。409 时 GET 同一路径恢复再决定操作。令牌仅保存在本机，不进共享记录。

A4 联调顺序

1. B 提供正式坐标、开放窗口和步行矩阵。T1 返回可行站序、时间和任务实例，A 据此生成预告。调整用 adjust 预览，apply 确认后由 T2 返回修复结果和新版本。
2. B 将到站来源、任务实例 ID、媒体证据引用和判定结果写入 TripService，返回版本化快照。A 仅消费确认事实，游客授权分享的情节记忆单独传递。已有开发存档继续独立读取，不导入正式状态。
3. B 判定结局资格和 ID，A 根据快照生成回顾。联测缩时跳站、重复提交、冷启动恢复与未达成结局。以上对接待双方确认，当前真实模型处理叙事、图像与转写，路线及到站仍为开发模拟。

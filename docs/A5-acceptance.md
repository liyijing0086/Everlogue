# A5 验收 · 2026-12-26

首轮基线 05e1fb2，分支 feat/a5-core-modules。运行 tools/start-a4.cmd。A0 API 35，覆盖安装。以下均为开发体验。

| 操作 | 证据与结果 |
|---|---|
| 启动 | [三个入口](A5-home.png)，保留旧存档 |
| 无旅程听景 | [断桥资料](A5-guide.png)，[真实问答及来源](A5-answer.png)。本机无可用中文 TTS，未听验 |
| 无旅程识景 | [测试图真实分析](A5-vision.png)，无标牌不定位；手选断桥并收藏 |
| 重启 | [两项收藏](A5-keepsakes.png)仍在 |
| 任务中切换 | [剧情听景](A5-in-trip.png)，[返回后选项与草稿](A5-draft.png)，[PHOTO 返回未提交](A5-returned.png) |
| 三站 | 断桥选择伞，[清波门](A5-second.png)选择只剩一点路、暂不转达，雷峰塔保留私人创作。[回顾](A5-recap.png) |
| 重启后行迹 | [打开历史](A5-history.png)并[导出 PNG](A5-card-saved.png)。系统分享面板已打开，未发送 |
| 跨旅程 | [山水知音单站和湖上有情三站共存](A5-two-trips.png) |
| 照片授权 | [选择测试图](A5-photo-card.png)，[撤回](A5-revoked.png)后可选项消失。[再次导出](A5-card-redrawn.png)与未选照片的 PNG SHA256 相同 |
| 外部地图 | A0 无 geo 处理器，按名称跳转未离开剧情。未验证实际地图来回 |

模拟器相机按快门时无响应，关闭系统相机后相册导入可用。未经真机、重启手机、弱网、所有系统版本及正式路线验收。A4 草稿依赖进程，单次授权上传无法撤回已发请求。未覆盖所有媒体撤回、文件故障、旧版数据迁移、单卡和删除路径。部分截图来自本轮首次构建，最后一版消除识景重复预览并补充演示卡保存。覆盖安装后复验首页、问答、历史与分享。

- python -B -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -p no:cacheprovider 通过 350 项、10 个子测试，含 A3、T1、T3、40 项练习、记忆与回顾。
- Gradle --offline :app:assembleDebug :app:testDebugUnitTest 通过，53 项。A5 单测覆盖归档序列化、权限与隔离、调用版本和名称查询。界面和设备持久化通过手动驱动模拟器验证。
- python -m backend.content --mode release --json 未通过。正式地点 0/6，NPC 10/6。独立体验不代表正式判定。


## PR #23 后复测（c8f9a74）

2026-12-26 在原有 A0（emulator-5570）使用原调试签名覆盖安装，无卸载或清库。联合后端 8004，设备 8001。原有存档与本次测试记录共存。

| 场景 | 本次结果 |
|---|---|
| [首页](A5-retest-home.png) | 入景、行囊、行迹可独立访问 |
| [识景](A5-retest-vision.png) | 从相册选桥景测试图并授权识别，返回可见景物，缺标牌不定位 |
| [拾遗](A5-retest-kept.png) | 独立听景收藏南北水面，重启应用后仍有该条记录。断桥名称问答由本地 HTTP 请求复测 |
| [剧情听景](A5-retest-guide.png) / [返回](A5-retest-draft.png) | 金钗和 first-meeting 草稿保留。点击地图搜索后留在剧情，系统未找到 geo 处理器 |
| [三站回顾](A5-retest-recap.png) | 金钗、只剩一点路、暂不转达、未授权私人创作，回顾隐藏该创作 |
| [重启前已有记录](A5-retest-trips.png) / [新旅程归档后重启](A5-retest-history.png) | 断桥残雪辨金钗及原有两条记录共存 |
| [素材许可](A5-retest-eligible.png) / [撤回后导出](A5-retest-export.png) | 用本次新增的南北水面记录测试授权、选择和撤回，重开历史后该项不再可选，[相册 PNG](A5-retest-card.png) 读回为 1080 × 1440 |

- python -B -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error --tb=short -p no:cacheprovider 通过 395 项和 10 个子测试。
- Gradle :app:assembleDebug 构建成功。中文路径下 Gradle 测试进程报 ClassNotFoundException，改用 EverlogueA0/project 原目录联接执行 :app:testDebugUnitTest，66 项通过，无跳过。JUnitCore 独立复核亦通过。
- python -m backend.content --mode release --json 未通过。当前 10 条候选地点，可发布 0/6，有向步行边 0/90，任务 0/40、事件 0/40、替代 0/15、结局规则 0/12。正式路线与正式归档未验收。
- 首轮的照片授权撤回未重复，复测使用文化收藏。未实测中文朗读、地图软件往返、设备重启、真机媒体、正式动态旅程与不同系统版本。

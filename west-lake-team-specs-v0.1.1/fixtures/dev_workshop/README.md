# 开发样例：纸景与声音展台

`dev_workshop@1`，格式 `schemaVersion=1`。这是团队自编的虚构测试内容，没有对应的正式景区。地点、人物、两条普通话测试短句均不代表景区事实或方言；没有坐标和本地音频，不接入 Android 景区选择页。

| 配置 | 测试值 |
|---|---|
| 主题 | `collect_postcard` 收集明信片、`deliver_note` 转交便笺 |
| 两站 | `view_stop` / `paper_display` → `sound_stop` / `sound_display` |
| 任务 | `collect_view` PHOTO → `listen_voice` DIALECT |
| 标签 | `paper_leaf`、`paper_wave` |
| 短句 | `dev_welcome`（欢迎来看看）、`dev_farewell`（下次再见） |
| 剧本 | `collect_postcard.json`、`deliver_note.json`；每份四个组合结局 |

测试入口是根目录 `tools/acceptance/ContentAcceptance.kt`：调用 `validateSceneBundle(sceneJson, scriptsByTheme)` 后，从包内读取站点、任务、标签、短句和委托选项，不复用西湖 ID。随后用同一套 `PersistedTripService` 完成八条组合，半途及结局重建服务，读取同一行程的成果。测试中的素材可读与播毕条件属于服务替身输入，没有执行拍摄、录音或音频播放。

可在仓库根目录运行：

```powershell
.\tools\verify-arrival.ps1 -KotlinHome 'D:/IntelliJ IDEA 2026.1/plugins/Kotlin/kotlinc'
```

成功时出现 `PASS: dev_workshop@1, 8 reusable routes...`。此用例证明格式 1 的“照片 → 短句”两站核心流程可复用，不证明任意站数、其他任务类型、地图、第二景区页面或音频资源已支持。

使用说明：文本作为本仓库开发样例随代码审阅，没有外部照片、录音或文化资料素材。本仓库尚无统一对外发布许可，团队内部测试用途不等同于对外分发授权。

# 代码修改日志

## 2026-11-28 · B 分支首项两站剧情流程

### 修改

- 新增 `app/src/main/kotlin/everlogue/trip/ArrivalModels.kt`，定义本地到站与照片任务所需的数据类型。
- 新增 `LocalArrivalScript.kt`，读取并校验西湖场景与两份备用剧本，按第一站景物标签选择清河坊对白。
- 新增 `LocalPhotoTrip.kt`，处理到站、照片任务提交、重复命令与状态推进。
- 新增 `tools/acceptance/ArrivalAcceptance.kt` 和 `tools/verify-arrival.ps1`，提供离线验收入口。

### 验证

- 在 B 分支运行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify-arrival.ps1`。
- 结果为 `PASS: 4 fixture routes, arrival and task guards, replay, and ambiguous branches`。故人重逢与江湖送信两个主题分别在 `willow`、`water` 标签下输出预期对白。
- 验证覆盖提前到站、重复上报、无效素材和标签、已提交结果覆盖、重复分支配置。

### 当前范围

本次为可独立验证的本地 Kotlin 流程，尚未接入 Android 页面、Room 数据库和在线模型。

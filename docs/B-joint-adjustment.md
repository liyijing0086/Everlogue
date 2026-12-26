# P4.5 联合接口与离线验收

2026-12-27 · B 3b49dfc · 工具验收通过，T3 待在线联调。

## 本地单旅程入口

联合 Python 环境安装两份 requirements，在根目录运行 `python -X utf8 -m uvicorn backend.joint_api:app --host 127.0.0.1 --port 8001`。沿用 [P3.4](B-replan-api.md) 可信记录配置。仅将服务绑定到受控的单旅程环境。模型配置见 backend/.env.example。每次预览以当前已确认记录和 PlanSource 为准，工具前后、返回前检查同版内容指纹与记录。已有 /plan、/replan、/a4/outline 和练习入口沿用原契约。

`POST /a4/v2/adjust` 接收 text、base。客户端只提交用户原话与从已确认行程读取的完整版本。下列可复制输入对应 [P3.4 样例](../backend/tests/fixtures/p34/exchange.json)。需按 test_replan_api.context 装配临时合成包和服务端记录。

```json
{
  "text": "我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事。",
  "base": {
    "schemaVersion": "p0.4-draft",
    "scenePackId": "fixture_lake",
    "scenePackVersion": 1,
    "tripId": "repair-demo",
    "planVersion": 2,
    "stateVersion": 7
  }
}
```

- 默认规则只识别任务卡和周清单中的两句固定表达。开启 EVERLOGUE_ADJUST_ONLINE=1 时调用 A 的 Chat 意图解析，发送输入文字。仅在用户授权且已配置模型时启用。模型最多两次，禁用内部叠加重试。两次失败时仅对命中固定句且预算允许的输入采用规则。其余询问游客，原行程保留。
- A 的 demo.run 执行主管、行程、剧情、内容与角色节点。当前站已到达时从后续未到访站选目标。B 调用 normalize、analyze_gaps、P4.4 review、真实 T2 和独立复核。正式包从同目录 Catalogue.knowledge 取核验资料。测试包按 places 中的资料过滤。当前对话为受控短句。正式多轮模型对白待验。
- 200 返回 trace、candidate、requiresConfirmation、dialogue 和 culture。调度端保存完整 candidate，展示 preview、时差和获准的对白与文化内容。预计事实仅供校验。拒绝直接丢弃。确认走 [P4.3 本地接口](../B-to-A-handoff.md)，同一命令 ID 和完整原候选重试。旧两站按此前入口回放。
- 422 为非法结构，409 包括版本变化、意图不清或无合法修复。503 为可信源未就绪或数据异常，504 为工具超时。失败时无候选。A 调度层遇工具超时最多重试一次。可经服务端依赖 proposal_editor 注入 A 的提案编辑器，输入授权参数及上次反馈，返回 P4.4 JSON。每次工具调用只允许一次纠正。缺省直接从可信约束求解。

## 调用证据

运行 `python -X utf8 -m pytest backend/tests/test_adjustment.py -q -s -W error`，查看 P45 行。关联号与候选号每次更新。一次实测关联号为 `71b2ef44e72241d9a247f7d0ee14c7d3`，候选为 `repair_316756ac14194563a1a800eb10d8ea70`。仅记录匿名测试标识和工具摘要。

| 环节 | 输入与实测 |
|---|---|
| 解析 | fixture_lake@1，版本 (2,7)，当前 s1，下一站 s2。跳 s2，剩余 30 分钟，拒绝任务为空 |
| 反馈与修正 | 初稿附 citedFactIds=["heard"]。程序拒绝 EVIDENCE_REQUIRED，允许 removeCitation。测试编辑器移除引用，同版重提 VALID。重复虚构两次即停止 |
| 缺口与候选 | 4 处冲突，REBIND 和 SUBSTITUTE。p1、p3 共 27 分钟，原余程 32 分钟。听闻仅作预计，未授权亲见。可信文件字节一致，写入 0 |
| 本地确认 | Python 对照 P3.4 样例的版本、站序、任务与事件及结局。Android ConfirmationTest 独立读取该固定样例，26 分钟预算拒绝，30 分钟授权后 (2,7) 到 (3,8)，同命令重复仍一条变更。历史事实 seen、trusted 保留。后端与客户端分段验证 |

真实模型专项仅在启用在线开关且有授权的环境运行 `python -X utf8 -m pytest backend/tests/test_adjustment.py -k live_intent_only -q`，成功要求 intentSource=model。当前离线签收范围包括真实调度图、测试传输、合成内容与真实求解，真机链路及正式数据另验。

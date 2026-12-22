# P2.4 初始规划接口与 A 端验收

2026-12-22 · B2-8、AB2 · 只读 POST /plan。入口见 [FastAPI](../backend/api/plan.py)，算法见 [P2.3](B-joint-planner.md)。

## 两种复现方式

仓库根安装 [后端依赖](../backend/README.md) 后执行以下命令。第一条会在 127.0.0.1 随机端口临时启动 Uvicorn，读取当前库，再切换到临时合成库调用同一接口并自动关闭服务。第二条运行 ASGI 契约与失败用例。

```powershell
python -X utf8 -m pytest backend/tests/plan_http_smoke.py -q -s -W error
python -X utf8 -m pytest backend/tests/test_plan_api.py -q -W error
```

预期分别通过 1 项和 8 项。输出 exchange 含请求、服务响应和 A 的读取结果，见[一次实测记录](../backend/tests/fixtures/p24/exchange.json)。proposalId 每次新建。合成包 fixture_lake 仅在测试进程注入，不能直接向默认服务发送合成请求。测试用真实 CP-SAT 和 RouteChecker，未使用 MockB 或在线模型。

要单独验证默认库，可在两个终端分别执行以下命令。

```powershell
python -m uvicorn backend.main:app --host 127.0.0.1 --port 8000
```

```powershell
curl.exe -i -H "Content-Type: application/json" --data-binary "@backend/tests/fixtures/p24/request.json" http://127.0.0.1:8000/plan
```

[默认请求](../backend/tests/fixtures/p24/request.json) 使用 AB0 的临时包标识 demo_west_lake / 1，地点取自 stations，仅作内容接入探测。正式包冻结后由服务端 plan_source 和调用端同步切换。当前 places、机器事件和结局规则均为 0，预计返回 503 DATA_NOT_READY。健康检查正常不表示内容已可求解。

## 调用边界

1. A 用 [planning.py](../backend/agents/adapters/planning.py) 的 initial 和 tool_request 建请求。HTTP 只发 `tool.arguments.model_dump(mode="json")`，即严格的 PlanRequest 单对象。首次 planVersion、stateVersion 均为 0。必须携带 ISO 8601 带时区的 startTime。客户端不能指定文件、搜索参数或初始证据。
2. B 核对包和版本，按主题、身份加载 P1 数据并建立双图，搜索第一名，复核路线后再验证完整提案。默认搜索 5 秒，单线程、种子 42。诊断仅使用原搜索余量，内容加载不计入搜索时限。单次调用不会推进版本、授予事实或写入行程。
3. 成功返回 CandidateResult。candidate 的 base、remainingRoute、endingId、projectedFactIds、reason 供内部使用。新增可选 details，含求解状态、故事、按站耗时、终点接驳、事件证据、结局条件和评分分项。无 details 的旧样例仍可读取，序列化时省略缺省字段。使用旧版严格模型的独立客户端先同步 backend/models/planning.py。
4. 对 200 和业务失败，将响应原文交 A 的 check，传入本地版本和可信许可函数。许可函数用当前请求、可信内容和 RouteChecker.check_proposal 校验，不能无条件放行。服务故障先由传输层处理。只将 Exchange.preview 传给游客。实际调用见 [test_live_exchange](../backend/tests/plan_http_smoke.py)。演示编排中的 demo_policy 绑定旧样例，不能用于授权新候选。
5. 游客确认和本地提交仍由 TripService 负责。此卡未新增写接口或 /replan，未修改 Android 状态机、数据库及历史行程。

## 响应速查

| HTTP | 返回 | 调用方行为 |
|---|---|---|
| 200 | candidate，details.status 为 OPTIMAL 或 FEASIBLE | 后者仅证可行。按 base 和许可策略核对后预览 |
| 400 / 422 | error.code 为 INVALID_REFERENCE | 分别核对请求格式和具体引用字段 |
| 409 | STALE_VERSION | 重新读取版本 |
| 409 | BUDGET_EXCEEDED | 原预算已证无解，单独放宽预算后找到可行解。提示用时为可行样例，未证明最短 |
| 409 | CAUSAL_GAP | 原条件下已证无解，未单独证实预算原因。按提示核对身份、事件、开放与交通约束 |
| 504 | TIMEOUT | 限时未得解，允许有限重试。不能据此判定无解 |
| 503 / 500 | 服务级 status、message | DATA_NOT_READY、DATA_ERROR 或 MODEL_INVALID。不可送入候选解析或视作用户无解 |

业务失败遵循 Failure.error 的五个 AB0 码，只有 TIMEOUT 可同输入重试。服务故障独立返回，不向调用方暴露异常、输入正文或本地路径。

## 实测范围

- 西湖库按同一请求测试 120 分钟、30 分钟、换 scholar 和 1 分钟，均为 503 DATA_NOT_READY。待正式地点、机器规则和主案例冻结后重跑。
- 合成库预算 35 分钟用时 33，27 分钟用时 27，26 分钟返回 409 BUDGET_EXCEEDED。限制身份可只去除可选事件，也可导致 409 CAUSAL_GAP。极小搜索时限返回 504 TIMEOUT。500 故障分支用替身注入。
- 本机 HTTP 成功样本中，两站分别耗至第 12 和第 24 分钟，末站到终点再走 3 分钟。A 的真实适配器读取原文，得到需确认的两站 27 分钟预览。尚未验证正式库成功响应、A 的完整 LangGraph 编排、线上部署、手机或实地导航。

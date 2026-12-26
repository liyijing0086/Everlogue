# P3.4 只读重规划与可恢复性

2026-12-26 · B3-8、B3-9 · [接口](../backend/api/replan.py) · [实测交换](../backend/tests/fixtures/p34/exchange.json) · [模拟记录](../backend/tests/fixtures/p34/simulation.json)

## 复现与输入

仓库根运行 `python -X utf8 -m pytest backend/tests/test_replan_api.py -q -s -W error`，预期 5 项通过。测试在临时目录生成七表和可信记录，使用 HTTPX ASGI 调用真实 CP-SAT。EXCHANGE 行为跳站加缩时的请求与原始响应，RECORD 行为成对模拟。每次预览的新 ID 可能不同。未调用在线模型。

backend.main 和 backend.joint_api 均注册 POST /replan。发送样例中的 request 对象，不能把整个交换文件当作请求。需两处带时区时间，分别为 snapshot.request.startTime 和 currentTime。首次 /plan 预览不能直接作为已确认快照。

本地单旅程读取器按服务端环境变量 EVERLOGUE_REPAIR_CONTEXT 指向的 UTF-8 JSON 读取 RepairContext。仅供本机联调。state 为 P3.1 CommittedState，包含真实 snapshot、已验收 results、consequencesByChoice、currentPlaceId、currentTime 和扰动前 remainingMinutes。另有原 endingId、consequenceRules。具体构造见 [测试 context](../backend/tests/test_replan_api.py)。只允许服务端选择路径和内容包，已有记录须与 PlanSource 的包 ID、版本和已确认旅程一致。真实记录不要入库。默认未配置返回 503 DATA_NOT_READY。测试包仅在测试进程注入，正式库尚不能照搬样例求解。

## 调用和交接

1. 使用 A 的 replan、tool_request 构建请求，HTTP 只发 arguments。按实例提交 refusedTaskInstanceIds，按站提交 skipStopIds。remainingMinutes 从当前观测起算。
2. 客户端先处理服务故障。500 为模型异常，503 为可信记录或内容不可用。400 为报文错误，422 为错误引用或快照与观测不一致，409 STALE_VERSION 要刷新。409 CAUSAL_GAP 表示在固定结局、后果、时间与替代域内无解，附调整方向，未证明某个放宽条件一定有效。504 TIMEOUT 可有限重试。
3. 成功按 CandidateResult 解析。candidate.base 为预览依据，repair.before 为原未完成部分，remainingRoute 为候选，repair.changes 标注重绑、移址和替代来源及授权条件，droppedTaskInstanceIds 为不再执行的来源。preservedConsequences、projectedFactIds 和 endingId 仅用于内部核验。stops、endWalkMinutes 和 costs 核算时间与变更，deltaMinutes 等于新余程减原余程，原余程不能重放时为空。成本相对已排除明确跳站和拒绝的基准计算，详见 [排序定义](B-repair-solver.md)。
4. A 用 check 核对版本、引用与可信许可策略，只展示 Exchange.preview 中的 summary、placeIdsInOrder、totalMinutes、requiresConfirmation。按本地目录映射地点名。拒绝即丢弃。重复预览不推进版本，不写入事实。仅剩接驳时 terminalOnly 为真，remainingRoute 中唯一的无任务终点是展示标记，不额外计算驻留。已在终点允许 0 分钟。
5. 新增的 candidate.repair 可选，旧提案仍可解析，独立严格客户端先同步 backend/models/planning.py。正式提交、幂等和真实 TripService 读取留待后续阶段。当前无写接口。

## 同批扰动模拟

[simulate](../backend/repair/simulation.py) 接受具有相同经历的候选和同一组目标 ID。以 P3.1 样本和 P3.3 规则为基础，复制同一个未完成方案，只把 s2 的 item_3 从允许证词替代的 photo 模板换为无此替代规则的 inspect 模板，其他条件一致。固定种子 42，单线程，每次搜索 5 秒。表中为复核后分钟数。

| 扰动 | photo | inspect |
|---|---:|---:|
| 跳过 s2，55 分钟 | 27 | 无解 |
| 拒绝 item_3，55 分钟 | 27 | 无解 |
| 仅缩时至 30 分钟 | 25 | 25 |
| 跳过 s2 并缩时至 30 分钟 | 27 | 无解 |
| 成功数 / 总数 | 4/4 | 1/4 |
| 超时 | 0 | 0 |

成功要求保留全部必要后果、原结局并通过重放。分母包含超时。单独极短时限测试每组 4 次均未得解，单列超时，不计作证实无解。上述比例仅描述这批合成场景，不用于默认排序，也不能外推真实游客成功率。

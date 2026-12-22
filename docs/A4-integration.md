# A4 联合预览与 A → B 交接

基线 7078c5f，A4-1 至 A4-4。只读，不生成正式旅程，不推进版本，不写奖励。

## 在 Windows 运行

1. 按 [后端说明](../backend/README.md) 安装双方依赖，沿用 A3.5 本机 EverlogueA0 工具目录和 SDK。首次从旧 APK 升级请执行 `.\tools\start-a4.cmd -Build`。以后双击 `tools/start-a4.cmd`。多设备传 `-Serial emulator-5570`。启动重开应用，保留存档，先完成正在进行的操作。
2. 选「正式 T1 预览」，选主题、身份、时长、起点、终点。杭州时间留空取当前时间，偏好可省略。点击「预览联合路线」。正式库未就绪时显示原因。成功只显示站序和含终点接驳的总分钟数，不能在此确认或领奖。
3. A4 使用 backend.joint_api:app 和本机 127.0.0.1:8004，设备端 8001 通过 adb reverse 指向 8004。服务检查 /health、/a3/catalog 及 t1Available。日志在 %LOCALAPPDATA%\EverlogueA0\a4-logs。停止用 `.\tools\start-a4.cmd -Stop`，不停止 A3.5。
4. A3.5 旧脚本仍使用 8001 → 8001，backend.a3_api:app。重新运行旧脚本切回，或在联合版显式选择「A3.5 开发演示」。两服务共用原存档目录，避免两个客户端同时操作同一演示会话。A3 演示调用在线模型仍需原有服务端密钥，T1 自身不需要。
5. 手动仅启动后端可运行 `python -m uvicorn backend.joint_api:app --host 127.0.0.1 --port 8004`。不要公开此开发服务。B 的 /plan 是内部调试接口，含完整候选，不向游客转发或对公网暴露。上线需在网关隔离内部路由。

## 数据流

Android A3Screen → A3ViewModel → POST /a4/preview → Selection → initial → tool_request → B 的 plan 共享处理函数 → CP-SAT → B 独立复核 → A check 与可信 RouteChecker 再核 → Skeleton → 公开预览。正式流程不调用 journey_plan。测试包仅由测试服务端注入，标识 SYNTHETIC。前端不能传入包、求解参数、版本或事实。

请求示例（站序不由请求决定）

```json
{"theme":"romance","role":"scholar","start":"duanqiao","end":"qingbo_gate","minutes":90,"startTime":"2026-12-23T09:00:00+08:00","preferences":[]}
```

主题、身份、起终点采用稳定 ID，驻点不按名称猜测地理地点。服务端读取 plan_source 的包名和版本，沿用 p0.4-draft，生成 tripId，初始版本 0/0。当前包配置 demo_west_lake / 1 是 B 的暂用标识。预览不会生成可操作存档。A4-5 应在服务端持有并重核同一候选，不能由客户端重建内部字段。

Skeleton.request 保存请求和时间预算，proposal 保存原始编号、base、remainingRoute、preview、预计事实、结局、求解证据和接驳。chapters() 按站序绑定时长、原任务实例与事件证据，保留同站多任务。预计事实不等于已获得事实。public() 仅输出 source、placeIdsInOrder 和 totalMinutes。成功预览不展示模型文本或内部字段。

- INVALID_REFERENCE 核对选择，未知驻点与未核验驻点分开处理。STALE_VERSION 需刷新状态。
- BUDGET_EXCEEDED 提示增加时间，CAUSAL_GAP 提示修改行程条件。TIMEOUT 最多再试一次，沿用同一请求。
- DATA_NOT_READY 表示缺少正式内容，DATA_ERROR 表示读取异常，MODEL_INVALID 表示求解复核失败。NETWORK_ERROR、INVALID_RESPONSE 拒绝采用。网络传输异常在设备提示重试。均不自动切换演示。
- /replan 尚未注册。开发演示中的行程调整不作为 T2 验收。

## 验收与重建

```powershell
python -B -m backend.agents.a4_mapping
python -B -m backend.services.knowledge.check_content
python -B -m backend.content --mode release --json
python -B -X utf8 -m pytest backend/tests backend/tests/plan_http_smoke.py -q -W error
python -B -X utf8 -m pytest backend/tests/agents/test_a4.py -s -q
```

[逐项映射](A4-content-mapping.md) 和 [机器报告](A4-content-mapping.json) 由第一条命令生成。JSON 的 events.paths 逐个列出主题、故事、地点、任务和有效身份。静态可达仅指内容关联。正式可达还需 B 的事实、通行方向、时段和时间预算验证。测试临时包的两站 p1、p4 和 27 分钟仅为求解回归基准，不能用于西湖推荐。

## A 给 B 的首批数据清单

|候选驻点与 NPC|内容关联|缺口及处理|
|---|---|---|
|duanqiao / xiao_qing|event_token → task_token，CLUE|需约定传说摘记与辨别证据，不把推测当物主事实|
|qingbo_gate / xu_xian|event_trust → task_trust，DIALECT_TEXT，hz_close|文本理解与录音结果类型不同。先约定口语理解与是否转达两个结果，不以方言推算抵达时间|
|leifeng_pagoda / bai_suzhen|event_wish → task_wish，WRITE|需区分私人愿望和同意公开，不跨站传播未授权内容|

三组均可供 romance / scholar / bridge_meeting 做内容联调。当前均为 CONTENT_ONLY，taskLinks.adjudication 与事件 logicStatus 均为 AWAITING_B。公共任务模板与组件当前只接受 PHOTO 和 DIALECT。A 提供内容指引、证据样本与公开范围，AB 先统一结果类型，B 再扩展校验或双方选择已有兼容任务。不能直接改标签。task_silhouette 虽位于雷峰塔，关联的是其他故事，不能直接替换 task_wish。

1. B 在 places.json 核验入口、经纬度、坐标系、触发半径、来源、开放窗口、visitMinutes、cultureNotes 和 walkEdges。候选三地需核验六个有向组合，含终点接驳，未知不能按零分钟。A 保留 10 个驻点，AB 按核验情况选择 6～8 个进入正式包，其他仅留内容层。现有摄影任务还引用 long_bridge、sudi、leifeng_pagoda。若部分未入选，需同步处理正式引用和素材数量要求。6 个正式地点需 30 条有向边，8 个需 56 条。小案例不代表发布达标。
2. B 在 tasks.json 补 completion、resultType、estimatedMinutes、允许的标签或方言 ID 和适用地点。A 核对 taskLinks 角色交集、素材与拒绝反馈。B 在 stories.json 内补 facts、initialFactIds、events、endingRules。事件逐项需要 roleIds、requiresAny、producesFactIds、excludesEventIds 和地点、任务绑定。跨故事复用事件时先约定唯一机器 ID 与映射，避免覆盖。当前 event_trust、event_wish 均关联多个母题。
3. bridge_meeting 中 romance 可用的结局原型为 umbrella、lake_message、brief_love。B 需给出有证据支持的 endingRules.requiresAny。A 核实可公开的文化含义和事实来源。未完成的委托不能作为成功事实。
4. T2 前先约定拒绝、跳站后能保留的事实与可替代路径。按任务有向 substitutions 逐条校验前置、证据和替代效果，亲见、听闻和选择不能自动互换。缺必要证据应报告不可达。保留版本及任务实例 ID，正式写入归 TripService。
5. 发布门槛还包括 60 条嵌入地点的文化资料、40 个可用任务、30 条事实、40 个事件、15 条替代和 12 条结局规则。A 的独立文本表不能直接计入 B 的机器规则。8 条方言自带 4 个外部链接，现有方言规范允许不进入来源表，A 后续可统一登记。

## 后续顺序建议

A4-5 用通过校验的骨架驱动个性化大纲。A4-6 接正式确认和版本快照。A4-7 接任务证据与判定。A4-8 等待 B 的 T2 再接跳站及缩时。A4-9 从正式事实和结局生成回顾。A4-10 在正式可解数据上完成真机、恢复及跨站联测。阶段顺序供 AB 协商。

## 本次结果

- A 侧引用检查未发现断链，发布检查未通过。B 当前正式可规划地点、事件和结局规则均为 0。
- 真实 HTTP 合成结果为 p1 → p4，三项任务，27 分钟，含 3 分钟终点步行。只使用注入测试包，未改西湖库。
- 回归覆盖后端 301 项及 10 个子测试。Android 通过 JUnitCore 直接运行编译后的 13 个测试类，45 项通过。Gradle 测试进程加载 GradleWorkerMain 失败，不能记作 Gradle 测试任务通过。
- 联合服务手动启动后，A4 脚本复用服务并完成 A0 覆盖安装和端口映射。实测 [正式库缺口提示](A4-emulator.png)，未验证从零冷启、真机、正式数据成功页或在线模型。启动时的健康接口 model_available 固定为 false，不能据此判断 A3 模型密钥状态。

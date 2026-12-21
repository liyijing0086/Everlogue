# A0 智能体设计（待 B 确认）

**历史 A0 记录**　以下为 958a357 时点的设计、样例或实测。当前契约、复签结论及复现命令请看 [A0.5 复签](../AB0-A-review.md)、[新报文](interfaces.json) 和 [新轨迹](demo.json)。历史模型日志不代表新输入实测。

```mermaid
flowchart LR
  UI[Android ViewModel] --> API[B FastAPI]
  API --> S[Supervisor]
  S --> I[Itinerary]
  I -->|初始需求| P[B T1]
  I -->|途中变更| D[Story Director]
  D --> R[B T2]
  R --> V[程序校验]
  P --> V
  V -->|冲突和位置| S
  V -->|通过| C[Culture]
  C --> N[Character]
  N --> A[提案预览]
  A --> UI
  UI -->|确认命令| T[TripService]
  T --> DB[(Room)]
  T -->|新快照| UI
```

图为目标边界。当前 backend/agents/demo.py 只跑途中分支，读入合成快照。Supervisor 的 supervise/review 分别负责入口与回收。五个角色是具名职责节点，仅 --live 的意图解析访问模型。默认规则只覆盖示例句型，不能泛化到任意旅游请求。B 调用由注入的 RepairTool 实现，只有 MockB，未连 FastAPI。

|角色|输入 → 输出|允许工具与权限|
|---|---|---|
|Supervisor|原话、快照、反馈 → 意图、分派、预览或提示|脱敏解析、读快照、检查版本和重试上限；不写进度|
|Itinerary|意图、地点、原预算、换站偏好 → PlanningRequest|初始可请求 T1；示例把排除站与预算交导演，不做求解|
|Story Director|需求、信任选择、已有事实、缺口 → RepairRequest|只读 T2 候选；仅本示例疑点允许询问，不把证词当目击|
|Culture|当前地点 → 有来源的原文或空|本地 places.json；只取 VERIFIED、有 HTTPS 出处和允许 kind 的条目，人工需核对原文与来源，传说明确标注。未联网考据|
|Character|身份、在场 NPC 可见事实和选择 → NPCDialogue|只读当前投影，示例以白素贞温和口吻回应许仙，缺事实或身份不符则静默；不暴露未来条件或工具|

```mermaid
sequenceDiagram
 participant U as 游客
 participant A as Android
 participant S as Supervisor
 participant D as 行程与导演
 participant B as B 工具
 participant T as TripService
 U->>A: 缩时并跳站
 A->>S: 原话和快照版本
 S->>D: 60 分钟并续篇
 D->>B: 排除 s2
 B-->>S: CAUSAL_GAP
 S->>D: 最多退回一次
 D->>B: 请求允许的证词
 B-->>S: 候选或失败
 S-->>A: 校验后预览或提示调整
 alt 拒绝或仅预览
 A-->>U: 保持原行程
 else 确认
 U->>A: 接受
 A->>T: commandId 和提案及双版本
 T->>T: 核对版本、权限、约束和幂等
 T-->>A: 原子写入后新快照或过期错误
 end
```

接入时 UI 只读 observeTrip。提案生成后与当前快照再比版本，确认后由 TripService 再查；过期、地点关闭或新操作均需丢弃旧预览重算。断网仅显示原缓存，工具超时不推断无解。未实现确认、拒绝、存档或真实工具端点。拒绝时调用方丢弃草案，不发命令。

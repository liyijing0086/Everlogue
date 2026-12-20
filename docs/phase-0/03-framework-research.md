# T3 技术选型与依据 · 2026-12-20

采用 Python 3.14.15、LangGraph 1.3.5、Pydantic 2.14.4 与可替换 Chat Completions 适配器。选择依据是同一条可观察图可分别执行确定性回归和真实中文解析，并能在一次退回后终止。其余两个项目仅阅读上游，不引入代码、数据库或前端。维护日期是查询时的仓库 pushed_at，不代表长期支持承诺。

|维度|LangGraph|WAygent|TRPG_Agent|
|---|---|---|---|
|上游与维护|[官方仓库](https://github.com/langchain-ai/langgraph)、[PyPI 发布](https://pypi.org/project/langgraph/)，MIT，持续发布|[sagiri942/WAygent](https://github.com/sagiri942/WAygent)，MIT，2026-10-18|[qigangc/TRPG_Agent](https://github.com/qigangc/TRPG_Agent)，MIT，2026-06-23，个人单人跑团项目|
|环境与依赖|当前 Python ≥3.11，langchain-core、checkpoint、SDK，实装见 requirements-a.txt|[Dockerfile](https://github.com/sagiri942/WAygent/blob/main/Dockerfile) Python 3.13.2，Compose、React、MySQL；[运行锁](https://github.com/sagiri942/WAygent/blob/main/requirements.runtime.lock.txt) FastAPI 0.142.2、LangGraph 1.2.12、Pydantic 2.13.5|[依赖表](https://github.com/qigangc/TRPG_Agent/blob/main/requirements.txt) 未声明 Python 下限，FastAPI ≥0.115、Uvicorn、Jinja2、zhipuai、langchain-openai，main.py 本地 Web|
|调度、状态和工具|[图 API](https://docs.langchain.com/oss/python/langgraph/graph-api) 节点返回部分更新，边和条件分支调度，reducer 合并，可配置检查点与工具节点|app/chat 主 ReAct 代理收集偏好并受控提交，规划图检索天气地点、生成候选、优化和交通复核，任务事件 SSE 回放，MySQL 检查点|app.py 接收自由输入，game_engine.py 按回合组织上下文和检定，llm_client.py 生成，SSE 回传；单主持人，无五代理调度依据|
|记忆、剧情和输出|可承载会话状态、类型化输入输出，角色可见性与叙事规则需业务实现|画像、旧对话压缩、长期旅行偏好和行程版本；结构化需求与工具结果由程序质检，未确认 NPC 隔离或叙事因果支持|worlds 与 rules 提供背景规则，角色属性、消息和 JSON 存档维持连续性，先叙述再通过结构化 GameAction 表达检定、经验和快捷行动|
|采用范围与风险|直接用 StateGraph/条件边，独立校验输出；检查点不能代替 Room，避免无限循环|参考需求补全、版本与错误反馈；整套搬入会重复 B 求解和服务，锁版本也不同|参考自由行动与结构化判定分离；叙事先于验证易剧透，未证实逐 NPC 知识隔离，不能用模型文字写进度|

## 从跑团到实地导览

[上游流程与存档](https://github.com/qigangc/TRPG_Agent#readme)中，玩家可自由输入或使用快捷建议，主持人根据世界和历史叙述，程序执行 d20 检定。可迁移的是“行动意图 → 结构化请求 → 程序结算”。实地到站和媒体完成须有真实事件。世界状态取 TripService 快照，NPC 仅见已发生且其有权知道的事实交集。传闻不能当作目击，选择后果不能被新叙述覆盖。把尚未确认的后续事件留在候选中。

本项目自主部分是按约束位置退回导演、保持选择和事实边界、拒绝过期结果及游客确认流程的设计与样例。框架调度、第三方模式与 B 端 T1/T2 各自独立。当前只运行 LangGraph，未运行两个参考系统，也未证明多代理优于单代理。后续固定模型、预算、扰动集，比较冲突解决率、错误提交率、延迟和成本。

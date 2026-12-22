# Everlogue 本地后端

只读 POST /plan 已注册。[P2.4 调用示例与响应](../docs/B-plan-api.md) 包含本机 Uvicorn 测试和 A 适配器读取记录。默认库尚缺正式地点和剧情规则。

P2.3 初始联合规划可用 `python -X utf8 -m backend.planner.solver --help` 查看参数。合成库复现、评分和状态见 [联合规划算法与实验](../docs/B-joint-planner.md)。

运行 `.\.venv\Scripts\python.exe -X utf8 -m backend.content.task_check` 查看七表统计、任务与替代关系、引用和未支持组件清单。发布检查追加 `--mode release`。见 [P1.4 规则和验收口径](../docs/B-task-rules.md)。

P1.3 可用 `.\.venv\Scripts\python.exe -X utf8 -m backend.content.story_check --root backend/tests/fixtures/p13` 查看合成样例的因果路径。省略 --root 及其参数时只读正式 stories.json。详见[事实字典与结局检查](../docs/B-causality.md)。

从仓库根目录运行以下 PowerShell 命令。已验证 Windows、CPython 3.12.7。requirements.txt 固定服务和测试依赖，包含 FastAPI、Pydantic、Uvicorn、HTTPX 和 pytest。无需激活环境或设置模型密钥。

## 首次安装

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install --only-binary=:all: -r backend/requirements.txt
.\.venv\Scripts\python.exe -m pip check
```

## 启动和检查

```powershell
.\.venv\Scripts\python.exe -m uvicorn backend.main:app
```

默认监听本机 127.0.0.1 的 8000 端口，按 Ctrl+C 停止。若端口占用，启动前执行 `$env:UVICORN_PORT='18082'`，并同步修改请求地址。[配置示例](.env.example) 展示可设置的进程环境变量，服务不会自动加载该文件。

在另一个终端执行以下命令。

```powershell
Invoke-RestMethod http://127.0.0.1:8000/health
(Invoke-RestMethod http://127.0.0.1:8000/openapi.json).paths.'/health'.get
.\.venv\Scripts\python.exe -m pytest backend/tests --ignore=backend/tests/agents -q -W error
```

GET /health 返回 HTTP 200 和 `{"status":"ok","model_available":false}`。status 仅表示本服务可响应。当前没有注册模型，即使本机有密钥也返回 false。OpenAPI 应包含 GET /health 的 HealthResponse 定义，交互文档位于 /docs。

上方命令运行 B 的测试。联合回归可在单独的 Python 3.12 环境中执行 `python -m pip install -r backend/requirements.txt -r backend/requirements-a.txt` 后运行 `python -m pytest backend/tests -q -W error`。

读取七份 JSON 并输出缺口可用 `.\.venv\Scripts\python.exe -X utf8 -m backend.content`。发布检查追加 `--mode release --json`。详见 [P1.1 使用说明](../docs/B-content-checks.md)。

调研阶段可单独传入 `--candidates <候选清单路径>`，只统计候选，不计入正式景点或步行边目标。

只检查地点并生成有向步行矩阵、覆盖率和复核清单时运行 `.\.venv\Scripts\python.exe -X utf8 -m backend.content.matrix`。发布检查追加 `--mode release`。参见 [P1.2 地理字段和使用说明](../docs/B-geography.md)。

[P0.4 规划契约与试读命令](../docs/B-planning-contract.md) 使用本地 JSON 样例。服务尚未注册 /plan 和 /replan。

已有 P0.2 环境请重跑上方 pip install 和 pip check。单独查看路径、状态和耗时可运行 `.\.venv\Scripts\python.exe -m pytest backend/tests/test_solver_smoke.py -q -s -W error`。见[选型与手算对照](../docs/B-solver-selection.md)。

应用入口为 backend/main.py，路由在 api/，响应模型在 models/，请求测试在 tests/。本阶段仅提供本机检查入口，未接入算法、Android 或在线模型。

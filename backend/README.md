# Everlogue 本地后端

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
.\.venv\Scripts\python.exe -m pytest backend/tests -q -W error
```

GET /health 返回 HTTP 200 和 `{"status":"ok","model_available":false}`。status 仅表示本服务可响应。当前没有注册模型，即使本机有密钥也返回 false。OpenAPI 应包含 GET /health 的 HealthResponse 定义，交互文档位于 /docs。全套测试应显示 22 passed，包含 2 项 HTTP、5 项图及求解器和 15 项规划契约测试。

[P0.4 规划契约与试读命令](../docs/B-planning-contract.md) 使用本地 JSON 样例。服务尚未注册 /plan 和 /replan。

已有 P0.2 环境请重跑上方 pip install 和 pip check。单独查看路径、状态和耗时可运行 `.\.venv\Scripts\python.exe -m pytest backend/tests/test_solver_smoke.py -q -s -W error`。见[选型与手算对照](../docs/B-solver-selection.md)。

应用入口为 backend/main.py，路由在 api/，响应模型在 models/，请求测试在 tests/。本阶段仅提供本机检查入口，未接入算法、Android 或在线模型。

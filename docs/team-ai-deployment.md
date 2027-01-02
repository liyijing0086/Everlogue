# 让队友安装后直接使用 AI

## 结论

APK 不能直接调用 DeepSeek 并携带模型密钥：密钥会被反编译提取，也无法限制额度。
正确结构是：

```text
队友手机 APK  →  HTTPS 团队服务器  →  DeepSeek
                      ↑
              .env 里的模型密钥只在这里
```

现在 App 已有“云端服务器 + 团队访问码”连接能力；后端新增了访问码校验，APK 支持在构建时预置服务器地址和访问码。这样新队友安装后不需要填写服务器，也不需要填写模型密钥。

## 1. 准备团队服务器

### 方式 A：自己的电脑 + HTTPS 隧道（最快做内测）

1. 在服务端 `backend/.env` 配置模型密钥，并设置一个 32–128 位的随机团队访问码：

```env
LLM_API_KEY=...
LLM_BASE_URL=https://api.deepseek.com
LLM_MODEL=deepseek-flash
EVERLOGUE_TEAM_CODE=这里填至少32位随机数
```

不要把 `backend/.env` 发给队友，也不要提交到 Git。

2. 启动 A8 后端（脚本默认只监听 `127.0.0.1:8008`）：

```powershell
.\tools\start-a8.cmd -BackendOnly
```

3. 用 Cloudflare Tunnel 或 Caddy 把 `http://127.0.0.1:8008` 暴露成 HTTPS。

临时隧道示例：

```powershell
cloudflared tunnel --url http://127.0.0.1:8008
```

命令会给出类似 `https://xxx.trycloudflare.com` 的地址。临时隧道地址会变化，适合演示；正式给队友使用应使用固定域名的 Tunnel 或云服务器上的 HTTPS 反向代理。

如果 Cloudflare Quick Tunnel 返回 429 或客户端下载过慢，可临时使用不注册的 Serveo SSH 隧道：

```powershell
ssh -T -o ServerAliveInterval=30 -R 80:127.0.0.1:8008 serveo.net
```

它会输出一个 `https://....serveousercontent.com` 地址；API 请求可以正常到达（浏览器访问可能有提示页，App 不依赖浏览器）。这个地址只在本次 SSH 会话期间有效，**换地址后必须重新构建并分发 APK**。

当前 App 的云端地址必须是 HTTPS 根地址，不能直接填 `http://局域网IP:8008`。

### 方式 B：Tailscale Funnel（免费稳定，无需域名）

如果 Cloudflare Quick Tunnel 被限流，且不想购买域名，可在运行后端的电脑上使用 Tailscale Funnel：

1. 安装并登录 Tailscale；
2. 在 Tailscale 管理后台的 Funnel 引导页启用 HTTPS 证书和 Funnel 访问策略；
3. 执行：

```powershell
tailscale funnel --bg --yes 8008
```

会得到固定的：

```text
https://<机器名>.<tailnet>.ts.net
```

队友好手机不需要安装 Tailscale；只要 APK 的 `teamOrigin` 填这个地址即可。电脑和 Tailscale 需要保持在线。当前演示地址是 `https://ice.tail9201b8.ts.net`，它只应搭配团队访问码使用。

### 方式 C：云服务器

把后端和 Python 环境放到一台长期在线的主机，使用反向代理（Caddy/Nginx）提供 HTTPS，然后把域名作为 `teamOrigin`。不要直接把 Uvicorn 端口用明文 HTTP 暴露到公网。

## 2. 构建一个预配置的 APK

在仓库根目录执行（替换 URL 和访问码）：

```powershell
.\gradlew.bat :app:assembleDebug `
  -PteamOrigin=https://你的团队域名 `
  -PteamCode=你的团队访问码
```

也可以把 `teamOrigin` 和 `teamCode` 写进本机 `local.properties`（该文件已被 Git 忽略），然后正常构建。

构建后：

- 新安装的 App 默认连接 `teamOrigin`；
- 请求 `/a4/tour/*` 时携带来自己的 `teamCode`；
- 队友不需要填写模型密钥；
- 已有本地旧数据的设备仍可能保留旧的“本机联调”设置，需要清除 App 数据，或在「我的 → 连接」重新连接团队服务器。

## 3. 把 APK 发给队友

只需分发 APK，不要分发：

- `backend/.env`
- 模型 API Key
- 服务器私钥/证书

队友安装后，服务器必须保持运行；App 不是离线模型，服务器不可达时 AI 功能不可用。当前首次打开后，App 会在进入「入景」时自动读取团队目录；不需要再手动填 URL。

## 4. 安全边界

- `EVERLOGUE_TEAM_CODE` 是团队入口访问码，不是模型密钥；它会进入 APK，被反编译后仍可能被提取。只用于内部测试，泄露后更换并重新构建 APK。
- 模型密钥只留在服务器 `.env`。这正是不要让队友各自填/携带模型密钥的原因。
- `/health` 保持公开用于存活检查；设置团队访问码后，除健康检查/文档入口外的 API（包括 `/a4/tour/*`、`/plan`、`/replan`、`/session`）都需要 Bearer 访问码。App 的所有云端请求都会携带来访问码。
- 正式景区 T1/T2 数据目前仍有 `DATA_NOT_READY`；团队能使用 A8 的 AI 故事体验，但不要把正式西湖路线说成已经可用。

## 5. 本地联调不发生改变

不设置 `EVERLOGUE_TEAM_CODE` 时，后端保持原来的本机联调行为；不传 `teamOrigin/teamCode` 构建 APK 时，App 仍默认 `http://127.0.0.1:8001` 的 USB/adb reverse 模式。

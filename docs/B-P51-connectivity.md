# P5.1 联合服务连接与设备协议核对

2026-12-27 · 基线 B 2c1efd7。B5-2 已完成模拟器协议核对。B5-1 的实体机记录待补。

## 连接方式

与 A3ViewModel 的调试地址一致，使用 USB 调试与 adb reverse。手机和电脑各自访问回环地址。电脑服务仅绑定 127.0.0.1。Debug 配置见 app/src/debug/res/xml/a3_network.xml。请在专用测试机上操作，安装前确认没有需保留的同包异签名数据。

手工联调时在仓库根的 A/B 联合环境运行 `python -X utf8 -m uvicorn backend.joint_api:app --host 127.0.0.1 --port 8001 --no-access-log`。另开终端执行 `adb devices -l`，选一台授权设备。执行 `adb -s <设备号> reverse --no-rebind tcp:8001 tcp:8001` 后用设备浏览器打开 http://127.0.0.1:8001/health，预期 status 为 ok。结束时仅移除本次映射。已有 A 的 8001 映射时先协调释放。主服务使用实际数据，就绪状态分别以 /plan 和 /replan 为准。

## 设备验收复现

在 PowerShell 仓库根使用已安装 backend 两套依赖的环境，确保 adb 位于 PATH。序列号仅写入本地会话。先退出手工调试的 8001 转发。测试进程仅对本机回环开启临时端口。它创建并清理自己的反向转发，测试结束可用 adb reverse --list 核对。

```powershell
adb devices -l
$env:P51_SERIAL = Read-Host '输入已授权测试设备号'
$env:P51_ADB = (Get-Command adb.exe).Source
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest -PdynamicRoomAcceptance=true
adb -s $env:P51_SERIAL install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s $env:P51_SERIAL install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
python -X utf8 -m pytest backend/tests/test_p51.py -q -s --tb=short -W error
adb -s $env:P51_SERIAL reverse --list
Remove-Item Env:P51_SERIAL
Remove-Item Env:P51_ADB
```

预期 3 passed、PASS protocol 和 9 行同一 request 的 p51 记录。设备用例被跳过时检查 P51_SERIAL。adb 未授权时查看手机授权弹窗。错误端口探测使用独立临时端口，Android 日志标签 P51 的 stage=address 对应连接失败。出现 correlation 错误时检查 reverse 指向、是否启动 joint_api 和反向代理是否透传响应头。HTTP 400 的 issue 在服务端按 ID 查看。启动器选用 --no-access-log 以避免原始路径与查询串被常规访问日志收集。

## 协议核对

本次同一 X-Request-ID 串联 9 个 HTTP 交换。每轮使用随机 32 位小写十六进制串。客户端未提供或格式错误时由服务端生成。服务端记录路由模板、HTTP 状态、毫秒和首个错误位置。禁止用游客 ID、令牌或设备号作关联 ID。该值仅用于查日志。业务确认去重沿用 commandId。

| 请求 | Android 对照字段 | 实测 |
|---|---|---|
| GET /health | status 字符串、model_available 布尔 | 200，ok |
| GET /a3/catalog | t1Available、places 数组 | 200，联合能力开启，十站目录 |
| GET /fixture | pack ID 和版本、可用角色、主题及起终点 ID | 200，仅测试宿主挂载，正式应用无此路径 |
| POST /plan | base 六字段原样返回、operation、正整数分钟、预计事实数组 | 200，PLAN，初始版本 (0,0) |
| POST /replan | 同 tripId、包、身份和主题，采用 P3.4 已确认历史，带时区 currentTime、remainingMinutes=30、skipStopIds=[s2] | 200，REPLAN，(2,7) |
| POST /a4/v2/adjust | text 与同一 base，核对路线顺序、对白、确认标记和写入数 | 200，27 分钟，等待确认，写入 0 |
| POST /plan × 3 | 未知 schemaVersion、budgetMinutes 显式 null、移除 budgetMinutes | 三次 400，分别定位 literal_error、int_type、missing |

A 的十站目录按真实素材读取。求解使用 [P3.4](../backend/tests/fixtures/p34/exchange.json) 的合成包和已提交观察，另核其同包目录。初始规划用于协议检查，后续修复从已有历史发起。预览复核比较站序与业务版本，新求解产生的候选号各自独立。测试结束可信文件字节相同。此项覆盖 HTTP 联通、字段与错误定位。正式 ID 到实景的映射、页面整条旅程与真实数据另验。

## 设备证据

| 环境 | 版本与输入 | 结果 |
|---|---|---|
| Android 模拟器 | Medium_Phone_API_37.0，sdk_gphone64_x86_64，Android 17 API 37，Debug 0.1.0，USB 反向转发机制 | PASS protocol，0483a7bfba814456b05c108a5fe1429e，六次 200、三次预期 400，清理转发成功 |
| AB 实体测试机 | 待 A 与 B 选定，记录型号、系统 API、包版本和匿名 trace | 待真机运行并留存服务端对应行 |

[Android 探针](../app/src/androidTest/java/com/everlogue/app/trip/ProtocolProbe.kt)使用 HttpURLConnection。 [后端测试](../backend/tests/test_p51.py)使用真实 uvicorn 和求解器、离线规则及备用短句，关闭在线模式。未测试游客真机定位、GPS、演示到站、正式冻结数据、真实模型和媒体。

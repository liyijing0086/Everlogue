# A0 运行记录与复现 · 2026-12-20

**历史 A0 记录**　以下为 958a357 时点的设计、样例或实测。当前契约、复签结论及复现命令请看 [A0.5 复签](../AB0-A-review.md)、[新报文](interfaces.json) 和 [新轨迹](demo.json)。历史模型日志不代表新输入实测。

从正式仓库根目录执行。独立环境位于 backend/.venv-a，未修改全局 Python。Windows PowerShell，首次安装执行前两行，已存在可从第三行继续。

```powershell
py -3.14 -m venv backend/.venv-a
.\backend\.venv-a\Scripts\python.exe -m pip install -r backend/requirements-a.txt
$py = ".\backend\.venv-a\Scripts\python.exe"
$env:PYTHONUTF8 = "1"
& $py -m pip check
& $py -m unittest discover -s backend/tests/agents -v
& $py -m backend.agents.demo
# 以下两行会向服务商发出计费请求
& $py -m backend.services.llm.chat
& $py -m backend.agents.demo --live
```

实测 CPython 3.14.15、langgraph 1.3.5、pydantic 2.14.4、httpx 0.29.0、python-dotenv 1.2.4，完整冻结见 backend/requirements-a.txt。pip check 无冲突。16 项 unittest 检查示例重放、一次修正、版本过期、重复冲突、超预算、超时、未知任务、输出格式、NPC 可见范围、出处和接口样例等。

## 真实调用与回退

当前使用本机 DEEPSEEK_API_KEY，默认仅发往 https://api.deepseek.com 。换环境时可复制 backend/.env.example 为 backend/.env，在本地填写 LLM_API_KEY、LLM_BASE_URL（不含 /chat/completions）、LLM_MODEL，按需改 LLM_TIMEOUT（秒）、LLM_MAX_RETRIES、LLM_TEMPERATURE。环境变量优先。git check-ignore 已检查 .env 和虚拟环境。勿提交密钥。仅发送合成用例。

[脱敏探针日志](model.jsonl)，服务返回 deepseek-flash，关闭思考。各请求均一次尝试。valid 表示本用例断言通过。

|用例|毫秒|输入 / 输出 Token|判据|
|---|---:|---:|---|
|普通生成|6384|8 / 1|含西湖|
|JSON|3839|36 / 5|对象等于 minutes=60|
|中文意图|2144|68 / 21|严格类型及四字段比对|
|画坊师傅对白|2452|28 / 10|含学徒且不超过20字，未人工评价质量|
|工具请求|2594|267 / 23|仅一个 read_snapshot，参数为空对象，未执行外部工具|
|主动超时|1297|无|设置 0.001 秒、关闭重试，得到 ConnectTimeout；配置是网络阶段超时，不是总墙钟时限|
|另一次图内解析|4315|68 / 21|真实解析后执行 Mock 修复，输出见 [demo.json](history-a0/demo.json)|

五次成功探针共 467 Token，加图内一次共 556。按 [DeepSeek 公开价](https://api-docs.deepseek.com/quick_start/pricing/) 周日非高峰、未命中输入每百万 $0.15 和输出 $0.60 估算，475 输入与 81 输出约 $0.000120。接口未返回账单，cost 留空，超时请求无用量数据。网络异常重试上限由配置控制，无有效意图则询问；异常响应和读超时重试另由单测模拟。未做长时稳定性、并发、真实游客质量或多厂商验证。

## Android

本机原临时 JDK 缺安全策略文件，SDK 缺 android.jar，旧模拟器镜像缺 encryptionkey.img。独立恢复路径 %LOCALAPPDATA%\EverlogueA0，使用 Corretto 17.0.21.1、Gradle 8.7、SDK Platform 35、Build Tools 35.0.0。中文路径触发 AGP 检查。单独传 -Pandroid.overridePathCheck=true 时构建 APK 成功，但 12 个测试类均 ClassNotFoundException。相同类路径换英文联接后 JUnitCore 通过 40 项。最终经目录联接运行完整 Gradle，47 个任务全部执行，BUILD SUCCESSFUL。原目录和联接指向同一工作树，未修改项目配置。其他机器可使用相同版本 JDK、SDK 与项目自带 gradlew.bat 替换下列本机路径。

```powershell
$d = "$env:LOCALAPPDATA\EverlogueA0"
$env:JAVA_HOME = "$d\jdk"
$env:ANDROID_HOME = "$d\sdk"
$env:GRADLE_USER_HOME = "$d\gradle"
# project 为本次已创建的目录联接，首次建立须从正式根目录执行
if (!(Test-Path "$d\project")) {
  New-Item -ItemType Junction -Path "$d\project" -Target (Get-Location).Path
}
Set-Location "$d\project"
& "$d\gradle87\bin\gradle.bat" --offline :app:testDebugUnitTest :app:assembleDebug --max-workers=4
# 无缓存的新环境去掉 --offline
$adb = "$d\sdk\platform-tools\adb.exe"
& $adb devices
# 若 A0 未启动
$env:ANDROID_AVD_HOME = "$d\avd"
$env:ANDROID_USER_HOME = "$d\user"
# 已启动时跳过下一行
Start-Process -WindowStyle Hidden "$d\sdk\emulator\emulator.exe" -ArgumentList '-avd A0 -port 5570 -no-snapshot -gpu swiftshader_indirect'
& $adb -s emulator-5570 wait-for-device
& $adb -s emulator-5570 install -r app/build/outputs/apk/debug/app-debug.apk
& $adb -s emulator-5570 shell am start -W -n com.everlogue.app/.MainActivity
```

模拟器操作和结果见 [Android 审查](01-android-audit.md)。已有旅程时应用会恢复最近快照，请使用干净测试 AVD 复现首次入口。

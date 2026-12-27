[CmdletBinding()]
param([switch]$Stop, [switch]$Build, [switch]$SkipInstall, [switch]$BackendOnly, [string]$Serial, [switch]$Joint)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$kit = Join-Path $env:LOCALAPPDATA 'EverlogueA0'
$python = if ($env:VIRTUAL_ENV) {
    Join-Path $env:VIRTUAL_ENV 'Scripts\python.exe'
} else {
    Join-Path $kit 'ab05\Scripts\python.exe'
}
$sdk = if ($env:ANDROID_HOME -and (Test-Path -LiteralPath "$env:ANDROID_HOME\platform-tools\adb.exe")) {
    $env:ANDROID_HOME
} elseif (Test-Path -LiteralPath "$kit\sdk\platform-tools\adb.exe") {
    "$kit\sdk"
} else {
    "$env:LOCALAPPDATA\Android\Sdk"
}
$servicePort = if ($Joint -and $env:EVERLOGUE_A8 -eq '1') { 8008 } elseif ($Joint -and $env:EVERLOGUE_A7 -eq '1') { 8007 } elseif ($Joint) { 8004 } else { 8001 }
$entry = if ($Joint) { 'backend.joint_api:app' } else { 'backend.a3_api:app' }
$mode = if ($servicePort -eq 8008) { 'A8' } elseif ($Joint) { 'A4 T1' } else { 'A3.5' }
$url = "http://127.0.0.1:$servicePort/a3/catalog"

if ($Stop) {
    $ids = @(Get-NetTCPConnection -LocalPort $servicePort -State Listen -ErrorAction SilentlyContinue |
        Where-Object LocalAddress -EQ '127.0.0.1' | Select-Object -ExpandProperty OwningProcess -Unique)
    if (!$ids) { Write-Host "$mode 后端已停止。"; return }
    foreach ($id in $ids) {
        $process = Get-CimInstance Win32_Process -Filter "ProcessId=$id"
        if ($process.CommandLine -notmatch ("\buvicorn\s+" + [regex]::Escape($entry) + "\s+--host\s+127\.0\.0\.1\s+--port\s+$servicePort(?:\s|$)")) {
            throw "$servicePort 的监听者不是预期的 $mode 服务，已保留该进程。"
        }
        Stop-Process -Id $id -ErrorAction Stop
    }
    Write-Host "$mode 后端已停止。模拟器和旅程存档仍保留。"
    return
}

$adb = Join-Path $sdk 'platform-tools\adb.exe'
$apk = Join-Path $repo 'app\build\outputs\apk\debug\app-debug.apk'
if (!(Test-Path -LiteralPath $python)) { throw "找不到后端 Python 环境 $python" }
if (!$BackendOnly -and !(Test-Path -LiteralPath $adb)) { throw "找不到 ADB $adb" }
$env:PYTHONUTF8 = '1'
$env:ANDROID_HOME = $sdk

function Test-EverlogueA3Service {
    try {
        $data = Invoke-RestMethod -Uri $url -TimeoutSec 2
        if ($Joint) {
            $health = Invoke-RestMethod -Uri "http://127.0.0.1:$servicePort/health" -TimeoutSec 3
            if ($health.status -ne 'ok' -or !$data.t1Available -or !$data.outlineAvailable) { return $false }
        } elseif ($data.t1Available) { return $false }
        return ($data.themes.Count -eq 3 -and $data.roles.Count -eq 6 -and $null -ne $data.availability)
    } catch { return $false }
}
function Invoke-EverlogueAdb {
    param([string[]]$Arguments)
    & $adb @Arguments
    if ($LASTEXITCODE -ne 0) { throw "ADB 操作失败（$LASTEXITCODE）。请检查设备连接。" }
}
function Get-EverlogueDeviceRows {
    foreach ($line in @(Invoke-EverlogueAdb @('devices'))) {
        if ($line -match '^(\S+)\s+(device|unauthorized|offline)\s*$') {
            [pscustomobject]@{ Serial = $Matches[1]; Status = $Matches[2] }
        }
    }
}

Push-Location -LiteralPath $repo
try {
    if ($Joint) {
        & $python -c 'import uvicorn, backend.joint_api'
        if ($LASTEXITCODE -ne 0) { throw '缺少联合后端依赖，请按 backend/README.md 安装两份依赖。' }
    } else {
        & $python -c 'import uvicorn; from backend.services.llm.chat import Chat; Chat()'
    }
    if ($LASTEXITCODE -ne 0) { throw '后端依赖或模型配置检查失败。请检查已有 Python 环境和 DeepSeek 配置。' }
    if ($BackendOnly) {
        if (Test-EverlogueA3Service) { Write-Host "$mode 后端已就绪。"; return }
        & $python -B -m uvicorn $entry --host 127.0.0.1 --port $servicePort --no-access-log
        if ($LASTEXITCODE -ne 0) { throw "$mode 后端已退出，请检查端口 $servicePort。" }
        return
    }
    if ($Build -or (!$SkipInstall -and !(Test-Path -LiteralPath $apk))) {
        $env:JAVA_HOME = Join-Path $kit 'jdk'
        $env:GRADLE_USER_HOME = Join-Path $kit 'gradle'
        $gradle = Join-Path $kit 'gradle87\bin\gradle.bat'
        $junction = Join-Path $kit 'project'
        if (!(Test-Path -LiteralPath $gradle) -or !(Test-Path -LiteralPath $junction)) {
            throw '未找到本机 A3 构建环境。请先构建 Debug APK，或用 -SkipInstall 启动已安装版本。'
        }
        if (@((Get-Item -LiteralPath $junction).Target) -notcontains $repo) {
            throw '构建目录联接没有指向本仓库。请检查 EverlogueA0\project。'
        }
        Push-Location -LiteralPath $junction
        try {
            & $gradle --offline :app:assembleDebug --max-workers=4
            if ($LASTEXITCODE -ne 0) { throw 'Debug APK 构建失败。' }
        } finally { Pop-Location }
    }

    if (!(Test-EverlogueA3Service)) {
        if (Get-NetTCPConnection -LocalPort $servicePort -State Listen -ErrorAction SilentlyContinue) {
            throw "$servicePort 已被占用，且未检测到 $mode 接口。请先检查监听进程。"
        }
        $logs = Join-Path $kit $(if ($Joint) { 'a4-logs' } else { 'a35-logs' })
        New-Item -ItemType Directory -Path $logs -Force | Out-Null
        $prefix = Join-Path $logs (Get-Date -Format 'yyyyMMdd-HHmmss-fff')
        $service = @{
            WindowStyle='Hidden'; FilePath=$python; WorkingDirectory=$repo
            ArgumentList="-m uvicorn $entry --host 127.0.0.1 --port $servicePort --no-access-log"
            RedirectStandardOutput="$prefix.out"; RedirectStandardError="$prefix.err"
        }
        Start-Process @service
        for ($i=0; $i -lt 60 -and !(Test-EverlogueA3Service); $i++) { Start-Sleep -Seconds 1 }
        if (!(Test-EverlogueA3Service)) { throw "$mode 后端启动失败。检查 $prefix.err" }
    }

    $rows = @(Get-EverlogueDeviceRows)
    $ready = @($rows | Where-Object Status -EQ 'device')
    if ($Serial) {
        if ($Serial -notin $ready.Serial) { throw "设备 $Serial 尚未连接或授权。请在手机上允许 USB 调试。" }
    } else {
        $phone = @($ready | Where-Object Serial -NotMatch '^emulator-')
        if ($phone.Count -gt 1) { throw '连接了多台真机。请用 -Serial 指定设备。' }
        if ($phone.Count -eq 1) { $Serial = $phone[0].Serial }
        else {
            if ($rows.Status -contains 'unauthorized') {
                Write-Warning '真机尚未授权。请解锁手机并允许 USB 调试，随后重跑脚本。'
            }
            $virtual = @($ready | Where-Object Serial -Match '^emulator-')
            if ($virtual.Count -gt 1) { throw '存在多台模拟器。请用 -Serial 指定设备。' }
            if ($virtual.Count -eq 1) { $Serial = $virtual[0].Serial }
            else {
                $emulator = Join-Path $sdk 'emulator\emulator.exe'
                if (!(Test-Path -LiteralPath $emulator) -or !(Test-Path -LiteralPath "$kit\avd\A0.ini")) {
                    throw '未找到已授权真机或现有 A0 模拟器。请连接手机并允许 USB 调试。'
                }
                $env:ANDROID_AVD_HOME = "$kit\avd"
                $env:ANDROID_USER_HOME = "$kit\user"
                Write-Host '正在启动 A0 模拟器。'
                Start-Process -FilePath $emulator -ArgumentList '-avd A0 -port 5570 -no-snapshot -gpu swiftshader_indirect'
                $Serial = 'emulator-5570'
            }
        }
    }

    if ($Serial -match '^emulator-') {
        $booted = $false
        for ($i=0; $i -lt 60; $i++) {
            if ((Get-EverlogueDeviceRows | Where-Object Status -EQ 'device').Serial -contains $Serial) {
                try {
                    $state = & $adb -s $Serial shell getprop sys.boot_completed 2>$null
                    if ("$state".Trim() -eq '1') { $booted = $true; break }
                } catch {}
            }
            Start-Sleep -Seconds 1
        }
        if (!$booted) { throw '模拟器还未完成启动。请等桌面出现后重跑脚本。' }
    }
    Invoke-EverlogueAdb @('-s',$Serial,'reverse', 'tcp:8001',"tcp:$servicePort")
    if (!$SkipInstall) { Invoke-EverlogueAdb @('-s',$Serial,'install','-r',$apk) }
    Invoke-EverlogueAdb @('-s',$Serial,'shell','am','start','-S','-n','com.everlogue.app/.MainActivity')
    if ($Serial -match '^emulator-') {
        $port = $Serial.Substring('emulator-'.Length)
        $window = Get-Process | Where-Object { $_.MainWindowTitle -like "Android Emulator -*:$port" } |
            Select-Object -First 1
        if ($window) {
            try { $null = (New-Object -ComObject WScript.Shell).AppActivate($window.Id) } catch {}
        }
    }
    Write-Host "《入景》已启动。设备 $Serial，$mode 后端 127.0.0.1:$servicePort。"
} finally {
    Pop-Location
}

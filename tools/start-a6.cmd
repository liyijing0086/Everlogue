@echo off
setlocal
set EVERLOGUE_A6_DEMO=1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-a4.ps1" %*
exit /b %errorlevel

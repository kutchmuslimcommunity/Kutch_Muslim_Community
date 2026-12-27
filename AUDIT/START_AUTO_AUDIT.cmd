@echo off
setlocal
set "ROOT=C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community"
powershell.exe -NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "%~dp0PREFLIGHT_AND_RUN.ps1" -ProjectRoot "%ROOT%"
exit /b %errorlevel%

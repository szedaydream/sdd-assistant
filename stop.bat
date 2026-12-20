@echo off
cd /d "%~dp0"
echo 正在停止SDD规格书助手（端口9090）...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":9090" ^| findstr "LISTENING"') do (
  taskkill /PID %%a /T /F >nul 2>&1
  echo 已停止PID %%a
)
echo 完成
timeout /t 2 /nobreak >nul

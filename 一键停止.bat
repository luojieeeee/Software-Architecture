@echo off
setlocal

rem ==========================================================
rem  剪爱 Jian.Ai - 一键停止（双击本文件即可）
rem  实际逻辑：03-源码\deploy\stop-all.ps1
rem  默认保留中间件容器（mysql/redis/rabbitmq）
rem  注意：本文件必须保存为 GBK(936)，且不要在中途 chcp。
rem ==========================================================

cd /d "%~dp0"

echo.
echo  Stopping Jian.Ai dev environment ...
echo.

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp003-源码\deploy\stop-all.ps1" %*

if errorlevel 1 (
    echo.
    echo  [FAILED] 停止过程中出错
) else (
    echo.
    echo  [OK] 已停止
)
echo.
pause

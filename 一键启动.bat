@echo off
setlocal

rem ==========================================================
rem  剪爱 Jian.Ai - 一键启动（双击本文件即可）
rem  实际逻辑：03-源码\deploy\start-all.ps1
rem  注意：本文件必须保存为 GBK(936)，且不要在中途 chcp；
rem        中途切换代码页会让 cmd 按错误编码切分行，导致命令被截断。
rem ==========================================================

cd /d "%~dp0"

echo.
echo  Starting Jian.Ai dev environment ...
echo.

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp003-源码\deploy\start-all.ps1" %*

if errorlevel 1 (
    echo.
    echo  [FAILED] 未启动成功，请查看 03-源码\deploy\logs\ 下的日志
) else (
    echo.
    echo  [OK] 服务已就绪 - 前端 http://localhost:5173/
)
echo.
pause

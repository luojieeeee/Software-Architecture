<#
 ==========================================================
 剪爱（Jian.Ai）连锁理发门店预约平台 —— 一键停止

 按监听端口精确回收进程（不误杀同名进程），可选连中间件一起停。

 用法：
   powershell -ExecutionPolicy Bypass -File stop-all.ps1
   powershell -File stop-all.ps1 -StopMiddleware   # 顺带停 mysql/redis/rabbitmq 容器
   powershell -File stop-all.ps1 -OnlyMiddleware   # 只停容器，保留前后端
 ==========================================================
#>
[CmdletBinding()]
param(
    [switch]$StopMiddleware,
    [switch]$OnlyMiddleware
)

$ErrorActionPreference = 'Stop'
# 不强制 UTF-8 输出：宿主控制台是 GBK(936) 时会导致中文乱码，沿用控制台编码。

$DeployDir = $PSScriptRoot
$SourceDir = Split-Path $DeployDir -Parent
$LogDir    = Join-Path $DeployDir 'logs'
$ComposeFile = Join-Path $DeployDir 'docker-compose.yml'

function Write-Ok   { param($Msg) Write-Host "  OK  $Msg" -ForegroundColor Green }
function Write-Warn { param($Msg) Write-Host "  --  $Msg" -ForegroundColor Yellow }

# docker 把进度信息写 stderr，PS 5.1 在 ErrorActionPreference='Stop' 时会当成终止性错误
function Invoke-Docker {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$DockerArgs)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { return (& docker @DockerArgs 2>&1 | ForEach-Object { "$_" }) }
    finally { $ErrorActionPreference = $prev }
}

function Stop-PortProcess {
    param([int]$Port, [string]$Name)

    $conns = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if (-not $conns) { Write-Warn "$Name :$Port 未在监听"; return }

    # 注意：不能用 $pid —— 它是 PowerShell 只读自动变量（当前会话进程 ID）
    $procIds = $conns | Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($procId in $procIds) {
        if ($procId -le 4) { continue }
        $p = Get-Process -Id $procId -ErrorAction SilentlyContinue
        $desc = if ($p) { "$($p.ProcessName) (PID $procId)" } else { "PID $procId" }
        try {
            Stop-Process -Id $procId -Force -ErrorAction Stop
            Write-Ok "已停止 $Name — $desc"
        } catch {
            Write-Warn "停止失败 $Name — $desc : $($_.Exception.Message)"
        }
    }

    # 等端口真正释放
    for ($i = 0; $i -lt 15; $i++) {
        $still = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
        if (-not $still) { return }
        Start-Sleep -Seconds 1
    }
    Write-Warn "$Name :$Port 端口仍未释放"
}

Write-Host ''
Write-Host '==========================================================' -ForegroundColor Blue
Write-Host '  剪爱 Jian.Ai  ·  一键停止' -ForegroundColor Blue
Write-Host '==========================================================' -ForegroundColor Blue

if (-not $OnlyMiddleware) {
    Write-Host '  停止应用进程：' -ForegroundColor Gray
    Stop-PortProcess -Port 5173 -Name '前端(Vite)'
    Stop-PortProcess -Port 8080 -Name '后端(SpringBoot)'

    # 清理 pid 文件（进程已死，文件留着会误导下次排查）
    foreach ($f in @(Join-Path $LogDir 'backend.pid'), (Join-Path $LogDir 'frontend.pid')) {
        if (Test-Path $f) { Remove-Item $f -Force -ErrorAction SilentlyContinue }
    }
}

if ($StopMiddleware -or $OnlyMiddleware) {
    Write-Host '  停止中间件容器：' -ForegroundColor Gray
    try {
        $prev = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        & docker info *>$null
        $ok = ($LASTEXITCODE -eq 0)
        $ErrorActionPreference = $prev
        if (-not $ok) { throw 'docker 不可用' }
        Push-Location $DeployDir
        try {
            $lines = Invoke-Docker compose -f $ComposeFile stop mysql redis rabbitmq
            $lines | Where-Object { $_ -and $_.Trim() } | ForEach-Object { Write-Host "      $_" -ForegroundColor Gray }
        } finally { Pop-Location }
        Write-Ok '中间件容器已停止（数据卷保留，下次 start-all 会原样拉起）'
    } catch {
        Write-Warn "停止容器失败：$($_.Exception.Message)"
    }
} else {
    Write-Host ''
    Write-Host '  中间件容器保持运行（需要停止请加 -StopMiddleware）' -ForegroundColor Gray
}

Write-Host ''
Write-Host '  已停止。重新启动：03-源码\deploy\start-all.ps1' -ForegroundColor Cyan
Write-Host ''
exit 0

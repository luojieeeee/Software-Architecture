<#
 ==========================================================
 剪爱（Jian.Ai）连锁理发门店预约平台 —— 一键启动
 文档对应：01-架构设计文档/07-物理架构视图.md §7.4

 一条命令拉起整套开发环境：
   [1/4] Docker Desktop（未运行时自动拉起）
   [2/4] 三个中间件容器 mysql / redis / rabbitmq
   [3/4] Spring Boot 后端（本地 jar，:8080）
   [4/4] Vue3 前端 dev server（Vite，:5173）

 用法：
   powershell -ExecutionPolicy Bypass -File start-all.ps1
   powershell -File start-all.ps1 -SkipFrontend        # 只起后端
   powershell -File start-all.ps1 -SkipMiddleware      # 中间件已在外面跑着
   powershell -File start-all.ps1 -TimeoutSec 300      # 慢机器放宽等待

 幂等：已在监听的端口会被复用（跳过启动），不会重复拉起。
 ==========================================================
#>
[CmdletBinding()]
param(
    [switch]$SkipMiddleware,
    [switch]$SkipBackend,
    [switch]$SkipFrontend,
    [switch]$NoBrowser,
    [switch]$DisableDemoInbox,
    [int]$TimeoutSec = 180
)

$ErrorActionPreference = 'Stop'
# 不要强制 [Console]::OutputEncoding = UTF8：双击 .bat 启动时宿主控制台是 GBK(936)，
# 强行按 UTF-8 输出会让中文提示全变成乱码。ps1 本身是 UTF-8 BOM，中文能被正确解析，
# 输出沿用控制台既有编码即可。

# ---------------- 路径解析（脚本位于 03-源码/deploy）----------------
$DeployDir   = $PSScriptRoot
$SourceDir   = Split-Path $DeployDir -Parent          # 03-源码
$RootDir     = Split-Path $SourceDir -Parent          # 项目根
$BackendDir  = Join-Path $SourceDir 'backend'
$FrontendDir = Join-Path $SourceDir 'frontend'
$Jar         = Join-Path $BackendDir 'jianai-app/target/jianai-app-0.1.0-SNAPSHOT.jar'
$EnvFile     = Join-Path $DeployDir '.env'
$ComposeFile = Join-Path $DeployDir 'docker-compose.yml'
$LogDir      = Join-Path $DeployDir 'logs'

if (-not (Test-Path $LogDir)) { New-Item -ItemType Directory -Path $LogDir -Force | Out-Null }
$BackendOut = Join-Path $LogDir 'backend.out.log'
$BackendErr = Join-Path $LogDir 'backend.err.log'
$FrontendOut = Join-Path $LogDir 'frontend.out.log'
$FrontendErr = Join-Path $LogDir 'frontend.err.log'
$BackendPidFile  = Join-Path $LogDir 'backend.pid'
$FrontendPidFile = Join-Path $LogDir 'frontend.pid'

# ---------------- 小工具 ----------------
function Write-Step { param($No, $Msg) Write-Host "  [$No] $Msg" -ForegroundColor Cyan }
function Write-Ok   { param($Msg) Write-Host "      OK  $Msg" -ForegroundColor Green }
function Write-Warn { param($Msg) Write-Host "      !!  $Msg" -ForegroundColor Yellow }
function Write-Fail { param($Msg) Write-Host "      XX  $Msg" -ForegroundColor Red }

function Test-PortListening {
    param([int]$Port)
    $c = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    return ($null -ne $c)
}

function Get-PortPid {
    param([int]$Port)
    $c = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($c) { return $c.OwningProcess } else { return 0 }
}

# docker 的进度/提示信息写在 stderr 上，而 PS 5.1 在 $ErrorActionPreference='Stop' 时
# 会把 native 命令的 stderr 当成终止性错误（"Container xxx Creating" 就能把脚本打断）。
# 所以所有 docker 调用统一走这里：临时降级 + 合并 stderr + 转纯文本。
function Invoke-Docker {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$DockerArgs)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        return (& docker @DockerArgs 2>&1 | ForEach-Object { "$_" })
    } finally { $ErrorActionPreference = $prev }
}

function Test-DockerReady {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & docker info *>$null; return ($LASTEXITCODE -eq 0) }
    finally { $ErrorActionPreference = $prev }
}

# 用系统 curl 探测：本机注入了 http_proxy，必须 --noproxy 才能直连 localhost
function Invoke-LocalCurl {
    param([string[]]$CurlArgs, [string]$Body)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        if ($Body) {
            $out = ($Body | & curl.exe --noproxy '*' -s @CurlArgs --data-binary '@-' 2>&1 | ForEach-Object { "$_" })
            return ($out -join "`n")
        }
        $out = (& curl.exe --noproxy '*' -s @CurlArgs 2>&1 | ForEach-Object { "$_" })
        return ($out -join "`n")
    } finally { $ErrorActionPreference = $prev }
}

# 生成一个 cmd 启动器，再用 WMI 启动它。
# 为什么不直接 Start-Process：
#   1) Start-Process 的子进程挂在 PowerShell 进程树上，启动窗口一关就可能被一起回收；
#   2) Win32_Process.Create 拉起的进程父进程是 WmiPrvSE，真正脱离启动方，服务才不会跟着窗口死。
function New-Launcher {
    param([string]$Path, [string]$WorkDir, [string[]]$EnvLines,
          [string]$CommandLine, [string]$OutFile, [string]$ErrFile)

    $lines = @('@echo off')
    $lines += "cd /d `"$WorkDir`""
    # 清掉这两个：Spring 宽松绑定会把 SERVER__PORT 当成 server.port，端口被劫持成随机值
    $lines += 'set "SERVER__PORT="'
    $lines += 'set "SERVER__HOST="'
    $lines += $EnvLines
    $lines += "$CommandLine 1>`"$OutFile`" 2>`"$ErrFile`""
    $text = ($lines -join "`r`n") + "`r`n"
    # 路径含中文，cmd 默认按 GBK(936) 解析，必须按 936 写盘，否则闪退
    [System.IO.File]::WriteAllText($Path, $text, [System.Text.Encoding]::GetEncoding(936))
    return $Path
}

function Start-Detached {
    param([string]$CmdFile)
    $cimArgs = @{ CommandLine = "cmd.exe /c `"$CmdFile`"" }
    $r = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments $cimArgs
    if ($null -eq $r -or $r.ReturnValue -ne 0) {
        throw "Win32_Process.Create 失败（ReturnValue=$($r.ReturnValue)）"
    }
    return $r.ProcessId
}

function Get-ContainerHealth {
    param([string]$Name)
    $st = Invoke-Docker -DockerArgs @('inspect', '-f', '{{.State.Health.Status}}', $Name)
    return ("$st".Trim())
}

function Get-ContainerState {
    param([string]$Name)
    $st = Invoke-Docker -DockerArgs @('inspect', '-f', '{{.State.Status}}', $Name)
    return ("$st".Trim())
}

function Wait-Condition {
    param([scriptblock]$Condition, [int]$Seconds, [string]$What)
    $deadline = (Get-Date).AddSeconds($Seconds)
    $spin = @('|', '/', '-', '\')
    $i = 0
    while ((Get-Date) -lt $deadline) {
        if (& $Condition) { Write-Host ''; return $true }
        Write-Host "`r      $($spin[$i % 4]) 等待 $What ...（剩余 $([math]::Ceiling(($deadline - (Get-Date)).TotalSeconds))s）" -NoNewline -ForegroundColor Gray
        $i++
        Start-Sleep -Seconds 2
    }
    Write-Host ''
    return $false
}

function Read-EnvFile {
    param([string]$Path)
    $map = @{}
    if (Test-Path $Path) {
        foreach ($line in (Get-Content $Path)) {
            $t = $line.Trim()
            if ($t -and -not $t.StartsWith('#') -and $t -like '*=*') {
                $i = $t.IndexOf('=')
                if ($i -gt 0) { $map[$t.Substring(0, $i).Trim()] = $t.Substring($i + 1).Trim() }
            }
        }
    }
    return $map
}

# 解析可用的 node（Vite 5 要求 node ^18 || >=20；本机 E:\nodejs 是 node 14，跑不了）
function Resolve-NodeDir {
    $candidates = @(
        'C:\Users\26633\.workbuddy\binaries\node\versions\22.22.2-6',
        'C:\Program Files\nodejs',
        'E:\nodejs'
    )
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $cmdNode = Get-Command node -ErrorAction SilentlyContinue
        if ($cmdNode) { $candidates = @((Split-Path $cmdNode.Source -Parent)) + $candidates }
        foreach ($dir in ($candidates | Select-Object -Unique)) {
            $exe = Join-Path $dir 'node.exe'
            if (-not (Test-Path $exe)) { continue }
            $ver = (& $exe -v 2>&1 | ForEach-Object { "$_" }) -join "`n"
            if ($ver -match 'v(\d+)\.') {
                if ([int]$Matches[1] -ge 18) { return @{ Dir = $dir; Exe = $exe; Version = $ver.Trim() } }
            }
        }
    } finally { $ErrorActionPreference = $prev }
    return $null
}

# 解析可用的 JDK 17（不能盲信 PATH：本机 PATH 残留指向已卸载 JDK 的桩程序）
function Resolve-Java {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\java.exe') }
    $candidates += 'E:\JDK17\bin\java.exe'
    $candidates += 'C:\Program Files\Java\jdk-17\bin\java.exe'
    $cmd = Get-Command java -ErrorAction SilentlyContinue
    if ($cmd) { $candidates += $cmd.Source }
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        foreach ($exe in ($candidates | Select-Object -Unique)) {
            if (-not (Test-Path $exe)) { continue }
            $v = (& $exe -version 2>&1 | ForEach-Object { "$_" }) -join "`n"
            if ($v -match 'version' -and $v -match '"17') { return $exe }
        }
    } finally { $ErrorActionPreference = $prev }
    return $null
}

Write-Host ''
Write-Host '==========================================================' -ForegroundColor Blue
Write-Host '  剪爱 Jian.Ai  ·  一键启动' -ForegroundColor Blue
Write-Host '==========================================================' -ForegroundColor Blue
Write-Host "  项目根 : $RootDir"
Write-Host "  日志   : $LogDir"
Write-Host ''

# ==================== [1/4] Docker Desktop ====================
if ($SkipMiddleware) {
    Write-Step '1/4' '跳过中间件（已指定 -SkipMiddleware）'
} else {
    Write-Step '1/4' '检查 Docker Desktop ...'
    $dockerOk = Test-DockerReady

    if ($dockerOk) {
        Write-Ok 'Docker 守护进程可用'
    } else {
        Write-Warn 'Docker 未运行，正在启动 Docker Desktop ...'
        $ddPath = 'C:\Program Files\Docker\Docker\Docker Desktop.exe'
        if (-not (Test-Path $ddPath)) {
            Write-Fail "找不到 Docker Desktop：$ddPath"; exit 1
        }
        Start-Process $ddPath | Out-Null
        $dockerOk = Wait-Condition -Seconds $TimeoutSec -What 'Docker 就绪' -Condition { return (Test-DockerReady) }
        if (-not $dockerOk) { Write-Fail 'Docker Desktop 启动超时，请手动启动后重试'; exit 1 }
        Write-Ok 'Docker Desktop 已就绪'
    }

    # ---------------- [2/4] 中间件容器 ----------------
    Write-Step '2/4' '拉起中间件 mysql / redis / rabbitmq ...'
    $mw = @('jianai-mysql', 'jianai-redis', 'jianai-rabbitmq')
    $allRunning = $true
    foreach ($n in $mw) { if ((Get-ContainerState $n) -ne 'running') { $allRunning = $false } }

    if ($allRunning) {
        # 已运行的容器不重新 up：compose 可能判定配置不一致而 recreate，
        # 白白耗时还可能打断正在跑的环境。仅在缺失时才真正拉起。
        Write-Ok '中间件容器已在运行，复用（不重建）'
    } else {
        # 只 up 中间件：compose 里的 backend/web 是镜像部署用的，本机会与 jar + vite 抢端口
        Push-Location $DeployDir
        try {
            $lines = Invoke-Docker -DockerArgs @('compose', '-f', $ComposeFile, 'up', '-d', 'mysql', 'redis', 'rabbitmq')
            $lines | Where-Object { $_ -and $_.Trim() } | ForEach-Object { Write-Host "      $_" -ForegroundColor Gray }
        } finally { Pop-Location }
    }

    $healthOk = Wait-Condition -Seconds $TimeoutSec -What '容器 healthy' -Condition {
        foreach ($n in @('jianai-mysql', 'jianai-redis', 'jianai-rabbitmq')) {
            if ((Get-ContainerHealth $n) -ne 'healthy') { return $false }
        }
        return $true
    }
    if (-not $healthOk) {
        Write-Fail '容器未全部 healthy，执行 docker compose ps 查看详情'
        exit 1
    }
    Write-Ok 'mysql / redis / rabbitmq 全部 healthy'
}

# Start-Process 用「不区分大小写」的字典构造子进程环境块。本机 shell 同时注入了
# HTTP_PROXY / http_proxy 这类大小写变体，会直接抛 "已添加项。字典中的关键字..."。
# 本地服务一律直连，不需要代理，这里统一清干净（curl 侧另有 --noproxy 兜底）。
foreach ($proxyVar in @('http_proxy', 'https_proxy', 'all_proxy', 'no_proxy',
                        'HTTP_PROXY', 'HTTPS_PROXY', 'ALL_PROXY', 'NO_PROXY')) {
    Remove-Item "Env:\$proxyVar" -ErrorAction SilentlyContinue
}

# ==================== [3/4] 后端 ====================
$BackendPort = 8080
$BackendPid  = 0

if ($SkipBackend) {
    Write-Step '3/4' '跳过后端（已指定 -SkipBackend）'
} elseif (Test-PortListening $BackendPort) {
    $BackendPid = Get-PortPid $BackendPort
    Write-Step '3/4' "后端已在运行（:8080，PID $BackendPid），复用"
} else {
    Write-Step '3/4' '启动后端（本地 jar，:8080）...'

    if (-not (Test-Path $Jar)) {
        Write-Fail "找不到 jar：$Jar"
        Write-Host '      先构建：cd 03-源码/backend && ./build.sh -pl jianai-app -am clean install -DskipTests' -ForegroundColor Yellow
        exit 1
    }

    $javaBin = Resolve-Java
    if (-not $javaBin) { Write-Fail '找不到可用的 JDK 17（已尝试 JAVA_HOME / E:\JDK17 / PATH）'; exit 1 }

    $cfg = Read-EnvFile $EnvFile
    $dbUser  = if ($cfg['MYSQL_USER'])      { $cfg['MYSQL_USER'] }      else { 'jianai' }
    $dbPass  = if ($cfg['MYSQL_PASSWORD'])  { $cfg['MYSQL_PASSWORD'] }  else { 'Jianai@2026' }
    $mqUser  = if ($cfg['MQ_USER'])         { $cfg['MQ_USER'] }         else { 'jianai' }
    $mqPass  = if ($cfg['MQ_PASS'])         { $cfg['MQ_PASS'] }         else { 'Jianai@2026' }
    $jwt     = $cfg['JWT_SECRET']
    if (-not $jwt -or $jwt -like '__________*') {
        Write-Fail "deploy/.env 中 JWT_SECRET 未设置（HS256 要求至少 32 字节）"; exit 1
    }
    # 本机 3306 被 Windows 版 MySQL 占用，容器映射到 3307
    $dbPort = if ($env:DB_PORT) { $env:DB_PORT } else { '3307' }

    # 剥离 SERVER__PORT / SERVER__HOST：Spring 宽松绑定会把它当成 server.port，端口被劫持成随机值
    Remove-Item Env:\SERVER__PORT -ErrorAction SilentlyContinue
    Remove-Item Env:\SERVER__HOST -ErrorAction SilentlyContinue

    $env:JDBC_URL          = "jdbc:mysql://localhost:$dbPort/jianai?useUnicode=true&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
    $env:DB_USER           = $dbUser
    $env:DB_PASSWORD       = $dbPass
    $env:REDIS_HOST        = 'localhost'
    $env:MQ_HOST           = 'localhost'
    $env:MQ_USER           = $mqUser
    $env:MQ_PASSWORD       = $mqPass
    $env:JIANAI_JWT_SECRET = $jwt

    $launcher = New-Launcher -Path (Join-Path $LogDir 'run-backend.cmd') -WorkDir $BackendDir `
        -EnvLines @("set `"JDBC_URL=$($env:JDBC_URL)`"",
                    "set `"DB_USER=$dbUser`"",
                    "set `"DB_PASSWORD=$dbPass`"",
                    ('set "JIANAI_PHONE_DEMO_INBOX=' + (-not $DisableDemoInbox).ToString().ToLowerInvariant() + '"'),
                    'set "REDIS_HOST=localhost"',
                    'set "MQ_HOST=localhost"',
                    "set `"MQ_USER=$mqUser`"",
                    "set `"MQ_PASSWORD=$mqPass`"",
                    "set `"JIANAI_JWT_SECRET=$jwt`"") `
        -CommandLine ('"' + $javaBin + '" -jar "' + $Jar + '"') `
        -OutFile $BackendOut -ErrFile $BackendErr

    $BackendPid = Start-Detached -CmdFile $launcher
    "$BackendPid" | Out-File -FilePath $BackendPidFile -Encoding ascii
    Write-Host "      PID=$BackendPid  JDK=$javaBin" -ForegroundColor Gray

    # 就绪判定用真实登录接口：能返回 200 说明 DB / Redis / JWT 全通，比 actuator 更可信
    $ready = Wait-Condition -Seconds $TimeoutSec -What '后端就绪' -Condition {
        $r = Invoke-LocalCurl @('-X', 'POST', 'http://localhost:8080/api/v1/auth/login',
            '-H', 'Content-Type: application/json',
            '-m', '5') -Body '{"username":"admin","password":"admin123"}'
        return ($r -match '"code"\s*:\s*200')
    }
    if (-not $ready) {
        Write-Fail "后端启动超时，查看日志：$BackendErr / $BackendOut"
        exit 1
    }
    Write-Ok '后端已就绪（登录接口自检通过）'
    # Start-Detached 返回的是 cmd 启动器的 PID；换成真正监听 8080 的 java 进程 PID，
    # 免得 pid 文件指着一个已经退出的 cmd 壳
    $BackendPid = Get-PortPid $BackendPort
    "$BackendPid" | Out-File -FilePath $BackendPidFile -Encoding ascii
}

# ==================== [4/4] 前端 ====================
$FrontendPort = 5173
$FrontendPid  = 0

if ($SkipFrontend) {
    Write-Step '4/4' '跳过前端（已指定 -SkipFrontend）'
} elseif (Test-PortListening $FrontendPort) {
    $FrontendPid = Get-PortPid $FrontendPort
    Write-Step '4/4' "前端已在运行（:5173，PID $FrontendPid），复用"
} else {
    Write-Step '4/4' '启动前端 dev server（Vite，:5173）...'

    if (-not (Test-Path (Join-Path $FrontendDir 'node_modules/vite/bin/vite.js'))) {
        Write-Fail "前端依赖未安装：$FrontendDir\node_modules"
        Write-Host '      先安装：cd 03-源码/frontend && npm install' -ForegroundColor Yellow
        exit 1
    }

    $node = Resolve-NodeDir
    if (-not $node) { Write-Fail '找不到 node >= 18（Vite 5 要求 ^18 || >=20）'; exit 1 }
    Write-Host "      node=$($node.Version) ($($node.Dir))" -ForegroundColor Gray

    $launcher = New-Launcher -Path (Join-Path $LogDir 'run-frontend.cmd') -WorkDir $FrontendDir `
        -EnvLines @("set `"PATH=$($node.Dir);%PATH%`"") `
        -CommandLine ('"' + $node.Exe + '" node_modules\vite\bin\vite.js') `
        -OutFile $FrontendOut -ErrFile $FrontendErr

    $FrontendPid = Start-Detached -CmdFile $launcher
    "$FrontendPid" | Out-File -FilePath $FrontendPidFile -Encoding ascii
    Write-Host "      PID=$FrontendPid" -ForegroundColor Gray

    $ready = Wait-Condition -Seconds 60 -What '前端就绪' -Condition {
        if (-not (Test-PortListening $FrontendPort)) { return $false }
        $code = Invoke-LocalCurl @('-o', 'NUL', '-w', '%{http_code}', '-m', '5', "http://localhost:$FrontendPort/")
        return ("$code".Trim() -eq '200')
    }
    if (-not $ready) {
        Write-Fail "前端启动超时，查看日志：$FrontendOut"
        exit 1
    }
    Write-Ok '前端已就绪'
    $FrontendPid = Get-PortPid $FrontendPort
    "$FrontendPid" | Out-File -FilePath $FrontendPidFile -Encoding ascii
}

# ==================== 汇总 ====================
Write-Host ''
Write-Host '==========================================================' -ForegroundColor Green
Write-Host '  全部就绪' -ForegroundColor Green
Write-Host '==========================================================' -ForegroundColor Green
Write-Host "  前端地址 : http://localhost:5173/" -ForegroundColor White
Write-Host "  后端地址 : http://localhost:8080/api/v1" -ForegroundColor White
Write-Host "  MQ 管理台 : http://localhost:15672/  (jianai / Jianai@2026)" -ForegroundColor White
Write-Host ''
Write-Host '  演示账号：' -ForegroundColor Gray
Write-Host '    admin      / admin123     全平台管理员（ALL）'
Write-Host '    manager01  / manager123   店长（store=1）'
Write-Host '    barber01   / barber123    技师（store=2, barber_id=4）'
Write-Host '    customer01 / customer123  顾客（member_id=4）'
Write-Host ''
Write-Host "  后端 PID : $BackendPid   日志: $BackendOut"
Write-Host "  前端 PID : $FrontendPid  日志: $FrontendOut"
Write-Host '  一键停止 : 03-源码\deploy\stop-all.ps1'
Write-Host ''

if (-not $NoBrowser) {
    Start-Process 'http://localhost:5173/'
}
exit 0

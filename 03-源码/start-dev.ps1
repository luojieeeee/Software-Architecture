$ErrorActionPreference = "Stop"

param(
    [switch]$NoBrowser
)

$rootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$deployDir = Join-Path $rootDir "deploy"
$frontendDir = Join-Path $rootDir "frontend"
$backendDir = Join-Path $rootDir "backend"
$runDir = Join-Path $rootDir ".run"

function Write-Step([string]$Message) {
    Write-Host ""
    Write-Host ("==> {0}" -f $Message) -ForegroundColor Cyan
}

function Fail([string]$Message) {
    Write-Host ""
    Write-Host ("ERROR: {0}" -f $Message) -ForegroundColor Red
    exit 1
}

function Test-PortAvailable([int]$Port) {
    $listener = $null
    try {
        $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $Port)
        $listener.Start()
        return $true
    } catch {
        return $false
    } finally {
        if ($listener) {
            $listener.Stop()
        }
    }
}

function Get-FreePort([int]$PreferredPort) {
    if (Test-PortAvailable -Port $PreferredPort) {
        return $PreferredPort
    }
    for ($port = $PreferredPort + 1; $port -le $PreferredPort + 50; $port++) {
        if (Test-PortAvailable -Port $port) {
            return $port
        }
    }
    Fail ("找不到可用端口，起始端口为 {0}" -f $PreferredPort)
}

function Ensure-Command([string]$Name, [string]$Hint) {
    if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) {
        Fail $Hint
    }
}

function Resolve-NodeExe() {
    $candidates = @()
    $cmd = Get-Command node -ErrorAction SilentlyContinue
    if ($cmd) {
        $candidates += $cmd.Source
    }
    $candidates += "E:\nodejs\node.exe"
    $candidates += "C:\Program Files\nodejs\node.exe"

    foreach ($candidate in ($candidates | Select-Object -Unique)) {
        if (-not $candidate) { continue }
        if (-not (Test-Path $candidate)) { continue }
        try {
            $major = & $candidate -p "process.versions.node.split('.')[0]" 2>$null
            if ([int]$major -ge 18) {
                return $candidate
            }
        } catch {
        }
    }
    Fail "未找到 Node.js 18+。当前前端使用 Vite 5，请先安装或切换到 Node 18/20。"
}

function Resolve-JavaExe() {
    $candidates = @()
    if ($env:JAVA_HOME) {
        $candidates += (Join-Path $env:JAVA_HOME "bin\java.exe")
    }
    $candidates += "E:\JDK17\bin\java.exe"
    $cmd = Get-Command java -ErrorAction SilentlyContinue
    if ($cmd) {
        $candidates += $cmd.Source
    }

    foreach ($candidate in ($candidates | Select-Object -Unique)) {
        if (-not $candidate) { continue }
        if (-not (Test-Path $candidate)) { continue }
        try {
            $versionText = (& $candidate -version 2>&1 | Out-String)
            if ($versionText -like '*version "17*') {
                return $candidate
            }
        } catch {
        }
    }
    Fail "未找到可用的 JDK 17。请设置 JAVA_HOME，或确认 E:\JDK17\bin\java.exe 存在。"
}

function Resolve-MavenHome() {
    $candidates = @(
        "D:\Programs\IntelliJ IDEA Ultimate\plugins\maven\lib\maven3",
        "C:\Program Files\JetBrains\IntelliJ IDEA Ultimate\plugins\maven\lib\maven3",
        $env:M2_HOME,
        $env:MAVEN_HOME
    ) | Where-Object { $_ }

    foreach ($candidate in ($candidates | Select-Object -Unique)) {
        if (-not (Test-Path $candidate)) { continue }
        $jar = Get-ChildItem -Path (Join-Path $candidate "boot\plexus-classworlds-*.jar") -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($jar) {
            return $candidate
        }
    }
    Fail "未找到 Maven。请安装 Maven，或使用 IntelliJ IDEA 自带 Maven。"
}

function Read-SimpleEnvFile([string]$FilePath) {
    $result = @{}
    if (-not (Test-Path $FilePath)) {
        return $result
    }
    foreach ($line in Get-Content -Path $FilePath) {
        if (-not $line) { continue }
        $trimmed = $line.Trim()
        if (-not $trimmed) { continue }
        if ($trimmed.StartsWith("#")) { continue }
        $parts = $trimmed -split "=", 2
        if ($parts.Count -ne 2) { continue }
        $result[$parts[0].Trim()] = $parts[1].Trim()
    }
    return $result
}

function Ensure-EnvFile([string]$EnvFile, [string]$TemplateFile) {
    if (-not (Test-Path $EnvFile)) {
        Copy-Item $TemplateFile $EnvFile
        Write-Host ("已生成 {0}" -f $EnvFile) -ForegroundColor Yellow
    }
}

function Test-DockerReady() {
    try {
        docker info *> $null
        return $true
    } catch {
        return $false
    }
}

function Wait-ContainerHealthy([string]$ContainerName, [int]$TimeoutSeconds) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $status = ""
        try {
            $status = (docker inspect --format "{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}" $ContainerName 2>$null).Trim()
        } catch {
            $status = ""
        }
        if ($status -eq "healthy") {
            Write-Host ("{0} -> healthy" -f $ContainerName) -ForegroundColor Green
            return
        }
        Start-Sleep -Seconds 3
    }
    Fail ("等待容器健康超时：{0}" -f $ContainerName)
}

function Write-ChildFile([string]$Path, [string]$Content) {
    $dir = Split-Path -Parent $Path
    if (-not (Test-Path $dir)) {
        New-Item -ItemType Directory -Path $dir | Out-Null
    }
    [System.IO.File]::WriteAllText($Path, $Content, [System.Text.Encoding]::ASCII)
}

Write-Step "检查运行目录"
if (-not (Test-Path $runDir)) {
    New-Item -ItemType Directory -Path $runDir | Out-Null
}

Write-Step "检查基础命令"
Ensure-Command -Name docker -Hint "未找到 docker 命令。请先安装并启动 Docker Desktop。"
Ensure-Command -Name "npm.cmd" -Hint "未找到 npm。请先安装 Node.js 18+。"
if (-not (Test-DockerReady)) {
    Fail "Docker Engine 未就绪。请先启动 Docker Desktop，等待显示 Engine running。"
}

$nodeExe = Resolve-NodeExe
$javaExe = Resolve-JavaExe
$mavenHome = Resolve-MavenHome
$npmCmd = (Get-Command "npm.cmd" -ErrorAction Stop).Source
$envFile = Join-Path $deployDir ".env"
$envTemplateFile = Join-Path $deployDir ".env.example"
Ensure-EnvFile -EnvFile $envFile -TemplateFile $envTemplateFile
$deployEnv = Read-SimpleEnvFile -FilePath $envFile

$mysqlPort = Get-FreePort -PreferredPort 3306
$redisPort = Get-FreePort -PreferredPort 6379
$mqPort = Get-FreePort -PreferredPort 5672
$mqManagePort = Get-FreePort -PreferredPort 15672
$backendPort = Get-FreePort -PreferredPort 8080
$frontendPort = Get-FreePort -PreferredPort 5173

Write-Step "启动中间件容器"
$env:MYSQL_HOST_PORT = [string]$mysqlPort
$env:REDIS_HOST_PORT = [string]$redisPort
$env:MQ_HOST_PORT = [string]$mqPort
$env:MQ_MANAGEMENT_HOST_PORT = [string]$mqManagePort
docker compose -f (Join-Path $deployDir "docker-compose.yml") up -d mysql redis rabbitmq
Wait-ContainerHealthy -ContainerName "jianai-mysql" -TimeoutSeconds 180
Wait-ContainerHealthy -ContainerName "jianai-redis" -TimeoutSeconds 90
Wait-ContainerHealthy -ContainerName "jianai-rabbitmq" -TimeoutSeconds 180

Write-Step "检查前端依赖"
if (-not (Test-Path (Join-Path $frontendDir "node_modules"))) {
    Push-Location $frontendDir
    try {
        & $npmCmd install
    } finally {
        Pop-Location
    }
}

$dbUser = if ($deployEnv.ContainsKey("MYSQL_USER")) { $deployEnv["MYSQL_USER"] } else { "jianai" }
$dbPassword = if ($deployEnv.ContainsKey("MYSQL_PASSWORD")) { $deployEnv["MYSQL_PASSWORD"] } else { "Jianai@2026" }
$mqUser = if ($deployEnv.ContainsKey("MQ_USER")) { $deployEnv["MQ_USER"] } else { "jianai" }
$mqPassword = if ($deployEnv.ContainsKey("MQ_PASS")) { $deployEnv["MQ_PASS"] } else { "Jianai@2026" }
$jwtSecret = if ($deployEnv.ContainsKey("JWT_SECRET")) { $deployEnv["JWT_SECRET"] } else { "jianai-jwt-dev-secret-key-please-override-1234567890" }

$classworldsJar = Get-ChildItem -Path (Join-Path $mavenHome "boot\plexus-classworlds-*.jar") | Sort-Object Name | Select-Object -First 1
$m2Conf = Join-Path $mavenHome "bin\m2.conf"
$jansiPath = Join-Path $mavenHome "lib\jansi-native"
$backendScript = Join-Path $runDir "start-backend.generated.ps1"
$frontendScript = Join-Path $runDir "start-frontend.generated.ps1"

$backendTemplate = @'
$ErrorActionPreference = "Stop"
Set-Location "__BACKEND_DIR__"
Write-Host "Backend -> http://localhost:__BACKEND_PORT__" -ForegroundColor Cyan
Write-Host "Swagger -> http://localhost:__BACKEND_PORT__/swagger-ui.html" -ForegroundColor Cyan
Write-Host "MySQL/Redis/MQ -> localhost:__MYSQL_PORT__ / __REDIS_PORT__ / __MQ_PORT__" -ForegroundColor Cyan
$env:JDBC_URL = "jdbc:mysql://localhost:__MYSQL_PORT__/jianai?useUnicode=true&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USER = "__DB_USER__"
$env:DB_PASSWORD = "__DB_PASSWORD__"
$env:REDIS_HOST = "localhost"
$env:REDIS_PORT = "__REDIS_PORT__"
$env:MQ_HOST = "localhost"
$env:MQ_PORT = "__MQ_PORT__"
$env:MQ_USER = "__MQ_USER__"
$env:MQ_PASSWORD = "__MQ_PASSWORD__"
$env:JIANAI_JWT_SECRET = "__JWT_SECRET__"
$env:SERVER_PORT = "__BACKEND_PORT__"
$javaArgs = @("-classpath", "__CW_JAR__", "-Dclassworlds.conf=__M2_CONF__", "-Dmaven.home=__MAVEN_HOME__", "-Dlibrary.jansi.path=__JANSI_PATH__", "-Dmaven.multiModuleProjectDirectory=__BACKEND_DIR__", "org.codehaus.plexus.classworlds.launcher.Launcher", "-pl", "jianai-app", "-am", "spring-boot:run")
& "__JAVA_EXE__" @javaArgs
'@
$frontendTemplate = @'
$ErrorActionPreference = "Stop"
Set-Location "__FRONTEND_DIR__"
Write-Host "Frontend -> http://localhost:__FRONTEND_PORT__" -ForegroundColor Cyan
Write-Host "API Base -> http://localhost:__BACKEND_PORT__" -ForegroundColor Cyan
$env:VITE_API_BASE = "http://localhost:__BACKEND_PORT__"
$viteScript = Join-Path $PWD "node_modules\vite\bin\vite.js"
$viteArgs = @($viteScript, "--host", "0.0.0.0", "--port", "__FRONTEND_PORT__")
& "__NODE_EXE__" @viteArgs
'@

$backendContent = $backendTemplate.
    Replace("__BACKEND_DIR__", $backendDir).
    Replace("__BACKEND_PORT__", [string]$backendPort).
    Replace("__MYSQL_PORT__", [string]$mysqlPort).
    Replace("__REDIS_PORT__", [string]$redisPort).
    Replace("__MQ_PORT__", [string]$mqPort).
    Replace("__DB_USER__", $dbUser).
    Replace("__DB_PASSWORD__", $dbPassword).
    Replace("__MQ_USER__", $mqUser).
    Replace("__MQ_PASSWORD__", $mqPassword).
    Replace("__JWT_SECRET__", $jwtSecret).
    Replace("__CW_JAR__", $classworldsJar.FullName).
    Replace("__M2_CONF__", $m2Conf).
    Replace("__MAVEN_HOME__", $mavenHome).
    Replace("__JANSI_PATH__", $jansiPath).
    Replace("__JAVA_EXE__", $javaExe)
$frontendContent = $frontendTemplate.
    Replace("__FRONTEND_DIR__", $frontendDir).
    Replace("__FRONTEND_PORT__", [string]$frontendPort).
    Replace("__BACKEND_PORT__", [string]$backendPort).
    Replace("__NODE_EXE__", $nodeExe)

Write-ChildFile -Path $backendScript -Content $backendContent
Write-ChildFile -Path $frontendScript -Content $frontendContent

Write-Step "拉起后端与前端窗口"
Start-Process -FilePath "powershell.exe" -ArgumentList @("-NoExit", "-ExecutionPolicy", "Bypass", "-File", $backendScript) | Out-Null
Start-Sleep -Seconds 4
Start-Process -FilePath "powershell.exe" -ArgumentList @("-NoExit", "-ExecutionPolicy", "Bypass", "-File", $frontendScript) | Out-Null

if (-not $NoBrowser) {
    Start-Sleep -Seconds 3
    Start-Process ("http://localhost:{0}" -f $frontendPort) | Out-Null
}

Write-Step "启动完成"
Write-Host ("前端地址: http://localhost:{0}" -f $frontendPort) -ForegroundColor Green
Write-Host ("后端地址: http://localhost:{0}" -f $backendPort) -ForegroundColor Green
Write-Host ("Swagger : http://localhost:{0}/swagger-ui.html" -f $backendPort) -ForegroundColor Green
Write-Host ("RabbitMQ: http://localhost:{0}" -f $mqManagePort) -ForegroundColor Green
Write-Host "关闭方式：前端/后端直接关各自窗口；中间件执行 docker compose -f .\deploy\docker-compose.yml down。" -ForegroundColor Yellow

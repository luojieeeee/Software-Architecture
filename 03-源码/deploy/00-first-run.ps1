# ==========================================================
# JianAi - First run preparation
#
# ASCII-only on purpose: safe under Windows PowerShell 5.1
# (PS 5.1 mangles UTF-8 without BOM -> never put CJK comments here)
#
# WHY THIS SCRIPT EXISTS:
#   The project lives at E:\Software Architecture\S26051198... - a path with
#   a SPACE and CHINESE characters. Docker Desktop bind mounts frequently
#   fail to mount such paths into WSL. So we copy the few deploy files to a
#   plain ASCII, space-free directory and run compose from there.
#
# HOW BIG IS IT:
#   The whole deploy folder is ~56 KB (6 text files). Nothing heavy here.
#   Real Docker disk usage goes to the WSL data dir (see 01-fix-wsl.ps1),
#   which lives on E:\DockerWsl - not here, and not on C:.
#
# USAGE:
#   powershell -ExecutionPolicy Bypass -File .\00-first-run.ps1
#   powershell -ExecutionPolicy Bypass -File .\00-first-run.ps1 -TargetDir "F:\jianai-deploy"
# ==========================================================

param(
    [string]$TargetDir = "E:\jianai-deploy"
)

$ErrorActionPreference = "Stop"

$src = Split-Path -Parent $MyInvocation.MyCommand.Path

# ---------- validate target drive ----------
$drive = $TargetDir.Substring(0,1).ToUpper()
$psd   = Get-PSDrive -Name $drive -ErrorAction SilentlyContinue
if (-not $psd) {
    Write-Host ("ERROR: no such drive {0}:" -f $drive) -ForegroundColor Red
    exit 1
}
$freeGB = [math]::Round($psd.Free / 1GB, 1)
if ($freeGB -lt 5) {
    Write-Host ("ERROR: {0}: only {1} GB free - too tight." -f $drive, $freeGB) -ForegroundColor Red
    Write-Host "Pick another volume (E: or G: have hundreds of GB free)."
    exit 1
}

Write-Host "=== JianAi deploy preparation ===" -ForegroundColor Cyan
Write-Host ("  source : {0}" -f $src)
Write-Host ("  target : {0}" -f $TargetDir)
Write-Host ("  drive {0}: {1} GB free" -f $drive, $freeGB)
Write-Host ""

if ($TargetDir -match '[^ -~]') {
    Write-Host "WARNING: target path contains non-ASCII characters." -ForegroundColor Yellow
    Write-Host "         Use something like E:\jianai-deploy instead."
}
if ($TargetDir -match ' ') {
    Write-Host "WARNING: target path contains a space." -ForegroundColor Yellow
    Write-Host "         This is the very thing we are trying to avoid."
}

# ---------- copy ----------
Write-Host "[1/3] Creating directories"
if (-not (Test-Path $TargetDir)) { New-Item -ItemType Directory -Path $TargetDir | Out-Null }
if (-not (Test-Path (Join-Path $TargetDir "initdb"))) {
    New-Item -ItemType Directory -Path (Join-Path $TargetDir "initdb") | Out-Null
}
Write-Host ("      ok  {0}" -f $TargetDir)

Write-Host "[2/3] Copying deploy files (a few KB total)"
$files = @("docker-compose.yml","nginx.conf",".env.example","Dockerfile","backup.sh")
$bytes = 0
foreach ($f in $files) {
    $p = Join-Path $src $f
    if (Test-Path $p) {
        Copy-Item $p $TargetDir -Force
        $bytes += (Get-Item $p).Length
    } else {
        Write-Host ("      skip {0} (missing)" -f $f) -ForegroundColor Yellow
    }
}
Write-Host ("      copied {0} files, {1} bytes" -f $files.Count, $bytes)

Write-Host "[3/3] Generating .env"
$envFile = Join-Path $TargetDir ".env"
if (-not (Test-Path $envFile)) {
    Copy-Item (Join-Path $TargetDir ".env.example") $envFile -Force
    Write-Host "      created .env from template"
} else {
    Write-Host "      .env already exists, keeping it"
}

# ---------- done ----------
Write-Host ""
Write-Host "=== DONE ===" -ForegroundColor Green
Write-Host ""
Write-Host "NOTE: this folder holds only config text files (~$bytes bytes)."
Write-Host "Docker images, containers and named volumes do NOT go here -"
Write-Host "they live in the WSL virtual disk at E:\DockerWsl."
Write-Host ""
Write-Host "Next steps (PowerShell or Git Bash):"
Write-Host "  cd $TargetDir"
Write-Host "  docker compose pull"
Write-Host "  docker compose up -d mysql redis rabbitmq"
Write-Host "  docker compose ps"

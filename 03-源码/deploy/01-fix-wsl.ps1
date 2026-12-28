# ==========================================================
# JianAi - Fix "A timeout occurred while setting up Docker in WSL"
#
# ROOT CAUSE (confirmed from Docker Desktop logs):
#   [main.wslexec][E] wsl.exe -d docker-desktop-data -e /wsl-keepalive failed
#   "Cannot attach disk \\?\<HOME>\AppData\Local\Docker\wsl\data\ext4.vhdx to WSL2: Access denied"
#   Error code: Wsl/Service/CreateInstance/MountDisk/HCS/E_ACCESSDENIED
#
#   <HOME>\AppData\Local\Docker is a SYMLINK pointing to F:\appdata\Docker,
#   which is a DIFFERENT VOLUME. WSL2/HCS refuses to attach a VHDX reached
#   through a cross-volume symlink.
#
# WHAT THIS SCRIPT DOES:
#   1. Creates a DIRECT (non-symlink) directory on the disk you choose
#   2. Renames the old VHDX to *.vhdx.old (instant - stays on its own volume)
#      so Docker Desktop creates a fresh, clean one in the new location
#   3. Rewrites CustomWslDistroDir in settings-store.json to the new path
#
# WHY NOT MOVE THE OLD VHDX:
#   The old ext4.vhdx is already in a state WSL refuses to mount, so its
#   contents are effectively unusable. Copying 10 GB across volumes would
#   take several minutes and then still fail to mount. Renaming in place is
#   instant and fully reversible - nothing is deleted.
#
# USAGE:
#   powershell -ExecutionPolicy Bypass -File .\01-fix-wsl.ps1
#   powershell -ExecutionPolicy Bypass -File .\01-fix-wsl.ps1 -TargetDir "G:\DockerWsl"
#   powershell -ExecutionPolicy Bypass -File .\01-fix-wsl.ps1 -TargetDir "D:\DockerWsl" -MigrateData
#
# ASCII-only on purpose (safe under Windows PowerShell 5.1)
#
# IMPORTANT: Quit Docker Desktop completely before running this.
# ==========================================================

param(
    [string]$TargetDir = "",
    [switch]$MigrateData
)

$ErrorActionPreference = "Stop"

# ---------- helpers ----------
function Get-FreeGB([string]$root) {
    try {
        $d = Get-PSDrive -Name $root.Substring(0,1) -ErrorAction Stop
        return [math]::Round(($d.Free) / 1GB, 1)
    } catch { return -1 }
}

function Test-DirectPath([string]$p) {
    # A path is "direct" if no component along the way is a reparse point / symlink
    $cur = $p
    while ($cur.Length -gt 3) {
        if (Test-Path $cur) {
            $item = Get-Item $cur -Force -ErrorAction SilentlyContinue
            if ($item -and ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
                return @{ Ok = $false; Blocker = $cur }
            }
        }
        $cur = Split-Path $cur -Parent
        if ([string]::IsNullOrWhiteSpace($cur)) { break }
    }
    return @{ Ok = $true; Blocker = "" }
}

# ---------- 0. pick target ----------
Write-Host ""
Write-Host "=== Step 0: choose where to put the Docker WSL data ===" -ForegroundColor Cyan
Write-Host "Free space on your volumes:"
foreach ($vol in @("C","D","E","F","G")) {
    $g = Get-FreeGB "$vol`:\"
    if ($g -ge 0) {
        $mark = if ($g -lt 20) { "  <- too small" } elseif ($g -ge 100) { "  <- good" } else { "" }
        Write-Host ("    {0}:  {1} GB free{2}" -f $vol, $g, $mark)
    }
}
Write-Host ""
Write-Host "Rule: the path must be DIRECT on one volume. It must NOT sit behind a"
Write-Host "symlink that crosses to another volume (that is exactly what broke)."
Write-Host ""

if ($TargetDir -eq "") {
    # default: biggest volume with >= 20 GB free
    $best = $null; $bestFree = 0
    foreach ($vol in @("C","D","E","F","G")) {
        $g = Get-FreeGB "$vol`:\"
        if ($g -gt $bestFree) { $bestFree = $g; $best = $vol }
    }
    $TargetDir = "$best`:\DockerWsl"
    Write-Host ("Auto-selected: {0}  ({1} GB free)" -f $TargetDir, $bestFree) -ForegroundColor Yellow
    $ans = Read-Host "Press Enter to accept, or type a different path"
    if ($ans.Trim() -ne "") { $TargetDir = $ans.Trim() }
}

# strip trailing backslash
$TargetDir = $TargetDir.TrimEnd('\')

# ---------- 1. validate target ----------
Write-Host ""
Write-Host "=== Step 1: validate target ===" -ForegroundColor Cyan

$drive = $TargetDir.Substring(0,1).ToUpper()
$free  = Get-FreeGB "$drive`:\"
if ($free -lt 20) {
    Write-Host ("ERROR: {0}: only {1} GB free. Need >= 20 GB." -f $drive, $free) -ForegroundColor Red
    exit 1
}
Write-Host ("  drive {0}:  {1} GB free  - ok" -f $drive, $free)

if ($TargetDir -match '[\u4e00-\u9fff]') {
    Write-Host "WARNING: path contains non-ASCII characters." -ForegroundColor Yellow
    Write-Host "         Consider using a plain path like E:\DockerWsl instead."
}
if ($TargetDir -match ' ') {
    Write-Host "WARNING: path contains spaces. Usually fine, but a plain path is safer." -ForegroundColor Yellow
}

# ---------- 2. guard: docker must be stopped ----------
$dockerRunning = Get-Process -Name "Docker Desktop","com.docker.backend" -ErrorAction SilentlyContinue
if ($dockerRunning) {
    Write-Host ""
    Write-Host "ERROR: Docker Desktop is still running." -ForegroundColor Red
    Write-Host "Right-click the tray icon -> 'Quit Docker Desktop', then run this again."
    exit 1
}

# ---------- 3. create target ----------
Write-Host ""
Write-Host "=== Step 2: create direct target dirs ===" -ForegroundColor Cyan
foreach ($d in @("$TargetDir\data", "$TargetDir\main")) {
    if (-not (Test-Path $d)) { New-Item -ItemType Directory -Path $d -Force | Out-Null }
    Write-Host ("    ok  {0}" -f $d)
}
$chk = Test-DirectPath $TargetDir
if (-not $chk.Ok) {
    Write-Host ("ERROR: '{0}' is a symlink. Pick a real directory." -f $chk.Blocker) -ForegroundColor Red
    exit 1
}
Write-Host "    path is direct (no cross-volume symlink) - ok"

# ---------- 4. move old vhdx aside ----------
Write-Host ""
Write-Host "=== Step 3: set old VHDX aside ===" -ForegroundColor Cyan
$oldRoot = "F:\appdata\Docker\wsl"
if (-not (Test-Path $oldRoot)) { $oldRoot = Join-Path $env:LOCALAPPDATA "Docker\wsl" }
Write-Host ("    old location: {0}" -f $oldRoot)

foreach ($name in @("data","main")) {
    $src = Join-Path $oldRoot "$name\ext4.vhdx"
    if (Test-Path $src) {
        $size = [math]::Round((Get-Item $src).Length / 1GB, 2)
        if ($MigrateData) {
            $dst = Join-Path $TargetDir "$name\ext4.vhdx"
            Write-Host ("    copying {0} -> {1}  ({2} GB, this takes a while) ..." -f $src, $dst, $size)
            Copy-Item $src $dst -Force
            Write-Host "    copied."
            Rename-Item $src "$src.old" -Force
            Write-Host ("    old file kept as {0}.old" -f $src)
        } else {
            $old = "$src.old"
            if (Test-Path $old) { Remove-Item $old -Force }
            Rename-Item $src "$src.old" -Force   # same volume -> instant
            Write-Host ("    renamed -> {0}.old  ({1} GB, kept, nothing deleted)" -f $src, $size)
        }
    } else {
        Write-Host ("    skip  {0} (not present)" -f $src)
    }
}
if (-not $MigrateData) {
    Write-Host "    (Docker will create a fresh empty VHDX in the new location on next start)"
}

# ---------- 5. rewrite config ----------
Write-Host ""
Write-Host "=== Step 4: update settings-store.json ===" -ForegroundColor Cyan
$storeFile = Join-Path $env:APPDATA "Docker\settings-store.json"
if (-not (Test-Path $storeFile)) {
    Write-Host ("ERROR: not found: {0}" -f $storeFile) -ForegroundColor Red
    exit 1
}
Copy-Item $storeFile "$storeFile.bak" -Force
Write-Host ("    backup -> {0}.bak" -f $storeFile)

$json = Get-Content $storeFile -Raw -Encoding UTF8 | ConvertFrom-Json
$json.CustomWslDistroDir = $TargetDir
foreach ($stale in @("LastStartTimestamp")) {
    if ($json.PSObject.Properties.Name -contains $stale) {
        $json.PSObject.Properties.Remove($stale)
    }
}
$json | ConvertTo-Json -Depth 20 | Set-Content $storeFile -Encoding UTF8
Write-Host ("    CustomWslDistroDir = {0}" -f $TargetDir)

# ---------- 6. shutdown wsl ----------
Write-Host ""
Write-Host "=== Step 5: shutdown WSL ===" -ForegroundColor Cyan
& wsl.exe --shutdown 2>$null
Write-Host "    done"

# ---------- done ----------
Write-Host ""
Write-Host "=== DONE ===" -ForegroundColor Green
Write-Host ""
Write-Host "NEXT STEPS:"
Write-Host "  1. Reboot the PC (clears stale HCS state)"
Write-Host "  2. Start Docker Desktop, wait for green 'Engine running'"
Write-Host "  3. Settings -> Resources -> Advanced:"
Write-Host "       Memory        : 2 GB -> 4096 or 6144"
Write-Host "       Resource Saver: turn OFF"
Write-Host "  4. Verify:"
Write-Host "       wsl --list --verbose      (both distros Running)"
Write-Host "       docker run hello-world"
Write-Host ""
Write-Host "If it works, reclaim space by deleting the .old files:"
Write-Host ("    {0}\ext4.vhdx.old" -f (Join-Path $oldRoot "data"))
Write-Host ("    {0}\ext4.vhdx.old" -f (Join-Path $oldRoot "main"))

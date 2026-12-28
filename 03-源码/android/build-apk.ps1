param(
    [string]$SdkPath = $env:ANDROID_SDK_ROOT,
    [string]$OutputPath = (Join-Path $PSScriptRoot '..\..\04-演示\JianAi-Customer.apk'),
    [ValidateRange(1, 2100000000)][int]$VersionCode = 1,
    [string]$VersionName = '1.0-demo'
)

$ErrorActionPreference = 'Stop'
if (-not $SdkPath) { $SdkPath = $env:ANDROID_HOME }
if (-not $SdkPath) { $SdkPath = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }

$platformJar = Join-Path $SdkPath 'platforms\android-35\android.jar'
$buildTools = Join-Path $SdkPath 'build-tools\34.0.0'
$frontend = Join-Path $PSScriptRoot '..\frontend'
$keystore = Join-Path $env:USERPROFILE '.android\debug.keystore'
$output = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath)
$stage = Join-Path ([System.IO.Path]::GetTempPath()) ([System.Guid]::NewGuid().ToString())

function Invoke-BuildCommand([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "命令执行失败 ($LASTEXITCODE) $Program" }
}

if (-not $env:JAVA_HOME) { throw '请将 JAVA_HOME 设置为 JDK 17 目录。' }
if (-not (Test-Path -LiteralPath $platformJar) -or -not (Test-Path -LiteralPath $buildTools)) {
    throw 'Android SDK 需要 platforms;android-35 和 build-tools;34.0.0。'
}

try {
    Push-Location $frontend
    try {
        Invoke-BuildCommand 'npm.cmd' @('run', 'build:apk')
    } finally {
        Pop-Location
    }

    New-Item -ItemType Directory -Path $stage | Out-Null
    $webDist = (Resolve-Path -LiteralPath (Join-Path $frontend 'dist-apk')).Path
    $classes = Join-Path $stage 'classes'
    $dex = Join-Path $stage 'dex'
    New-Item -ItemType Directory -Path $classes,$dex | Out-Null
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'AndroidManifest.xml'),(Join-Path $PSScriptRoot 'res'),(Join-Path $PSScriptRoot 'src') -Destination $stage -Recurse

    $resourceArchive = Join-Path $stage 'res.zip'
    $unsigned = Join-Path $stage 'unsigned.apk'
    $aligned = Join-Path $stage 'aligned.apk'
    $aapt2 = Join-Path $buildTools 'aapt2.exe'
    Invoke-BuildCommand $aapt2 @('compile', '--dir', (Join-Path $stage 'res'), '-o', $resourceArchive)
    Invoke-BuildCommand $aapt2 @('link', '-I', $platformJar, '--manifest', (Join-Path $stage 'AndroidManifest.xml'),
        '--version-code', "$VersionCode", '--version-name', $VersionName, '-o', $unsigned, $resourceArchive)

    $sources = Get-ChildItem -LiteralPath (Join-Path $stage 'src') -Recurse -Filter '*.java'
    Invoke-BuildCommand (Join-Path $env:JAVA_HOME 'bin\javac.exe') (@('--release', '8', '-encoding', 'UTF-8',
        '-classpath', $platformJar, '-d', $classes) + $sources.FullName)
    $classFiles = Get-ChildItem -LiteralPath $classes -Recurse -Filter '*.class'
    Invoke-BuildCommand (Join-Path $buildTools 'd8.bat') (@('--lib', $platformJar, '--min-api', '24', '--output', $dex) + $classFiles.FullName)

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::Open($unsigned, [System.IO.Compression.ZipArchiveMode]::Update)
    try {
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, (Join-Path $dex 'classes.dex'), 'classes.dex') | Out-Null
        # Android AssetManager expects forward slashes in APK entry names.
        foreach ($file in Get-ChildItem -LiteralPath $webDist -File -Recurse) {
            $relativePath = $file.FullName.Substring($webDist.Length + 1).Replace('\', '/')
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, "assets/web/$relativePath") | Out-Null
        }
    } finally {
        $archive.Dispose()
    }
    Invoke-BuildCommand (Join-Path $buildTools 'zipalign.exe') @('-f', '4', $unsigned, $aligned)

    if (-not (Test-Path -LiteralPath $keystore)) {
        New-Item -ItemType Directory -Path (Split-Path -Parent $keystore) -Force | Out-Null
        Invoke-BuildCommand (Join-Path $env:JAVA_HOME 'bin\keytool.exe') @('-genkeypair', '-keystore', $keystore,
            '-storepass', 'android', '-keypass', 'android', '-alias', 'androiddebugkey',
            '-dname', 'CN=Android Debug,O=Android,C=US', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000')
    }

    $apksigner = Join-Path $buildTools 'apksigner.bat'
    $signed = Join-Path $stage 'customer.apk'
    Invoke-BuildCommand $apksigner @('sign', '--ks', $keystore, '--ks-key-alias', 'androiddebugkey',
        '--ks-pass', 'pass:android', '--key-pass', 'pass:android', '--out', $signed, $aligned)
    Invoke-BuildCommand $apksigner @('verify', '--verbose', $signed)
    Invoke-BuildCommand (Join-Path $buildTools 'zipalign.exe') @('-c', '4', $signed)
    New-Item -ItemType Directory -Path (Split-Path -Parent $output) -Force | Out-Null
    Copy-Item -LiteralPath $signed -Destination $output -Force
    Get-Item -LiteralPath $output | Select-Object FullName,Length
} finally {
    if (Test-Path -LiteralPath $stage) {
        $stageFullPath = (Resolve-Path -LiteralPath $stage).Path
        if ($stageFullPath -eq $stage -and (Split-Path -Parent $stageFullPath) -eq [System.IO.Path]::GetTempPath().TrimEnd('\')) {
            Remove-Item -LiteralPath $stageFullPath -Recurse -Force
        }
    }
}

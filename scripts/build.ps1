# Build KunciTV and copy the APK to dist\.
# Usage:
#   powershell -ExecutionPolicy Bypass -File scripts\build.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\build.ps1 -Release

param(
    [switch]$Release
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)

function Test-Jdk17([string]$dir) {
    if (-not $dir) { return $false }
    $java = Join-Path $dir "bin\java.exe"
    if (!(Test-Path $java)) { return $false }
    $old = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $out = (& $java -version 2>&1 | Out-String)
    $ErrorActionPreference = $old
    return ($out -match 'version "17\.')
}

function Find-Jdk17 {
    $candidates = @(
        $env:JAVA_HOME,
        "C:\Program Files\Microsoft\jdk-17*",
        "C:\Program Files\Java\jdk-17*",
        "C:\Program Files\Eclipse Adoptium\jdk-17*",
        "$env:LOCALAPPDATA\Programs\Android Studio\jbr"
    )
    foreach ($c in $candidates) {
        if (-not $c) { continue }
        foreach ($dir in (Get-Item $c -ErrorAction SilentlyContinue)) {
            if (Test-Jdk17 $dir.FullName) { return $dir.FullName }
        }
    }
    return $null
}

$jdk = Find-Jdk17
if (-not $jdk) {
    Write-Host "JDK 17 tidak ditemukan. Set JAVA_HOME ke folder JDK 17." -ForegroundColor Red
    exit 1
}
$env:JAVA_HOME = $jdk
Write-Host "JDK: $jdk"

Push-Location $root
try {
    if ($Release) {
        & ".\gradlew.bat" :app:assembleRelease --console=plain
        $apk = Join-Path $root "app\build\outputs\apk\release\app-release.apk"
        $variant = "release"
    } else {
        & ".\gradlew.bat" :app:assembleDebug --console=plain
        $apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
        $variant = "debug"
    }

    if ($LASTEXITCODE -ne 0) { throw "Build gagal (exit $LASTEXITCODE)" }
    if (!(Test-Path $apk)) { throw "APK tidak ditemukan: $apk" }

    $gradle = Get-Content (Join-Path $root "app\build.gradle.kts") -Raw
    $version = "1.0.0"
    if ($gradle -match 'versionName\s*=\s*"([^"]+)"') { $version = $Matches[1] }

    $dist = Join-Path $root "dist"
    New-Item -ItemType Directory -Force -Path $dist | Out-Null
    $out = Join-Path $dist "KunciTV-$version-$variant.apk"
    $generic = Join-Path $dist "KunciTV-$version.apk"
    Copy-Item $apk $out -Force
    Copy-Item $apk $generic -Force

    $size = [math]::Round((Get-Item $out).Length / 1MB, 1)
    Write-Host ""
    Write-Host "APK siap: $out ($size MB)" -ForegroundColor Green
    Write-Host "Salinan : $generic"
    Write-Host "Pasang:  adb install -r `"$generic`"" 
} finally {
    Pop-Location
}

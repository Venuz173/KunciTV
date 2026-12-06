# Connect to the TV over ADB, install KunciTV, and make it Device Owner.
# Usage:
#   powershell -ExecutionPolicy Bypass -File scripts\setup-tv.ps1 -TvIp 192.168.1.50
#   ... -TvIp 192.168.1.50 -SkipOwner     (overlay-only mode, no factory reset needed)

param(
    [Parameter(Mandatory = $true)]
    [string]$TvIp,
    [string]$Port = "5555",
    [string]$Apk = "",
    [switch]$SkipOwner
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)

function Find-Adb {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $sdk = $env:ANDROID_HOME
    if (-not $sdk) { $sdk = "$env:LOCALAPPDATA\Android\Sdk" }
    $p = Join-Path $sdk "platform-tools\adb.exe"
    if (Test-Path $p) { return $p }
    return $null
}

function Find-Apk {
    if ($Apk -and (Test-Path $Apk)) { return (Resolve-Path $Apk).Path }
    $distDir = Join-Path $root "dist"
    if (Test-Path $distDir) {
        $latest = Get-ChildItem -Path $distDir -Filter "KunciTV-*.apk" -File -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($latest) { return $latest.FullName }
    }
    $candidates = @(
        (Join-Path $root "app\build\outputs\apk\release\app-release.apk"),
        (Join-Path $root "app\build\outputs\apk\debug\app-debug.apk")
    )
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }
    return $null
}

$adb = Find-Adb
if (-not $adb) {
    Write-Host "adb tidak ditemukan. Install Android Platform-Tools atau set ANDROID_HOME." -ForegroundColor Red
    exit 1
}

$apkPath = Find-Apk
if (-not $apkPath) {
    Write-Host "APK belum ada. Jalankan dulu: scripts\build.ps1" -ForegroundColor Red
    exit 1
}

$serial = "${TvIp}:$Port"
Write-Host "Menghubungkan ke $serial ..." -ForegroundColor Cyan
& $adb connect $serial
Start-Sleep -Seconds 2

$devices = & $adb devices
if ($devices -notmatch [regex]::Escape($serial)) {
    Write-Host ""
    Write-Host "TV belum terdeteksi." -ForegroundColor Red
    Write-Host "Pastikan: Debugging ADB aktif, TV dan komputer di WiFi yang sama, dan IP benar."
    exit 1
}

Write-Host "Memasang $apkPath ..." -ForegroundColor Cyan
& $adb -s $serial install -r $apkPath
if ($LASTEXITCODE -ne 0) {
    Write-Host "Install gagal. Coba cabut pasang ulang kabel / restart debugging." -ForegroundColor Red
    exit 1
}

if (-not $SkipOwner) {
    Write-Host ""
    Write-Host "Mengaktifkan Device Owner..." -ForegroundColor Cyan
    $result = & $adb -s $serial shell dpm set-device-owner id.kuncitv.tv/.admin.AdminReceiver 2>&1
    $result | ForEach-Object { Write-Host $_ }

    if ($result -match "Success") {
        Write-Host "Device Owner aktif." -ForegroundColor Green
    } else {
        Write-Host ""
        Write-Host "Device Owner gagal (biasanya karena TV sudah punya akun Google)." -ForegroundColor Yellow
        Write-Host "Solusi: factory reset TV, lewati akun, lalu jalankan skrip ini lagi."
        Write-Host "Aplikasi tetap terpasang dan bisa dipakai mode overlay (tanpa kiosk)."
    }
}

Write-Host ""
Write-Host "Membuka KunciTV di TV..." -ForegroundColor Cyan
& $adb -s $serial shell am start -n id.kuncitv.tv/.MainActivity | Out-Null

Write-Host ""
Write-Host "Selesai. Di TV:" -ForegroundColor Green
Write-Host "  1. Isi token bot Telegram"
Write-Host "  2. Simpan PIN"
Write-Host "  3. Aktifkan Admin, Aksesibilitas, Overlay, Izin Setelan, VPN"
Write-Host "  4. Dari Telegram kirim: /pair KODE (kode tampil di layar TV)"

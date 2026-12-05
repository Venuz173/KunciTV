# Generates launcher icons (PNG) and the Android TV banner.
# Run from the KunciTV folder: powershell -ExecutionPolicy Bypass -File scripts\make_icons.ps1

Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$res  = Join-Path $root "app\src\main\res"

function New-RoundedRectPath([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

function New-Icon([int]$size, [string]$path) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.Clear([System.Drawing.Color]::FromArgb(255, 13, 27, 21))

    $s = $size / 108.0
    $green = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 84, 208, 138))
    $dark  = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 11, 18, 16))

    $screen = New-RoundedRectPath (11*$s) (22*$s) (86*$s) (57*$s) (7*$s)
    $g.FillPath($green, $screen)

    $g.FillRectangle($green, 49*$s, 72*$s, 10*$s, 11*$s)
    $base = New-RoundedRectPath (32*$s) (82*$s) (44*$s) (7*$s) (3.5*$s)
    $g.FillPath($green, $base)

    $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 11, 18, 16)), (6*$s)
    $g.DrawArc($pen, 44*$s, 33*$s, 20*$s, 20*$s, 180, 180)

    $body = New-RoundedRectPath (38*$s) (42*$s) (32*$s) (24*$s) (4*$s)
    $g.FillPath($dark, $body)

    $g.FillEllipse($green, 51*$s, 49*$s, 6*$s, 6*$s)
    $g.FillRectangle($green, 52.6*$s, 53*$s, 2.8*$s, 8*$s)

    $g.Dispose()
    $dir = Split-Path -Parent $path
    if (!(Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "icon -> $path"
}

function New-Banner([string]$path) {
    $w = 320; $h = 180
    $bmp = New-Object System.Drawing.Bitmap($w, $h)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.Clear([System.Drawing.Color]::FromArgb(255, 11, 18, 16))

    $panel = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 19, 37, 28))
    $p = New-RoundedRectPath 18 30 284 120 12
    $g.FillPath($panel, $p)

    $green = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 84, 208, 138))
    $screen = New-RoundedRectPath 36 50 248 64 8
    $g.FillPath($green, $screen)

    $g.FillRectangle($green, 150, 114, 20, 14)
    $base = New-RoundedRectPath 120 126 80 10 5
    $g.FillPath($green, $base)

    $dark = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 11, 18, 16))
    $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 11, 18, 16)), 12
    $g.DrawArc($pen, 141, 61, 38, 38, 180, 180)
    $body = New-RoundedRectPath 130 78 60 34 7
    $g.FillPath($dark, $body)

    $g.FillEllipse($green, 153, 85, 14, 14)
    $g.FillRectangle($green, 157, 94, 6, 12)

    $g.Dispose()
    $dir = Split-Path -Parent $path
    if (!(Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "banner -> $path"
}

New-Icon 48  (Join-Path $res "mipmap-mdpi\ic_launcher.png")
New-Icon 72  (Join-Path $res "mipmap-hdpi\ic_launcher.png")
New-Icon 96  (Join-Path $res "mipmap-xhdpi\ic_launcher.png")
New-Icon 144 (Join-Path $res "mipmap-xxhdpi\ic_launcher.png")
New-Icon 192 (Join-Path $res "mipmap-xxxhdpi\ic_launcher.png")
New-Banner   (Join-Path $res "drawable-nodpi\tv_banner.png")

Write-Host "Selesai."

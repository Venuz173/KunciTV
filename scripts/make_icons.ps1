# Generates launcher icons (PNG) and the Android TV banner in Nintendo Switch Neon style.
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

function New-LeftJoyConPath([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddLine($x + $r, $y, $x + $w, $y)
    $p.AddLine($x + $w, $y, $x + $w, $y + $h)
    $p.AddLine($x + $w, $y + $h, $x + $r, $y + $h)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

function New-RightJoyConPath([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddLine($x, $y, $x + $w - $r, $y)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddLine($x + $w - $r, $y + $h, $x, $y + $h)
    $p.CloseFigure()
    return $p
}

function New-Icon([int]$size, [string]$path) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.Clear([System.Drawing.Color]::FromArgb(255, 26, 28, 34))

    $s = $size / 108.0
    $blue  = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 0, 195, 227))
    $red   = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 255, 60, 40))
    $panel = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 43, 47, 58))
    $white = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 244, 246, 250))

    $leftJc  = New-LeftJoyConPath  (8*$s)  (20*$s) (24*$s) (68*$s) (10*$s)
    $rightJc = New-RightJoyConPath (76*$s) (20*$s) (24*$s) (68*$s) (10*$s)
    $g.FillPath($blue, $leftJc)
    $g.FillPath($red, $rightJc)
    $g.FillRectangle($panel, 35*$s, 20*$s, 38*$s, 68*$s)

    $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 244, 246, 250)), (5*$s)
    $g.DrawArc($pen, 45*$s, 34*$s, 18*$s, 18*$s, 180, 180)
    $g.DrawLine($pen, 45*$s, 42.5*$s, 45*$s, 51*$s)
    $g.DrawLine($pen, 63*$s, 42.5*$s, 63*$s, 51*$s)

    $body = New-RoundedRectPath (39*$s) (49*$s) (30*$s) (23*$s) (4*$s)
    $g.FillPath($white, $body)

    $g.FillEllipse($blue, 51*$s, 55*$s, 6*$s, 6*$s)
    $g.FillRectangle($blue, 52.5*$s, 59*$s, 3*$s, 7*$s)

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
    $g.Clear([System.Drawing.Color]::FromArgb(255, 26, 28, 34))

    $blue  = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 0, 195, 227))
    $red   = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 255, 60, 40))
    $panel = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 43, 47, 58))
    $white = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 244, 246, 250))

    $leftJc  = New-LeftJoyConPath  18 32 50 116 16
    $rightJc = New-RightJoyConPath 252 32 50 116 16
    $g.FillPath($blue, $leftJc)
    $g.FillPath($red, $rightJc)
    $g.FillRectangle($panel, 74, 32, 172, 116)

    $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 244, 246, 250)), 10
    $g.DrawArc($pen, 141, 52, 38, 38, 180, 180)
    $g.DrawLine($pen, 141, 70, 141, 83)
    $g.DrawLine($pen, 179, 70, 179, 83)

    $body = New-RoundedRectPath 130 80 60 40 7
    $g.FillPath($white, $body)

    $g.FillEllipse($blue, 153, 91, 14, 14)
    $g.FillRectangle($blue, 157, 100, 6, 12)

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

# Generates the README banner (docs/banner.png).
# Usage: powershell -ExecutionPolicy Bypass -File scripts\make_banner.ps1

Add-Type -AssemblyName System.Drawing

$W = 1280
$H = 400
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$outDir = Join-Path $root "docs"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function New-RoundedPath([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

$bmp = New-Object System.Drawing.Bitmap($W, $H)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit

# Background gradient
$bgRect = New-Object System.Drawing.Rectangle(0, 0, $W, $H)
$bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    $bgRect,
    [System.Drawing.Color]::FromArgb(255, 6, 16, 11),
    [System.Drawing.Color]::FromArgb(255, 14, 39, 27),
    15
)
$g.FillRectangle($bg, $bgRect)

# Soft green glow on the right
$glow = New-Object System.Drawing.Drawing2D.GraphicsPath
$glow.AddEllipse(760, -140, 760, 660)
$glowBrush = New-Object System.Drawing.Drawing2D.PathGradientBrush($glow)
$glowBrush.CenterColor = [System.Drawing.Color]::FromArgb(70, 84, 208, 138)
$glowBrush.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 84, 208, 138))
$g.FillPath($glowBrush, $glow)

# Fine top/bottom accent lines
$accentPen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(90, 84, 208, 138)), 2
$g.DrawLine($accentPen, 0, 2, $W, 2)
$g.DrawLine($accentPen, 0, $H - 2, $W, $H - 2)

# ---------- Logo tile ----------
$tile = New-RoundedPath 58 58 96 96 24
$tileBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    (New-Object System.Drawing.Rectangle(58, 58, 96, 96)),
    [System.Drawing.Color]::FromArgb(255, 123, 227, 167),
    [System.Drawing.Color]::FromArgb(255, 44, 122, 79),
    90
)
$g.FillPath($tileBrush, $tile)

$lockDark = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 7, 20, 14))
$shacklePen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 7, 20, 14)), 9
$g.DrawArc($shacklePen, 83, 80, 46, 46, 180, 180)
$body = New-RoundedPath 82 100 48 38 7
$g.FillPath($lockDark, $body)
$keyhole = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 84, 208, 138))
$g.FillEllipse($keyhole, 101, 109, 10, 10)
$g.FillRectangle($keyhole, 104.5, 116, 3, 12)

# ---------- Title ----------
$white = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 240, 250, 244))
$muted = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 158, 188, 172))
$soft = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 211, 235, 221))
$green = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 123, 227, 167))

$fontTitle = New-Object System.Drawing.Font("Segoe UI", 62, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontTag = New-Object System.Drawing.Font("Segoe UI", 22, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$fontPill = New-Object System.Drawing.Font("Segoe UI", 12, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontFeature = New-Object System.Drawing.Font("Segoe UI", 17, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$fontFooter = New-Object System.Drawing.Font("Segoe UI", 13, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)

$g.DrawString("KunciTV", $fontTitle, $white, 176, 52)
$g.DrawString("Pengunci TV Android jarak jauh via Telegram", $fontTag, $muted, 180, 136)

# ---------- Pills ----------
$pillLabels = @("ANDROID TV", "TELEGRAM BOT", "DEVICE OWNER", "OPEN SOURCE")
$pillFont = $fontPill
$x = 180
$y = 186
foreach ($label in $pillLabels) {
    $size = $g.MeasureString($label, $pillFont)
    $pw = $size.Width + 26
    $ph = 30
    $path = New-RoundedPath $x $y $pw $ph 15
    $fill = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 15, 38, 27))
    $pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 47, 92, 68)), 1.5
    $g.FillPath($fill, $path)
    $g.DrawPath($pen, $path)
    $g.DrawString($label, $pillFont, $green, $x + 13, $y + 8)
    $x += $pw + 10
}

# ---------- Feature line ----------
$dot = [char]0x00B7
$featureLine = "Kunci instan   $dot   Timer   $dot   Jadwal tidur   $dot   Jeda internet   $dot   Blokir aplikasi"
$g.DrawString($featureLine, $fontFeature, $soft, 180, 250)
$g.DrawString("Open source $dot MIT $dot github.com/Venuz173/KunciTV", $fontFooter, $muted, 180, 306)

# ---------- TV illustration ----------
$frameRect = New-RoundedPath 824 66 388 218 18
$frameFill = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 10, 27, 19))
$framePen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 46, 107, 75)), 2
$g.FillPath($frameFill, $frameRect)
$g.DrawPath($framePen, $frameRect)

$screen = New-RoundedPath 846 88 344 160 10
$screenBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    (New-Object System.Drawing.Rectangle(846, 88, 344, 160)),
    [System.Drawing.Color]::FromArgb(255, 19, 56, 39),
    [System.Drawing.Color]::FromArgb(255, 10, 30, 21),
    90
)
$g.FillPath($screenBrush, $screen)

# big lock on the TV
$bigShackle = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 84, 208, 138)), 12
$g.DrawArc($bigShackle, 981, 114, 74, 74, 180, 180)
$bigBody = New-RoundedPath 967 146 102 66 11
$bigGreen = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 84, 208, 138))
$g.FillPath($bigGreen, $bigBody)
$g.FillEllipse($lockDark, 1008, 162, 20, 20)
$g.FillRectangle($lockDark, 1014, 176, 8, 22)

$captionFont = New-Object System.Drawing.Font("Segoe UI", 13, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$g.DrawString("T E R K U N C I", $captionFont, $green, 1028, 220)

# TV stand
$standNeck = New-RoundedPath 995 284 34 18 4
$standBase = New-RoundedPath 950 300 124 10 5
$g.FillPath($bigGreen, $standNeck)
$g.FillPath($bigGreen, $standBase)

$g.Dispose()
$path = Join-Path $outDir "banner.png"
$bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "banner -> $path"

# Generates the README banner (docs/banner.png) in Nintendo Switch Neon style.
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

function New-LeftJoyCon([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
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

function New-RightJoyCon([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddLine($x, $y, $x + $w - $r, $y)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddLine($x + $w - $r, $y + $h, $x, $y + $h)
    $p.CloseFigure()
    return $p
}

$bmp = New-Object System.Drawing.Bitmap($W, $H)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit

# Switch Dark OS matte background
$bgRect = New-Object System.Drawing.Rectangle(0, 0, $W, $H)
$bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    $bgRect,
    [System.Drawing.Color]::FromArgb(255, 22, 24, 30),
    [System.Drawing.Color]::FromArgb(255, 32, 35, 44),
    15
)
$g.FillRectangle($bg, $bgRect)

$blueBrush  = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 0, 195, 227))
$redBrush   = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 255, 60, 40))
$panelBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 43, 47, 58))
$whiteBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 244, 246, 250))
$mutedBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 164, 174, 191))
$softBrush  = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 214, 222, 235))

# Top Joy-Con split bar
$g.FillRectangle($blueBrush, 0, 0, $W / 2, 5)
$g.FillRectangle($redBrush, $W / 2, 0, $W / 2, 5)

# ---------- Logo tile (Switch Neon Joy-Con + Lock) ----------
$logoL = New-LeftJoyCon  58 60 22 92 14
$logoR = New-RightJoyCon 132 60 22 92 14
$g.FillPath($blueBrush, $logoL)
$g.FillPath($redBrush, $logoR)
$g.FillRectangle($panelBrush, 83, 60, 46, 92)

$shacklePen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 244, 246, 250)), 7
$g.DrawArc($shacklePen, 94, 78, 24, 24, 180, 180)
$g.DrawLine($shacklePen, 94, 89, 94, 100)
$g.DrawLine($shacklePen, 118, 89, 118, 100)
$lockBody = New-RoundedPath 87 98 38 30 6
$g.FillPath($whiteBrush, $lockBody)
$g.FillEllipse($blueBrush, 102, 106, 8, 8)
$g.FillRectangle($blueBrush, 104, 112, 4, 9)

# ---------- Title ----------
$fontTitle   = New-Object System.Drawing.Font("Segoe UI", 62, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontTag     = New-Object System.Drawing.Font("Segoe UI", 22, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$fontPill    = New-Object System.Drawing.Font("Segoe UI", 12, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontFeature = New-Object System.Drawing.Font("Segoe UI", 17, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
$fontFooter  = New-Object System.Drawing.Font("Segoe UI", 13, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)

$g.DrawString("KunciTV", $fontTitle, $whiteBrush, 176, 52)
$g.DrawString("Pengunci TV Android jarak jauh via Telegram", $fontTag, $mutedBrush, 180, 136)

# ---------- Pills ----------
$pillLabels = @("ANDROID TV", "TELEGRAM BOT", "SWITCH NEON", "OPEN SOURCE")
$x = 180
$y = 186
foreach ($label in $pillLabels) {
    $size = $g.MeasureString($label, $fontPill)
    $pw = $size.Width + 26
    $ph = 30
    $path = New-RoundedPath $x $y $pw $ph 10
    $fill = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 34, 37, 45))
    $pen  = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 62, 68, 84)), 1.5
    $g.FillPath($fill, $path)
    $g.DrawPath($pen, $path)
    $g.DrawString($label, $fontPill, $blueBrush, $x + 13, $y + 8)
    $x += $pw + 10
}

# ---------- Feature line ----------
$dot = [char]0x00B7
$featureLine = "Kiosk lock  $dot  Pesan orang tua  $dot  Timer 30/60m  $dot  Jeda internet  $dot  Cek update"
$g.DrawString($featureLine, $fontFeature, $softBrush, 180, 250)
$g.DrawString("Open source $dot MIT $dot github.com/Venuz173/KunciTV", $fontFooter, $mutedBrush, 180, 306)

# ---------- Switch Console TV illustration ----------
$jcLeft  = New-LeftJoyCon  820 74 62 216 26
$jcRight = New-RightJoyCon 1152 74 62 216 26
$g.FillPath($blueBrush, $jcLeft)
$g.FillPath($redBrush, $jcRight)

$screenFrame = New-RoundedPath 888 74 258 216 8
$g.FillPath($panelBrush, $screenFrame)
$innerScreen = New-RoundedPath 902 88 230 188 6
$innerFill = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 22, 24, 30))
$g.FillPath($innerFill, $innerScreen)

# Padlock inside console screen
$bigShackle = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 244, 246, 250)), 11
$g.DrawArc($bigShackle, 987, 112, 60, 60, 180, 180)
$g.DrawLine($bigShackle, 987, 141, 987, 156)
$g.DrawLine($bigShackle, 1047, 141, 1047, 156)
$bigBody = New-RoundedPath 971 152 92 62 10
$g.FillPath($whiteBrush, $bigBody)
$g.FillEllipse($blueBrush, 1008, 167, 18, 18)
$g.FillRectangle($blueBrush, 1013, 180, 8, 20)

$captionFont = New-Object System.Drawing.Font("Segoe UI", 13, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$g.DrawString("T E R K U N C I", $captionFont, $blueBrush, 969, 232)

$g.Dispose()
$path = Join-Path $outDir "banner.png"
$bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "banner -> $path"

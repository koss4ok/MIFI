param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("build", "docker", "crud", "validation", "events", "minio", "metrics", "rate", "test", "race")]
    [string]$Scenario
)
$ErrorActionPreference = "Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force -Path results | Out-Null
Start-Transcript -Path (Join-Path (Get-Location).Path "results\evidence-$Scenario-session.txt") -Force | Out-Null
trap {
    $_ | Out-String | Set-Content -Path (Join-Path (Get-Location).Path "results\evidence-$Scenario-error.txt")
    Stop-Transcript | Out-Null
    exit 1
}
$Host.UI.RawUI.WindowTitle = "WSL evidence - $Scenario"
Write-Host "`$ wsl --exec bash evidence/evidence.sh $Scenario"
wsl.exe --exec bash evidence/evidence.sh $Scenario
if ($LASTEXITCODE -ne 0) { throw "Evidence command failed: $LASTEXITCODE" }

Add-Type -AssemblyName System.Drawing
Add-Type @'
using System;
using System.Runtime.InteropServices;
public static class EvidenceConsoleCapture {
    [StructLayout(LayoutKind.Sequential)]
    public struct RECT { public int Left, Top, Right, Bottom; }
    [DllImport("kernel32.dll")] public static extern IntPtr GetConsoleWindow();
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
    [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint flags);
}
'@
$handle = [EvidenceConsoleCapture]::GetConsoleWindow()
$rect = New-Object EvidenceConsoleCapture+RECT
if ($handle -eq [IntPtr]::Zero -or -not [EvidenceConsoleCapture]::GetWindowRect($handle, [ref]$rect)) { throw "Console window not available" }
$image = New-Object System.Drawing.Bitmap ($rect.Right - $rect.Left), ($rect.Bottom - $rect.Top)
$graphics = [System.Drawing.Graphics]::FromImage($image)
$dc = $graphics.GetHdc()
try {
    if (-not [EvidenceConsoleCapture]::PrintWindow($handle, $dc, 0)) { throw "Console capture failed" }
} finally {
    $graphics.ReleaseHdc($dc)
    $graphics.Dispose()
}
New-Item -ItemType Directory -Force -Path screenshots | Out-Null
$image.Save((Join-Path (Get-Location).Path "screenshots\evidence-$Scenario.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$image.Dispose()
Stop-Transcript | Out-Null

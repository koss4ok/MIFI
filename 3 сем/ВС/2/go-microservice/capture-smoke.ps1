$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$Host.UI.RawUI.WindowTitle = "WSL Docker CRUD and MinIO"
wsl.exe --exec bash ./smoke-test.sh
if ($LASTEXITCODE -ne 0) { throw "Smoke test failed with exit code $LASTEXITCODE" }
Add-Type -AssemblyName System.Drawing
Add-Type @'
using System;
using System.Runtime.InteropServices;
public static class CaptureSmokeConsole {
    [StructLayout(LayoutKind.Sequential)]
    public struct RECT { public int Left, Top, Right, Bottom; }
    [DllImport("kernel32.dll")] public static extern IntPtr GetConsoleWindow();
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
    [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint flags);
}
'@
$handle = [CaptureSmokeConsole]::GetConsoleWindow()
$rect = New-Object CaptureSmokeConsole+RECT
if ($handle -eq [IntPtr]::Zero -or -not [CaptureSmokeConsole]::GetWindowRect($handle, [ref]$rect)) { throw "Console window not available" }
$image = New-Object System.Drawing.Bitmap ($rect.Right - $rect.Left), ($rect.Bottom - $rect.Top)
$graphics = [System.Drawing.Graphics]::FromImage($image)
$dc = $graphics.GetHdc()
try {
    if (-not [CaptureSmokeConsole]::PrintWindow($handle, $dc, 0)) { throw "Console capture failed" }
} finally {
    $graphics.ReleaseHdc($dc)
    $graphics.Dispose()
}
New-Item -ItemType Directory -Force -Path screenshots | Out-Null
$image.Save((Join-Path $PSScriptRoot "screenshots\crud.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$image.Dispose()
Write-Host 'Saved screenshots\crud.png'

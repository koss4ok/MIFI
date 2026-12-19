param([Parameter(Mandatory=$true)][string]$OutputPath)
Add-Type -AssemblyName System.Drawing
Add-Type @'
using System;
using System.Runtime.InteropServices;
public static class CaptureWindow {
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr hWnd, out RECT r);
}
'@
$rect = New-Object CaptureWindow+RECT
if (-not [CaptureWindow]::GetWindowRect([CaptureWindow]::GetForegroundWindow(), [ref]$rect)) { throw "GetWindowRect failed" }
# WSLg X11 windows have a 32-pixel transparent host shadow around the frame.
# Exclude the shadow so the capture contains only the actual terminal window.
$rect.Left += 32
$rect.Top += 32
$rect.Right -= 32
$rect.Bottom -= 32
$width = $rect.Right - $rect.Left
$height = $rect.Bottom - $rect.Top
if ($width -lt 200 -or $height -lt 100) { throw "Invalid foreground window size" }
$image = New-Object System.Drawing.Bitmap $width, $height
$graphics = [System.Drawing.Graphics]::FromImage($image)
try {
    $graphics.CopyFromScreen($rect.Left, $rect.Top, 0, 0, (New-Object System.Drawing.Size $width, $height))
    $image.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)
} finally {
    $graphics.Dispose()
    $image.Dispose()
}

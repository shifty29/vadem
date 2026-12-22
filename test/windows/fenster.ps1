# Zeigt nur die eigenen Fenster von Vadem: Lage, Eigenschaften, Bild.
param([int]$Id, [string]$Bild)
Add-Type -AssemblyName System.Drawing
Add-Type @"
using System; using System.Text; using System.Collections.Generic; using System.Runtime.InteropServices;
public class W {
  public delegate bool P(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumWindows(P p, IntPtr l);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out R r);
  [DllImport("user32.dll", EntryPoint="GetWindowLongPtrW")] public static extern IntPtr Get(IntPtr h, int i);
  [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint f);
  [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
  public struct R { public int l, t, r, b; }
  public static List<IntPtr> Of(uint id) { var o = new List<IntPtr>(); EnumWindows((h, l) => { uint p; GetWindowThreadProcessId(h, out p); if (p == id) o.Add(h); return true; }, IntPtr.Zero); return o; }
}
"@
[void][W]::SetProcessDPIAware()
$n = 0
foreach ($h in [W]::Of($Id)) {
  $s = New-Object Text.StringBuilder 200; [void][W]::GetWindowText($h, $s, 200)
  if (-not $s.ToString().StartsWith('Vadem')) { continue }
  $r = New-Object W+R; [void][W]::GetWindowRect($h, [ref]$r)
  $x = [W]::Get($h, -20).ToInt64()
  "{0} | sichtbar {1} | {2},{3} bis {4},{5} | oben {6} | Ebene {7} | Klicks durch {8} | ohne Fokus {9}" -f $s, [W]::IsWindowVisible($h), $r.l, $r.t, $r.r, $r.b, (($x -band 8) -ne 0), (($x -band 0x80000) -ne 0), (($x -band 0x20) -ne 0), (($x -band 0x8000000) -ne 0)
  if ($Bild -and [W]::IsWindowVisible($h) -and $r.r -gt $r.l) {
    $b = New-Object Drawing.Bitmap ($r.r - $r.l), ($r.b - $r.t); $g = [Drawing.Graphics]::FromImage($b); $g.Clear([Drawing.Color]::FromArgb(90,100,70)); $dc = $g.GetHdc()
    [void][W]::PrintWindow($h, $dc, 2); $g.ReleaseHdc($dc); $b.Save("$Bild-$n.png"); $n++
  }
}

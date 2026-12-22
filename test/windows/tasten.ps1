# Prüft die beiden Tasten, ohne sie zu drücken: Ist F7/F8 bei Windows vergeben, und schaltet die Meldung das eigene Fenster?
param([int]$Id, [string]$Log, [string]$Daten)
Add-Type @"
using System; using System.Runtime.InteropServices;
public class K {
  [DllImport("user32.dll", SetLastError=true)] public static extern bool RegisterHotKey(IntPtr h, int id, uint m, uint vk);
  [DllImport("user32.dll")] public static extern bool UnregisterHotKey(IntPtr h, int id);
  [DllImport("user32.dll")] public static extern bool PostThreadMessage(uint t, uint m, IntPtr w, IntPtr l);
}
"@
function Frei($vk) { $ok = [K]::RegisterHotKey([IntPtr]::Zero, 77, 0x4000, $vk); if ($ok) { [void][K]::UnregisterHotKey([IntPtr]::Zero, 77) }; $ok }
function Zeile($t) { [IO.File]::AppendAllText($Log, "2026/12/22 13:00:00 1 abc [INFO Client 1] $t`r`n"); Start-Sleep -Milliseconds 700 }
function Fenster($w) { "--- $w"; powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\fenster.ps1" -Id $Id }
"Start: F7 frei {0}, F8 frei {1}" -f (Frei 0x76), (Frei 0x77)
Zeile '[WINDOW] Gained focus'
"Spiel vorn: F7 frei {0}, F8 frei {1}, F9 frei {2}" -f (Frei 0x76), (Frei 0x77), (Frei 0x78)
foreach ($t in (Get-Process -Id $Id).Threads) { [void][K]::PostThreadMessage($t.Id, 0x0312, [IntPtr]0, [IntPtr]0) }
Start-Sleep -Milliseconds 600; Fenster 'nach Taste Karte'
foreach ($t in (Get-Process -Id $Id).Threads) { [void][K]::PostThreadMessage($t.Id, 0x0312, [IntPtr]1, [IntPtr]0) }
Start-Sleep -Milliseconds 600; Fenster 'nach Taste Anleitung'
foreach ($w in 0, 1) { foreach ($t in (Get-Process -Id $Id).Threads) { [void][K]::PostThreadMessage($t.Id, 0x0312, [IntPtr]$w, [IntPtr]0) }; Start-Sleep -Milliseconds 400 }
Fenster 'beide noch einmal'
Zeile '[WINDOW] Lost focus'
"Spiel hinten: F7 frei {0}, F8 frei {1}" -f (Frei 0x76), (Frei 0x77)
Fenster 'Spiel hinten'

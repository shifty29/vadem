# Prüft Installation, Aktualisierung bei laufendem Programm und Deinstallation. Angabe: die Setup-Datei.
param([Parameter(Mandatory)][string]$Setup)
$ErrorActionPreference = 'Stop'
$name = 'Vadem'; $ort = "$env:LOCALAPPDATA\Programs\$name"; $daten = "$env:APPDATA\$name"
$reg = "HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\$name"; $link = "$env:APPDATA\Microsoft\Windows\Start Menu\Programs\$name.lnk"
$version = [regex]::Match((Get-Content "$PSScriptRoot\..\..\src\vadem\App.java" -Raw), 'VERSION = "([^"]+)"').Groups[1].Value
$fehler = 0
function Pruef($gut, $was) { if ($gut) { "ok  $was" } else { "FEHLER $was"; $script:fehler++ } }
function Laeuft { @(Get-Process $name -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$ort\*" }) }
function Installiere { (Start-Process (Resolve-Path $Setup) '/S' -Wait -PassThru).ExitCode }
Pruef ((Installiere) -eq 0) 'Erste Installation'
Pruef (Test-Path "$ort\$name.exe") 'Programm liegt in LocalAppData\Programs'
Pruef ((Get-ItemProperty $reg).DisplayVersion -eq $version) 'Steht in den Windows-Apps'
Pruef ((New-Object -ComObject WScript.Shell).CreateShortcut($link).TargetPath -eq "$ort\$name.exe") 'Startmenü zeigt auf das Programm'
"    Größe {0:N1} MB, Dateien {1}" -f ((Get-ChildItem $ort -Recurse -File | Measure-Object Length -Sum).Sum / 1MB), (Get-ChildItem $ort -Recurse -File).Count
Start-Process $link; Start-Sleep 5
Pruef ((Laeuft).Count -gt 0) 'Startet über das Startmenü'
Pruef ((Installiere) -eq 0) 'Aktualisierung, während es läuft'
Pruef ((Laeuft).Count -eq 0) 'Dabei hat es sich selbst beendet'
Pruef (-not (Test-Path "$daten\beenden")) 'Kein Rest vom Beenden'
$vorher = @(Get-ChildItem $daten -Recurse -File).Count
Start-Process $link; Start-Sleep 4
Start-Process "$ort\Deinstallieren.exe" '/S' -Wait; Start-Sleep 8
Pruef ((Laeuft).Count -eq 0) 'Deinstallation beendet das Programm'
Pruef (-not (Test-Path $ort)) 'Programmordner weg'
Pruef (-not (Test-Path $reg)) 'Eintrag in Windows-Apps weg'
Pruef (-not (Test-Path $link)) 'Startmenü-Eintrag weg'
Pruef (@(Get-ChildItem $daten -Recurse -File).Count -ge $vorher) 'Gemerkter Stand noch da'
Pruef ((Installiere) -eq 0) 'Neu installiert'
exit $fehler

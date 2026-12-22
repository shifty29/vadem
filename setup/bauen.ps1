# Übersetzt den Quelltext und baut daraus unter Windows die Setup-Datei bau\Vadem-Setup.exe.
# Braucht ein JDK 25 (JAVA_HOME oder Eclipse Adoptium) und NSIS (winget install NSIS.NSIS).
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$bau = Join-Path $root 'bau'
$version = [regex]::Match((Get-Content "$root\src\vadem\App.java" -Raw), 'VERSION = "([^"]+)"').Groups[1].Value
$jdk = $env:JAVA_HOME
if (-not $jdk -or -not (Test-Path "$jdk\bin\jpackage.exe")) {
  $jdk = Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -Filter 'jdk-25*' | Select-Object -Last 1 -ExpandProperty FullName
}
$nsis = 'C:\Program Files (x86)\NSIS\makensis.exe'
function Pruef($schritt) { if ($LASTEXITCODE -ne 0) { throw "${schritt}: $LASTEXITCODE" } }

if (Test-Path $bau) { Remove-Item $bau -Recurse }
$quellen = Get-ChildItem "$root\src\vadem\*.java" | ForEach-Object FullName
& "$jdk\bin\javac.exe" --release 25 -encoding UTF-8 -d "$bau\klassen" $quellen
Pruef 'javac'
& "$jdk\bin\jar.exe" --create --file "$root\programm\Vadem.jar" --manifest "$root\setup\manifest.txt" -C "$bau\klassen" vadem
Pruef 'jar'
& "$jdk\bin\jpackage.exe" --type app-image --dest $bau --name Vadem --app-version $version `
  --vendor 'Privates Projekt, nicht von Grinding Gear Games' --description 'Vadem' --copyright 'Quellen und Lizenzen: app\lizenzen' `
  --icon "$root\setup\vadem.ico" --input "$root\programm" --main-jar Vadem.jar --main-class vadem.App `
  --add-modules java.desktop --jlink-options '--strip-debug --no-header-files --no-man-pages' `
  --java-options '-Xmx192m' --java-options '-XX:+UseSerialGC' --java-options '--enable-native-access=ALL-UNNAMED' `
  --java-options '-Dsun.java2d.d3d=false' --java-options '-Dsun.java2d.noddraw=true'
Pruef 'jpackage'
Push-Location $PSScriptRoot
& $nsis -V2 -INPUTCHARSET UTF8 "-DVERSION=$version" "-DQUELLE=$bau\Vadem" "-DZIEL=$bau\Vadem-Setup.exe" installer.nsi
Pop-Location
Pruef 'makensis'
$summe = (Get-FileHash "$bau\Vadem-Setup.exe" -Algorithm SHA256).Hash.ToLower()
"$summe  Vadem-Setup.exe" | Set-Content "$bau\Vadem-Setup.exe.sha256" -Encoding ascii
"Fertig: Vadem $version, {0:N1} MB, SHA-256 $summe" -f ((Get-Item "$bau\Vadem-Setup.exe").Length / 1MB)

@echo off
rem Startet eine Testfassung von Vadem mit einem eigenen Ordner "Testdaten" neben dieser Datei.
rem Beim ersten Start wird der gespeicherte Stand hierher kopiert. Das installierte Vadem und seine Daten werden nur gelesen.
rem Kopiert wird in einen Zwischenordner. Erst wenn jede Datei gleich ist, bekommt er den Namen "Testdaten".
setlocal EnableExtensions DisableDelayedExpansion
title Vadem testen
cd /d "%~dp0" 2>nul || goto keinordner
if not exist "programm\Vadem.jar" goto nichtentpackt

set "JAVA="
if defined JAVA_HOME call :java "%JAVA_HOME%\bin"
for /f "delims=" %%D in ('dir /b /ad "%ProgramFiles%\Eclipse Adoptium" 2^>nul') do if not defined JAVA call :java "%ProgramFiles%\Eclipse Adoptium\%%D\bin"
for %%J in (java.exe) do if not defined JAVA if not "%%~$PATH:J"=="" call :java "%%~dp$PATH:J."
if not defined JAVA goto keinjava

if not exist "Testdaten" goto uebernehmen
if exist "Testdaten\uebernahme.txt" goto start

echo Der Ordner Testdaten ist schon da, aber nicht von dieser Startdatei fertig angelegt.
echo Vielleicht stammt er aus einem anderen Test, oder das Kopieren wurde abgebrochen.
echo.
echo   1 = Genau diesen Ordner benutzen
echo   2 = Ihn umbenennen und deinen gespeicherten Stand neu kopieren
echo   Nur Enter = nichts tun
echo.
set "WAHL="
set /p "WAHL=Deine Wahl: "
if "%WAHL%"=="1" goto behalten
if "%WAHL%"=="2" goto beiseite
echo Es wurde nichts geaendert.
goto ende

:behalten
echo Von Hand bestaetigt.> "Testdaten\uebernahme.txt"
if not exist "Testdaten\uebernahme.txt" goto schreibfehler
goto start

:beiseite
set "NR=1"
:altsuchen
if not exist "Testdaten alt %NR%" goto altfrei
set /a NR+=1
goto altsuchen
:altfrei
ren "Testdaten" "Testdaten alt %NR%"
if exist "Testdaten" goto schreibfehler
echo Der bisherige Ordner heisst jetzt "Testdaten alt %NR%".

:uebernehmen
rem Reste eines abgebrochenen Versuchs bleiben liegen, werden aber nie benutzt.
set "NR=1"
:neusuchen
if not exist "Testdaten unfertig %NR%" goto neufrei
echo Ein frueherer Versuch wurde abgebrochen. "Testdaten unfertig %NR%" wird nicht benutzt, du kannst den Ordner loeschen.
set /a NR+=1
goto neusuchen
:neufrei
set "NEU=Testdaten unfertig %NR%"
mkdir "%NEU%"
if not exist "%NEU%\" goto schreibfehler
if not defined APPDATA goto pruefen
set "ALT=%APPDATA%\Vadem"
if not exist "%ALT%\verlauf.txt" echo Kein gespeicherter Stand gefunden. Der Test beginnt von vorn.
if exist "%ALT%\verlauf.txt" copy /b /y "%ALT%\verlauf.txt" "%NEU%\verlauf.txt" >nul || goto kopierfehler
if exist "%ALT%\einstellungen.txt" copy /b /y "%ALT%\einstellungen.txt" "%NEU%\einstellungen.txt" >nul || goto kopierfehler
rem Builds gibt es einzeln oder mehrere zusammen in einem ZIP.
for %%E in (build zip) do if exist "%ALT%\Builds\*.%%E" (
  if not exist "%NEU%\Builds\" mkdir "%NEU%\Builds"
  copy /b /y "%ALT%\Builds\*.%%E" "%NEU%\Builds\" >nul || goto kopierfehler
)

:pruefen
rem Jede Datei muss angekommen und Byte fuer Byte gleich sein.
set "FALSCH="
if not defined APPDATA goto fertig
for %%F in (verlauf.txt einstellungen.txt) do if exist "%ALT%\%%F" fc /b "%ALT%\%%F" "%NEU%\%%F" >nul 2>nul || set "FALSCH=1"
if not exist "%ALT%\Builds\" goto geprueft
set "HIER=%CD%"
pushd "%ALT%\Builds" || goto kopierfehler
for %%F in (*.build *.zip) do fc /b "%%F" "%HIER%\%NEU%\Builds\%%F" >nul 2>nul || set "FALSCH=1"
popd
:geprueft
if defined FALSCH goto kopierfehler

:fertig
echo Vollstaendig kopiert.> "%NEU%\uebernahme.txt"
if not exist "%NEU%\uebernahme.txt" goto schreibfehler
ren "%NEU%" "Testdaten"
if not exist "Testdaten\uebernahme.txt" goto schreibfehler

:start
start "" "%JAVA%" -Xmx192m -XX:+UseSerialGC --enable-native-access=ALL-UNNAMED -Dsun.java2d.d3d=false -Dsun.java2d.noddraw=true -jar "programm\Vadem.jar" "%CD%\Testdaten" || goto startfehler
exit /b 0

rem Setzt JAVA, wenn in diesem Ordner Java 25 oder neuer liegt.
:java
if not exist "%~1\javaw.exe" exit /b 0
if not exist "%~1\java.exe" exit /b 0
rem Die erste Zeile heisst zum Beispiel "openjdk 25.0.1 2025-10-21". Aeltere Fassungen nennen eine kleinere Zahl oder gar keine.
for /f "tokens=1,2 delims=.- " %%A in ('""%~1\java.exe" --version" 2^>nul') do (
  if "%%A"=="openjdk" if %%B0 GEQ 250 set "JAVA=%~1\javaw.exe"
  if "%%A"=="java" if %%B0 GEQ 250 set "JAVA=%~1\javaw.exe"
)
exit /b 0

:keinordner
echo Dieser Ordner laesst sich nicht oeffnen. Entpack das Testpaket auf deine Festplatte und starte es dort.
goto ende

:nichtentpackt
echo Neben dieser Datei fehlt der Ordner programm. Entpack zuerst das ganze ZIP und starte dann die entpackte Datei.
goto ende

:keinjava
echo Java 25 fehlt, oder es ist nur ein aelteres Java da. Es wurde nichts gestartet.
echo So kommt es auf den PC: winget install EclipseAdoptium.Temurin.25.JDK
goto ende

:kopierfehler
echo Dein Stand liess sich nicht vollstaendig kopieren. Es wurde nichts gestartet, und an deinen Daten ist nichts anders.
echo Ist Vadem noch offen, oder ist die Festplatte voll? Dann schliess Vadem oder schaff Platz und starte diese Datei noch einmal.
echo Der unfertige Ordner heisst "%NEU%". Du kannst ihn loeschen.
goto ende

:schreibfehler
echo In diesem Ordner laesst sich nichts anlegen oder umbenennen. Es wurde nichts gestartet.
echo Schliess Vadem und offene Ordnerfenster, oder leg das Testpaket woanders hin, zum Beispiel auf den Desktop.
goto ende

:startfehler
echo Vadem liess sich nicht starten.

:ende
echo.
pause
exit /b 1

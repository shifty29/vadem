; Installationsprogramm für Vadem. Aufruf: makensis -DVERSION=<Version> -DQUELLE=<Ordner Vadem> -DZIEL=<Setup.exe> installer.nsi
; Installiert nur für den angemeldeten Benutzer, braucht keine Administratorrechte und rührt nichts vom Spiel an.
Unicode true
ManifestDPIAware true
SetCompressor /SOLID lzma
!include MUI2.nsh
!include FileFunc.nsh
!include StrFunc.nsh
${StrStr}

!define NAME "Vadem"
!define SCHLUESSEL "Software\Microsoft\Windows\CurrentVersion\Uninstall\${NAME}"
!define DATEN "$APPDATA\${NAME}"
!define HINWEIS "This product isn't affiliated with or endorsed by Grinding Gear Games in any way."

Name "${NAME}"
OutFile "${ZIEL}"
RequestExecutionLevel user
InstallDir "$LOCALAPPDATA\Programs\${NAME}"
InstallDirRegKey HKCU "${SCHLUESSEL}" "InstallLocation"
BrandingText "${HINWEIS}"
VIProductVersion "${VERSION}.0"
VIAddVersionKey /LANG=1031 "ProductName" "${NAME}"
VIAddVersionKey /LANG=1031 "ProductVersion" "${VERSION}"
VIAddVersionKey /LANG=1031 "FileVersion" "${VERSION}"
VIAddVersionKey /LANG=1031 "FileDescription" "${NAME} Installation"
VIAddVersionKey /LANG=1031 "CompanyName" "Privates Projekt, nicht von Grinding Gear Games"
VIAddVersionKey /LANG=1031 "LegalCopyright" "Quellen und Lizenzen liegen bei"

!define MUI_ICON "vadem.ico"
!define MUI_UNICON "vadem.ico"
!define MUI_ABORTWARNING
!define MUI_WELCOMEFINISHPAGE_BITMAP "seite.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "seite.bmp"
!define MUI_WELCOMEPAGE_TITLE "${NAME} ${VERSION}"
!define MUI_WELCOMEPAGE_TEXT "Zeigt dir über Path of Exile 2 den nächsten Schritt der Kampagne und eine Karte dazu.$\r$\n$\r$\nLiest die Logdatei des Spiels und auf Wunsch Gegenstände, die du kopierst. Schreibt nichts ins Spiel oder in seine Ordner und verschickt nichts über dich oder dein Spiel.$\r$\n$\r$\n${HINWEIS}"
!define MUI_COMPONENTSPAGE_NODESC
!define MUI_FINISHPAGE_RUN "$INSTDIR\${NAME}.exe"
!define MUI_FINISHPAGE_RUN_TEXT "${NAME} jetzt starten"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "German"

; Bittet ein laufendes Programm, sich zu beenden, und wartet, bis seine Datei frei ist.
!macro BEENDEN un
Function ${un}Beenden
  IfFileExists "$INSTDIR\${NAME}.exe" 0 fertig
  nochmal:
  IfFileExists "${DATEN}\*.*" 0 warten
  FileOpen $0 "${DATEN}\beenden" w
  FileClose $0
  warten:
  StrCpy $1 0
  schleife:
    ClearErrors
    FileOpen $0 "$INSTDIR\${NAME}.exe" a
    IfErrors 0 frei
    Sleep 300
    IntOp $1 $1 + 1
    IntCmp $1 20 0 schleife
  MessageBox MB_RETRYCANCEL|MB_ICONEXCLAMATION "${NAME} läuft noch. Bitte schließ es und versuch es noch einmal." /SD IDCANCEL IDRETRY nochmal
  Abort
  frei:
  FileClose $0
  Delete "${DATEN}\beenden"
  fertig:
FunctionEnd
!macroend
!insertmacro BEENDEN ""
!insertmacro BEENDEN "un."

; Löscht nur, was dieses Programm selbst angelegt hat.
!macro PROGRAMM_ENTFERNEN
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\${NAME}.exe"
  Delete "$INSTDIR\Deinstallieren.exe"
!macroend

; $0 bleibt leer, wenn der Ordner nicht zum Spiel gehört. Epic schreibt den Namen ohne Leerzeichen.
!macro ImSpiel
  ${StrStr} $0 "$INSTDIR" "Path of Exile"
  ${StrStr} $1 "$INSTDIR" "PathOfExile"
  StrCpy $0 "$0$1"
!macroend

Function .onVerifyInstDir
  !insertmacro ImSpiel
  StrCmp $0 "" +2
  Abort
FunctionEnd

Section "!Programm und Startmenü" HAUPT
  SectionIn RO
  !insertmacro ImSpiel
  StrCmp $0 "" +3
  MessageBox MB_ICONSTOP "In den Ordner des Spiels wird nichts installiert." /SD IDOK
  Abort
  IfFileExists "$INSTDIR\${NAME}.exe" eigener
  ${DirState} "$INSTDIR" $0
  StrCmp $0 "1" 0 eigener
  MessageBox MB_ICONSTOP "In diesem Ordner liegt schon etwas anderes. Bitte nimm einen leeren Ordner." /SD IDOK
  Abort
  eigener:
  Call Beenden
  IfFileExists "$INSTDIR\${NAME}.exe" 0 neu
  !insertmacro PROGRAMM_ENTFERNEN
  neu:
  SetOutPath "$INSTDIR"
  File /r "${QUELLE}\*.*"
  WriteUninstaller "$INSTDIR\Deinstallieren.exe"
  CreateShortcut "$SMPROGRAMS\${NAME}.lnk" "$INSTDIR\${NAME}.exe" "" "$INSTDIR\${NAME}.exe" 0 SW_SHOWNORMAL "" "Zeigt den nächsten Schritt in der Kampagne von Path of Exile 2"
  WriteRegStr HKCU "${SCHLUESSEL}" "DisplayName" "${NAME}"
  WriteRegStr HKCU "${SCHLUESSEL}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${SCHLUESSEL}" "Publisher" "Privates Projekt, nicht von Grinding Gear Games"
  WriteRegStr HKCU "${SCHLUESSEL}" "DisplayIcon" "$INSTDIR\${NAME}.exe"
  WriteRegStr HKCU "${SCHLUESSEL}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${SCHLUESSEL}" "UninstallString" '"$INSTDIR\Deinstallieren.exe"'
  WriteRegStr HKCU "${SCHLUESSEL}" "QuietUninstallString" '"$INSTDIR\Deinstallieren.exe" /S'
  WriteRegDWORD HKCU "${SCHLUESSEL}" "NoModify" 1
  WriteRegDWORD HKCU "${SCHLUESSEL}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "${SCHLUESSEL}" "EstimatedSize" "$0"
SectionEnd

Section /o "Verknüpfung auf dem Desktop" DESKTOP
  CreateShortcut "$DESKTOP\${NAME}.lnk" "$INSTDIR\${NAME}.exe"
SectionEnd

Section "Uninstall"
  Call un.Beenden
  !insertmacro PROGRAMM_ENTFERNEN
  RMDir "$INSTDIR"
  Delete "$SMPROGRAMS\${NAME}.lnk"
  Delete "$DESKTOP\${NAME}.lnk"
  DeleteRegKey HKCU "${SCHLUESSEL}"
  IfFileExists "${DATEN}\*.*" 0 ende
  MessageBox MB_YESNO|MB_ICONQUESTION|MB_DEFBUTTON2 "Soll auch dein gemerkter Stand gelöscht werden (Haken, Einstellungen, Builds, gemeldete Fehler)?$\r$\n$\r$\nBei Nein findet eine spätere Installation alles wieder." /SD IDNO IDNO ende
  RMDir /r "${DATEN}"
  ende:
SectionEnd

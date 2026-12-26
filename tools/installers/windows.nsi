; slot's setup for Windows 10 and 11. Made with NSIS, see build.sh.
; It installs for the person who starts it, so it never asks for an administrator. What people make in slot is never touched, not even when
; slot is removed: the keys to their apps are in there.
Unicode true
Target x86-unicode
ManifestDPIAware true
ManifestSupportedOS all
RequestExecutionLevel user
SetCompressor /SOLID lzma
SetCompressorDictSize 32

!define APP "slot"
!define ID "Software\Microsoft\Windows\CurrentVersion\Uninstall\slot"
Name "${APP}"
OutFile "${OUT}"
InstallDir "$LOCALAPPDATA\Programs\slot"
InstallDirRegKey HKCU "Software\slot" "Folder"
BrandingText "slot ${VERSION}"
ShowInstDetails nevershow
ShowUninstDetails nevershow
SetFont "Segoe UI" 9
VIProductVersion "${VERSION}.0"
VIFileVersion "${VERSION}.0"
!define /date YEAR "%Y"

!include MUI2.nsh
!include LogicLib.nsh
!include WinVer.nsh
!include FileFunc.nsh
!include x64.nsh

!define MUI_ICON "${ART}\setup.ico"
!define MUI_UNICON "${ART}\setup.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "${ART}\welcome.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "${ART}\goodbye.bmp"
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_RIGHT
!define MUI_HEADERIMAGE_BITMAP "${ART}\header.bmp"
!define MUI_HEADERIMAGE_UNBITMAP "${ART}\header.bmp"
!define MUI_BGCOLOR "F3F5F0"
!define MUI_TEXTCOLOR "1D2B25"
!define MUI_INSTFILESPAGE_COLORS "1D2B25 F3F5F0"
!define MUI_INSTFILESPAGE_PROGRESSBAR "smooth"

!define MUI_WELCOMEPAGE_TITLE "$(HelloTitle)"
!define MUI_WELCOMEPAGE_TEXT "$(HelloText)"
!define MUI_PAGE_CUSTOMFUNCTION_SHOW HelloShow
!insertmacro MUI_PAGE_WELCOME
!define MUI_PAGE_CUSTOMFUNCTION_SHOW FilesShow
!insertmacro MUI_PAGE_INSTFILES
!define MUI_FINISHPAGE_TITLE "$(DoneTitle)"
!define MUI_FINISHPAGE_TEXT "$(DoneText)"
!define MUI_FINISHPAGE_RUN "$INSTDIR\slot.exe"
!define MUI_FINISHPAGE_RUN_TEXT "$(DoneRun)"
!define MUI_FINISHPAGE_SHOWREADME ""
!define MUI_FINISHPAGE_SHOWREADME_TEXT "$(DoneDesk)"
!define MUI_FINISHPAGE_SHOWREADME_FUNCTION DeskIcon
!define MUI_FINISHPAGE_SHOWREADME_NOTCHECKED
!define MUI_FINISHPAGE_NOREBOOTSUPPORT
!define MUI_PAGE_CUSTOMFUNCTION_SHOW DoneShow
!insertmacro MUI_PAGE_FINISH

!define MUI_WELCOMEPAGE_TITLE "$(ByeTitle)"
!define MUI_WELCOMEPAGE_TEXT "$(ByeText)"
!define MUI_PAGE_CUSTOMFUNCTION_SHOW un.HelloShow
!insertmacro MUI_UNPAGE_WELCOME
!define MUI_PAGE_CUSTOMFUNCTION_SHOW un.FilesShow
!insertmacro MUI_UNPAGE_INSTFILES
!define MUI_FINISHPAGE_TITLE "$(GoneTitle)"
!define MUI_FINISHPAGE_TEXT "$(GoneText)"
!define MUI_PAGE_CUSTOMFUNCTION_SHOW un.DoneShow
!insertmacro MUI_UNPAGE_FINISH

!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "German"
!macro say NAME EN DE
  LangString ${NAME} ${LANG_ENGLISH} "${EN}"
  LangString ${NAME} ${LANG_GERMAN} "${DE}"
!macroend
!insertmacro say HelloTitle "Put your app out there" "Bring deine App nach draußen"
!insertmacro say HelloText "slot puts the Android app you built into Zapstore and looks after it from then on.$\r$\n$\r$\nIt takes about a minute, and you don't need an administrator." "slot bringt die Android-App, die du gebaut hast, in den Zapstore und kümmert sich danach um sie.$\r$\n$\r$\nDas dauert etwa eine Minute, und du brauchst keinen Administrator."
!insertmacro say HelloAgain "slot is already here. This brings it to version ${VERSION}. Your apps, profiles and keys stay as they are." "slot ist schon da. Jetzt kommt Version ${VERSION}. Deine Apps, Profile und Schlüssel bleiben, wie sie sind."
!insertmacro say HelloGo "Install" "Installieren"
!insertmacro say HelloUpdate "Update" "Aktualisieren"
!insertmacro say DoneTitle "slot is ready" "slot ist bereit"
!insertmacro say DoneText "You'll find it in the Start menu. Got an app file already? Just drop it into the window." "Du findest es im Startmenü. Hast du schon eine App-Datei? Zieh sie einfach ins Fenster."
!insertmacro say DoneRun "Open slot" "slot öffnen"
!insertmacro say DoneDesk "Put slot on the desktop" "slot auf den Desktop legen"
!insertmacro say Working "Putting slot in its place…" "slot kommt an seinen Platz …"
!insertmacro say Leaving "Clearing slot away…" "slot wird weggeräumt …"
!insertmacro say StillOpen "slot is still open. Close its window, then choose Retry." "slot ist noch offen. Schließ das Fenster und wähle dann Wiederholen."
!insertmacro say TooOld "slot needs Windows 10 or 11 with 64 bits." "slot braucht Windows 10 oder 11 mit 64 Bit."
!insertmacro say Recovery "slot recovery file" "slot-Sicherungsdatei"
!insertmacro say Hint "Publish and look after your Android apps" "Android-Apps veröffentlichen und pflegen"
!insertmacro say ByeTitle "Remove slot?" "slot entfernen?"
!insertmacro say ByeText "Only the program goes. Your apps, profiles and keys stay on this computer, and slot finds them again if you come back.$\r$\n$\r$\nMoving to another computer? Save your recovery file first: in slot, open Settings, then Keep your apps safe." "Nur das Programm geht. Deine Apps, Profile und Schlüssel bleiben auf diesem Computer, und slot findet sie wieder, wenn du zurückkommst.$\r$\n$\r$\nZiehst du auf einen anderen Computer um? Sichere vorher deine Sicherungsdatei: in slot unter Einstellungen, Deine Apps absichern."
!insertmacro say ByeGo "Remove" "Entfernen"
!insertmacro say GoneTitle "slot is gone" "slot ist weg"
!insertmacro say GoneText "Your apps in Zapstore stay online, and everything you made is still on this computer." "Deine Apps im Zapstore bleiben online, und alles, was du gemacht hast, liegt noch auf diesem Computer."

VIAddVersionKey /LANG=${LANG_ENGLISH} "ProductName" "slot"
VIAddVersionKey /LANG=${LANG_ENGLISH} "FileDescription" "slot setup"
VIAddVersionKey /LANG=${LANG_ENGLISH} "FileVersion" "${VERSION}"
VIAddVersionKey /LANG=${LANG_ENGLISH} "ProductVersion" "${VERSION}"
VIAddVersionKey /LANG=${LANG_ENGLISH} "CompanyName" "slot"
VIAddVersionKey /LANG=${LANG_ENGLISH} "LegalCopyright" "© ${YEAR} slot"

Function .onInit
  ; The setup itself is a 32-bit program, as most are. slot needs 64 bits, which Windows 11 on ARM can do as well.
  ${If} ${IsNativeAMD64}
  ${AndIf} ${AtLeastWin10}
    Return
  ${EndIf}
  ${If} ${IsNativeARM64}
  ${AndIf} ${AtLeastWin11}
    Return
  ${EndIf}
  MessageBox MB_OK|MB_ICONSTOP "$(TooOld)" /SD IDOK
  Abort
FunctionEnd

; The pictures are four times as large as a normal screen needs. Windows itself would shrink them by leaving out rows, and hair turns to
; crumbs that way. This takes the average of the pixels instead, for whatever size the field has on this screen.
!macro crisp UN
Function ${UN}Crisp
  System::Store "S"
  Pop $1 ; the file
  Pop $0 ; the field
  System::Call 'user32::GetClientRect(p r0, @ r2)'
  System::Call '*$2(i, i, i.r3, i.r4)'
  System::Call 'user32::LoadImage(p 0, t r1, i 0, i 0, i 0, i 0x2010) p.r5'
  ${If} $5 <> 0
  ${AndIf} $3 > 0
    System::Call 'gdi32::GetObject(p r5, i 24, @ r2)'
    System::Call '*$2(i, i.r6, i.r7)'
    System::Call 'user32::GetDC(p 0) p.r8'
    System::Call 'gdi32::CreateCompatibleDC(p r8) p.R0'
    System::Call 'gdi32::CreateCompatibleDC(p r8) p.R1'
    System::Call 'gdi32::CreateCompatibleBitmap(p r8, i r3, i r4) p.R2'
    System::Call 'gdi32::SelectObject(p R0, p r5) p.R3'
    System::Call 'gdi32::SelectObject(p R1, p R2) p.R4'
    System::Call 'gdi32::SetStretchBltMode(p R1, i 4)'
    System::Call 'gdi32::SetBrushOrgEx(p R1, i 0, i 0, p 0)'
    System::Call 'gdi32::StretchBlt(p R1, i 0, i 0, i r3, i r4, p R0, i 0, i 0, i r6, i r7, i 0x00CC0020)'
    System::Call 'gdi32::SelectObject(p R0, p R3)'
    System::Call 'gdi32::SelectObject(p R1, p R4)'
    System::Call 'gdi32::DeleteDC(p R0)'
    System::Call 'gdi32::DeleteDC(p R1)'
    System::Call 'user32::ReleaseDC(p 0, p r8)'
    System::Call 'gdi32::DeleteObject(p r5)'
    SendMessage $0 ${STM_SETIMAGE} ${IMAGE_BITMAP} $R2 ; the page itself clears the old one away
  ${EndIf}
  System::Store "L"
FunctionEnd
!macroend
!insertmacro crisp ""
!insertmacro crisp "un."
!macro picture UN FIELD FILE
  Push ${FIELD}
  Push "$PLUGINSDIR\${FILE}"
  Call ${UN}Crisp
!macroend

Function FilesShow
  !insertmacro picture "" $mui.Header.Image modern-header.bmp
FunctionEnd
Function un.FilesShow
  !insertmacro picture "un." $mui.Header.Image modern-header.bmp
FunctionEnd
Function DoneShow
  !insertmacro picture "" $mui.FinishPage.Image modern-wizard.bmp
FunctionEnd
Function un.DoneShow
  !insertmacro picture "un." $mui.FinishPage.Image modern-wizard.bmp
FunctionEnd

Function HelloShow
  !insertmacro picture "" $mui.WelcomePage.Image modern-wizard.bmp
  ${If} ${FileExists} "$INSTDIR\slot.exe"
    SendMessage $mui.WelcomePage.Text ${WM_SETTEXT} 0 "STR:$(HelloAgain)"
    SendMessage $mui.Button.Next ${WM_SETTEXT} 0 "STR:$(HelloUpdate)"
  ${Else}
    SendMessage $mui.Button.Next ${WM_SETTEXT} 0 "STR:$(HelloGo)"
  ${EndIf}
FunctionEnd

Function un.HelloShow
  !insertmacro picture "un." $mui.WelcomePage.Image modern-wizard.bmp
  SendMessage $mui.Button.Next ${WM_SETTEXT} 0 "STR:$(ByeGo)"
FunctionEnd

; Windows doesn't let anyone write to a program that is running.
!macro closed UN
Function ${UN}Closed
  again:
  ${If} ${FileExists} "$INSTDIR\slot.exe"
    ClearErrors
    FileOpen $0 "$INSTDIR\slot.exe" a
    ${If} ${Errors}
      MessageBox MB_RETRYCANCEL|MB_ICONEXCLAMATION "$(StillOpen)" /SD IDCANCEL IDRETRY again
      Abort
    ${EndIf}
    FileClose $0
  ${EndIf}
FunctionEnd
!macroend
!insertmacro closed ""
!insertmacro closed "un."

Function DeskIcon
  CreateShortCut "$DESKTOP\slot.lnk" "$INSTDIR\slot.exe" "" "$INSTDIR\slot.exe" 0 SW_SHOWNORMAL "" "$(Hint)"
FunctionEnd

!macro refresh
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
!macroend

Section
  Call Closed
  SetDetailsPrint textonly
  DetailPrint "$(Working)"
  SetDetailsPrint none
  SetOutPath "$INSTDIR"
  ; Parts of an older version would get in the way. These two folders hold nothing but slot itself.
  ${If} ${FileExists} "$INSTDIR\slot.exe"
    RMDir /r "$INSTDIR\app"
    RMDir /r "$INSTDIR\runtime"
  ${EndIf}
  File /r "${FROM}\*.*"
  WriteUninstaller "$INSTDIR\uninstall.exe"
  CreateShortCut "$SMPROGRAMS\slot.lnk" "$INSTDIR\slot.exe" "" "$INSTDIR\slot.exe" 0 SW_SHOWNORMAL "" "$(Hint)"

  WriteRegStr HKCU "Software\slot" "Folder" "$INSTDIR"
  WriteRegStr HKCU "${ID}" "DisplayName" "slot"
  WriteRegStr HKCU "${ID}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${ID}" "DisplayIcon" "$INSTDIR\slot.exe"
  WriteRegStr HKCU "${ID}" "Publisher" "slot"
  WriteRegStr HKCU "${ID}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${ID}" "UninstallString" '"$INSTDIR\uninstall.exe"'
  WriteRegStr HKCU "${ID}" "QuietUninstallString" '"$INSTDIR\uninstall.exe" /S'
  WriteRegDWORD HKCU "${ID}" "NoModify" 1
  WriteRegDWORD HKCU "${ID}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "${ID}" "EstimatedSize" "$0"

  ; Recovery files are slot's own, so they open with it. For app files slot only offers itself: people may have another program for them.
  WriteRegStr HKCU "Software\Classes\slot.recovery" "" "$(Recovery)"
  WriteRegStr HKCU "Software\Classes\slot.recovery\DefaultIcon" "" "$INSTDIR\slot.exe,0"
  WriteRegStr HKCU "Software\Classes\slot.recovery\shell\open\command" "" '"$INSTDIR\slot.exe" "%1"'
  WriteRegStr HKCU "Software\Classes\.slotrecovery" "" "slot.recovery"
  WriteRegStr HKCU "Software\Classes\Applications\slot.exe" "FriendlyAppName" "slot"
  WriteRegStr HKCU "Software\Classes\Applications\slot.exe\shell\open\command" "" '"$INSTDIR\slot.exe" "%1"'
  WriteRegStr HKCU "Software\Classes\Applications\slot.exe\SupportedTypes" ".apk" ""
  WriteRegStr HKCU "Software\Classes\Applications\slot.exe\SupportedTypes" ".aab" ""
  WriteRegStr HKCU "Software\Classes\.apk\OpenWithList\slot.exe" "" ""
  WriteRegStr HKCU "Software\Classes\.aab\OpenWithList\slot.exe" "" ""
  !insertmacro refresh
SectionEnd

Section Uninstall
  Call un.Closed
  SetDetailsPrint textonly
  DetailPrint "$(Leaving)"
  SetDetailsPrint none
  ; Only what the setup put there. Everything people made lies in %APPDATA%\slot and stays.
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\slot.exe"
  Delete "$INSTDIR\LICENSE.txt"
  Delete "$INSTDIR\uninstall.exe"
  RMDir "$INSTDIR"
  Delete "$SMPROGRAMS\slot.lnk"
  Delete "$DESKTOP\slot.lnk"
  DeleteRegKey HKCU "${ID}"
  DeleteRegKey HKCU "Software\slot"
  DeleteRegKey HKCU "Software\Classes\slot.recovery"
  DeleteRegKey HKCU "Software\Classes\.slotrecovery"
  DeleteRegKey HKCU "Software\Classes\Applications\slot.exe"
  DeleteRegKey HKCU "Software\Classes\.apk\OpenWithList\slot.exe"
  DeleteRegKey HKCU "Software\Classes\.aab\OpenWithList\slot.exe"
  !insertmacro refresh
SectionEnd

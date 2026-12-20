; Flower 2.0 installer look: a short dark flow (Welcome, Installing, Done) on the launcher's colours.
; Included by electron-builder before its page definitions, so these defines reach MUI2.

!define MUI_BGCOLOR "0B1430"
!define MUI_TEXTCOLOR "FFFFFF"
!define MUI_INSTFILESPAGE_COLORS "D6DCEA 0B1430"
!define MUI_INSTFILESPAGE_PROGRESSBAR "smooth"
!ifndef BUILD_UNINSTALLER
  !define MUI_CUSTOMFUNCTION_GUIINIT flowerGuiInit
  !define MUI_WELCOMEPAGE_TITLE "Flower 2.0"
  !define MUI_WELCOMEPAGE_TEXT "The Minecraft launcher with a little more care in it.$\r$\n$\r$\nEvery version gets its own mods, worlds and settings, performance mods keep themselves up to date, and the new glass look comes with it.$\r$\n$\r$\nIt installs for your Windows account only, so no admin password is needed.$\r$\n$\r$\nClick Install to start."
  !define MUI_FINISHPAGE_TITLE "You're all set"
  !define MUI_FINISHPAGE_TEXT "Flower is installed.$\r$\n$\r$\nOpen it, sign in with Microsoft and press Play. It updates itself from now on."
  !define MUI_FINISHPAGE_RUN_TEXT "Open Flower now"
!else
  !define MUI_CUSTOMFUNCTION_UNGUIINIT un.flowerGuiInit
  !define MUI_WELCOMEPAGE_TITLE "Remove Flower"
  !define MUI_WELCOMEPAGE_TEXT "This removes the Flower launcher from this PC.$\r$\n$\r$\nYour worlds, instances and settings stay in your .flowerclient folder, so nothing you made is lost."
  !define MUI_FINISHPAGE_TITLE "Flower was removed"
  !define MUI_FINISHPAGE_TEXT "Thanks for playing. Your worlds are still in your .flowerclient folder if you come back."
!endif


; Install for the current user only: skips the "who is this for" page.
!macro customInstallMode
  StrCpy $isForceCurrentInstall "1"
!macroend

!macro customWelcomePage
  !insertmacro skipPageIfUpdated
  !define MUI_PAGE_CUSTOMFUNCTION_SHOW flowerWelcomeShow
  !insertmacro MUI_PAGE_WELCOME
!macroend

; Runs right before the Installing page is added, so this show function belongs to it.
!macro customPageAfterChangeDir
  !define MUI_PAGE_CUSTOMFUNCTION_SHOW flowerInstShow
!macroend

!macro flowerColorWindow
  SetCtlColors $HWNDPARENT "FFFFFF" "0B1430"
  GetDlgItem $1 $HWNDPARENT 1028
  SetCtlColors $1 "5D6A88" "0B1430"
  GetDlgItem $1 $HWNDPARENT 1256
  SetCtlColors $1 "5D6A88" "0B1430"
!macroend

!ifdef BUILD_UNINSTALLER
Function un.flowerGuiInit
  !insertmacro flowerColorWindow
FunctionEnd
!else
Function flowerGuiInit
  !insertmacro flowerColorWindow
FunctionEnd

Function flowerWelcomeShow
  ; there's no folder page any more, so the welcome page's button starts the install
  GetDlgItem $0 $HWNDPARENT 1
  SendMessage $0 ${WM_SETTEXT} 0 "STR:Install"
FunctionEnd

Function flowerInstShow
  FindWindow $0 "#32770" "" $HWNDPARENT
  SetCtlColors $0 "FFFFFF" "0B1430"
  GetDlgItem $1 $0 1006
  SetCtlColors $1 "FFFFFF" "0B1430"
  GetDlgItem $1 $0 1004
  ; a flat rose bar on a dark track (needs the control's visual style off to take colours)
  System::Call 'uxtheme::SetWindowTheme(p r1, w " ", w " ")'
  SendMessage $1 0x0409 0 0x00B68FFF
  SendMessage $1 0x2001 0 0x0048271C
FunctionEnd
!endif

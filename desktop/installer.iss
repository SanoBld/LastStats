; LastStats Windows installer (Inno Setup), same installer as the Flutter app.
; Compiled by .github/workflows/build-desktop.yml, after ./gradlew :desktop:createDistributable
;
; Usage: ISCC.exe desktop\installer.iss      (APP_VERSION env var = e.g. "5.0.0")
;
; The in-app updater downloads LastStats-Setup.exe and starts it with
; /SILENT /SUPPRESSMSGBOXES /CLOSEAPPLICATIONS /RESTARTAPPLICATIONS: those switches are Inno Setup's.
; Installed for the current user (no admin prompt), so a silent update never stops on a UAC window.

#define MyAppExeName "LastStats.exe"
#define MyAppVersion GetEnv("APP_VERSION")
#define MyAppArch GetEnv("APP_ARCH")
#if MyAppArch == ""
  #define MyAppArch "x64"
#endif
#if MyAppVersion == ""
  #define MyAppVersion "0.0.0-dev"
#endif

[Setup]
; Same AppId as the old Flutter installer, so this updates it in place
; instead of adding a second entry in Windows apps.
AppId={{8F2E4C1A-9B3D-4E5F-A123-1234567890AB}
AppName=LastStats
AppVersion={#MyAppVersion}
AppPublisher=SanoBld
AppPublisherURL=https://github.com/SanoBld/LastStats-App
DefaultDirName={autopf}\LastStats
DefaultGroupName=LastStats
UninstallDisplayIcon={app}\{#MyAppExeName}
#if MyAppArch == "arm64"
OutputBaseFilename=LastStats-Setup-arm64
#else
OutputBaseFilename=LastStats-Setup
#endif
OutputDir=installer_output
Compression=lzma
SolidCompression=yes
SetupIconFile=icons\icon.ico
WizardStyle=modern
DisableProgramGroupPage=yes
; Per-user install by default (no admin rights); the person can still pick "all users" in the dialog
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
CloseApplications=yes
RestartApplications=yes
VersionInfoDescription=LastStats installer
#if MyAppArch == "arm64"
ArchitecturesInstallIn64BitMode=arm64
ArchitecturesAllowed=arm64
#else
ArchitecturesInstallIn64BitMode=x64compatible
ArchitecturesAllowed=x64compatible
#endif

[Languages]
Name: "english";           MessagesFile: "compiler:Default.isl"
Name: "french";            MessagesFile: "compiler:Languages\French.isl"
Name: "spanish";           MessagesFile: "compiler:Languages\Spanish.isl"
Name: "german";            MessagesFile: "compiler:Languages\German.isl"
Name: "italian";           MessagesFile: "compiler:Languages\Italian.isl"
Name: "portuguese";        MessagesFile: "compiler:Languages\Portuguese.isl"
Name: "japanese";          MessagesFile: "compiler:Languages\Japanese.isl"
Name: "russian";           MessagesFile: "compiler:Languages\Russian.isl"
Name: "arabic";            MessagesFile: "compiler:Languages\Arabic.isl"
; Chinese (Simplified) is not bundled with Inno Setup: left out, as in the Flutter app.

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[InstallDelete]
; Remove files left by the old Flutter version.
Type: filesandordirs; Name: "{app}\data"
Type: files; Name: "{app}\*.dll"

[Files]
Source: "build\compose\binaries\main\app\LastStats\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{group}\LastStats"; Filename: "{app}\{#MyAppExeName}"; AppUserModelID: "SanoBld.LastStats"
Name: "{group}\{cm:UninstallProgram,LastStats}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\LastStats"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Run]
; Normal install: "Launch LastStats" tick box on the last page
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,LastStats}"; Flags: nowait postinstall skipifsilent
; Silent update started by the app: the app closed itself first, so open it again when done
Filename: "{app}\{#MyAppExeName}"; Flags: nowait; Check: WizardSilent

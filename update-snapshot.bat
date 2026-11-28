@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul 2>&1

set "REPO=exitishere42/artnet2view"
set "INSTALL_DIR=%USERPROFILE%\artnet2view"
set "SNAPSHOT_URL=https://github.com/%REPO%/releases/download/snapshot/artnet2view-snapshot-all.jar"

echo ==================================================================
echo   artnet2view - Schnelles Snapshot-Update (Dev Channel)
echo   Zielordner: %INSTALL_DIR%
echo ==================================================================

if not exist "%INSTALL_DIR%" mkdir "%INSTALL_DIR%"

echo [*] Lade neuesten artnet2view Snapshot herunter...
powershell -NoProfile -Command ^
    "$ProgressPreference = 'SilentlyContinue'; " ^
    "try { " ^
    "    Invoke-WebRequest -Uri '%SNAPSHOT_URL%' -OutFile '%INSTALL_DIR%\artnet2view-snapshot-temp.jar'; " ^
    "    Move-Item -Path '%INSTALL_DIR%\artnet2view-snapshot-temp.jar' -Destination '%INSTALL_DIR%\artnet2view.jar' -Force; " ^
    "    Write-Host '[OK] Snapshot erfolgreich heruntergeladen und aktualisiert!' -ForegroundColor Green; " ^
    "} catch { " ^
    "    Write-Host ('[!] Fehler beim Herunterladen des Snapshots: ' + $_.Exception.Message) -ForegroundColor Red; " ^
    "    exit 1; " ^
    "}"

if %ERRORLEVEL% NEQ 0 (
    echo [!] Update fehlgeschlagen.
    pause
    exit /b 1
)

echo [*] Starte aktualisiertes artnet2view...
start "" javaw -jar "%INSTALL_DIR%\artnet2view.jar"
timeout /t 2 >nul
exit /b 0

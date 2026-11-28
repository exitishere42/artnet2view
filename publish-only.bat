@echo off
setlocal
cd /d d:\programming\java\artnet2view

set "JAR="
for %%F in (target\artnet2view-*-all.jar) do set "JAR=%%F"
if not defined JAR (
    echo [!] Kein Fat-JAR in target\ gefunden.
    exit /b 1
)
echo [*] Gefundenes JAR: %JAR%
copy /y "%JAR%" "artnet2view-snapshot-all.jar" >nul
if not exist "artnet2view-snapshot-all.jar" (
    echo [!] Kopieren des JAR fehlgeschlagen.
    exit /b 1
)
echo [*] Aktualisiere GitHub Snapshot Release...
gh release delete snapshot --yes >nul 2>&1
git tag -d snapshot >nul 2>&1
git push origin :refs/tags/snapshot >nul 2>&1

gh release create snapshot "artnet2view-snapshot-all.jar" "%JAR%" install.bat install.sh uninstall.bat uninstall.sh update-snapshot.bat update-snapshot.sh --title "artnet2view Continuous Snapshot" --notes "Automated rolling development snapshot for testing." --prerelease
if errorlevel 1 (
    echo [!] Fehler beim Veroeffentlichen.
    exit /b 1
)
echo [OK] Snapshot Release erfolgreich aktualisiert!
del "artnet2view-snapshot-all.jar" >nul 2>&1

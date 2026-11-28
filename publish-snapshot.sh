#!/usr/bin/env bash
set -e

echo "[*] Erstelle Fat-JAR..."
mvn clean package -DskipTests

JAR=$(ls target/artnet2view-*-all.jar 2>/dev/null | head -n 1)
if [ -z "$JAR" ]; then
    echo "[!] Keine Fat-JAR in target/ gefunden."
    exit 1
fi

cp "$JAR" "artnet2view-snapshot-all.jar"

echo "[*] Aktualisiere GitHub Snapshot Release..."
gh release delete snapshot --yes 2>/dev/null || true
git tag -d snapshot 2>/dev/null || true
git push origin :refs/tags/snapshot 2>/dev/null || true

gh release create snapshot "artnet2view-snapshot-all.jar" "$JAR" install.bat install.sh uninstall.bat uninstall.sh update-snapshot.bat update-snapshot.sh --title "artnet2view Continuous Snapshot" --notes "Automated rolling development snapshot for testing." --prerelease

echo "[OK] Snapshot Release erfolgreich aktualisiert!"

#!/usr/bin/env bash
set -e

REPO="exitishere42/artnet2view"
INSTALL_DIR="${INSTALL_DIR:-$HOME/artnet2view}"
SNAPSHOT_URL="https://github.com/$REPO/releases/download/snapshot/artnet2view-snapshot-all.jar"

echo "=================================================================="
echo "  artnet2view - Schnelles Snapshot-Update (Dev Channel)"
echo "  Zielordner: $INSTALL_DIR"
echo "=================================================================="

mkdir -p "$INSTALL_DIR"

echo "[*] Lade neuesten artnet2view Snapshot herunter..."
if command -v curl &> /dev/null; then
    curl -fL --progress-bar -o "$INSTALL_DIR/artnet2view-snapshot-temp.jar" "$SNAPSHOT_URL"
elif command -v wget &> /dev/null; then
    wget -q --show-progress -O "$INSTALL_DIR/artnet2view-snapshot-temp.jar" "$SNAPSHOT_URL"
else
    echo "[!] Weder curl noch wget installiert."
    exit 1
fi

mv "$INSTALL_DIR/artnet2view-snapshot-temp.jar" "$INSTALL_DIR/artnet2view.jar"
echo "[OK] Snapshot erfolgreich aktualisiert!"

if command -v java &> /dev/null; then
    echo "[*] Starte aktualisiertes artnet2view..."
    nohup java -jar "$INSTALL_DIR/artnet2view.jar" >/dev/null 2>&1 &
fi

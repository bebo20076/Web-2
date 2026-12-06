#!/bin/sh
# Builds release/PulseRGB (Windows x64) and release/PulseRGB-windows-x64.zip
set -e
cd "$(dirname "$0")"
rm -rf release && mkdir -p release/PulseRGB
GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -trimpath -ldflags "-H=windowsgui -s -w" -o release/PulseRGB/PulseRGB.exe .
cp -r dist/* release/PulseRGB/
cd release && python3 -c "import shutil; shutil.make_archive('PulseRGB-windows-x64', 'zip', '.', 'PulseRGB')"
ls -la PulseRGB PulseRGB-windows-x64.zip

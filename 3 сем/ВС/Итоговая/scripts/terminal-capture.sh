#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
window=$(xdotool search --onlyvisible --class XTerm | head -n 1)
xdotool windowfocus --sync "$window"
sleep 1
xdotool key --window "$window" ctrl+l
xdotool type --window "$window" --clearmodifiers --delay 5 "$1"
xdotool key --window "$window" Return
sleep "${3:-2}"
powershell.exe -NoProfile -File "$(wslpath -w "$PWD/scripts/window-capture.ps1")" \
  -OutputPath "$(wslpath -w "$PWD/evidence/screenshots/$2.png")"

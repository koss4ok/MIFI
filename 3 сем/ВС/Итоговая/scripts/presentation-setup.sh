#!/usr/bin/env bash
set -euo pipefail
python3 -m venv --system-site-packages "$HOME/.local/opt/stream-docs-venv"
"$HOME/.local/opt/stream-docs-venv/bin/pip" install python-pptx
mkdir -p "$HOME/.local/share/fonts/windows-times"
for f in times.ttf timesbd.ttf timesi.ttf timesbi.ttf; do
  if [ -f "/mnt/c/Windows/Fonts/$f" ]; then
    cp "/mnt/c/Windows/Fonts/$f" "$HOME/.local/share/fonts/windows-times/$f"
  fi
done
fc-cache -f "$HOME/.local/share/fonts/windows-times"
fc-match 'Times New Roman'

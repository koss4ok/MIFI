#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/build-structured-report.py
"$HOME/.local/opt/stream-docs-venv/bin/python" scripts/build-presentation.py
bash scripts/render-deliverables.sh

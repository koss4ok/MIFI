#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dir="$HOME/.local/share/stream-deliverables"
cmp Отчёт.docx "$dir/Отчёт.docx"
cmp Отчёт.pdf "$dir/pdf/Отчёт.pdf"
cmp Презентация.pptx "$dir/Презентация.pptx"
pdfinfo Отчёт.pdf | grep -E 'Pages:|Page size:'
"$HOME/.local/opt/stream-docs-venv/bin/python" scripts/check-deliverables.py

#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
dir="$HOME/.local/share/stream-deliverables"
"$HOME/.local/opt/stream-docs-venv/bin/python" scripts/check-deliverables.py
if ! git -c core.filemode=false diff --quiet HEAD -- Отчёт.docx; then
  echo 'Исходный отчёт изменился после подготовки; перезапись отменена.' >&2
  exit 1
fi
for path in Отчёт.pdf Презентация.pptx; do
  if [ -e "$path" ]; then
    echo "Файл уже существует, перезапись отменена: $path" >&2
    exit 1
  fi
done
cp "$dir/Отчёт.docx" Отчёт.docx
cp "$dir/pdf/Отчёт.pdf" Отчёт.pdf
cp "$dir/Презентация.pptx" Презентация.pptx
echo 'Итоговые файлы размещены в каталоге проекта.'

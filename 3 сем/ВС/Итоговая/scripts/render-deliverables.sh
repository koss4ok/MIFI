#!/usr/bin/env bash
set -euo pipefail
dir="$HOME/.local/share/stream-deliverables"
mkdir -p "$dir/pdf"
rm -f "$dir/pdf/Отчёт.pdf" "$dir/pdf/Презентация.pdf"
libreoffice "-env:UserInstallation=file://$dir/lo-profile" --headless \
  --convert-to pdf --outdir "$dir/pdf" "$dir/Отчёт.docx"
pdfinfo "$dir/pdf/Отчёт.pdf" | grep -E 'Pages:|Page size:|File size:'
libreoffice "-env:UserInstallation=file://$dir/lo-profile" --headless \
  --convert-to pdf --outdir "$dir/pdf" "$dir/Презентация.pptx"
pdfinfo "$dir/pdf/Презентация.pdf" | grep -E 'Pages:|Page size:|File size:'

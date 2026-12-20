#!/usr/bin/env python3
from pathlib import Path
import subprocess
from docx import Document
from pptx import Presentation

home = Path.home() / ".local/share/stream-deliverables"
report = Document(home / "Отчёт.docx")
deck = Presentation(home / "Презентация.pptx")
pdf = home / "pdf/Отчёт.pdf"
info = subprocess.check_output(["pdfinfo", str(pdf)], text=True)
pages = int(next(x.split(":")[1] for x in info.splitlines() if x.startswith("Pages:")))
text = subprocess.check_output(["pdftotext", "-layout", str(pdf), "-"], text=True)
page_texts = [x for x in text.split("\f") if x.strip()]
assert 5 <= pages <= 10, f"Страниц в отчёте: {pages}"
assert len(report.inline_shapes) >= 10, f"Изображений в отчёте: {len(report.inline_shapes)}"
assert len(deck.slides) >= 5, f"Слайдов: {len(deck.slides)}"
for title in ("Введение", "Архитектура решения", "Развёртывание", "Заключение", "Ссылки", "Приложение"):
    assert title in text, f"Раздел отсутствует в PDF: {title}"
for i in range(1, 12):
    assert f"Рисунок {i}" in text, f"Не найден рисунок {i}"
print(f"Отчёт: {pages} страниц A4, {len(report.inline_shapes)} снимков; презентация: {len(deck.slides)} слайдов.")
print("Символов на страницах PDF:", [len(s.strip()) for s in page_texts])

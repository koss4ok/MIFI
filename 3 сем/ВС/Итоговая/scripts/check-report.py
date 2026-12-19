#!/usr/bin/env python3
from pathlib import Path
from zipfile import ZipFile
from docx import Document

root = Path(__file__).resolve().parent.parent
path = root / "Отчёт.docx"
doc = Document(path)
assert len(doc.inline_shapes) >= 10, f"too few screenshots: {len(doc.inline_shapes)}"
for name in ("Normal", "Title", "Heading 1", "Heading 2", "Caption"):
    style = doc.styles[name]
    assert style.font.name == "Times New Roman", (name, style.font.name)
    assert str(style.font.color.rgb) == "000000", (name, style.font.color.rgb)
with ZipFile(path) as z:
    assert z.testzip() is None
print(f"Report OK: {len(doc.paragraphs)} paragraphs, {len(doc.inline_shapes)} screenshots, black Times New Roman styles")

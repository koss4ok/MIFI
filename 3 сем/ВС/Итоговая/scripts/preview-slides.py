#!/usr/bin/env python3
from pathlib import Path
import subprocess
from PIL import Image, ImageOps, ImageDraw

home = Path.home() / ".local/share/stream-deliverables"
preview = home / "previews"
preview.mkdir(exist_ok=True)
subprocess.run(["pdftoppm", "-png", "-r", "30", str(home / "pdf/Презентация.pdf"), str(preview / "slide")], check=True)
pages = sorted(preview.glob("slide-*.png"))
canvas = Image.new("RGB", (1500, 360 * 2), "white")
for index, path in enumerate(pages):
    page = Image.open(path).convert("RGB")
    page.thumbnail((288, 320))
    x = (index % 5) * 300 + 6
    y = (index // 5) * 360 + 20
    canvas.paste(page, (x, y))
    ImageDraw.Draw(canvas).text((x, y - 17), f"Slide {index + 1}", fill="black")
canvas.save(home / "preview-slides.png")
print(home / "preview-slides.png")

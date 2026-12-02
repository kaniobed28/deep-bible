"""Builds Play Store graphics into store/: icon-512, feature graphic, screenshots (from shared/build/screens)."""
import importlib.util
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "store"
spec = importlib.util.spec_from_file_location("icons", ROOT / "tools" / "make_icons.py")
icons = importlib.util.module_from_spec(spec); spec.loader.exec_module(icons)

OUT.mkdir(exist_ok=True)
icons.full_icon(512).convert("RGB").save(OUT / "icon-512.png")

# Feature graphic 1024x500
W, H = 1024, 500
fg = Image.new("RGB", (W, H))
d = ImageDraw.Draw(fg)
for y in range(H):
    t = y / (H - 1)
    d.line([(0, y), (W, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(icons.BG_TOP, icons.BG_BOTTOM)))
book = icons.book(760).crop((120, 150, 640, 590)).resize((390, 330), Image.LANCZOS)
fg.paste(book, (40, 90), book)
title = ImageFont.truetype("C:/Windows/Fonts/georgiab.ttf", 78)
sub = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 31)
d.text((455, 160), "Deep Bible", font=title, fill=icons.PAGE)
d.text((458, 265), "Tap any word to see the", font=sub, fill=icons.GOLD)
d.text((458, 305), "original Greek & Hebrew", font=sub, fill=icons.GOLD)
fg.save(OUT / "feature-graphic.png")

# Screenshots: Play wants exactly 9:16 -> scale the 1080x2200 renders into 1080x1920,
# padding the sides with the screen's own background colour.
shots = ROOT / "shared" / "build" / "screens"
order = ["0-home", "2-word-sheet", "3-verse-words", "1-reader-kjv", "7-catalog", "0-home-dark", "10-search"]
for i, name in enumerate(order, 1):
    im = Image.open(shots / f"{name}.png").convert("RGB")
    w, h = im.size
    nh = 1920; nw = round(w * nh / h)
    canvas = Image.new("RGB", (1080, 1920), im.getpixel((5, h // 2)))
    canvas.paste(im.resize((nw, nh), Image.LANCZOS), ((1080 - nw) // 2, 0))
    canvas.save(OUT / "screenshots" / f"{i:02d}-{name}.png")
print("store assets written")

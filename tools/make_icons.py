"""
Draws the Deep Bible app icon (open book with Hebrew aleph and Greek omega)
and writes every Android + iOS icon size.

Usage: python tools/make_icons.py
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "androidApp" / "src" / "main" / "res"
IOS = ROOT / "iosApp" / "iosApp" / "Assets.xcassets" / "AppIcon.appiconset" / "app-icon-1024.png"

BG_TOP = (122, 75, 30)      # #7A4B1E
BG_BOTTOM = (74, 42, 14)
PAGE = (251, 245, 233)
PAGE_SHADE = (233, 220, 196)
INK = (122, 75, 30)
GOLD = (233, 190, 140)

FONT_CANDIDATES = ["C:/Windows/Fonts/timesbd.ttf", "C:/Windows/Fonts/times.ttf", "C:/Windows/Fonts/georgia.ttf"]


def font(size):
    for f in FONT_CANDIDATES:
        try:
            return ImageFont.truetype(f, size)
        except OSError:
            pass
    return ImageFont.load_default()


def background(size):
    img = Image.new("RGB", (size, size))
    d = ImageDraw.Draw(img)
    for y in range(size):
        t = y / (size - 1)
        d.line([(0, y), (size, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(BG_TOP, BG_BOTTOM)))
    # soft glow behind the book
    glow = Image.new("L", (size, size), 0)
    ImageDraw.Draw(glow).ellipse([size * 0.18, size * 0.16, size * 0.82, size * 0.80], fill=90)
    glow = glow.filter(ImageFilter.GaussianBlur(size * 0.09))
    img.paste(Image.new("RGB", (size, size), GOLD), (0, 0), glow)
    return img


def book(size):
    """Transparent layer with the book, drawn in the centre 60% (adaptive-icon safe zone)."""
    s = size
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, top, bottom = s * 0.5, s * 0.31, s * 0.70
    w = s * 0.275  # page width
    sag = s * 0.035

    def page(sign):
        outer = cx + sign * w
        return [
            (cx, top + sag), (cx + sign * w * 0.5, top - sag * 0.4), (outer, top),
            (outer, bottom), (cx + sign * w * 0.5, bottom - sag * 1.3), (cx, bottom + sag * 0.2),
        ]

    # shadow
    shadow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    for sign in (-1, 1):
        sd.polygon([(x, y + s * 0.025) for x, y in page(sign)], fill=(30, 15, 0, 110))
    layer.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(s * 0.012)))
    d = ImageDraw.Draw(layer)

    # page stack edges
    for sign in (-1, 1):
        d.polygon([(x, y + s * 0.012) for x, y in page(sign)], fill=PAGE_SHADE)
        d.polygon(page(sign), fill=PAGE)
    d.line([(cx, top + sag), (cx, bottom + sag * 0.2)], fill=PAGE_SHADE, width=max(1, int(s * 0.006)))

    # letters
    f = font(int(s * 0.19))
    for ch, sign in (("\u05d0", -1), ("\u03a9", 1)):   # aleph (right-to-left page on the right? keep: aleph left, omega right)
        x = cx + sign * w * 0.5
        y = (top + bottom) / 2 + s * 0.005
        d.text((x, y), ch, font=f, fill=INK, anchor="mm")
    return layer


def full_icon(size, round_mask=False):
    img = background(size).convert("RGBA")
    img.alpha_composite(book(size))
    if round_mask:
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
        out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out.paste(img, (0, 0), mask)
        return out
    return img


def main():
    big = 1024
    # iOS: opaque, square (iOS applies its own mask)
    full_icon(big).convert("RGB").save(IOS)

    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        d = RES / f"mipmap-{name}"
        d.mkdir(parents=True, exist_ok=True)
        legacy = int(48 * scale)
        full_icon(big).resize((legacy, legacy), Image.LANCZOS).save(d / "ic_launcher.png")
        full_icon(big, round_mask=True).resize((legacy, legacy), Image.LANCZOS).save(d / "ic_launcher_round.png")
        adaptive = int(108 * scale)
        book(big).resize((adaptive, adaptive), Image.LANCZOS).save(d / "ic_launcher_foreground.png")
        background(big).resize((adaptive, adaptive), Image.LANCZOS).save(d / "ic_launcher_background.png")

    # adaptive icon xml -> bitmap layers
    for old in (RES / "drawable" / "ic_launcher_background.xml", RES / "drawable-v24" / "ic_launcher_foreground.xml"):
        if old.exists():
            old.unlink()
    for folder in (RES / "drawable", RES / "drawable-v24"):
        if folder.exists() and not any(folder.iterdir()):
            folder.rmdir()
    xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
"""
    for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (RES / "mipmap-anydpi-v26" / n).write_text(xml, encoding="utf-8")

    full_icon(512).save(ROOT / "tools" / "icon-preview.png")
    print("icons written")


if __name__ == "__main__":
    main()

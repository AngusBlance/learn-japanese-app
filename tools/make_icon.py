#!/usr/bin/env python3
"""Makes the app icon: a rice-coloured あ, drawn with its real strokes, on matcha green.

The strokes come from app/src/main/assets/strokes/hiragana.json (KanjiVG, CC BY-SA, credited in
the app). Writes the adaptive icon foreground/background vectors and the legacy webp mipmaps.

    python3 tools/make_icon.py
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
MATCHA = "#6E8B3D"
RICE = "#F6F4EC"
CHAR = "あ"
GLYPH_SIZE = 50  # height of the kana inside the 108-unit adaptive icon (safe zone is a 66 circle)
STROKE = 8.5  # stroke width in KanjiVG units (109 box)

strokes = json.loads((ROOT / "app/src/main/assets/strokes/hiragana.json").read_text(encoding="utf-8"))[CHAR]
points = [list(zip(s[0::2], s[1::2])) for s in strokes]
xs = [x for s in points for x, _ in s]
ys = [y for s in points for _, y in s]
cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
scale = GLYPH_SIZE / (max(ys) - min(ys))


def to_icon(x, y, size=108.0):
    """KanjiVG coordinates → icon coordinates in a box of [size] centred on the kana."""
    k = size / 108.0
    return ((x - cx) * scale + 54) * k, ((y - cy) * scale + 54) * k


def path_data(s):
    (x0, y0), *rest = [to_icon(x, y) for x, y in s]
    return f"M{x0:.2f},{y0:.2f}" + "".join(f"L{x:.2f},{y:.2f}" for x, y in rest)


paths = "\n".join(
    f'    <path android:pathData="{path_data(s)}" android:strokeColor="{RICE}" android:strokeWidth="{STROKE * scale:.2f}"\n'
    f'        android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000" />'
    for s in points
)
header = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by tools/make_icon.py: edit that, not this. -->\n'
          '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
          '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n')
(RES / "drawable/ic_launcher_foreground.xml").write_text(header + paths + "\n</vector>\n", encoding="utf-8")
(RES / "drawable/ic_launcher_background.xml").write_text(
    header + f'    <path android:fillColor="{MATCHA}" android:pathData="M0,0h108v108h-108z" />\n</vector>\n', encoding="utf-8")

# Legacy icons (Android 7, minSdk 24): the full-bleed design cropped like a launcher would, drawn 4x then shrunk.
for folder, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    for name, round_ in (("ic_launcher", False), ("ic_launcher_round", True)):
        big = px * 4
        img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        # A legacy icon shows the middle 72 of the 108 units, so the kana is drawn 1.5x bigger.
        box = big * 108 / 72
        off = (box - big) / 2
        if round_:
            d.ellipse([0, 0, big - 1, big - 1], fill=MATCHA)
        else:
            d.rounded_rectangle([0, 0, big - 1, big - 1], radius=big * 0.18, fill=MATCHA)
        width = round(STROKE * scale * box / 108)
        for s in points:
            line = [(x - off, y - off) for x, y in (to_icon(x, y, box) for x, y in s)]
            d.line(line, fill=RICE, width=width, joint="curve")
            for x, y in (line[0], line[-1]):
                d.ellipse([x - width / 2, y - width / 2, x + width / 2, y + width / 2], fill=RICE)
        img.resize((px, px), Image.LANCZOS).save(RES / f"mipmap-{folder}/{name}.webp", lossless=True)
print("icon written")

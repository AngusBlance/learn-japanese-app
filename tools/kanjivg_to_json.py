#!/usr/bin/env python3
"""Convert KanjiVG stroke SVGs into the app's stroke asset.

Usage: kanjivg_to_json.py <dir with KanjiVG svg files> <output json> [hiragana|katakana|kanji]

KanjiVG (https://kanjivg.tagaini.net, CC BY-SA 3.0, Ulrich Apel) stores each
character as SVG paths, one per stroke, in stroke order, on a 109x109 canvas.
We flatten each path's Bézier curves and resample it to POINTS evenly spaced
points, so the app can draw guides and compare strokes without an SVG parser.

Output: {"あ": [[x0, y0, x1, y1, ...], ...stroke 2..., ...], ...}
"""
import json
import math
import re
import sys
from pathlib import Path

POINTS = 24
# Single kana that have drawing exercises (basic and が-style), from the app's table
# (tools/kana_table.json, written by KanaTableExportTest). Combinations like きゃ aren't drawn.
TABLE = json.loads((Path(__file__).parent / "kana_table.json").read_text(encoding="utf-8"))


def singles(script):
    if script == "kanji":  # the kanji the app teaches (written by KanjiTableExportTest)
        table = json.loads((Path(__file__).parent / "kanji_table.json").read_text(encoding="utf-8"))
        return "".join(k["char"] for k in table["kanji"])
    return "".join(k["char"] for k in TABLE if k["script"] == script and k["group"] != "combo")


def tokens(d):
    for cmd, args in re.findall(r"([MmCcSsLlZz])([^MmCcSsLlZz]*)", d):
        nums = [float(n) for n in re.findall(r"-?\d*\.?\d+(?:e-?\d+)?", args)]
        yield cmd, nums


def cubic(p0, p1, p2, p3, steps=16):
    out = []
    for i in range(1, steps + 1):
        t = i / steps
        mt = 1 - t
        out.append((
            mt**3 * p0[0] + 3 * mt * mt * t * p1[0] + 3 * mt * t * t * p2[0] + t**3 * p3[0],
            mt**3 * p0[1] + 3 * mt * mt * t * p1[1] + 3 * mt * t * t * p2[1] + t**3 * p3[1],
        ))
    return out


def flatten(d):
    pts, cur, start, last_ctrl = [], (0.0, 0.0), (0.0, 0.0), None
    for cmd, n in tokens(d):
        rel = cmd.islower()
        c = cmd.upper()
        if c == "M":
            for i in range(0, len(n), 2):
                p = (cur[0] + n[i], cur[1] + n[i + 1]) if rel else (n[i], n[i + 1])
                if i == 0:
                    start = p
                pts.append(p)
                cur = p
            last_ctrl = None
        elif c == "L":
            for i in range(0, len(n), 2):
                cur = (cur[0] + n[i], cur[1] + n[i + 1]) if rel else (n[i], n[i + 1])
                pts.append(cur)
            last_ctrl = None
        elif c == "C":
            for i in range(0, len(n), 6):
                o = cur if rel else (0, 0)
                p1 = (o[0] + n[i], o[1] + n[i + 1])
                p2 = (o[0] + n[i + 2], o[1] + n[i + 3])
                p3 = (o[0] + n[i + 4], o[1] + n[i + 5])
                pts += cubic(cur, p1, p2, p3)
                cur, last_ctrl = p3, p2
        elif c == "S":
            for i in range(0, len(n), 4):
                o = cur if rel else (0, 0)
                p1 = (2 * cur[0] - last_ctrl[0], 2 * cur[1] - last_ctrl[1]) if last_ctrl else cur
                p2 = (o[0] + n[i], o[1] + n[i + 1])
                p3 = (o[0] + n[i + 2], o[1] + n[i + 3])
                pts += cubic(cur, p1, p2, p3)
                cur, last_ctrl = p3, p2
        elif c == "Z":
            pts.append(start)
            cur = start
    return pts


def resample(pts, n=POINTS):
    seg = [math.dist(a, b) for a, b in zip(pts, pts[1:])]
    total = sum(seg)
    if total == 0:
        return [pts[0]] * n
    out, acc, i = [pts[0]], 0.0, 0
    for k in range(1, n - 1):
        target = total * k / (n - 1)
        while acc + seg[i] < target:
            acc += seg[i]
            i += 1
        t = (target - acc) / seg[i] if seg[i] else 0
        a, b = pts[i], pts[i + 1]
        out.append((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t))
    out.append(pts[-1])
    return out


def main(src, dst, script="hiragana"):
    result = {}
    for ch in singles(script):
        svg = (Path(src) / f"{ord(ch):05x}.svg").read_text(encoding="utf-8")
        strokes = re.findall(r'<path id="kvg:[0-9a-f]+-s(\d+)"[^>]* d="([^"]+)"', svg)
        strokes.sort(key=lambda s: int(s[0]))
        result[ch] = [[round(v, 1) for p in resample(flatten(d)) for v in p] for _, d in strokes]
    Path(dst).parent.mkdir(parents=True, exist_ok=True)
    Path(dst).write_text(json.dumps(result, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(result)} characters, {sum(len(v) for v in result.values())} strokes -> {dst}")


if __name__ == "__main__":
    main(*sys.argv[1:4])

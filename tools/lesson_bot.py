#!/usr/bin/env python3
"""Plays kana lessons on a running emulator through the real UI, for end-to-end testing.

Usage (with the app open on the Kana tab, Android tools on PATH):
  tools/lesson_bot.py <screenshot dir> [sessions] [--reverse-second-drawing] [--swap=ニ,に] [--perfect] [--choose=z,d,ky]

--swap draws the listed kana with their first two strokes swapped, every time they come up (they
should pass with "Stroke order may be wrong", S-037).

--katakana switches the Kana tab to カタカナ first (--hiragana switches back).
--review starts the daily review (the "N to review today" line, S-010) instead of Auto practice.
--choose picks whole rows by their row letter (e.g. "z" for ざ…, "ky" for きゃ…) with
Choose kana instead of starting Auto practice.

Answers every exercise correctly (except one deliberate typo per typing exercise,
unless --perfect),
draws the correct KanjiVG strokes with simulated touches, reveals listening answers
(it can't hear), and screenshots each exercise type the first time it appears.
"""
import json
import re
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STROKES = {k: v for f in ("hiragana", "katakana")
           for k, v in json.loads((ROOT / f"app/src/main/assets/strokes/{f}.json").read_text(encoding="utf-8")).items()}
# The app's kana table (written by KanaTableExportTest), so the bot knows every item the app does.
TABLE = json.loads((ROOT / "tools/kana_table.json").read_text(encoding="utf-8"))  # hiragana and katakana
R = {k["char"]: k["romaji"] for k in TABLE}  # kana -> romaji
ROMAJI = set(R.values())
BASE = {k["char"]: k["base"] for k in TABLE}


SCRIPT = {k["char"]: k["script"] for k in TABLE}


def kana_for(rom, els, drawable=False):
    """The kana for a romaji prompt, in the script on screen. じ/ぢ (and ず/づ) share one; the app then shows "(し + ゛)"."""
    # Drawing prompts only show romaji, so the script comes from the flag (or kana on screen).
    on_screen = "katakana" if any(SCRIPT.get(t) == "katakana" for _, _, t in els) else "hiragana"
    script = "katakana" if "--katakana" in sys.argv else on_screen
    options = [c for c, r in R.items() if r == rom and SCRIPT[c] == script and (not drawable or c in STROKES)]
    if len(options) > 1:
        hint = next((t for _, _, t in els if t.startswith("(") and "゛" in t), "")
        options = [c for c in options if BASE[c] and BASE[c] in hint] or options
    return options[0]
PROMPTS = ("New kana!", "Which sound is this?", "Which kana is this?", "Which kana did you hear?", "Match the pairs",
           "Type the romaji", "Type each one in order", "Trace this kana", "Draw it from memory")


def adb(*args):
    return subprocess.run(["adb", "shell", *args], capture_output=True, text=True, timeout=60).stdout


def dump():
    """[(centre, bounds, label)] for every node with text or a content description."""
    adb("uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("cat", "/sdcard/ui.xml")
    out = []
    for node in re.findall(r"<node [^>]*>", xml):
        label = re.search(r' text="([^"]*)"', node).group(1) or re.search(r'content-desc="([^"]*)"', node).group(1)
        b = list(map(int, re.findall(r"\d+", re.search(r'bounds="([^"]*)"', node).group(1))))
        if label:
            out.append((((b[0] + b[2]) // 2, (b[1] + b[3]) // 2), b, label))
    return out


def tap(xy):
    adb("input", "tap", str(xy[0]), str(xy[1]))


def find(els, label):
    return next((xy for xy, _, t in els if t == label), None)


def draw(bounds, char, reverse_first=False, swap_first_two=False):
    side = bounds[2] - bounds[0]
    cmds = []
    strokes = list(STROKES[char])
    if swap_first_two and len(strokes) >= 2:
        strokes[0], strokes[1] = strokes[1], strokes[0]
    for i, flat in enumerate(strokes):
        pts = [(bounds[0] + flat[j] * side / 109, bounds[1] + flat[j + 1] * side / 109) for j in range(0, len(flat), 2)]
        if reverse_first and i == 0:
            pts.reverse()
        cmds.append(f"input motionevent DOWN {pts[0][0]:.0f} {pts[0][1]:.0f}")
        cmds += [f"input motionevent MOVE {x:.0f} {y:.0f}" for x, y in pts[1:]]
        cmds.append(f"input motionevent UP {pts[-1][0]:.0f} {pts[-1][1]:.0f}")
    adb(" ; ".join(cmds))


def choose(rows):
    """Choose kana mode: tap each row's letter (scrolling down to find it), then Study."""
    def wait_for(label):
        for _ in range(20):
            if any(t.startswith(label) for _, _, t in dump()):
                return
            time.sleep(0.5)
        sys.exit(f"{label!r} never appeared")

    tap(find(dump(), "Choose kana"))
    wait_for("Pick kana")
    for label in rows:
        for _ in range(12):
            xy = next((xy for xy, _, t in dump() if t == label and xy[0] < 150 and 600 < xy[1] < 2050), None)  # below the header
            if xy:
                tap(xy)
                break
            adb("input", "swipe", "540", "1800", "540", "1100", "300")
            time.sleep(0.6)
        else:
            sys.exit(f"row {label!r} not found")
    time.sleep(1)  # let the list stop scrolling
    tap(next(xy for xy, _, t in dump() if t.startswith("Study ")))
    wait_for("Close lesson")


def play(shots: Path, sessions: int, reverse_second: bool, perfect: bool = False, rows=None, swap=()):
    seen, drawings, log = set(), 0, []

    def shot(name):
        subprocess.run(["android", "screen", "capture", "-o", str(shots / f"{name}.png")], capture_output=True, timeout=90)

    for flag, name in (("--katakana", "Katakana"), ("--hiragana", "Hiragana")):
        picker = find(dump(), "ひらがな") or find(dump(), "カタカナ")  # the script menu button
        if flag in sys.argv and picker:
            tap(picker)
            time.sleep(1)
            for _ in range(10):  # the English name is only in the menu, once it has opened
                item = find(dump(), name)
                if item:
                    tap(item)
                    break
                time.sleep(0.5)
            else:
                sys.exit(f"{name!r} not in the script menu")
            time.sleep(1)
    start = find(dump(), "Auto practice")
    review = next((xy for xy, _, t in dump() if t.endswith("to review today")), None)
    if "--review" in sys.argv and not review:
        sys.exit("nothing to review today")
    if start and "--review" in sys.argv:
        tap(review)
    elif start and rows:
        choose(rows)
    elif start:  # otherwise carry on with the lesson already open
        tap(start)
    time.sleep(1.5)
    for _ in range(sessions * 400):  # each exercise takes ~2 steps (answer + Continue)
        els = dump()
        labels = [t for _, _, t in els]
        if "Session done" in labels or "Review done" in labels:
            shot("summary")
            log.append("summary")
            sessions -= 1
            if sessions == 0:
                break
            tap(find(els, "Keep going"))
            time.sleep(1.5)
            continue
        if find(els, "Continue"):
            tap(find(els, "Continue"))
            time.sleep(0.8)
            continue
        prompt = next((t for t in labels if t in PROMPTS), None)
        log.append(prompt)
        if prompt and prompt not in seen:
            shot("ex-" + re.sub(r"\W+", "-", prompt).strip("-").lower())
            seen.add(prompt)
        if prompt in ("New kana!", "Which sound is this?"):
            big = next(t for xy, _, t in els if t in R and xy[1] < 1500)
            tap(find(els, R[big]))
        elif prompt == "Which kana is this?":
            rom = next(t for xy, _, t in els if t in ROMAJI and xy[1] < 1400)
            tap(next(xy for xy, _, t in els if R.get(t) == rom and xy[1] > 1400))
        elif prompt == "Which kana did you hear?":
            tap(find(els, "Show the answer"))
        elif prompt == "Match the pairs":
            for xy, _, t in [(xy, b, t) for xy, b, t in els if t in ROMAJI and xy[0] < 540]:
                tap(xy)
                time.sleep(0.2)
                tap(next(x for x, _, u in els if R.get(u) == t and x[0] > 540))
                time.sleep(0.3)
        elif prompt in ("Type the romaji", "Type each one in order"):
            chars = [t for xy, _, t in els if t in R and 300 < xy[1] < 1800]
            if not perfect:
                adb("input", "text", "x")  # deliberate miss on the first kana
                time.sleep(0.4)
            for c in (chars if perfect else chars[1:]):
                adb("input", "text", R[c])
                time.sleep(0.4)
            time.sleep(0.6)
            res = next((t for _, _, t in dump() if t.startswith(("Nice!", "Not quite"))), "?")
            log.append({"typed": "".join(chars), "result": res})
        elif prompt in ("Trace this kana", "Draw it from memory"):
            drawings += 1
            bounds = next(b for _, b, t in els if t == "Drawing area")
            rom = next(t for xy, _, t in els if t in ROMAJI and xy[1] < 800)
            kana = kana_for(rom, els, drawable=True)
            draw(bounds, kana, reverse_first=reverse_second and drawings == 2, swap_first_two=kana in swap)
            time.sleep(0.5)
            tap(find(dump(), "Check"))
            time.sleep(1)
            shot(f"draw{drawings}-result")
            log.append({"drew": kana + (" (strokes 1-2 swapped)" if kana in swap else ""), "result": [t for _, _, t in dump() if "%" in t or "order" in t or "backwards" in t][:3]})
        else:
            shot("unknown")
            log.append(("unknown screen", labels[:12]))
            break
        time.sleep(0.8)
    print(json.dumps(log, ensure_ascii=False))


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    args = [a for a in sys.argv[2:] if not a.startswith("--")]
    rows = next((a.split("=", 1)[1].split(",") for a in sys.argv if a.startswith("--choose=")), None)
    play(out, int(args[0]) if args else 1, "--reverse-second-drawing" in sys.argv, "--perfect" in sys.argv, rows,
         next((a.split("=", 1)[1].split(",") for a in sys.argv if a.startswith("--swap=")), []))

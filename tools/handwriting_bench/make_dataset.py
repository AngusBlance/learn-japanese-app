"""Generate dummy hiragana handwriting for benchmarking drawing markers.

Usage: python tools/handwriting_bench/make_dataset.py [--seed N] [--voiced]
Writes tools/handwriting_bench/data/dataset.json (basic 46 kana; other seeds: holdout_seed<N>.json).
--voiced writes data/voiced_seed<N>.json instead: が…ぽ, where "wrong kana" includes the plain kana
(か for が: the dakuten left off) and the other mark (ば for ぱ).

Every sample starts from the KanjiVG strokes in app/src/main/assets/strokes/hiragana.json
(109-unit canvas, y down) and is distorted the way real handwriting differs from it.
Categories, and what a good marker should say about each:

  clean        tiny wobble only                                   -> pass
  natural      simplified strokes (no brush hooks), per-stroke shifts/rotations,
               different proportions, compact or slanted layout   -> pass
  messy        the same, much stronger, plus long tails            -> readable, borderline
  owner        the owner's real drawings (traced from screenshots) -> pass
  wrong_order  natural drawing with two strokes swapped            -> readable, fail order
  reversed     natural drawing with one stroke drawn backwards     -> readable, fail direction
  missing      natural drawing with one stroke left out            -> fail
  extra        natural drawing with a stray extra stroke           -> fail
  wrong_kana   a natural drawing of a different (often look-alike) kana -> fail

Because the base shapes come from KanjiVG, markers that compare against KanjiVG get a
head start on everything except `owner`; the report keeps that in mind.
"""
import json
import math
import random
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STROKES = ROOT / "app/src/main/assets/strokes/hiragana.json"
OUT = Path(__file__).parent / "data/dataset.json"  # seed 7; other seeds go to data/holdout_seed<N>.json
OWNER = Path(__file__).parent / "data/owner_samples.json"

LOOKALIKES = {
    "あ": "おめぬ", "お": "あむ", "め": "ぬあね", "ぬ": "めね", "ね": "れわぬ", "れ": "ねわ", "わ": "ねれ",
    "は": "ほけ", "ほ": "はま", "け": "はい", "さ": "ちき", "ち": "さら", "き": "さま", "る": "ろら",
    "ろ": "るら", "こ": "いに", "い": "こり", "り": "いけ", "う": "らつ", "ら": "うち", "つ": "しう",
    "し": "つく", "く": "へし", "へ": "く", "ま": "もよほ", "も": "まし", "よ": "ま", "た": "なに",
    "な": "たは", "に": "こた", "ゆ": "や", "や": "ゆか", "ん": "そ", "そ": "ん", "て": "そ", "と": "し",
    "の": "め", "ひ": "し", "ふ": "ぶ", "み": "め", "む": "お", "す": "む", "せ": "さ", "か": "や",
    "え": "ん", "を": "ち",
}

Pt = tuple[float, float]


def load_kanjivg(path=STROKES) -> dict[str, list[list[Pt]]]:
    raw = json.loads(path.read_text())
    return {k: [[(s[i], s[i + 1]) for i in range(0, len(s), 2)] for s in v] for k, v in raw.items()}


def length(s):
    return sum(math.dist(s[i], s[i + 1]) for i in range(len(s) - 1))


def resample(s, n):
    if len(s) < 2:
        return [s[0]] * n
    total = length(s) or 1e-6
    out, d_acc, i = [s[0]], 0.0, 0
    step = total / (n - 1)
    target = step
    while len(out) < n - 1 and i < len(s) - 1:
        seg = math.dist(s[i], s[i + 1])
        if d_acc + seg >= target and seg > 0:
            t = (target - d_acc) / seg
            out.append((s[i][0] + t * (s[i + 1][0] - s[i][0]), s[i][1] + t * (s[i + 1][1] - s[i][1])))
            target += step
        else:
            d_acc += seg
            i += 1
    while len(out) < n:
        out.append(s[-1])
    return out


def angle(a, b):
    return math.atan2(b[1] - a[1], b[0] - a[0])


def turn(a1, a2):
    d = abs(a1 - a2) % (2 * math.pi)
    return min(d, 2 * math.pi - d)


def simplify(s):
    """Drop brush hooks/flicks at the ends (sharp turns in the last or first ~15%) and smooth."""
    s = resample(s, 40)
    main = angle(s[8], s[-9])
    if turn(angle(s[-7], s[-1]), main) > math.radians(65):
        s = s[:-6]
    if turn(angle(s[0], s[5]), main) > math.radians(65):
        s = s[4:]
    sm = [s[0]]
    for i in range(1, len(s) - 1):
        sm.append(((s[i - 1][0] + 2 * s[i][0] + s[i + 1][0]) / 4, (s[i - 1][1] + 2 * s[i][1] + s[i + 1][1]) / 4))
    sm.append(s[-1])
    return sm


def wobble(s, rng, sigma):
    """Slow, smooth drift along the stroke (a few random control offsets, interpolated),
    plus a tiny tremor. Real strokes bend gently; they don't zig-zag."""
    n = len(s)
    k = 4
    ctrl = [(rng.gauss(0, sigma * 1.6), rng.gauss(0, sigma * 1.6)) for _ in range(k)]
    out = []
    for i, (x, y) in enumerate(s):
        t = i / max(1, n - 1) * (k - 1)
        j = min(int(t), k - 2)
        f = t - j
        f = f * f * (3 - 2 * f)
        ox = ctrl[j][0] * (1 - f) + ctrl[j + 1][0] * f
        oy = ctrl[j][1] * (1 - f) + ctrl[j + 1][1] * f
        out.append((x + ox + rng.gauss(0, 0.08), y + oy + rng.gauss(0, 0.08)))
    return out


def centroid(pts):
    return (sum(p[0] for p in pts) / len(pts), sum(p[1] for p in pts) / len(pts))


def affine(s, c, scale=1.0, rot=0.0, shift=(0, 0), sx=1.0, shear=0.0):
    cr, sr = math.cos(rot), math.sin(rot)
    out = []
    for x, y in s:
        x, y = (x - c[0]) * scale * sx, (y - c[1]) * scale
        x = x + shear * y
        x, y = x * cr - y * sr, x * sr + y * cr
        out.append((x + c[0] + shift[0], y + c[1] + shift[1]))
    return out


def add_tail(s, rng, frac):
    a = angle(s[-4], s[-1])
    L = length(s) * frac
    a += rng.uniform(-0.4, 0.4)
    return s + [(s[-1][0] + math.cos(a) * L * k / 4, s[-1][1] + math.sin(a) * L * k / 4) for k in range(1, 5)]


def touch_sampling(s, rng):
    """Phones report points unevenly: resample to a random density, then nudge spacing."""
    n = max(6, int(length(s) / rng.uniform(1.2, 2.6)))
    return resample(s, n)


def distort(strokes, rng, level):
    """level: 0 clean, 1 natural, 2 messy."""
    p = [
        dict(wob=0.35, shift=0.8, rot=2, scale=0.04, aspect=0.04, shear=0.03, compact=0.0, tail=0.0),
        dict(wob=0.8, shift=4.5, rot=9, scale=0.15, aspect=0.15, shear=0.15, compact=0.25, tail=0.15),
        dict(wob=1.4, shift=8.0, rot=16, scale=0.28, aspect=0.25, shear=0.25, compact=0.35, tail=0.4),
    ][level]
    strokes = [simplify(s) if level > 0 else resample(s, 40) for s in strokes]
    allpts = [q for s in strokes for q in s]
    cc = centroid(allpts)
    compact = rng.uniform(0, p["compact"])
    out = []
    for s in strokes:
        c = centroid(s)
        pull = ((cc[0] - c[0]) * compact, (cc[1] - c[1]) * compact)
        shift = (pull[0] + rng.uniform(-p["shift"], p["shift"]), pull[1] + rng.uniform(-p["shift"], p["shift"]))
        s = affine(s, c, scale=1 + rng.uniform(-p["scale"], p["scale"]), rot=math.radians(rng.uniform(-p["rot"], p["rot"])), shift=shift)
        if rng.random() < p["tail"]:
            s = add_tail(s, rng, rng.uniform(0.1, 0.35))
        out.append(s)
    allpts = [q for s in out for q in s]
    cc = centroid(allpts)
    gscale = rng.uniform(0.75, 1.05) if level else 1.0
    out = [affine(s, cc, scale=gscale, sx=1 + rng.uniform(-p["aspect"], p["aspect"]), shear=rng.uniform(-p["shear"], p["shear"]),
                  shift=(54.5 - cc[0] + rng.uniform(-6, 6) * (level > 0), 54.5 - cc[1] + rng.uniform(-6, 6) * (level > 0))) for s in out]
    out = [touch_sampling(wobble(s, rng, p["wob"]), rng) for s in out]
    return out


def stray(rng):
    x, y = rng.uniform(25, 85), rng.uniform(25, 85)
    a = rng.uniform(0, 2 * math.pi)
    L = rng.uniform(6, 14)
    return resample([(x, y), (x + math.cos(a) * L, y + math.sin(a) * L)], 8)


def rounded(strokes):
    return [[[round(x, 2), round(y, 2)] for x, y in s] for s in strokes]


# The app's kana table (tools/kana_table.json, written by KanaTableExportTest).
ALL = json.loads((ROOT / "tools/kana_table.json").read_text(encoding="utf-8"))
TABLE = [k for k in ALL if k["script"] == "hiragana"]
BASIC = "".join(k["char"] for k in TABLE if k["group"] == "basic")
ITEM = {k["char"]: k for k in ALL}  # every script: characters never repeat across scripts

# Katakana pairs people mix up: mostly the same strokes in another direction or slant.
KATA_LOOKALIKES = {
    "シ": "ツミ", "ツ": "シソ", "ソ": "ンリツ", "ン": "ソシ", "ク": "タケワ", "タ": "クヌ", "ワ": "ウフク",
    "ウ": "ワフ", "フ": "ヌワ", "ヌ": "スフメ", "ス": "ヌ", "メ": "ナヌ", "ナ": "メチ", "チ": "テナ",
    "テ": "チ", "コ": "ユロ", "ユ": "コヨ", "ロ": "コ", "ヨ": "ユ", "エ": "ユ", "ケ": "クナ", "ノ": "ソ",
    "リ": "ソ", "マ": "ム", "ム": "マ", "ア": "マ", "ヤ": "セ", "セ": "ヤ", "ル": "レ", "レ": "ル",
    "ハ": "ル", "ヘ": "ハ", "ホ": "オ", "オ": "ホ", "キ": "サ", "サ": "キ", "ヲ": "ラ", "ラ": "ヲ",
}


def voiced_lookalikes(kana):
    """が → か (marks left off), ぎ/ぐ (same row); ぱ → ば (the other mark) and は. Same for katakana."""
    k = ITEM[kana]
    same = [o for o in ALL if o["script"] == k["script"]]
    if k["row"] == "PA":
        ba = next(o["char"] for o in same if o["row"] == "BA" and o["column"] == k["column"])
        return ba + k["base"]
    row = [o["char"] for o in same if o["row"] == k["row"] and o["char"] != kana]
    return k["base"] + "".join(row)[:2]


def main(seed=7, voiced=False, katakana=False):
    rng = random.Random(seed)
    every = kvg_all = load_kanjivg(STROKES.with_name("katakana.json") if katakana else STROKES)
    # The basic dataset must stay byte-for-byte the same (ML Kit's answers for it are recorded),
    # so it only ever sees the basic 46, whatever else the stroke asset holds. Katakana: all 71.
    kvg = every if katakana else {k: v for k, v in every.items() if (k not in BASIC) == voiced}
    lookalike_pool = every if voiced or katakana else kvg
    samples = []

    def add(kana, cat, strokes, readable, order_ok=True, dir_ok=True, count_ok=True, drawn=None):
        samples.append(dict(
            id=f"{cat}-{kana}-{sum(1 for s in samples if s['category'] == cat and s['target'] == kana)}",
            target=kana, drawn=drawn or kana, category=cat, strokes=rounded(strokes),
            expect=dict(readable=readable, order_ok=order_ok, dir_ok=dir_ok, count_ok=count_ok,
                        should_pass=readable and order_ok and dir_ok and count_ok),
        ))

    for kana, ref in kvg.items():
        n = len(ref)
        for _ in range(3):
            add(kana, "clean", distort(ref, rng, 0), True)
        for _ in range(6):
            add(kana, "natural", distort(ref, rng, 1), True)
        for _ in range(4):
            add(kana, "messy", distort(ref, rng, 2), True)
        if n >= 2:
            # Swapping only the two dakuten ticks isn't counted as wrong order (the app doesn't check it),
            # so voiced kana always swap at least one stroke of the plain kana. Basic kana: marks = 0, as before.
            marks = len(ref) - len(kvg_all[ITEM[kana]["base"]]) if ITEM[kana]["base"] and (voiced or katakana) else 0
            for _ in range(2):
                d = distort(ref, rng, 1)
                i = rng.randrange(min(n - 1, n - marks))
                d[i], d[i + 1] = d[i + 1], d[i]
                add(kana, "wrong_order", d, True, order_ok=False)
            d = distort(ref, rng, 1)
            del d[rng.randrange(n)]
            add(kana, "missing", d, False, count_ok=False)
        for _ in range(2):
            d = distort(ref, rng, 1)
            i = rng.randrange(n)
            d[i] = d[i][::-1]
            add(kana, "reversed", d, True, dir_ok=False)
        d = distort(ref, rng, 1)
        d.insert(rng.randrange(n + 1), stray(rng))
        add(kana, "extra", d, False, count_ok=False)
        if ITEM[kana]["base"] and (voiced or katakana):
            others = list(voiced_lookalikes(kana))
        else:
            others = list((KATA_LOOKALIKES if katakana else LOOKALIKES).get(kana, ""))
        others = [o for o in others if o in lookalike_pool] + rng.sample([k for k in kvg if k != kana], 3)
        for other in others[:3]:
            add(kana, "wrong_kana", distort(lookalike_pool[other], rng, 1), False, drawn=other)

    for s in [] if voiced or katakana else json.loads(OWNER.read_text())["samples"]:
        add(s["target"], "owner", [resample([tuple(p) for p in st], max(8, int(length([tuple(p) for p in st]) / 1.8))) for st in s["strokes"]], True)

    out = OUT.with_name(f"katakana_seed{seed}.json") if katakana else OUT.with_name(f"voiced_seed{seed}.json") if voiced else OUT if seed == 7 else OUT.with_name(f"holdout_seed{seed}.json")
    out.write_text(json.dumps(dict(seed=seed, canvas=109, samples=samples), ensure_ascii=False, separators=(",", ":")))
    cats = {}
    for s in samples:
        cats[s["category"]] = cats.get(s["category"], 0) + 1
    print(len(samples), "samples", cats)


if __name__ == "__main__":
    main(int(sys.argv[sys.argv.index("--seed") + 1]) if "--seed" in sys.argv else 7, voiced="--voiced" in sys.argv,
         katakana="--katakana" in sys.argv)

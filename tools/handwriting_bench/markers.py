"""Drawing markers compared by the handwriting bench (see README.md).

Each marker takes (strokes, target, reference) for one sample, with strokes and reference
in KanjiVG's 109-unit canvas (y down), and returns a dict with some of:
  candidates  recognisers: best guesses, best first (any characters)
  score       0..1 how well it matches the target
  pass        the marker's own pass/fail
  order_ok / dir_ok / count_ok   stroke checks, when the marker does them
Batch markers (Zinnia, KanjiCanvas) take the whole dataset at once.
"""
import json
import math
import subprocess
import tempfile
from itertools import permutations
from pathlib import Path

import numpy as np

BENCH = Path("/data/android-dev/handwriting-bench")
HERE = Path(__file__).parent


def arr(stroke):
    return np.asarray(stroke, dtype=float)


def resample(s, n):
    s = arr(s)
    if len(s) < 2:
        return np.repeat(s[:1], n, axis=0)
    seg = np.linalg.norm(np.diff(s, axis=0), axis=1)
    cum = np.concatenate([[0], np.cumsum(seg)])
    if cum[-1] == 0:
        return np.repeat(s[:1], n, axis=0)
    t = np.linspace(0, cum[-1], n)
    return np.stack([np.interp(t, cum, s[:, 0]), np.interp(t, cum, s[:, 1])], axis=1)


def plen(s):
    s = arr(s)
    return float(np.linalg.norm(np.diff(s, axis=0), axis=1).sum()) if len(s) > 1 else 0.0


# ---------------------------------------------------------------- Zinnia + Tegaki (SVM recogniser)

def zinnia_batch(samples, nbest=40):
    z = BENCH / "zinnia"
    env = {"LD_LIBRARY_PATH": str(z / "usr/lib/x86_64-linux-gnu")}
    model = z / "usr/share/tegaki/models/zinnia/handwriting-ja.model"
    with tempfile.TemporaryDirectory() as d:
        files = []
        for i, s in enumerate(samples):
            strokes = "".join("(" + "".join(f"({int(x * 300 / 109)} {int(y * 300 / 109)})" for x, y in st) + ")" for st in s["strokes"])
            f = Path(d) / f"{i}.s"
            f.write_text(f"(character (width 300)(height 300)(strokes {strokes}))\n")
            files.append(str(f))
        out = subprocess.run([str(z / "usr/bin/zinnia"), "-m", str(model), "-n", str(nbest), *files],
                             capture_output=True, text=True, env=env, check=True).stdout
    results, cur = [], None
    for line in out.splitlines():
        if line.startswith("Answer:"):
            cur = []
            results.append(cur)
        elif cur is not None and line.strip():
            ch, sc = line.rsplit(" ", 1)
            cur.append((ch, float(sc)))
    return [{"candidates": [c for c, _ in r], "raw": r[:5]} for r in results]


# ---------------------------------------------------------------- KanjiCanvas (stroke-order-free, JS)

def kanjicanvas_batch(samples):
    js = HERE / "kanjicanvas_runner.js"
    inp = [[[[x * 256 / 109, y * 256 / 109] for x, y in st] for st in s["strokes"]] for s in samples]
    with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as f:
        json.dump(inp, f)
    out = subprocess.run(["node", str(js), str(BENCH / "kanjicanvas/docs/resources/javascript"), f.name],
                         capture_output=True, text=True, check=True).stdout
    return [{"candidates": c} for c in json.loads(out)]


# ---------------------------------------------------------------- $P point-cloud recogniser (Vatavu et al. 2012)

P_N = 32


def p_normalize(strokes):
    pts = np.concatenate([arr(s) for s in strokes])
    # resample the whole multi-stroke cloud by path length, stroke by stroke
    lens = [max(plen(s), 1e-6) for s in strokes]
    total = sum(lens)
    parts = [resample(s, max(2, round(P_N * L / total))) for s, L in zip(strokes, lens)]
    pts = np.concatenate(parts)[:P_N]
    if len(pts) < P_N:
        pts = np.concatenate([pts, np.repeat(pts[-1:], P_N - len(pts), axis=0)])
    mn, mx = pts.min(0), pts.max(0)
    pts = (pts - mn) / max((mx - mn).max(), 1e-6)
    return pts - pts.mean(0)


def p_cloud_distance(a, b, start):
    n = len(a)
    matched = np.zeros(n, bool)
    s = 0.0
    i = start
    for k in range(n):
        d = np.linalg.norm(b - a[i], axis=1)
        d[matched] = np.inf
        j = int(d.argmin())
        matched[j] = True
        w = 1 - ((i - start + n) % n) / n
        s += w * d[j]
        i = (i + 1) % n
    return s


def p_greedy(a, b):
    step = int(math.floor(len(a) ** 0.5))
    return min(min(p_cloud_distance(a, b, i), p_cloud_distance(b, a, i)) for i in range(0, len(a), step))


class DollarP:
    def __init__(self, reference_all):
        self.templates = {k: p_normalize(v) for k, v in reference_all.items()}

    def __call__(self, strokes, target, reference):
        q = p_normalize(strokes)
        d = sorted((p_greedy(q, t), k) for k, t in self.templates.items())
        best = d[0][0]
        return {"candidates": [k for _, k in d], "score": float(max(0.0, 1 - dict((k, v) for v, k in d)[target] / 4))}


# ---------------------------------------------------------------- Hanzi Writer's stroke grader (MIT), ported
# Thresholds are in Hanzi Writer's 1024-unit box; we scale them to KanjiVG's 109 units.

HW_SCALE = 109 / 1024
HW_COS = 0.0
HW_START_END = 250 * HW_SCALE
HW_FRECHET = 0.4
HW_MIN_LEN = 0.35
HW_AVG = 350 * HW_SCALE
HW_ROT = [math.pi / 16, math.pi / 32, 0, -math.pi / 32, -math.pi / 16]


def hw_frechet(c1, c2):
    long_, short = (c1, c2) if len(c1) >= len(c2) else (c2, c1)
    ca = np.zeros((len(long_), len(short)))
    for i in range(len(long_)):
        for j in range(len(short)):
            d = np.linalg.norm(long_[i] - short[j])
            if i == 0 and j == 0:
                ca[i, j] = d
            elif i == 0:
                ca[i, j] = max(ca[i, j - 1], d)
            elif j == 0:
                ca[i, j] = max(ca[i - 1, j], d)
            else:
                ca[i, j] = max(min(ca[i - 1, j], ca[i - 1, j - 1], ca[i, j - 1]), d)
    return ca[-1, -1]


def hw_normalize(c):
    c = resample(c, 30)
    c = c - c.mean(0)
    scale = math.sqrt((np.sum(c[0] ** 2) + np.sum(c[-1] ** 2)) / 2) or 1e-6
    c = c / scale
    # subdivide to max segment 0.05
    out = [c[0]]
    for p in c[1:]:
        seg = np.linalg.norm(p - out[-1])
        if seg > 0.05:
            n = math.ceil(seg / 0.05)
            prev = out[-1]
            for k in range(1, n + 1):
                out.append(prev + (p - prev) * k / n)
        else:
            out.append(p)
    return np.asarray(out)


def hw_shape_fit(a, b, leniency):
    na, nb = hw_normalize(a), hw_normalize(b)
    best = math.inf
    for th in HW_ROT:
        r = np.array([[math.cos(th), -math.sin(th)], [math.sin(th), math.cos(th)]])
        best = min(best, hw_frechet(na, nb @ r.T))
    return best <= HW_FRECHET * leniency


def hw_match_data(points, stroke, stroke_num, leniency=1.0, check_backwards=True):
    stroke = arr(stroke)
    dist_mod = 0.5 if stroke_num > 0 else 1.0
    avg = float(np.mean([np.min(np.linalg.norm(stroke - p, axis=1)) for p in points]))
    if avg > HW_AVG * dist_mod * leniency:
        return False, False, avg
    se = (np.linalg.norm(stroke[0] - points[0]) <= HW_START_END * leniency and
          np.linalg.norm(stroke[-1] - points[-1]) <= HW_START_END * leniency)
    uv, sv = np.diff(points, axis=0), np.diff(stroke, axis=0)
    uvn = uv / np.maximum(np.linalg.norm(uv, axis=1, keepdims=True), 1e-9)
    svn = sv / np.maximum(np.linalg.norm(sv, axis=1, keepdims=True), 1e-9)
    direction = float(np.mean(np.max(uvn @ svn.T, axis=1))) > HW_COS
    shape = hw_shape_fit(points, stroke, leniency)
    length_ok = leniency * (plen(points) + 25 * HW_SCALE) / (plen(stroke) + 25 * HW_SCALE) >= HW_MIN_LEN
    ok = se and direction and shape and length_ok
    if check_backwards and not ok:
        back, _, _ = hw_match_data(points[::-1], stroke, stroke_num, leniency, False)
        if back:
            return False, True, avg
    return ok, False, avg


def hanzi_writer(strokes, target, reference):
    """Quiz-style: stroke i must match reference stroke i. Pass = every stroke matched, right count."""
    matched, backwards = [], []
    for i, ref in enumerate(reference):
        if i >= len(strokes):
            matched.append(False)
            backwards.append(False)
            continue
        pts = arr(strokes[i])
        ok, back, avg = hw_match_data(pts, ref, i)
        if not ok:  # Hanzi Writer gives a slightly more lenient retry when a later stroke fits worse
            later = [hw_match_data(pts, r, j, check_backwards=False) for j, r in enumerate(reference[i + 1:], i + 1)]
            closest = min([avg] + [a for m, _, a in later if m])
            if closest < avg:
                ok, back, _ = hw_match_data(pts, ref, i, leniency=0.6 * (closest + avg) / (2 * avg))
        matched.append(ok)
        backwards.append(back)
    count_ok = len(strokes) == len(reference)
    frac = sum(matched) / len(reference)
    return {"score": frac * (1 if count_ok else 0.8), "pass": all(matched) and count_ok,
            "dir_ok": not any(backwards), "count_ok": count_ok}


# ---------------------------------------------------------------- ours v2 prototype
# Shape of each stroke on its own scale (so proportions don't matter), a lenient layout check
# (where strokes sit relative to each other), and order/direction only flagged when clearly wrong.

V2_N = 32


def v2_char_norm(strokes):
    pts = np.concatenate([arr(s) for s in strokes])
    mn, mx = pts.min(0), pts.max(0)
    size = max((mx - mn).max(), 1e-6)
    c = (mn + mx) / 2
    return [(arr(s) - c) / size for s in strokes]


def v2_stroke_norm(s, floor):
    s = resample(s, V2_N)
    c = s.mean(0)
    r = max(float(np.sqrt(((s - c) ** 2).sum(1).mean())), floor)
    return (s - c) / r


def v2_dtw(a, b):
    n, m = len(a), len(b)
    D = np.full((n + 1, m + 1), np.inf)
    D[0, 0] = 0
    cost = np.linalg.norm(a[:, None, :] - b[None, :, :], axis=2)
    for i in range(1, n + 1):
        for j in range(max(1, i - 6), min(m, i + 6) + 1):
            D[i, j] = cost[i - 1, j - 1] + min(D[i - 1, j], D[i, j - 1], D[i - 1, j - 1])
    return D[n, m] / (n + m)


def v2_shape(u, r):
    """0..1 shape similarity of one stroke vs one reference stroke (both char-normalised)."""
    floor = 0.06
    a, b = v2_stroke_norm(u, floor), v2_stroke_norm(r, floor)
    d = v2_dtw(a, b)
    return max(0.0, 1 - d / 0.55), max(0.0, 1 - v2_dtw(a[::-1], b) / 0.55)


V2_MAX_ORDER = 7  # stroke order is checked up to 7 strokes (5040 orders); ぎ/ぶ/ぼ have 6


def v2_centres(strokes):
    return np.array([resample(s, V2_N).mean(0) for s in strokes])


def v2_layout(us, rs):
    """0..1: do stroke centres sit in the same places relative to each other?"""
    return v2_layout_c(v2_centres(us), v2_centres(rs))


def v2_layout_c(uc, rc):
    if len(uc) == 1:
        return 1.0
    err = np.linalg.norm((uc - uc.mean(0)) - (rc - rc.mean(0)), axis=1).mean()
    return max(0.0, 1 - err / 0.3)


_TABLE = {k["char"]: k for k in json.loads((HERE.parents[1] / "tools/kana_table.json").read_text(encoding="utf-8"))}


def dakuten_ticks(char):
    """2 for が…ぼ in either script (the ticks' order isn't marked), 0 otherwise; like Kana.dakutenTicks."""
    k = _TABLE.get(char)
    return 2 if k and k["base"] and k["row"] != "PA" else 0


def ours_v2(strokes, target, reference):
    us, rs = v2_char_norm(strokes), v2_char_norm(reference)
    out = {"count_ok": len(us) == len(rs), "order_ok": True, "dir_ok": True}
    if not out["count_ok"] or not us:
        # best partial: greedy shape match, capped
        sims = [max(max(v2_shape(u, r)) for u in us) if us else 0 for r in rs]
        out.update(score=min(0.5, 0.8 * sum(sims) / max(len(us), len(rs))), **{"pass": False})
        return out
    n = len(rs)
    fwd = np.array([[v2_shape(u, r)[0] for r in rs] for u in us])
    bwd = np.array([[v2_shape(u, r)[1] for r in rs] for u in us])
    in_order = float(np.mean([fwd[i, i] for i in range(n)]))
    pairs = tuple(range(n))
    if 2 <= n <= V2_MAX_ORDER:
        uc, rc = v2_centres(us), v2_centres(rs)
        def fit(p):
            return np.mean([fwd[i, p[i]] for i in range(n)]) + 0.5 * v2_layout_c(uc, rc[list(p)])
        best_perm = max(permutations(range(n)), key=fit)
        perm_shape = float(np.mean([fwd[i, best_perm[i]] for i in range(n)]))
        # S-031: look-alike strokes (ニ's two lines) fit each other's shape, so also compare shape + layout.
        # The two dakuten ticks may be drawn either way round (StrokeMatcher's `ticks`).
        right = [tuple(range(n))] + ([tuple(range(n - 2)) + (n - 1, n - 2)] if dakuten_ticks(target) == 2 and n >= 3 else [])
        if tuple(best_perm) not in right and (perm_shape > in_order + 0.12 or fit(best_perm) > max(fit(p) for p in right) + 0.12):
            # S-037: a wrong order or direction only gets a message. Mark each stroke against the one it was meant to be.
            def fit_either(p):
                return np.mean([max(fwd[i, p[i]], bwd[i, p[i]]) for i in range(n)]) + 0.5 * v2_layout_c(uc, rc[list(p)])
            pairs = tuple(max(permutations(range(n)), key=fit_either))
            out["order_ok"] = pairs in right
    per = []
    for i in range(n):
        if bwd[i, pairs[i]] > fwd[i, pairs[i]] + 0.25 and plen(us[i]) > 0.07:  # length relative to the character, so pixels or units both work
            out["dir_ok"] = False
            per.append(bwd[i, pairs[i]])
        else:
            per.append(fwd[i, pairs[i]])
    shape = float(np.mean(per))
    layout = v2_layout_c(v2_centres(us), v2_centres(rs)[list(pairs)])
    score = 0.65 * shape + 0.35 * layout
    out["score"] = score
    out["shape"], out["layout"] = shape, layout
    out["pass"] = out["score"] >= 0.6
    return out

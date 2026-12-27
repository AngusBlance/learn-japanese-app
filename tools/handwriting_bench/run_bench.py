"""Compare drawing markers (and combinations) on the dummy handwriting.

Usage: python tools/handwriting_bench/run_bench.py [dataset.json]
Reads the raw marks in app/build/handwriting-bench/ (from run_markers.py, HandwritingBenchTest
and MlKitInkBenchTest) and prints a Markdown report; also writes it to
tools/handwriting_bench/results/<dataset>.md.

How each marker "passes" a drawing:
  recognisers (ML Kit, Zinnia, KanjiCanvas, $P): their best guess among the 46 basic hiragana is the target
  checkers (ours v1, ours v2, Hanzi Writer): their own pass/fail
Categories are judged by what a good marker should do:
  should pass: clean, natural, owner        should fail: missing, extra, wrong_kana
  messy is borderline and reported on its own; wrong_order and reversed only get a message (S-037).
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).parent
ROOT = HERE.parents[1]
RAW = ROOT / "app/build/handwriting-bench"
# Single kana the app's judge accepts as readings (basic and が-style) per script, from tools/kana_table.json.
TABLE = json.loads((ROOT / "tools/kana_table.json").read_text(encoding="utf-8"))
SCRIPT = {k["char"]: k["script"] for k in TABLE}
SINGLES = {sc: {k["char"] for k in TABLE if k["script"] == sc and k["group"] != "combo"} for sc in set(SCRIPT.values())}
BASIC = SINGLES["hiragana"]
BASE = {k["char"]: k["base"] for k in TABLE}
PASS_CATS = ["clean", "natural", "owner"]
FAIL_CATS = ["missing", "extra", "wrong_kana"]
CATS = PASS_CATS + ["messy", "wrong_order", "reversed"] + FAIL_CATS
RECOGNISERS = {"mlkit": "ML Kit", "zinnia": "Zinnia+Tegaki", "kanjicanvas": "KanjiCanvas", "dollar_p": "$P"}
CHECKERS = {"ours_v1": "Ours (current)", "ours_v2": "Ours v2 (prototype)", "hanzi_writer": "Hanzi Writer"}


def load(dataset: Path):
    samples = json.loads(dataset.read_text())["samples"]
    suffix = "" if dataset.name == "dataset.json" else "." + dataset.stem
    marks = {}
    for name in list(RECOGNISERS) + list(CHECKERS):
        f = RAW / f"{name}{suffix}.json"
        if f.exists():
            rows = json.loads(f.read_text())
            marks[name] = {r["id"]: r for r in rows}
    return samples, marks


def top_basic(cands, target="あ"):
    """Guesses that are single kana of the target's script (the app skips everything else)."""
    return [c for c in cands if c in SINGLES[SCRIPT[target]]]


def readable(marks, name, s):
    r = marks[name].get(s["id"])
    if r is None:
        return None
    t = top_basic(r.get("candidates", []), s["target"])
    # Like the app's DrawingJudge: for が-style kana, reading the plain kana (か) also counts.
    return bool(t) and t[0] in (s["target"], BASE.get(s["target"]))


def structure_v2(marks, s):
    r = marks["ours_v2"][s["id"]]
    return r["order_ok"] and r["dir_ok"] and r["count_ok"]


def structure_v1(marks, s):
    r = marks["ours_v1"][s["id"]]
    issues = " ".join(r["issues"]).lower()
    return not any(w in issues for w in ("backwards", "wrong order", "strokes, you drew"))


def deciders(marks):
    """name -> function(sample) -> pass?"""
    d = {}
    for k, label in CHECKERS.items():
        if k in marks:
            d[label] = (lambda k: lambda s: bool(marks[k][s["id"]]["pass"]))(k)
    for k, label in RECOGNISERS.items():
        if k in marks:
            d[f"{label} (reads it)"] = (lambda k: lambda s: readable(marks, k, s))(k)
    if "ours_v2" in marks:
        for k, label in RECOGNISERS.items():
            if k in marks:
                d[f"{label} + v2 stroke checks"] = (lambda k: lambda s: readable(marks, k, s) and structure_v2(marks, s))(k)
        if "mlkit" in marks:
            d["(ML Kit or v2 shape) + v2 stroke checks"] = lambda s: (readable(marks, "mlkit", s) or marks["ours_v2"][s["id"]]["score"] >= 0.6) and structure_v2(marks, s)
            d["ML Kit and v2 both pass"] = lambda s: readable(marks, "mlkit", s) and bool(marks["ours_v2"][s["id"]]["pass"])
        recs = [k for k in ("mlkit", "zinnia", "kanjicanvas") if k in marks]
        if len(recs) == 3:
            d["2 of 3 recognisers + v2 stroke checks"] = lambda s: sum(bool(readable(marks, k, s)) for k in recs) >= 2 and structure_v2(marks, s)
    if "ours_v1" in marks and "mlkit" in marks:
        d["ML Kit + current stroke checks"] = lambda s: readable(marks, "mlkit", s) and structure_v1(marks, s)
    return d


def report(dataset: Path):
    samples, marks = load(dataset)
    by_cat = {c: [s for s in samples if s["category"] == c] for c in CATS}
    lines = [f"Dataset `{dataset.name}`: {len(samples)} drawings. "
             "Cells are **% passed**. Want high in the first three columns, low in the last five.\n"]
    head = "| Marker | " + " | ".join(CATS) + " | accept good | reject bad | balanced |"
    lines += [head, "|" + "---|" * (len(CATS) + 4)]
    rows = []
    for name, fn in deciders(marks).items():
        rate = {}
        for c in CATS:
            vals = [fn(s) for s in by_cat[c]]
            vals = [v for v in vals if v is not None]
            rate[c] = 100 * sum(vals) / len(vals) if vals else float("nan")
        good = [fn(s) for c in ("clean", "natural") for s in by_cat[c]]
        bad = [fn(s) for c in FAIL_CATS for s in by_cat[c]]
        acc_good = 100 * sum(good) / len(good)
        rej_bad = 100 * (1 - sum(bad) / len(bad))
        rows.append((name, rate, acc_good, rej_bad, (acc_good + rej_bad) / 2))
    for name, rate, ag, rb, bal in rows:
        cells = []
        for c in CATS:
            v = rate[c]
            cells.append("-" if v != v else (f"{v:.0f}" if c != "owner" else f"{v * len(by_cat['owner']) / 100:.0f}/{len(by_cat['owner'])}"))
        lines.append(f"| {name} | " + " | ".join(cells) + f" | {ag:.0f} | {rb:.0f} | **{bal:.0f}** |")
    lines.append("\n`accept good` = clean + natural passed; `reject bad` = missing, extra and wrong kana failed; `balanced` = their average.\n")

    # owner samples in detail
    owners = by_cat["owner"]
    if owners:
        lines.append("Owner's real drawings (the app scored them こ 24%, き 6%, け 35%, い 4%):\n")
        lines.append("| Marker | " + " | ".join(s["target"] for s in owners) + " |")
        lines.append("|---|" + "---|" * len(owners))
        for k, label in {**CHECKERS, **RECOGNISERS}.items():
            if k not in marks:
                continue
            cells = []
            for s in owners:
                r = marks[k][s["id"]]
                if "candidates" in r and k in RECOGNISERS:
                    top = top_basic(r["candidates"], s["target"])[:3]
                    cells.append(("✅ " if top and top[0] == s["target"] else "❌ ") + " ".join(top))
                else:
                    cells.append(("✅ " if r["pass"] else "❌ ") + f"{r['score']:.0%}")
            lines.append(f"| {label} | " + " | ".join(cells) + " |")
        lines.append("")

    # wrong_kana: what recognisers think
    if "mlkit" in marks:
        ms = [r.get("ms", 0) for r in marks["mlkit"].values()]
        lines.append(f"ML Kit speed on the emulator: median {sorted(ms)[len(ms) // 2]:.0f} ms per drawing.\n")
    return "\n".join(lines)


if __name__ == "__main__":
    ds = Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "data/dataset.json"
    text = report(ds)
    out = HERE / "results"
    out.mkdir(exist_ok=True)
    (out / (ds.stem + ".md")).write_text(text + "\n")
    print(text)

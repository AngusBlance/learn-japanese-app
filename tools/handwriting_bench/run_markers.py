"""Run the Python-side markers over a dataset and save their raw output.

Usage: python tools/handwriting_bench/run_markers.py [dataset.json] [marker ...]
Output: app/build/handwriting-bench/<marker>.json (one entry per sample, same order).
Our current Kotlin matcher is run by HandwritingBenchTest (gradle), ML Kit by the
instrumented MlKitInkBenchTest on the emulator.
"""
import json
import sys
import time
from pathlib import Path

import markers as M

HERE = Path(__file__).parent
ROOT = HERE.parents[1]
OUT = ROOT / "app/build/handwriting-bench"


def main():
    args = sys.argv[1:]
    data = Path(args.pop(0)) if args and args[0].endswith(".json") else HERE / "data/dataset.json"
    wanted = args or ["zinnia", "kanjicanvas", "dollar_p", "hanzi_writer", "ours_v2"]
    samples = json.loads(data.read_text())["samples"]
    raw = {k: v for f in ("hiragana", "katakana") for k, v in json.loads((ROOT / f"app/src/main/assets/strokes/{f}.json").read_text()).items()}
    ref = {k: [[(s[i], s[i + 1]) for i in range(0, len(s), 2)] for s in v] for k, v in raw.items()}
    OUT.mkdir(parents=True, exist_ok=True)
    suffix = "" if data.name == "dataset.json" else "." + data.stem
    for name in wanted:
        t = time.time()
        if name == "zinnia":
            res = M.zinnia_batch(samples)
        elif name == "kanjicanvas":
            res = M.kanjicanvas_batch(samples)
        else:
            fn = M.DollarP(ref) if name == "dollar_p" else getattr(M, name)
            res = [fn(s["strokes"], s["target"], ref[s["target"]]) for s in samples]
        for s, r in zip(samples, res):
            r["id"] = s["id"]
        (OUT / f"{name}{suffix}.json").write_text(json.dumps(res, ensure_ascii=False, default=lambda o: o.item() if hasattr(o, "item") else str(o)))
        print(f"{name}: {len(res)} samples in {time.time() - t:.1f}s ({(time.time() - t) / len(res) * 1000:.1f} ms each)")


if __name__ == "__main__":
    main()

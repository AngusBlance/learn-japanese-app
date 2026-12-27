# Handwriting bench

Dummy hiragana handwriting plus the owner's real drawings, and scripts to compare drawing markers on them. Use it whenever drawing marking changes. The findings are in `agent-notes/research/handwriting-marking.md`.

## Data (`data/`, committed)

| File | What |
|---|---|
| `dataset.json` | 983 drawings, seed 7: 46 kana × 9 categories. Made by `make_dataset.py` |
| `holdout_seed8.json` | The same recipe with another seed, for checking that tuned markers aren't overfitted |
| `owner_samples.json` | The owner's four real drawings (こ き け い), traced from their phone screenshots, plus what ML Kit read for each |
| `recorded_mlkit_seed7.json` | ML Kit's answers for `dataset.json`, so JVM tests can run the full `DrawingJudge` without a device |

Categories and what a good marker should do:

| Category | What it is | Should |
|---|---|---|
| `clean` | KanjiVG strokes, tiny wobble | pass |
| `natural` | brush hooks removed, strokes shifted, rotated and rescaled, layout squashed or slanted | pass |
| `owner` | the owner's real drawings | pass |
| `messy` | the same distortions, much stronger, plus long tails | borderline |
| `wrong_order` | two strokes swapped | pass, with a message (S-037; the saved `results/` are older and count it as a fail) |
| `reversed` | one stroke drawn backwards | pass, with a message (same) |
| `missing` | one stroke left out | fail |
| `extra` | a stray extra stroke | fail |
| `wrong_kana` | a natural drawing of a different, often look-alike, kana | fail |

**Caveat:** the dummy drawings are built from KanjiVG, so markers that compare against KanjiVG have an advantage everywhere except `owner`. The generator's hook trimming also cuts the loop off る and changes そ, so ML Kit's misses on those are partly the generator's fault.

## Markers

| Marker | Where it runs |
|---|---|
| Ours, old (`LegacyStrokeMatcher`, shipped up to v0.1.6) | `HandwritingBenchTest` (JVM) |
| Ours, v2 (`StrokeMatcher`, Kotlin, plus Python twin `ours_v2`) | `HandwritingBenchTest` and `markers.py` |
| Google ML Kit Digital Ink (ja) | `MlKitInkBenchTest` (emulator) |
| Zinnia + Tegaki Japanese model | `markers.py`, via the `zinnia` CLI |
| KanjiCanvas, with hiragana patterns built from its own hand-drawn samples | `markers.py` + `kanjicanvas_runner.js` (Node) |
| Hanzi Writer's stroke grader, ported to Python (MIT) | `markers.py` |
| $P point-cloud recogniser | `markers.py` |

## Running it

Tools live on `/data` (never the main drive):

```sh
B=/data/android-dev/handwriting-bench
mkdir -p $B/zinnia && cd $B && apt-get download zinnia-utils libzinnia0 tegaki-zinnia-japanese \
  && for d in *.deb; do dpkg -x $d zinnia; done
git clone https://github.com/asdfjkl/kanjicanvas $B/kanjicanvas && tools/handwriting_bench/build_kanjicanvas_kana.sh $B/kanjicanvas
UV_CACHE_DIR=/data/android-dev/uv-cache uv venv $B/venv && VIRTUAL_ENV=$B/venv uv pip install numpy pillow
```

Then:

```sh
P=/data/android-dev/handwriting-bench/venv/bin/python
$P tools/handwriting_bench/make_dataset.py              # only if the generator changed
./gradlew testDebugUnitTest                             # also writes app/build/handwriting-bench/ours_v1*.json
$P tools/handwriting_bench/run_markers.py               # zinnia, kanjicanvas, dollar_p, hanzi_writer (~14 min), ours_v2
# ML Kit, with the emulator running:
./gradlew installDebug installDebugAndroidTest
adb push tools/handwriting_bench/data/dataset.json /sdcard/Android/data/io.github.angusblance.learnjapanese/files/
adb shell am instrument -w -e class io.github.angusblance.learnjapanese.MlKitInkBenchTest \
  io.github.angusblance.learnjapanese.test/androidx.test.runner.AndroidJUnitRunner
adb pull /sdcard/Android/data/io.github.angusblance.learnjapanese/files/mlkit.json app/build/handwriting-bench/
$P tools/handwriting_bench/run_bench.py                 # prints and writes results/dataset.md
```

`HandwritingRegressionTest` runs on every `./gradlew testDebugUnitTest` (and in CI). It guards the app's actual decision (`DrawingJudge` = ML Kit + `StrokeMatcher`) against this data, including the owner's drawings.

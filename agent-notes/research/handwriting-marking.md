# How should the app mark handwritten kana? (2026-12-15)

**Question.** The owner's drawings were scored 4–35% even though they're perfectly readable (S-013, `images/12`–`15`). They asked: "make dummy writing and compare the tools for marking it… maybe use both… look around online for other tools… come to a conclusion on how they mark on different types of data."

**Answer.** Use two markers together:
- **ML Kit** decides whether the drawing is *readable as the kana*.
- **Our stroke matcher (v2)** decides whether it was *written right*: stroke count, order and direction.

On ~2,000 dummy drawings, this pair accepts 96% of good handwriting, rejects 99% of bad drawings, and passes all four of the owner's real drawings. No single tool comes close.

## What was compared

Seven markers, all on the same data: `tools/handwriting_bench/`. Its README explains how to re-run everything.

| Marker | Kind | Licence / cost |
|---|---|---|
| Ours, old (`LegacyStrokeMatcher`) | point-by-point distance to KanjiVG strokes, whole-character scale | ours |
| **Ours v2** (`StrokeMatcher`) | each stroke's shape on its own scale (DTW), a lenient layout check, and explicit order/direction checks | ours |
| **Google ML Kit Digital Ink** | neural recogniser, on-device, ~20 MB Japanese model downloaded once | free, closed |
| Zinnia + Tegaki Japanese model | classic SVM recogniser, the one many Linux Japanese IMEs used | BSD / GPL model |
| KanjiCanvas | stroke-order-free template recogniser (JS); hiragana patterns built from its own hand-drawn samples | MIT |
| Hanzi Writer's stroke grader | how Hanzi Writer marks each stroke in its quizzes (distance, start/end, direction, Fréchet shape, length), ported | MIT |
| $P point-cloud | generic gesture recogniser, ignores order and direction | free |

Looked at but not run:
- **hiragana-dtw-recognizer**: a small hobby project. Its DTW + KanjiVG idea is what v2 already does.
- **ctegaki**: KanjiCanvas's C sibling, the same method.
- **Tesseract or other image OCR**: no Japanese data installed, and OCR of single handwritten characters is weak.
- **Google Input Tools' web handwriting API**: undocumented, and needs a network call per drawing.

## Data

The bench generates 983 drawings (and a 983-drawing held-out set with another seed) in 9 categories, from clean to messy. There are five kinds of bad drawing (wrong order, reversed stroke, missing stroke, extra stroke, wrong look-alike kana). The four owner drawings were traced from their screenshots.

The traced copies score the same under the old matcher as the app gave them (こ 23% vs 24%, き 5% vs 6%, い 7% vs 4%), so the tracing is faithful.

## Results (`dataset.json`, % of drawings passed)

| Marker | clean | natural | owner | messy | wrong order | reversed | missing | extra | wrong kana | accept good | reject bad |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Ours, old | 100 | **20** | **0/4** | 8 | 0 | 0 | 0 | 0 | 0 | 47 | 100 |
| Ours v2 | 100 | 100 | 3/4 | 99 | 3 (0 since S-031) | 0 | 0 | 0 | **15** | 100 | 94 |
| Hanzi Writer | 100 | 39 | 0/4 | 29 | 0 | 0 | 0 | 0 | 1 | 60 | 99 |
| ML Kit (reads it) | 99 | 95 | **4/4** | 90 | **86** | **59** | 14 | **89** | **0** | 96 | 58 |
| Zinnia + Tegaki | 81 | 66 | 1/4 | 68 | 4 | 48 | 6 | 24 | 3 | 71 | 83 |
| KanjiCanvas | 68 | 56 | 1/4 | 43 | 56 | 33 | 6 | 41 | 4 | 60 | 75 |
| $P | 100 | 76 | 1/4 | 48 | 87 | 76 | 23 | 70 | 1 | 84 | 55 |
| **ML Kit + v2 stroke checks** (shipped) | 99 | 95 | **4/4** | 90 | 3 (0 since S-031) | 0 | 0 | 0 | 0 | **96** | **99** (100) |
| ML Kit and v2 both pass | 99 | 95 | 3/4 | 89 | 1 | 0 | 0 | 0 | 0 | 96 | 100 |
| 2 of 3 recognisers + v2 checks | 93 | 83 | 1/4 | 78 | 1 | 0 | 0 | 0 | 0 | 86 | 100 |

The held-out set (`holdout_seed8`) gives the same numbers within 1–3 points. Full tables are in `tools/handwriting_bench/results/`.

## How each tool marks different kinds of data

- **The old matcher** is fair only on near-perfect copies of the template. It compares positions after scaling the *whole character*, so any change in proportions (a compact き, a long tail on い) makes every stroke "off". Only 20% of natural handwriting passed. It never lets a bad drawing through, but that's because it lets almost nothing through.
- **Hanzi Writer's grader** has the same weakness for kana: its distance and start/end thresholds are absolute. It is excellent at rejecting bad drawings and poor at accepting real ones. It was designed with the outline visible, where the learner traces in place.
- **v2** fixes proportions by judging each stroke's shape on its own scale. It accepts essentially all good handwriting, catches order, direction, missing and extra strokes, and costs ~12 ms.
  - Its weak spot is **look-alike and one-stroke kana**: ね/れ/わ, る/ろ, し/く/ん/て. Small endings (a loop, a hook) disappear when a stroke is judged on its own scale, and one-stroke kana have no layout to compare. Alone it passes 15% of wrong look-alikes and 3.8% of all wrong-kana pairs.
- **ML Kit** is by far the best reader. 95% of natural, 90% of messy and 4/4 owner drawings were read correctly, and it never read a wrong kana as the target. It takes ~5 ms on the emulator.
  - As designed, it doesn't care how you wrote it: 86% of wrong-order and 59% of reversed drawings still read fine, and so does a stray extra stroke.
  - Its misses on "natural" drawings are mostly る and そ, where the generator's hook trimming had damaged the shape, so it's better than 95% in practice.
- **Zinnia** is decent on clean drawings (81%) and falls off quickly with real variation. It has no idea of stroke order beyond what its model learned, and its model mixes kanji and kana. Only 1/4 owner drawings.
- **KanjiCanvas** is order- and count-free by design. Its hiragana templates come from one person's handwriting, so it's brittle: 56% natural, 1/4 owner.
- **$P** is good on clean drawings and order-blind by design. Look-alikes fool it less than v2, but it reads only 1/4 owner drawings.

## Combining them

The two good tools fail in opposite ways:
- ML Kit reads well but ignores how the character was written.
- v2 checks how it was written, but can be fooled by look-alikes.

The **pass rule** is therefore: *ML Kit's best hiragana guess is the target* **and** *v2 finds the right stroke count, order and direction*. This is `DrawingJudge`.
- When ML Kit reads a different kana, the feedback says so ("This looks more like ね").
- When the model hasn't downloaded yet (first launch, offline), v2 alone decides. That still accepts 100% of good drawings and rejects 93–94% of bad ones; only look-alikes get through.

Other combinations scored about the same or worse:
- "ML Kit **and** v2 both pass" is slightly stricter, and fails the owner's い, where v2's layout term dislikes the long tail.
- Three-recogniser voting is dragged down by Zinnia and KanjiCanvas.

The **score shown** is v2's (shape + layout), clamped to the right side of the 60% pass mark. A pass never shows "55%", and a fail never shows "70%".

## Look-alike strokes in the wrong order (S-031, 2026-12-18)

- **Bug:** v2 picked the best stroke order by shape + layout, but called a drawing out of order only if that order's *shape* fit clearly better. Strokes that look alike (ニ's two lines, ミ, ヨ, シ's dots, き's across strokes) fit each other's shape equally, so swapping them was never flagged; the layout term only lowered the score (a perfect ニ, bottom line first, scored 62% and passed). ML Kit ignores order.
- **Fix:** also flag it when another order fits clearly better in shape + 0.5 × layout together (same 0.12 margin). Python twin `ours_v2` matches (0 disagreements on all 4,066 bench drawings).
- How far apart good and bad are (best other order's fit minus the drawn order's): clean and owner 0; natural ≤ 0.097 (always two dakuten ticks trading places); messy ≤ 0.067; the wrong-order drawings v2 used to miss 0.095–0.578, 46 of 49 above 0.12.
- Wrong-order drawings not flagged, before → after: hiragana 5 → 0 of 70, held-out hiragana 5 → 1, voiced 8 → 0 of 50, katakana 31 → 2 of 134 (ギ, ド, just under the margin). Passed by the app's judge with ML Kit: 4 → 0, 6 → 0, 22 → 2.
- Clean, natural, messy and owner results are identical before and after on all four sets. Wrong-kana results for the judge are unchanged (0 pass).
- The two dakuten ticks may be drawn either way round (`StrokeMatcher.match(…, ticks)`): without that, the shape + layout rule flagged 3.3% of natural drawings with only their ticks swapped.
- Headroom is about 0.02: the worst correctly ordered drawing fits another order 0.097–0.101 better against the 0.12 margin, all voiced kana. No real human drawings of look-alike strokes yet (the owner's four are こ き け い).
- Perfect strokes of every kana with one neighbouring pair swapped (`WrongStrokeOrderTest`, not counting the two dakuten ticks alone): 35 of 237 swaps were missed, now 0.

## Limits

- The dummy data is generated from KanjiVG, which favours template matchers. The owner's four real drawings are the only true human data so far. **Recording more of the owner's drawings** (strokes + timing) is the best next step; it's on S-013's checklist.
- ML Kit was measured on the emulator with synthetic timing (12 ms between points). The app now records real touch timing.
- ML Kit needs one ~20 MB download, at first launch. Until then, v2 alone decides.

## Guarded by

- `HandwritingRegressionTest` (runs in CI): the owner's drawings must pass. With ML Kit's recorded answers, ≥94% of good drawings must pass and ≥99% of bad ones fail (katakana and voiced: ≥93% and ≥98%). Without ML Kit, ≥97% and ≥93%. Wrong-order drawings fail: ≥98% hiragana and voiced, ≥97% katakana (S-031).
- `WrongStrokeOrderTest` (S-031): every kana with two neighbouring strokes swapped is called out of order.
- `StrokeMatcherTest`: v2 alone may let at most 4% of wrong-kana pairs through.
- `DrawingJudgeTest`: the combination rules.

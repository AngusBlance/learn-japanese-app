# S-031: Catch wrong stroke order between look-alike strokes

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #18, 2026-12-18) |
| **Branch** | `fix/stroke-order-lookalikes` (from `main`) |
| **PR** | #18 (merged) |
| **Related** | S-002 (drawing scoring), S-013 (marking v2), S-022 (bug list entry "Known, not fixed: StrokeMatcher misses some wrong stroke orders"), research `agent-notes/research/handwriting-marking.md` |

## Goal

The owner, 2026-12-17, in tonight's list: "Do 2 3 4 5 8 ... <- do these whilst I sleep", where 4 = "Stroke order check for look-alike strokes (new, not yet a story): drawing ニ's bottom line first still passes".

Done looks like:
- Drawing ニ (or ミ, ヨ, キ, き, シ's dots, ご's marks…) with two look-alike strokes swapped fails with "Right shape, but the strokes are in the wrong order".
- Every correctly drawn kana still passes, including the owner's own drawings and messy handwriting.
- A test checks this for every kana in both scripts, and runs before every merge (CI).

## Scope

**May change:**
- `lesson/StrokeMatcher.kt` (the order check only)
- `tools/handwriting_bench/markers.py` (`ours_v2`, the Python twin) and `results/`
- tests: new `WrongStrokeOrderTest`, thresholds in `HandwritingRegressionTest` (only upward)
- docs: this story, `stories/README.md` row, S-022's bug entry, the research doc

**Must not change:**
- signing key, `applicationId`, rising `versionCode`
- saved progress format and settings (nothing here touches them)
- how good drawings are marked: clean, natural, messy and the owner's drawings must give the same results (checked per category on all four bench sets, below)
- `DrawingJudge` (ML Kit + StrokeMatcher rule) and the score formula (65% shape + 35% layout)

## Context

- **Key finding: the order check compared stroke shapes only.** `StrokeMatcher.match` picks the stroke order that fits best by shape + 0.5 × layout, but then flags "wrong order" only if that order's *shape* fit beats the drawn order's by `ORDER_MARGIN` (0.12). Two look-alike strokes (ニ's lines, ミ's three, シ's dots) fit each other's shape equally well, so the shape gap is ~0 and the swap was never flagged.
- The layout term did see the swap but only lowered the score: e.g. a perfect ニ drawn bottom line first scored 62% and passed (pass mark 60%). ML Kit ignores stroke order, so `DrawingJudge` passed it.
- Bench (tools/handwriting_bench, wrong_order = a natural drawing with two neighbouring strokes swapped, never just the two dakuten ticks), before the fix, `structureOk` was true (order not flagged) for:
  - hiragana `dataset.json`: 5 of 70 (き た も り り), judged pass (with ML Kit's recorded answers) 4
  - hiragana `holdout_seed8.json`: 5 of 70 (き き ほ ほ り; no ML Kit answers recorded for this set)
  - voiced `voiced_seed7.json`: 8 of 50 (が ご ぜ ぢ ぶ べ べ ぼ), judged pass 6
  - katakana `katakana_seed7.json`: 31 of 134 (ウ キ ク サ タ ニ ミ モ ヨ リ ヲ ギ ザ ズ ダ ヅ ド バ ボ ポ…), judged pass 22
- Perfect strokes (KanjiVG) with one neighbouring pair swapped: 35 of 237 swaps not flagged (き ほ ま も が ぎ ぶ ぼ ぽ ウ キ シ ツ テ ニ ホ ミ×2 モ ヨ ヲ ギ グ ザ ジ ズ ダ×2 ヅ デ ド バ ボ×2 ポ).
- How the gap measure separates good from bad (fit = mean shape + 0.5 × layout; gap = best other order's fit − drawn order's fit), over all four bench sets:
  - clean and owner: 0 (drawn order is best)
  - natural (1,128): at most 0.097 (natural-べ-3; the top ones are all voiced kana)
  - messy (752): at most 0.067
  - the 49 missed wrong-order drawings: 0.095 to 0.578, 46 of them over 0.12
- A pair-local measure (how much closer each moved stroke sits to the other stroke's place) separated no better (natural up to 0.098, misses from 0.036), so the simpler whole-character fit was kept.

## Decisions

- 2026-12-18: flag wrong order when another order fits clearly better **in shape, or in shape + layout together** (same 0.12 margin, layout weight 0.5 as already used to pick the order) - one extra condition, no new tuning, and no good drawing on any bench set changes result. Decided by agent overnight, pending owner confirmation.
- 2026-12-18: not counting a swap of only the two dakuten ticks as wrong order (as the bench already did): the app doesn't teach their order, and their small, close positions are where correct drawings come nearest the margin.
- 2026-12-18 (after review): the ticks are left out of the order check in code too: `StrokeMatcher.match(…, ticks = Kana.dakutenTicks)` treats the ticks drawn either way round as the right order. Without it, the shape + layout rule flagged 3.3% of natural drawings with only the ticks swapped (reviewer: 40 of 1,200, seed 11, ぞ じ で び べ ビ ブ ベ ぐ づ; bench seed 7: 14 of 400). Now 0 of both, and the wrong-order catch rates are unchanged.
- 2026-12-18: the order margin is a marking constant in `StrokeMatcher` (with `ORDER_MARGIN`), not `Tuning.kt`: it's not a teaching number, and the bench must be re-run to change it.

## Checklist

- [x] Measure per-category rates before (all four bench sets) - Context above
- [x] Fix `StrokeMatcher.match` order check (shape + layout fit) and keep the Python twin `ours_v2` in step (0 disagreements with Kotlin on all 4,066 bench drawings)
- [x] `WrongStrokeOrderTest`: every kana in both scripts, perfect strokes with each neighbouring pair swapped, must be flagged and fail the judge even when ML Kit reads it right; plus the owner's ニ example. Fails on the old code (35 of 237 swaps not flagged), passes now
- [x] `HandwritingRegressionTest`: new wrong-order test per script (fails on the old code: hiragana 0.943 < 0.98), thresholds raised with measured numbers
- [x] Good drawings unchanged: clean, natural, messy, owner give identical results before and after on all four sets; `PerfectKanaTest`, `DrawingJudgeTest`, `StrokeMatcherTest`, `HandwritingBenchTest` green
- [x] Bench re-run (`ours_v2` + recorded ML Kit), `results/*.md` and the research doc updated
- [x] Emulator (`emulator-test` skill, under the shared lock): `lesson_bot.py --perfect --hiragana --choose=na` and `--katakana --choose=na --swap=ニ,ヌ`: correct な に ぬ ね ナ ネ ノ pass at 99%; ニ with its bottom line first fails "55% · Right shape, but the strokes are in the wrong order" (screenshots looked at)
- [x] `lesson_bot.py --swap=<kana,…>` draws those kana with strokes 1 and 2 swapped, for checking this by hand
- [x] S-022's "Known, not fixed" entry points here
- [x] Tests and lint pass (no new lint warnings)

### Review findings (2026-12-18)

- Tick swaps were flagged at random (above); fixed, with a test (`WrongStrokeOrderTest`, the bench's natural and messy が-style drawings with the ticks swapped, none may be flagged; 14 of 400 were on the first version).
- **Headroom is small:** the worst correctly ordered drawing fits another order 0.097–0.101 better against the 0.12 margin, about 0.02 to spare, and every close call was a voiced kana.
- **No real data for look-alike strokes:** the only human drawings are the owner's こ き け い, none with look-alike strokes. **Owner: please draw ニ, ミ, ヨ, シ and a couple of voiced kana (e.g. ぞ, ベ) on the preview APK**, correctly, and say if any is called "wrong order". If one is, send the screenshot and we can widen the margin or record those drawings for the bench.

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`; plus the bot's `--swap` flag and a CLAUDE.md line)
- [x] Branch pushed and PR open, **not merged** (#18)
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-17: found while fixing ヲ marking (S-022): StrokeMatcher misses swaps of look-alike strokes; logged as "Known, not fixed".
- 2026-12-18: story written and worked overnight. Probe over all bench sets (per category: structure OK, StrokeMatcher pass, judged pass) before and after; numbers in Context and below.
- 2026-12-18: after the fix, wrong-order drawings not flagged: hiragana 5 → 0 of 70, holdout 5 → 1 (き), voiced 8 → 0 of 50, katakana 31 → 2 of 134 (ギ, ド). Judged pass (with ML Kit): hiragana 4 → 0, voiced 6 → 0, katakana 22 → 2. Clean, natural, messy and owner: identical counts. Wrong-kana structure-OK dropped slightly (44 → 42, 37 → 32; judged pass stays 0). The remaining 3 have gaps 0.095–0.116, just under the margin; lowering it to 0.10 would catch them but leave 0.003 between them and correct drawings.
- 2026-12-18: emulator (shared, under the lock). Before: on another agent's build of main (installed over mine while I waited), the bot's ニ with strokes 1 and 2 swapped passed, "Nice! 62% match". After, with this branch's APK reinstalled in the same lock session: the same drawing fails, "Not quite · 55% match · Right shape, but the strokes are in the wrong order"; ヌ swapped fails too; correct な に ぬ ね ナ ネ ノ pass at 99%. Gotchas: other agents install their own APKs on the shared emulator, so reinstall inside the same lock session as the check; `--choose=n` picks the ン row, the な row is `--choose=na` (row labels are romaji: a, ka, sa, ta, na…).
- 2026-12-18: review of PR #18: dakuten tick swaps were flagged 3.3% of the time by the new rule; ticks now left out (`ticks` parameter, `Kana.dakutenTicks`, Python twin too, 0 disagreements). Re-measured: wrong-order not flagged stays 0/70, 1/70, 0/50, 2/134; good drawings unchanged; tick-only swaps flagged 0 of 400 (bench) and 0 of 1,200 (reviewer's seed 11). No emulator re-run: non-dakuten kana behave exactly as before.
- 2026-12-23: Status corrected: PR #18 was merged into `main` on 2026-12-18 (`30700ac`) but this file still said "awaiting sign-off". The owner's sign-off words weren't recorded here, so the sign-off boxes are left as they were.

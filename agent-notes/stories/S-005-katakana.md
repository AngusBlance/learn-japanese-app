# S-005: Katakana

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `feat/katakana-custom-lessons` (with S-005, S-015, S-017, S-020) |
| **PR** | #4 (merged 2026-12-16, release v0.1.13) |
| **Related** | S-018 (do first: character sets as data), S-006 |

## Goal

As a learner who knows some hiragana, I want to learn katakana the same way (grid, stats, lessons, stages), so that I can read loanwords.

## Context

- `data/Kana.kt` only has `Hiragana`. The grid, the stats sheet and `SessionBuilder` assume one script.
- KanjiVG has katakana. Extend `tools/kanjivg_to_json.py` (codepoints 30A2–30F3) to produce `strokes/katakana.json`.
- Progress is keyed by the kana character, so katakana won't collide with hiragana.

## Open questions

1. **One Kana tab with a ひらがな/カタカナ switch, or a separate tab?** *Recommendation:* a switch in the Kana header. The bottom nav stays as is. (answer, 2026-12-16: owner said "Do all except the icon one"; built with this recommendation)
2. **Mix both scripts in auto practice?** *Recommendation:* no, practise the script being shown. (answer, 2026-12-16: owner said "Do all except the icon one"; built with this recommendation)

## Checklist

- [x] Flesh out this story (scope, checklist) and agree the open questions with the owner
- [x] Katakana stroke data from KanjiVG (`strokes/katakana.json`, 71 kana); stroke counts tested
- [x] ひらがな/カタカナ switch on the Kana tab, saved; lessons, grid and stats use the shown script
- [x] Katakana words for "Type words" (35 loanwords without ー)
- [x] Marking: readings only count within katakana (口 → ロ, 力 → カ); katakana bench + regression test
- [x] Bot plays katakana lessons on the emulator (writing-only and mixed), screenshots

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Merge all" (2026-12-16)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Stub written while setting up stories.
- 2026-12-16: Built on `feat/katakana-custom-lessons`. After S-018, katakana took: its KanjiVG strokes (`kanjivg_to_json.py … katakana`), `Scripts.katakana` getting `strokeAsset` + `Words.katakana`, adding it to `Scripts.shown`, and the header switch.
  - Progress is keyed by character, so katakana progress is separate automatically.
  - Bench: 1,550 generated katakana drawings (`make_dataset.py --katakana`, with katakana look-alikes シ/ツ, ソ/ン, ク/タ, ワ/ウ…). ML Kit + v2: good accepted 95.3%, bad rejected 96.5% (results/katakana_seed7.md); v2 Kotlin = Python on all 1,550. ML Kit's answers are recorded for `HandwritingRegressionTest`.
  - Emulator: writing-only カ/サ rows, all 8 drawings passed at 99%; mixed ヤ/ワ/ガ rows (reading, listening, typing, pairs, tracing ゲ) all worked. Hiragana drawn for katakana targets was rejected, as it should be.
- 2026-12-16: Owner said "Merge all". PR #4 merged into `main` (merge commit `1b79e07`); release v0.1.13.

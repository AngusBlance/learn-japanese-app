# S-015: Bug fixes, round 2

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `feat/katakana-custom-lessons` (with S-005, S-015, S-017, S-020) |
| **PR** | #4 (merged 2026-12-16, release v0.1.13) |
| **Related** | S-013 (round 1, merged in PR #2 as v0.1.8) |

## Goal

The running list of bugs and small polish the owner finds, after S-013 shipped. **Add every new bug here** with the owner's words, a screenshot in `images/` if there is one, and the likely cause. Fix them in a batch on one branch. Bigger changes get their own story.

## Scope

**May change:**
- whatever each bug needs inside `app/`
- `tools/`
- tests
- docs

**Must not change:** the saved progress format, signing, or how drawings are marked (that has its own bench and research; see S-013).

## Bugs

- **Progress lines on the kana grid are too thin** (owner, 2026-12-16: "The progress lines aren't thicc"; screenshot `images/16-thin-kana-progress-bars.png`):
  - Each kana tile's progress line is barely visible.
  - Code: `KanaTile` in `ui/kana/KanaScreen.kt` calls `ScoreBar(progress.overall, Modifier.fillMaxWidth())` with the default `height = 4.dp` (`ui/Components.kt`).
  - The track `Garden.Track` (`#E8E3D6`) is close to the white card, and the fill is a thin `Garden.Matcha` strip, so at a low score you only see a short sliver.
  - Fix idea: make the bar on the tiles thicker (about 6–8 dp, rounded) with a track that shows on the card, and check the other `ScoreBar` uses (stats sheet, lesson) still look right.

- **"New kana!" cards used up the lesson** (found by the bot, 2026-12-16): choosing 10 new kana for a 10-question lesson gave 10 intro cards and no questions (16 for 20 left 4). Intros counted towards the length. Fixed: they now come on top of it (Mixed and custom lessons).

## Carried over from S-013

- The owner was still on v0.1.6 when they reported harsh drawing scores on 2026-12-16 (v0.1.8 had 0 downloads). Confirm the new marking feels fair on the phone once they've installed v0.1.8.
- Record the owner's drawings (strokes, timing, target, result) locally with an export, to grow the real test set.
- Ask the owner whether long runs still feel harsh now that typing repeated letters works.

## Checklist

- [x] Thicker, more visible progress bars on the kana tiles; screenshot on the emulator before and after
- [x] Intro cards no longer count towards the lesson length (golden snapshot only gains the extra questions)
- [ ] Owner confirms v0.1.8's drawing marking feels fair (or files the cases here)

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Merge all" (2026-12-16)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story opened at the owner's request ("add to another general bugfix story") after S-013 merged. First bug: thin progress lines on the kana grid.
- 2026-12-16: The owner sent 7 drawings marked 2–41% and asked if they were "just bad". The phone was still running v0.1.6. Traced from the screenshots, the old matcher gives the same scores (こ 3%, き 30–42%, か 26–32%), while v0.1.8's marking gives 60–81% and passes all 7 (assuming correct stroke order, which a screenshot can't show).
- 2026-12-16: Progress bars: making `ScoreBar` 7 dp didn't help at first. The real cause: the tile is a fixed-size Column and the bar came last, so it was squeezed to a hairline whatever its height. Fixed by pinning the bar to the tile's bottom (a Box), 6 dp on a Sand track; screenshots before/after on the emulator.
- 2026-12-16: Owner said "Merge all". PR #4 merged into `main` (merge commit `1b79e07`); release v0.1.13.

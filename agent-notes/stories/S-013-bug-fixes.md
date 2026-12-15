# S-013: Bug fixes

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `fix/bug-fixes` (from `main`); a new branch per batch once one merges |
| **PR** | - |
| **Related** | S-004 (Stages), S-014 |

## Goal

A running list of bugs the owner finds while using the app, fixed in batches. **Add every new bug here** (with the owner's words, a screenshot in `images/` if there is one, and the likely cause) instead of opening a story per bug. Bigger changes get their own story.

## Scope

**May change:**
- whatever each bug needs inside `app/`
- `tools/lesson_bot.py`
- tests
- docs

**Must not change:** saved progress format, signing. Say in the PR what each fix touched.

## Bugs

- **Repeated letters while typing** (owner, 2026-12-15, screenshot `images/11-bug-repeated-letter-typing.png`):
  - In typing exercises, when two kana in a row start with the same letter (おおい, あ あ), the owner types `a`, then has to tap the input box again before the next `a` registers. Typing `aa` straight through doesn't work.
  - The test bot hit the same thing on the long-runs stage: it typed quickly and a repeated kana was marked wrong.
  - Code: `TypeExercise` in `ui/lesson/Exercises.kt`. The `OutlinedTextField` takes a plain `String`, and `advance()` clears `text` to `""` after each kana. `keyboardType = Password`.
  - Likely cause: the keyboard (Gboard) still thinks the field holds the old text, so resetting the value from code knocks its input state out of sync and the repeated key is swallowed.
  - Likely fix: drive the field with `TextFieldValue` (or the newer `TextFieldState`), and set the selection to the end when clearing. Maybe switch to `KeyboardType.Ascii`. Check on the emulator with the bot typing `aa` at full speed, and ideally on the owner's phone (Gboard).
- **Drawing scoring is far too strict on real handwriting** (owner, 2026-12-15, v0.1.6, Stages → Draw from memory; screenshots `images/12`–`15`): "Some of these probs should have been fine but did not count as fine, might be too strict. I think people would be able to read these even though they scored really low?" All four are readable to a person:
  - こ: 24%, "Stroke 2 is off". The bottom stroke was drawn starting higher, with a steeper drop.
  - き: 6%, all four strokes "off". A compact き in print style.
  - け: 35%, "wrong order". The order looks right; the strokes are just closer together than KanjiVG's.
  - い: 4%. Stroke 1 has a long tail to the right.

  Why (`lesson/StrokeMatcher.kt`):
  1. Points are compared one-to-one after scaling the **whole character's** bounding box, and a point a quarter of the box away scores 0 (`ZERO_AT = 0.25`). So different proportions (a compact き, a long tail on い) push every stroke "off", even when each stroke's shape is right.
  2. The score is 0.6 × mean + 0.4 × **worst** stroke, so one odd stroke sinks the whole kana.
  3. The wrong-order check compares the stroke positions, so when the layout is squashed, another order can fit better by chance (け).
  4. It was tuned on simulated jitter around KanjiVG, not real handwriting. KanjiVG strokes are brush-style (hooks, flicks); people draw them simpler.

  Fix direction:
  - Judge each stroke's **shape** on its own scale, using stroke directions rather than raw positions. Judge the **layout** (where strokes sit relative to each other) with a lenient term.
  - Match points elastically (DTW) rather than index to index.
  - Drop or soften the worst-stroke weight.
  - Only call "wrong order" when the order really differs, not when a permutation fits a squashed layout better.
  - Optional readability check: run Google ML Kit Digital Ink Recognition (on-device, Japanese, ~20 MB model download) and pass the shape if the recogniser reads it as the target kana. That's a direct proxy for "people would be able to read it". Keep our matcher for stroke order and direction.

  Needed first: **real drawings to test against.** Save the owner's drawings (strokes + target + score) locally, with an export, so failing cases become unit tests. The screenshots alone don't give stroke order or timing.
- **Long runs feel harsh in Stages** (seen while testing): every kana in a run is ±, so one slip costs 15 against +5 per kana. Check with the owner whether this is fine once the typing bug is fixed (the bug made slips much more common).

## Checklist

One box per bug. Tick it only when it's fixed and verified (test + emulator, and on the owner's phone if it's device-specific).

- [ ] Repeated letters in typing exercises (`TextFieldValue` with explicit selection); unit-test the input logic; bot types `aa` at full speed and passes on the emulator
- [ ] Record the owner's drawings (strokes, target, score) locally with an export, to collect real test cases
- [ ] Rework `StrokeMatcher`: per-stroke shape on its own scale + lenient layout, elastic matching, no worst-stroke veto, stricter "wrong order" rule. The owner's こ/き/け/い cases (rebuilt from screenshots or recordings) pass, and wrong kana still fail (`StrokeMatcherTest`)
- [ ] Decide with the owner whether to add the ML Kit readability check
- [ ] Ask the owner whether long runs still feel harsh after the typing fix

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Added the drawing-strictness bug from four of the owner's screenshots (こ 24%, き 6%, け 35%, い 4%, all readable).
- 2026-12-15: Opened with the owner's typing bug (screenshot from their phone, v0.1.6, Stages → Type words). Split out of the first S-013 draft at the owner's request, so this one only collects bugs.

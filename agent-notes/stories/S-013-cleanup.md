# S-013: Cleanup and small improvements

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `fix/cleanup` (from `main`) |
| **PR** | - |
| **Related** | S-004 (Stages) |

## Goal

A running list of small bugs and polish the owner finds while using the app, fixed together in one pass. Add new items to the checklist as they come up. Anything big gets its own story instead.

## Scope

**May change:**
- `ui/lesson/` (exercises)
- `lesson/` (sessions, stages)
- `tools/lesson_bot.py`
- tests
- docs

**Must not change:** saved progress format, signing.

## Context

- **Repeated letters while typing** (owner, 2026-12-15, screenshot `images/11-bug-repeated-letter-typing.png`):
  - In typing exercises, when two kana in a row start with the same letter (おおい, あ あ), the owner types `a`, then has to tap the input box again before the next `a` registers. Typing `aa` straight through doesn't work.
  - The test bot hit the same thing on the long-runs stage: it typed quickly and a repeated kana was marked wrong.
  - Code: `TypeExercise` in `ui/lesson/Exercises.kt`. The `OutlinedTextField` takes a plain `String`, and `advance()` clears `text` to `""` after each kana. `keyboardType = Password`.
  - Likely cause: the keyboard (Gboard) still thinks the field holds the old text, so resetting the value from code knocks its input state out of sync and the repeated key is swallowed.
  - Likely fix: drive the field with `TextFieldValue` (or the newer `TextFieldState`), and set the selection to the end when clearing. Maybe switch to `KeyboardType.Ascii`. Check on the emulator with the bot typing `aa` at full speed, and ideally on the owner's phone (Gboard).
- **New stage: listen and type** (owner, 2026-12-15):
  - Play a kana's sound and type its romaji, no options shown. It's harder than sound → kana multiple choice, because you have to produce the answer.
  - Fits after "Sound → kana" in the Stages order (`lesson/Stages.kt`), and can be scored on the Listening skill (or a new one; see the `add-exercise` skill).
  - Skipped when the phone has no Japanese voice, like the other listening stage.
  - Could reuse `TypeExercise` with the kana hidden and a play button instead.
- **Long runs feel harsh in Stages** (seen while testing): every kana in a run is ±, so one slip costs 15 against +5 per kana. Check with the owner whether this is fine once the typing bug is fixed (the bug made slips much more common).

## Open questions

1. **Listen-and-type: show which kana it was after answering, and play the sound again on demand?** *Recommendation:* yes to both: a replay button, and reveal the kana in the feedback. (answer: pending)

## Checklist

- [ ] Fix repeated letters in typing exercises (`TextFieldValue` with explicit selection); unit-test the input logic; bot types `aa` at full speed and passes on the emulator
- [ ] Teach `lesson_bot.py` the listen-and-type stage (it can't hear, so it reads the target from the UI tree or reveals)
- [ ] Add the "Listen and type" stage after "Sound → kana" (and as an occasional Mixed exercise once Listening is unlocked)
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

- 2026-12-15: Story opened with the owner's typing bug (screenshot from their phone, v0.1.6, Stages → Type words) and their idea for a listen-and-type stage.

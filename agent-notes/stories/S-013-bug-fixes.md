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
- **Long runs feel harsh in Stages** (seen while testing): every kana in a run is ±, so one slip costs 15 against +5 per kana. Check with the owner whether this is fine once the typing bug is fixed (the bug made slips much more common).

## Checklist

One box per bug. Tick it only when it's fixed and verified (test + emulator, and on the owner's phone if it's device-specific).

- [ ] Repeated letters in typing exercises (`TextFieldValue` with explicit selection); unit-test the input logic; bot types `aa` at full speed and passes on the emulator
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

- 2026-12-15: Opened with the owner's typing bug (screenshot from their phone, v0.1.6, Stages → Type words). Split out of the first S-013 draft at the owner's request, so this one only collects bugs.

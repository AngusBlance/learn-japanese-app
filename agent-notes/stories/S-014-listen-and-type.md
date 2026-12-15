# S-014: Listen-and-type stage

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/listen-and-type` (from `main`) |
| **PR** | - |
| **Related** | S-004 (Stages), S-013 |

## Goal

As a learner, I want to hear a kana and type its romaji, with no options to pick from, so that I practise recognising sounds without multiple-choice hints.

The owner, 2026-12-15: "maybe add a stage for listening, where we get a sounds then do the romanji."

## Scope

**May change:**
- `lesson/` (`Stages.kt`, `SessionBuilder`, `Exercise`)
- `ui/lesson/` (a typing exercise with the kana hidden and a play button)
- `tools/lesson_bot.py`
- tests
- docs

**Must not change:** other stages' order or scoring; saved progress format.

## Context

- **Listen and type** (owner, 2026-12-15):
  - Play a kana's sound and type its romaji, no options shown. It's harder than sound → kana multiple choice, because you have to produce the answer.
  - Fits after "Sound → kana" in the Stages order (`lesson/Stages.kt`), and can be scored on the Listening skill (or a new one; see the `add-exercise` skill).
  - Skipped when the phone has no Japanese voice, like the other listening stage.
  - Could reuse `TypeExercise` with the kana hidden and a play button instead.
- Follow the `add-exercise` skill: model → skill → Mixed → Stages → UI → tests → bot.
- Do it after S-013's typing fix, because it uses the same typing field.

## Open questions

1. **Show which kana it was after answering, and play the sound again on demand?** *Recommendation:* yes to both: a replay button, and reveal the kana in the feedback. (answer: pending)
2. **Score it as Listening, or as a new skill ("Listening, typed")?** *Recommendation:* Listening, so it's not yet another bar in the stats sheet. (answer: pending)

## Checklist

- [ ] Open questions answered
- [ ] Exercise + "Listen and type" stage after "Sound → kana", skipped with no Japanese voice
- [ ] Occasional Mixed exercise once Listening is unlocked
- [ ] Unit tests (stage order, skipping, scoring)
- [ ] Teach `lesson_bot.py` the exercise (it can't hear, so it reads the target from the UI tree or reveals); emulator run

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Split out of the first S-013 draft at the owner's request.

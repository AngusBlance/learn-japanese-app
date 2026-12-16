# S-020: Custom lessons (pick the question types)

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `feat/katakana-custom-lessons` (with S-005, S-015, S-017) |
| **PR** | #4 (merged 2026-12-16, release v0.1.13) |
| **Related** | S-004 (Stages), S-006 (complete hiragana: Choose kana covers the new rows), `add-exercise` skill |

## Goal

As a learner, I want to build my own lesson: pick the kana *and* the kinds of question, e.g. "only writing for the ざ and だ rows", or "only listening", so I can drill exactly what I'm weak at.

The owner, 2026-12-15: "I want to be able to select custom lessons so that it will let me choose to just write if I want or just a certain type of question for the characters I select etc"

Done looks like:
- Next to Mixed/Stages, a way to choose which question types a lesson uses (any mix of the 9).
- Works with Choose kana and Auto practice, in both Mixed and Stages styles.
- The choice is remembered like the length and style.

## Context

- **Question types already exist as data:** `lesson/Stages.kt` `Stage` has KANA_TO_ROMAJI, ROMAJI_TO_KANA, PAIRS, TYPE, WORDS, LONG_RUN, LISTEN, TRACE and DRAW. `SessionBuilder.stageExercise(stage, pool)` builds one question of any type. Stages mode already runs only `Stage.forLesson(...)`, which drops types the pool can't do: no drawing for combinations, no listening without a voice, no pairs with one kana.
- **Mixed mode** (`SessionBuilder.build`) today picks by weakest skill with every 3rd slot a drawing. With a type filter, the easiest correct version: each slot picks a type from the chosen set (weakest skill first among them), built with `stageExercise`. When every type is chosen, keep today's `build()` exactly, so the golden snapshot (`GoldenBehaviourTest`) still guards it.
- **Options travel in `LessonOptions`** (`@Serializable`, in the `Lesson` nav key; it already has `script`). Add `types: Set<Stage>` (default all), and save it in SharedPreferences next to length/style (`KanaScreen`).
- **Drawing only:** "Trace" vs "Draw from memory" are separate types, so "just write" can mean either or both. Combinations can't be drawn: if a lesson's kana and types leave nothing to ask (only きゃ, only Draw), the Start button says why instead of starting.
- **Scoring is unchanged:** each answer updates the same skill as now; Stages points work the same, with fewer stages.

## Open questions

1. **Where does the picker live?** *Recommendation:* a third row on the Kana screen, "Questions: All ▾", opening a bottom sheet of 9 checkboxes grouped Reading / Typing / Listening / Writing, with shortcuts "All" and "Just writing". (answer, 2026-12-16: owner said "Do all except the icon one"; built with this recommendation)
2. **Remember the choice, or reset to All each time?** *Recommendation:* remember it, and show it on the row ("Questions: Writing only") so it's never a surprise. (answer, 2026-12-16: owner said "Do all except the icon one"; built with this recommendation)
3. **Should tracing stay automatic in writing-only lessons?** Today tracing comes first until Tracing ≥ 50%, then from memory. *Recommendation:* if both Trace and Draw are picked, keep that rule; if only Draw is picked, always from memory. (answer, 2026-12-16: owner said "Do all except the icon one"; built with this recommendation)

## Checklist

- [x] Agree the open questions
- [x] `LessonOptions.types` (default all) + saved preference; golden snapshot unchanged for "all"
- [x] Mixed: slots chosen from the picked types (weakest skill first); Stages: only the picked stages
- [x] Picker UI on the Kana screen; Start explains when the kana and types leave nothing to ask
- [x] Unit tests: writing-only, listening-only, combos + draw-only (blocked), every type alone builds a lesson
- [x] ~~Bot `--types=` option~~ set through the real picker instead; played a writing-only katakana lesson on the emulator (all drawings passed), screenshots. Listening-only is covered by unit tests (the bot can't hear).
- [x] Docs: CLAUDE.md app structure, `add-exercise` skill (a new type must appear in the picker)

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Merge all" (2026-12-16)
- [x] Merged into `origin` only after the line above is ticked

## Scope

May change: `lesson/` (SessionBuilder, Stages), `ui/kana/KanaScreen.kt` and a new picker sheet, `ui/lesson/LessonViewModel.kt`, tests, `tools/lesson_bot.py`, docs. Must not change: scoring, saved progress format, marking.

## Context log

- 2026-12-15: Story written at the owner's request while complete hiragana (S-006/S-018) was being finished. The building blocks (`Stage`, `stageExercise`, `LessonOptions`) already exist, so this is mostly a filter and a picker.
- 2026-12-16: Built. "Practise" row on the Kana screen opens `QuestionTypesSheet` (shortcuts Everything / Reading / Typing / Listening / Writing only, plus 9 checkboxes; at least one stays on), saved in settings and passed as `LessonOptions.types`.
  - Mixed with a subset uses `SessionBuilder.buildCustom` (type weighted by the pool's weakest skill; Trace + Draw share a slot with the usual ghost rule); "everything" keeps `build()`, so the golden snapshot still guards it.
  - Stages runs only the picked stages.
  - Writing-only Auto picks drawable kana; Choose kana says "Can't draw these" for combinations only. If no picked type works (listening without a voice), the lesson uses every type that does.
  - Found with the bot: new-kana cards counted towards the length, so a writing-only lesson of 10 new kana had no drawing. They're now extra (also fixed for normal lessons, S-015).
- 2026-12-16: Owner said "Merge all". PR #4 merged into `main` (merge commit `1b79e07`); release v0.1.13.

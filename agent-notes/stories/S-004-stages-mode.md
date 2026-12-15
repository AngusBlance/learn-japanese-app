# S-004: Stages mode

| | |
|---|---|
| **Platform** | Android |
| **Status** | in progress |
| **Branch** | `feat/stages-mode` (from `main`) |
| **PR** | - |
| **Related** | S-003 |

## Goal

As a learner, I want a lesson style where each question type is a stage I have to clear (100 points, +5 right, −15 wrong), so that I only finish once I'm genuinely good at every kind of question.

The owner, 2026-12-15: "theres a website called kana that i think is cool, each type of question is a stage where you need to get say 100 points to complete the stage, getting a question right gives you 5 points and getting one wrong is -15 ish. Could this be an option, so you you need to be v good at each pat and the less only ends once you have done every type of question very well?"

Done looks like: a Mixed/Stages switch on the Kana screen. In Stages, the lesson shows the current stage, its points and a bar, moves to the next stage at 100, and ends with a summary once every stage is cleared.

## Scope

**May change:**
- `lesson/` (new `Stages.kt`; `SessionBuilder` gets `intros` and `stageExercise`)
- `ui/lesson/` (view model scoring, stage header, summary line)
- `ui/kana/KanaScreen.kt` (style switch)
- `Navigation.kt`, `ui/HomeScreen.kt`, `LearnJapaneseApp.kt` (pass/save `LessonOptions`)
- tests
- `tools/lesson_bot.py` (`--perfect`)
- docs

**Must not change:**
- Mixed mode behaviour: same lengths, same mix (S-003)
- How skill scores are recorded
- Saved progress format

## Context

- Stages, in order:
  1. kana→romaji
  2. romaji→kana
  3. pairs
  4. type the romaji
  5. type words
  6. type long runs
  7. sound→kana
  8. trace
  9. draw from memory
- Listening is skipped with no Japanese voice. Pairs, words and long runs are skipped with a single kana.
- Each scored item counts: every match in pairs and every kana in a long run is ±. So those stages clear faster, and one slip costs 15.
- In Stages mode the view model appends one question at a time (`LessonViewModel.next`). Intros come first and aren't scored.
- Auto picks 5 kana for Stages. Choose kana uses exactly what was picked.

## Open questions

1. **Should Stages show how many questions you've answered?** *Recommendation:* no. Points and the stage bar are the point of the mode. (answer: pending)

## Decisions

- 2026-12-15: Mixed stays the default. Stages is a remembered switch on the Kana screen. The owner asked for it "as an option".
- 2026-12-15: The question-count picker is hidden in Stages, because the stages decide the length.

## Checklist

- [x] `Stage`, `StagePoints`, `LessonOptions` in `lesson/Stages.kt`
- [x] `SessionBuilder.stageExercise` serves each stage's question type, aimed at the weakest kana for that skill
- [x] View model scores ±, advances at 100, ends after the last stage. Top bar shows "Stage n / N" and overall progress
- [x] Kana screen: Style Mixed/Stages switch with an explanation line, saved between launches
- [x] Unit tests: `StagesTest` (points rule, order, ends only when all cleared, −15 keeps you on the stage, each stage's question type, skipped stages). 26/26 pass
- [x] Emulator: switch and stage header seen on a fresh install (8 stages with TTS off)
- [ ] Emulator: full Stages lesson played to the summary with `lesson_bot.py --perfect`
- [ ] Docs: CLAUDE.md, decisions.md

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Built on `main` before the stories process existed, then moved to `feat/stages-mode`. First emulator run: a fresh install showed "Stage 1 / 8 · Kana → romaji · 0 / 100 pts". The bot needed `--perfect`, because its deliberate typos cost 15 each and typing stages never cleared.

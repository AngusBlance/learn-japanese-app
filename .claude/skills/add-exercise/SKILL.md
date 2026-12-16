---
name: add-exercise
description: Add or change a lesson exercise type, a skill, or a Stages stage in the Learn Japanese app, keeping scoring, session building, Stages mode, UI and tests in step. Use for any new kind of question or change to how answers are scored.
---

# Adding or changing an exercise

An exercise type touches several layers. Walk through them in order so nothing is left behind.

1. **Model**: `lesson/Exercise.kt` has the sealed `Exercise` types. Add a case, or reuse one (a "type the word" question is a `TypeSequence` with a `meaning`).
2. **Skill**: each answer is recorded against a `Skill` (`data/Progress.kt`). Reuse a skill if the exercise tests the same way of knowing a kana. A new skill needs a label, a description and a weight in `overall`, plus a row in the kana stats sheet (that one is automatic, it lists `Skill.entries`).
3. **Mixed mode**: `lesson/QuestionPicker.kt` decides how often it appears (S-028). Pairs and words/long runs have fixed slots, drawing comes every 3rd–5th question, and the rest are **cards** (one kana in one skill) picked by `CardWeights`; `ExerciseFactory.forSkill` turns a card into an exercise. A new skill gets cards automatically once you add it to `CardWeights.skills` (gate it behind a threshold there so beginners aren't swamped). Say whether the new kind is an **easy** one (multiple choice that gives the answer away, like kana → romaji or Pairs): easy kinds go in `SessionBuilder.EASY_STAGES` and only ask kana under `Tuning.CHOICE_UNTIL` (S-025); if it's a harder form of an existing skill, add it to `KanaProgress.HARDER_FORM_OF` so it also moves that skill once the easy questions stop.
4. **Stages mode and custom lessons**: add a `Stage` in `lesson/Stages.kt` in difficulty order, with the `Skill` it scores, build it in `SessionBuilder.stageExercise`, and exclude it in `Stage.forLesson` when it can't work (needs several kana, needs a voice). Put it in a `QuestionGroup` in `ui/kana/LessonSettingsSheet.kt` so the Customise lessons sheet's Practise section offers it (custom lessons are built from `Stage`s with `buildCustom`).
5. **UI**: write a composable in `ui/lesson/` taking `(exercise, answered, record, complete)` and add it to the `when` in `LessonScreen`. Call `record(kana, skill, correct)` once per scored item (this also scores Stage points). Call `complete(Feedback(...))` once at the end.
6. **Look**: Matcha Garden tokens are in `ui/theme/Theme.kt` (`Garden.*`), and the buttons are in `ui/Components.kt`. Big kana use `ZenKaku`. See `agent-notes/vision.md` for which reference image each exercise follows.
7. **Tests**: add to `LearningLogicTest` (mixed sessions) and `StagesTest` (stages). Then play it on the emulator (`emulator-test` skill), and update `tools/lesson_bot.py` if the bot can't answer it yet.
8. **Notes**: add a line to `agent-notes/decisions.md` if the owner decided something, and to `CLAUDE.md` if the layout changed.

Scoring rules worth keeping:
- Scores move by `MasteryEngine` (S-024): right closes a share of the gap to 100% (more with a streak), wrong takes a share of the score (more with wrongs in a row). Don't score anywhere else.
- Every answer goes through `LessonViewModel.record`/`recordDrawing`, which also tells the lesson's working set (Stages: `LessonFocus`) so missed kana come back; a new exercise touching several kana records each one.
- Intros (first sight) aren't scored.
- Revealing the answer with the eye counts as wrong.
- Drawings record `StrokeMatch.passed` with a sliding target from `Scoring.drawingTarget`.

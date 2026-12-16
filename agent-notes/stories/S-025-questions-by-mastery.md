# S-025: Questions that fit how well you know the kana

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #7) |
| **Branch** | `feat/reading-runs` (shared with S-024 and S-026 so the owner gets one preview) |
| **PR** | #7 (S-021, S-024, S-025, S-026 together) |
| **Related** | S-024 (mastery engine: streaks and multiplying penalties make "comes back when you get it wrong" faster; both change `lesson/SessionBuilder.kt`, so build whichever is second on top of the first), S-004 (Stages), S-020 (custom lessons), S-010 (daily review) |

## Goal

The owner, 2026-12-16 (verbatim):

> "For a new story I think the amount you have learned a character should affect the questions you get. For instance the reading kana -> romomanju and the other way around are good for when you are first learning, but is super slow for when you already kinda know it, so these questions should come up only for characters with a certain % of learntness, so we get them if we are first learning the letter and they come back up again if we get the letter wrong a bunch and we don't know it any more. Make this a story"

Done looks like:
- **A new kana** gets the easy multiple-choice questions (kana → romaji, romaji → kana) while you're learning it.
- **Once you "kinda know" a kana** (past a set %), those stop: it's asked with the quicker, harder ones instead (typing the romaji, listening, drawing, long runs).
- **If you start getting a known kana wrong**, its % drops below the line and the multiple-choice questions come back until you've got it again.
- Lessons feel faster for kana you already know.

## Scope

**May change:**
- `lesson/SessionBuilder.kt` (`single()`, `buildCustom()`, `stageExercise()` candidates, `pairs()`), a new constant or a small `QuestionPolicy` in `lesson/`
- `data/Progress.kt` only if typing/drawing should also credit Reading/Recall (see open question 3)
- tests, the golden snapshot, `CLAUDE.md`, the `add-exercise` skill, glossary, `decisions.md`

**Must not change:**
- The saved progress format (`kana-progress.json`, `settings` prefs): no new saved fields are needed. If any are added, give them defaults and add a load-old-file test (S-017: the owner must not lose progress).
- Drawing marking (`DrawingJudge`, `StrokeMatcher`).
- Signing key, `applicationId`, rising `versionCode`.
- Stages behaviour, unless the owner says otherwise (open question 2).

## Context (how it works today, 2026-12-16, after v0.1.17)

- **Key finding:** which question a kana gets in a Mixed lesson is picked **per skill score only**. There is no notion of "this kana is known, skip the easy ones". `SessionBuilder.single(target, pool, justIntroduced)`:
  - Reading (`Skill.RECOGNIZE`, kana → romaji `Exercise.Choice(..., KANA_TO_ROMAJI)`) is **always** a candidate.
  - Recall (romaji → kana, `ROMAJI_TO_KANA`) and Typing (`Exercise.TypeSequence`) unlock when Reading ≥ 0.3 (or the kana was just introduced).
  - Listening (`SOUND_TO_KANA`) unlocks when Reading ≥ 0.5 and TTS is available.
  - Picked by `weighted(unlocked) { (1.05 - score(skill)) * skill.weight }`. Reading and Recall have the **highest weights (2)**, so they keep turning up even for well-known kana until their own scores are near 100%.
  - Every 3rd slot is a drawing instead (traced until Tracing ≥ `GHOST_UNTIL` 0.5); every 5th is Pairs (a reading exercise: match kana to romaji); words and long runs are typing.
- **"% known"** for a kana = `KanaProgress.overallFor(kana)`: the weighted average of its skills (Reading 2, Recall 2, Typing 1.5, Listening 1, Tracing 0.5, Writing 1.5; combinations like きゃ have no drawing skills). The grid bar and the "% known" header show it. Thresholds already in `SessionBuilder`: `KNOWN = 0.8` (counts as known; leaves the auto pool), `UNLOCK = 0.6` (unlocks the next kana).
- **Scores go down on wrong answers** already: `Scoring.next(score, target) = score + 0.3 × (target − score)`, so a wrong answer takes off 30% of the score. S-024 makes repeated wrongs hurt more.
- Custom lessons (`buildCustom`) pick a question **type** first (weighted by the pool's average score in that skill), then a kana via `stageExercise`. Stages mode runs one stage per type; its Reading stage asks kana → romaji for every kana until 100 points.
- Typing the romaji for a kana is a harder version of Reading (same direction, no options). Drawing from memory is a harder version of Recall.

## Design (proposed)

One rule in one place: `QuestionPolicy` (or constants in `SessionBuilder`'s companion), used by `single()` and `buildCustom()`:

- `CHOICE_UNTIL = 0.6` (starting value, tunable; same as `UNLOCK`): a kana gets the multiple-choice questions (kana → romaji, romaji → kana) only while its `overallFor` is **below** this.
- **At or above it,** those are dropped from that kana's candidates: `single()` picks from Typing, Listening (and drawings through the drawing slots). Combinations still get Typing and Listening.
- **Back again when you slip:** nothing extra is needed. Wrong answers lower the scores, the % falls under `CHOICE_UNTIL`, and the choice questions are candidates again. S-024's multiplying penalty makes this happen after fewer mistakes.
- **Keep Reading/Recall from freezing** (open question 3): while choice questions are off, a right or wrong **Typing** answer also updates Reading, and **Draw from memory** also updates Recall. Without this, a kana's Reading and Recall scores stop moving once it passes the line, and its % can never reach 100.
- **Pairs:** pick its kana from the pool kana still under `CHOICE_UNTIL`; if fewer than 3 are left, that slot becomes a long run instead (open question 4).
- **Custom lessons:** if the learner chose *only* choice types (e.g. "Kana → romaji" alone), ask them anyway. The learner's pick wins, and this follows the existing "types a lesson can't do fall back" rule. With a mix of types, a kana above the line skips the choice types.
- **Stages:** unchanged (open question 2).

### Worked examples (today's scoring rule, `CHOICE_UNTIL` 0.6; make these table-driven tests)

- **New kana あ**, all skills 0 → 0% < 60% → candidates Reading, Recall, Typing (just introduced), no Listening yet. Same as today.
- **Known kana か**: Reading 0.9, Recall 0.9, Typing 0.8, Listening 0.7, Tracing 0.6, Writing 0.5 → % = (1.8 + 1.8 + 1.2 + 0.7 + 0.3 + 0.75) / 8.5 = 6.55 / 8.5 ≈ **77%** → no choice questions; candidates Typing, Listening.
- **か answered wrong 3 times in typing** (Typing and, with Q3, Reading both take the wrong answer): Typing 0.8 → 0.56 → 0.392 → 0.274; Reading 0.9 → 0.63 → 0.441 → 0.309 → % = (0.618 + 1.8 + 0.412 + 0.7 + 0.3 + 0.75) / 8.5 = 4.579 / 8.5 ≈ **54%** → under 60%, so choice questions come back for か.
- **Custom lesson "Kana → romaji" only** with か at 77% → か is still asked kana → romaji.

## Inspiration

- keybr.com (the owner's inspiration for the engine, 2026-12-16): new letters unlock only once the current ones are confident, and lessons focus on the weakest key. This story's "easy questions only below the line" is the same idea applied to question types.

## Open questions (each with a recommendation)

1. **Where's the line?** The % at which kana → romaji and romaji → kana stop. *Recommendation:* 60% (the same point that unlocks the next kana), tune after a few days of use. (answer 2026-12-16: the recommendation)
2. **Stages mode too?** Its first stages are exactly these questions. *Recommendation:* leave Stages as it is; it's the "drill every type" mode, and you choose it on purpose. (answer 2026-12-16: the recommendation)
3. **Should typing and drawing count towards Reading/Recall** once the easy questions stop? *Recommendation:* yes. Typing the romaji for a kana is harder reading, and drawing from memory is harder recall. Otherwise a known kana's % gets stuck below 100. (answer 2026-12-16: the recommendation)
4. **Pairs (match kana to romaji)** is also an easy reading exercise. Same rule? *Recommendation:* yes: Pairs uses only kana still under the line, and becomes a long typing run when there aren't enough. (answer 2026-12-16: the recommendation)
5. **Listening (sound → kana)** is multiple choice too, but you didn't mention it. *Recommendation:* keep it for known kana; it trains a different thing (hearing). (answer 2026-12-16: the recommendation, asked together with Q4)

## Decisions

- 2026-12-16: Owner picked every recommendation: line at 60% (`Tuning.CHOICE_UNTIL`), Stages unchanged, typing/drawing credit Reading/Recall, Pairs follow the rule, Listening stays.
- 2026-12-16: The credit applies when the kana is at or above the line **before** the answer, so a wrong typing also cuts Reading until it's back under; then only Typing moves. Drawing from memory credits Recall; tracing doesn't.
- 2026-12-16: Built on top of S-024/S-026 on `feat/reading-runs` (both change `SessionBuilder`), one preview for the owner.

## Checklist

- [x] Ask the owner the open questions (or go with the recommendations if they say so); record the answers here
- [x] `CHOICE_UNTIL` in one place; `single()` drops kana → romaji / romaji → kana for kana at or above it; unit tests from the worked examples with a seeded `Random` (e.g. "a 77% kana never gets a Choice exercise in 200 picks"; "after 3 wrong typings it can again")
- [x] Typing/drawing credit Reading/Recall (if Q3 is yes) in `KanaProgress.record` / `LessonViewModel.record`; unit test that a known kana's Reading moves with typing answers
- [x] Pairs / custom / Stages handled per answers 2 and 4; `CustomLessonsTest` covers "only choice types picked → still asked"
- [x] `LearningLogicTest` / `CustomLessonsTest` updated where behaviour intentionally changed; golden snapshot regenerated (`./gradlew testDebugUnitTest -Pgolden.update=true`) and the diff **reviewed and described** in the PR (`GoldenBehaviourTest`)
- [ ] Emulator (`emulator-test` skill): play several lessons with `tools/lesson_bot.py --perfect` until a row is past the line, and check from the bot's log that its kana stop getting "Which sound is this?" / "Which kana is this?"; then play without `--perfect` (deliberate typos) and check they come back. Screenshots of both
- [x] `CLAUDE.md` (`lesson/` bullet: how question types are picked), `add-exercise` skill (new types must say if they're "easy" choice types), glossary ("the choice line"), `decisions.md`
- [ ] Ship with the `ship-release` skill (branch, PR, preview APK)
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "sure then release push merge and whatever, just merge all branches in" (2026-12-16, after preview v0.1.23-pr7 was built; said before trying it on the phone)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written from the owner's request (quoted in Goal), during S-017 round 2. Grounded in `lesson/SessionBuilder.kt` (`single()`, `buildCustom()`, `stageExercise()`, `pairs()`), `lesson/Stages.kt` (`Stage` enum: each stage's skill) and the S-024 story (scoring rule and weights). Key finding: question types are picked per skill score, never by the kana's overall %, and Reading/Recall have the highest weights, so known kana keep getting them. Worked example arithmetic checked by hand.
- 2026-12-16: Built. `Tuning.CHOICE_UNTIL = 0.6`; `SessionBuilder.single()` drops Reading/Recall past it (Typing always a candidate there), Mixed Pairs use `easy(pool)` or become a long run when fewer than 3; `custom()` limits `EASY_STAGES` to kana under the line only when a harder type was picked too; `stageQuestion` takes `targets`. `KanaProgress.record(kana, …)` + `HARDER_FORM_OF` (Typing → Reading, Writing → Recall); `ProgressRepository.record(kana, …)` used by `LessonViewModel`. No new saved fields.
- 2026-12-16: `QuestionsByMasteryTest` (12 tests): worked example = 77%; 5 seeds × 50 questions never give か an easy question; it's typed, heard and drawn; all-known pools get runs not Pairs; credit only past the line; **with S-024's scoring two wrong typings take か to 57.6%** (Typing 80→60→36, Reading 90→67.5→40.5) and choice questions come back; combinations; custom only-easy / mixed; Stages unchanged. Existing tests unchanged.
- 2026-12-16: Golden snapshot regenerated. Diff: only sessions where kana pass 60% while the snapshot plays them "all right" change: easy questions (choice + Pairs) drop, typing goes up (e.g. combos s=1 n=50: 39 easy / 14 typing → 20 / 33). Lessons on new kana look the same.
- 2026-12-16: Owner signed off (quoted in the sign-off block) and asked to merge every branch; PR #7 merged to `main` with S-021, S-024, S-025 and S-026, which releases v0.1.<run>.

# S-009: Progress tab

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #20, 2026-12-18) |
| **Branch** | `feat/progress-tab` (from `main`) |
| **PR** | #20 |
| **Related** | S-017 (Back up / Restore, lives on this tab), S-010 (daily review, PR #16), S-016 (theory, PR #17 adds `theory:` keys), S-007 (Words, `word:` keys) |

## Goal

As a learner, I want to see my progress over time (kana known, streak, practice per day, weakest skills), so that I stay motivated and know what to work on.

- Owner, 2026-12-18 (overnight list): "Do 2 3 4 5 8 ..." where 5 = this story (priority #5 tonight).

Done looks like:
- The Progress tab (庭) shows a streak and the last 7 days, how many hiragana and katakana are known / learning / new, how strong each skill is, the weakest kana with a button to practise them, and how the Words sections are going.
- Back up / Restore still work, at the bottom.
- Readable at the owner's large text size.

## Scope

**May change:**
- `ui/progress/ProgressScreen.kt` (the tab), new `data/ProgressSummary.kt` (the maths), `data/ProgressRepository.kt` + `data/ProgressBackup.kt` (a small day log, see Design), `ui/HomeScreen.kt` (one line: pass `onStartLesson` to the tab), tests, this story, the stories index row, `CLAUDE.md` (one bullet).

**Must not change:**
- Signing key, `applicationId`, rising `versionCode`.
- Saved progress format: the day log is a **new field with a default** (`days`), so old `kana-progress.json` files and old backups load unchanged (tested in `ProgressSummaryTest`).
- Lesson building, scoring, drawing marking: untouched (the golden snapshot doesn't change).
- Back up / Restore behaviour (S-017).

## Context (checked 2026-12-18)

- The tab was a stub: `ui/progress/ProgressScreen.kt` showed only the S-017 backup card and "Streaks and your garden are coming soon." `HomeScreen` shows it as `Tab.PROGRESS` ("庭", Progress).
- Progress lives in `ProgressRepository` (`kana-progress.json`, `SavedProgress(version, kana: Map<String, KanaProgress>)`). The map's keys are kana chars ("あ", "ア"), `word:<id>` for phrases (S-007), and soon `theory:` keys (PR #17). So anything counting kana must look up `script.items`, never iterate the map.
- Each `KanaProgress` has a `SkillStat` per `Skill` (Reading, Recall, Typing, Listening, Tracing, Writing) with `score`, `attempts`, `lastPracticed`. `overallFor(kana)` = weighted average of the kana's skills (combinations like きゃ have no drawing skills: `Kana.skills`).
- Thresholds in `Tuning`: `KNOWN = 0.8` (known). The Kana tab header shows "% known" = average `overallFor` over `script.items`.
- Words: `WordBook.sections` (1 section, Greetings, 19 phrases); `PhraseLesson.known(progress)` = average over `PHRASE_SKILLS`; `WordSection.known(progress)` in `ui/words/WordsScreen.kt`.
- **No history is saved.** Only the last time each skill was practised (`SkillStat.lastPracticed`). That can't give a streak: practising a kana today overwrites yesterday's time. Every answer goes through `ProgressRepository.record` (kana: `LessonViewModel`, words: `PhraseLessonViewModel`).
- Lessons start via `onStartLesson(chars, LessonOptions)` (`HomeScreen` → `Navigation`); a non-empty `chars` list is a Choose-kana lesson.

## Open questions

1. **A literal growing garden, or plain charts?** *Recommendation:* simple charts plus a streak first; a garden later if wanted. (answer: decided by agent overnight, pending owner confirmation: simple cards and bars plus a streak)
2. **Save a day log for the streak?** *Recommendation:* yes, a tiny one (answers per day) inside `kana-progress.json`, plus days read from `lastPracticed` so the streak isn't empty on day one. (answer: decided by agent overnight, pending owner confirmation)

## Design

- `data/ProgressSummary.kt` (pure, unit-tested):
  - `KanaCounts(known, learning, new, averageKnown)` per script, from `script.items`: known = `overallFor ≥ Tuning.KNOWN`, learning = practised but under it, new = never practised (`isNew`). `averageKnown` matches the Kana tab header.
  - `skillStrengths(script, progress)`: for each `Skill`, the average score over **started** kana that have that skill (null if none). Example: あ Reading 1.0, い Reading 0.5 → Reading 75%.
  - `weakest(script, progress, n = 8)`: started kana under `KNOWN`, lowest `overallFor` first (ties: gojūon order), each with its weakest skill among those lessons can ask now (`CardWeights.skills`: Reading → Recall/Typing → Listening with a voice; Tracing or Writing by the ghost rule).
  - `words(progress)`: per `WordSection`, the same known/learning/new counts with `PhraseLesson.known`.
  - Activity: `activeDays = days in the log ∪ local days of every lastPracticed that fall before the log's first day` (the log records the zone at answer time; a fill-in uses today's zone, so after travel later fill-ins could mark a wrong day); `streak(activeDays, today)` counts back from today, or from yesterday if today isn't done yet (streak still alive). Worked examples (days as numbers, today = 18): {16, 17, 18} → 3; {16, 17} → 2; {15, 17} → 1; {15} → 0. `bestStreak({1, 2, 3, 7, 8}) = 3`.
  - Unknown map keys (`theory:…`, anything else) are never counted as kana or words.
- Day log: `SavedProgress.days: Map<Long, Int>` (local epoch day → answers), default empty. `ProgressRepository.record` adds 1 for today; exposed as a `StateFlow`. `ProgressBackup.days` (default empty) carries it; restoring **replaces** the phone's log with the backup's (as the dialog says); an old backup without `days` relies on the lastPracticed fill-in.
- `ProgressScreen`: header; streak card (number, best, 7 day dots, answers today); Kana card (both scripts: % known + a 3-part bar known / learning / new); a script switch (ひらがな / カタカナ, starts on the Kana tab's script) over "Skills" (6 bars) and "Work on these" (weakest tiles (tap one → a lesson on that kana, like "Practice あ" on the kana sheet) + "Practise these" → a Choose-kana lesson on them with the saved lesson settings; writing-only settings keep only drawable kana); Words card per section; the backup card last.

## Checklist

- [x] Ground the story in the code (above)
- [x] `ProgressSummary` + `ProgressSummaryTest`: counts, skill averages, weakest order, words, unknown keys ignored, streak examples, old progress file and old backup load (`./gradlew testDebugUnitTest`)
- [x] Day log in `ProgressRepository` / `ProgressBackup` with defaults (same file, so backup rules unchanged)
- [x] `ProgressScreen` cards; "Practise these" starts a lesson
- [x] Emulator (`emulator-test` skill): seeded with real lessons via `tools/lesson_bot.py`, screenshots at default and large text (font 1.3, density 480), looked at
- [x] `CLAUDE.md` bullet updated
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Follow-up (owner, 2026-12-18)

- "want to have a settings tab, or my profile with a settings in it that you can choose the voices in it for now. Progress could also be my profile."
- Plan: a follow-up PR on top of this one turns Progress into a "Profile" tab with Settings (voice choice from S-030 / PR #19) in it. Not renamed in this PR.

## Context log

- 2026-12-15: Stub written while setting up stories.
- 2026-12-18: Grounded in the code (agent, overnight). Open questions 1 and 2 decided by agent overnight, pending owner confirmation.
- 2026-12-18: Built: `data/ProgressSummary.kt`, day log (`days`) in `ProgressRepository`/`ProgressBackup`, new `ProgressScreen`. `ProgressSummaryTest` (12 tests: counts, unknown keys ignored, skill averages, weakest order, words, streak examples, local days, day log saved, old progress file and old backup load, restore merges days). Full `testDebugUnitTest`, `lintDebug` (only the 3 known warning ids), `assembleDebug` pass.
- 2026-12-18: Emulator: played one 20-question katakana Auto lesson with `tools/lesson_bot.py --perfect` on top of the shared emulator's existing progress (3 days of other agents' practice), then screenshotted the tab at default and at font 1.3 / density 480 (shots in `/data/android-dev/worktrees/s009-shots/`, not committed). Seen: streak 3 (W T F), ひらがな 3 known / 15 learning / 86 new, skills bars, 8 weakest katakana (all weakest in Listening, since the bot can't hear), Words, backup card; nothing clipped at large text. "Practise these" opened a 20-question Choose-kana lesson on ア ネ ノ ワ…. Not checked on the emulator: a single tile tap (same call as the button, one kana), restoring a backup with `days`, a real day rollover (unit-tested only).
- 2026-12-18: Review fixes: lastPracticed fill-in only before the log's first day (travel test); restore replaces the day log (test); weakest skill only from skills lessons can ask now (test); script switch refreshed after a restore; `today` re-read on resume. 14 tests in `ProgressSummaryTest`; unit tests, lint, build pass. Emulator re-check of "Work on these": tiles still say Listening, correctly: those katakana have Reading 99–100% (Listening unlocked) and Listening 0% because the bot can't hear.
- 2026-12-23: Status corrected: PR #20 was merged into `main` on 2026-12-18 (`a45673b`) but this file still said "awaiting sign-off". The owner's sign-off words weren't recorded here, so the sign-off boxes are left as they were.

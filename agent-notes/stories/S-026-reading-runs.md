# S-026: Reading runs, a quick mode for reading kana after kana

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #7) |
| **Branch** | `feat/reading-runs` (on top of `feat/mastery-engine`; one PR for both, at the owner's request) |
| **PR** | #7 (S-021, S-024, S-025, S-026 together) |
| **Related** | S-020 (custom lessons: long runs only is already possible, but buried), S-023 (lesson settings sheet: new settings go there), S-024 (mastery engine: which kana to pick), S-025 (choice questions only while learning), S-007 (words) |

## Goal

The owner, 2026-12-16 (verbatim):

> "I also think type the long runs might be, you know, once I've done the foundations and I understand the words, this may be the fastest way for me to learn how to read, where I just go character to character learning each one, no pause in between, I really like this for learning how to read. As such, I feel I may want to maybe have a mode where I can select this and then maybe select, I want to do like, very easily do this in the app. This seems like super useful."

> "write a story and then get to work on it when youre free"

Done looks like:
- One easy choice puts the app in **reading-run mode**. After that, one tap starts a run.
- A run is one **continuous stream of kana to type**, character after character, with **no stop between groups** (no feedback card or Continue button until the end).
- It uses the kana you've already started, leaning on your weakest (keybr-style), or the kana you pick with Choose kana.
- At the end: how many you got right and which ones you missed (no speed, per the owner's answers).

## Scope

**May change:**
- `lesson/Stages.kt` (`LessonOptions`: a run mode flag), `lesson/SessionBuilder.kt` (a `readingRun(...)` builder)
- `ui/lesson/Exercises.kt` (`TypeExercise`) or a new `ui/lesson/ReadingRun.kt`, `ui/lesson/LessonScreen.kt`, `LessonViewModel.kt`, the summary screen
- `ui/kana/LessonSettingsSheet.kt` (Style: Mixed / Stages / Reading run), `KanaScreen.kt` (the one-line summary), `LearnJapaneseApp` (saved setting; add it to `settingsSnapshot`/`restoreSettings` for the backup file)
- tests, `tools/lesson_bot.py` (play a run), docs

**Must not change:**
- The saved progress format (new settings get defaults; see S-017's backup rules and `BackupRulesTest`).
- Mixed and Stages lessons (golden snapshot unchanged).
- Signing key, `applicationId`, rising `versionCode`.

## Context (today, 2026-12-16, v0.1.20)

- **Long runs already exist:** `SessionBuilder.longRun(pool, size = 8)` = `Exercise.TypeSequence` of 8 kana picked with `pickWeak` from the lesson pool. Mixed lessons put one in every 14th slot; Stages has a "Type long runs" stage (`Stage.LONG_RUN`, skill TYPE).
- **"Long runs only" is possible but buried:** Customise → Practise → untick everything except *Type long runs* (S-020). Even then each run is 8 kana, then a feedback card and **Continue**, and the pool is only 5–10 kana (`poolSizeFor(length)`).
- **Typing UI:** `ui/lesson/Exercises.kt` `TypeExercise`: checks as you type (`RomajiInput.check`), each kana turns green/brown, "That one was か = ka" after a miss, and moves on without a pause. It records `Skill.TYPE` per kana. The field keeps everything typed (a Gboard fix, S-013); keep that.
- **Settings rule (S-023):** new lesson settings go in `LessonSettingsSheet`, and the Kana screen shows one line ("Mixed · Everything · 20 questions · Customise ›").
- Words: `script.words` (a short list) and `word(pool)` make typing exercises from words whose kana are all in the pool.

## Design (proposed)

- **Mode:** a third **Style** in the Customise sheet: *Mixed · Stages · Reading run*. Saved like `stagesMode` (as a `lessonStyle` setting). The Kana screen line reads "Reading run · 100 kana". **Auto practice** then starts a run; **Choose kana** runs just the picked kana.
- **Building a run:** `SessionBuilder.readingRun(kana, count)`:
  - Auto: every kana you've **started** in the current script, picked weighted by weakness (`1.1 − known`, or S-024's engine when it's in), never the same kana twice in a row.
  - Choose kana: only those.
  - If fewer than 5 are started, fill with the next new ones (no intro cards in a run; those come from Mixed).
  - Optional (question 4): every ~10 kana, drop in a real word whose kana are all started, with a gap before and after.
- **Screen:** one `ReadingRun` exercise, a scrolling text of `count` kana in lines (like keybr's text). The current kana is highlighted, done ones are green or brown, and the view scrolls as you go. Same checking as `TypeExercise`. A miss shows "That one was …" and moves on. No Continue until the end.
- **End:** the summary shows right / total, **kana per minute** (time from first keystroke to the last), and the missed kana as `か = ka` chips.
- **Scoring:** each kana records `Skill.TYPE` as now (S-025 may also credit Reading).

## Open questions (each with a recommendation)

1. **How do you start it?** *Recommendation:* a third Style, "Reading run", in Customise (next to Mixed/Stages). Choose it once and Auto practice starts runs until you switch back. The other option is a separate "Read" button on the Kana screen. (answer, 2026-12-16: **"Style in Customise (Recommended)"**)
2. **How long is a run?** *Recommendation:* by kana count: 50 / 100 / 200 (in the Questions row when Reading run is picked). The other option is by time: 1 / 2 / 5 minutes. (answer, 2026-12-16: **"both customisable"**: the sheet offers a kana count *or* a time, e.g. chips 50 / 100 / 200 kana and 1 / 2 / 5 min)
3. **Which kana?** *Recommendation:* every kana you've started, weighted towards your weakest; Choose kana to pick rows. (answer, 2026-12-16: **"mix, weak kana is more likely to turn up but mix a bit of everything in, use a likelyhood to ask var to each kana data type"**: every kana gets a likelihood-to-ask value from the S-024 engine; weak kana are likelier, but every started kana keeps some chance)
4. **Mix in real words?** *Recommendation:* yes, the occasional word built only from kana you've started (more once the Words tab, S-007, adds vocabulary). (answer, 2026-12-16: **yes**)
5. **Show speed?** *Recommendation:* yes, kana per minute at the end, and later a best-speed line on the Progress tab. (answer, 2026-12-16: not picked, so **no speed** on the summary for now; right/total and the misses only)

## Checklist

- [x] Owner answers the questions (or says go with the recommendations); record them here
- [x] `LessonOptions` + saved `lessonStyle` (default Mixed, old installs load fine; included in the backup file's settings)
- [x] `SessionBuilder.readingRun`: unit tests with a seeded `Random` (only started kana; weighted to weakest; never twice in a row; Choose kana respected; words only from started kana)
- [x] `ReadingRun` screen: continuous, scrolls, no Continue until the end; the summary shows right/total, kana per minute and misses
- [x] Customise sheet Style "Reading run" + length chips; the Kana screen line
- [ ] Golden snapshot unchanged for Mixed/Stages (`GoldenBehaviourTest`)
- [ ] Emulator (`emulator-test` skill): teach `tools/lesson_bot.py` to play a run; screenshots of the run mid-way and the summary, at default and large text (font scale 1.3, density 480)
- [x] `CLAUDE.md` (lesson + ui bullets), glossary ("reading run"), `decisions.md`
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

- 2026-12-16: Story written from the owner's message (quoted in Goal). Grounded in `SessionBuilder.longRun`/`word`, `ui/lesson/Exercises.kt` `TypeExercise`, `ui/kana/LessonSettingsSheet.kt` (`QuestionGroup`, Style chips) and `LessonOptions` (`lesson/Stages.kt`). Key finding: long-runs-only lessons are already possible through Customise, but they're 8 kana at a time with a stop after each, from a 5–10 kana pool. The ask is a continuous, one-tap mode.
- 2026-12-16: Owner answered: Style in Customise; length by count **or** time, both customisable; kana picked by a per-kana likelihood (weak more likely, a bit of everything); words mixed in; no speed. Build after S-024 (the likelihood comes from its engine).
- 2026-12-16: Built on `feat/reading-runs` (stacked on S-024; the owner asked to "merg everything into pre", so one PR/preview has both). `RunLength` (kana or minutes; `CHOICES` 50/100/200 kana, 1/2/5 min) in `LessonOptions.run`; `Exercise.Run`; `SessionBuilder.runPool` (started kana, topped up with new ones when fewer than 5) and `runToken` (likelihood pick, never the same kana twice, about every 10th a word made only from run kana); `ui/lesson/ReadingRun.kt` (6 kana a line, as many lines as fit, the line before dimmed, words on a light band, "That one was …" line, timer from the first keystroke); Customise Style "Reading run" + Length chips; settings saved and in the backup file. The setting was stored as `readingRun` (boolean next to `stagesMode`) rather than a `lessonStyle` string, so old installs need nothing. Summary: "Run done", "48 of 50 kana right", only the kana the run asked.
- Emulator: Reading run · 50 kana: continuous, counter 11 / 50, a missed い came back a few kana later, words いい/あお shown; finished "Not quite · 48 of 50 right" with misses; summary right. Large text: first try clipped the miss line, so lines now fit the space; rechecked. Typed with a small script reading "current kana X" (`tools/lesson_bot.py` doesn't play runs yet: not done). Timed runs (minutes) only unit-tested for parsing; not played on the emulator.
- 2026-12-16: Owner signed off (quoted in the sign-off block) and asked to merge every branch; PR #7 merged to `main` with S-021, S-024, S-025 and S-026, which releases v0.1.<run>.

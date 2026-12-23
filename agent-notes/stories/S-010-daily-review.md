# S-010: Daily review and spaced repetition

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (round 1: daily review; PR #16, 2026-12-18) |
| **Branch** | `feat/daily-review` (from `main`) |
| **PR** | [#16](https://github.com/AngusBlance/learn-japanese-app/pull/16) |
| **Related** | S-028 (card weights and rest: the schedule this reads), S-007 (Words tab), S-009 (Progress tab), S-011, S-012 |

## Goal

As a learner, I want the app to bring back kana, words (S-007) and note quiz questions (S-012) just before I'd forget them, all on one schedule, and to remind me to do my five minutes, so that I keep what I've learned.

## Context

- Scores never decay today. **Kana spacing is done in S-028** (2026-12-16): each kana × skill is a card with a rest of 15^score days; overdue cards weigh more, kana unseen for 7 days get a check-up, and Auto picks from every started kana. What's left here: the same for words and note quizzes (S-007, S-012), and reminders.
- The owner expects words and note quizzes to use "the same system as for memorising the hiragana". So build this on the shared item model from S-007, with one schedule per item **and skill** (reading and writing both ways are tracked separately).
- Candidate algorithms: SM-2 (simple, Anki's classic) or FSRS (more accurate, open source). Either fits on top of the existing per-skill stats, plus a due date.
- `SkillStat.lastPracticed` exists, which is enough to add time-based decay or due dates.
- Reminders need a notification permission (Android 13+) and WorkManager.

## Open questions

1. **Notifications at all?** *Recommendation:* opt-in, one gentle daily reminder at a time you choose. (answer: pending)

## Round 1 (2026-12-18): a "due today" review, on the S-028 schedule

The owner picked this as #2 for the overnight run (2026-12-17: "Do 2 3 4 5 8 ..."). This round builds the first version they can try on the phone. The stub above was written before S-028 (likelihood picker) and S-007 (Words tab) existed, so this section updates it.

**Done looks like:**
- The Kana tab shows how many cards are due today in this script, with a **Review** button; once they're done it says you're caught up.
- The review asks exactly the due cards (kana × skill), most overdue first, as normal questions; a missed one comes back once a few questions later.
- The Words tab has the same line for phrases, across every section.
- Auto practice, Stages, custom lessons and reading runs are unchanged.

### Scope

- *May change:* `lesson/Review.kt` (new), `lesson/SessionBuilder.kt` (review lesson), `lesson/PhraseLesson.kt` (`PhraseSession`, `PhraseReview`), `lesson/Stages.kt` (`LessonOptions.review`), `ui/ReviewRow.kt` (new), `ui/kana/KanaScreen.kt`, `ui/words/*`, `ui/lesson/LessonViewModel.kt` + `LessonScreen.kt`, `Navigation.kt`, `ui/HomeScreen.kt` (one parameter), `Tuning.kt` (own section), `tools/lesson_bot.py` (`--review`), docs.
- *Must not change:* the saved progress format (no new fields: due dates come from `lastPracticed` + score), how Auto/Stages/custom lessons/reading runs pick (golden snapshot identical), drawing marking, signing, `applicationId`, `versionCode`.

### Context (checked in the code, 2026-12-18)

- **There is already one schedule, from S-028.** A card is one kana in one skill (`lesson/Card.kt` `Card`). `CardWeights.rest(s) = Tuning.REST_BASE^s` days (15^s: s 0 → 1 day, 0.5 → 3.9, 0.8 → 8.7, 1.0 → 15). `CardWeights.overdue(stat, now)` = tried at least once and `daysSince(lastPracticed) > rest(score)`. `CardWeights.skills(kana, progress, listening)` lists the cards a kana has now (Reading/Recall only under `CHOICE_UNTIL`, Listening with a voice, one drawing card: Tracing until `GHOST_UNTIL`, then Writing).
- Auto (`QuestionPicker`) already favours overdue cards through the weight's overdue term, gives 7-day check-ups, and holds back new kana while more than `MAX_OVERDUE_FOR_NEW` known cards are overdue. But nothing on screen says what's due, and there's no way to just do your reviews.
- `SkillStat` (`data/Progress.kt`) has `score`, `attempts`, `lastPracticed` per skill: enough for due dates, no new saved fields needed.
- Words (S-007, `lesson/PhraseLesson.kt`): phrases are cards too (phrase × Reading/Recall/Typing/Listening, saved as `word:<id>` in the same progress file), weighted by the same `CardWeights.weight`. `PhraseLesson` works on one section.
- Kana lessons go through `LessonOptions` (`lesson/Stages.kt`) → `LessonViewModel` → `SessionBuilder.Lesson` (`next()`, `done`, `total`, `noteAnswer`). Words lessons go through `WordLesson` (nav key) → `PhraseLessonViewModel` → `PhraseLesson`.

### Design

- `lesson/Review.kt`:
  - `Review.dueAt(stat) = lastPracticed + rest(score) days` (never tried: not due, it's new).
  - **Due today** = due by the end of today (local midnight), like Anki's day: a card due at 8 pm shows in a morning review. `Review.endOfDay(now)`. And at least `Tuning.REVIEW_MIN_GAP_HOURS` (8) since it was last asked, so a card missed at 23:30 isn't due again at 00:05 (`Review.isDue(stat, by, now)`).
  - `Review.dueCards(items, skillsOf, statOf, by, now)`: the due cards, most overdue first, measured in rests (`days since / rest`), so a weak card a day late and a known card a week late compare fairly; ties: lower score first.
  - `ReviewQueue`: plays the cards in that order, never the same item twice running if it can help it; a missed card comes back once (`Tuning.REVIEW_RETRIES`), `Tuning.REASK_GAP` questions later. Its length = due cards, at most the lesson length chosen in the sheet (10/20/30/50), plus re-asks.
- Kana: `LessonOptions.review` (default false, so saved nav state still loads) → `SessionBuilder.reviewLesson(length)`: the `Lesson` runs a `ReviewQueue` over the script's started kana; questions are made by `ExerciseFactory.forSkill`, so they look like every other question. Answers are scored as usual (`MasteryEngine`), which moves `lastPracticed` and the rest: the count goes down as you review.
- Muted mid-review, a due Listening card is asked another way and stays due: kana under the choice line get Recall (romaji → kana), kana past it get Typing (no choice questions past the line, S-025); phrases get Recall (meaning → phrase).
- If nothing is due when it starts (e.g. "Keep going" after the last one), the lesson is a normal Auto practice lesson instead.
- Words: `PhraseReview` (same queue, over every section's started phrases), driven by `PhraseLessonViewModel` through a small `PhraseSession` interface that `PhraseLesson` also implements.
- UI: `ui/ReviewRow.kt` (`ReviewRow`), one rounded row under the Kana header: "14 to review today" + "Review ›" (tappable, matcha tint), or "Nothing to review today ✓" (quiet, not tappable); hidden until something is started. The same row is under the Words title. The count refreshes when progress changes and when the app comes back to the front (`rememberResumedNow`).
- New numbers in `Tuning.kt`: `REVIEW_RETRIES = 1`, `REVIEW_MIN_GAP_HOURS = 8`.

**Worked examples** (now = day 100, noon; end of today = day 101, 00:00):
| card | score | last asked | rest | due at | due today? |
|---|---|---|---|---|---|
| か · Reading | 0.0 | day 99, noon | 1 day | day 100, noon | yes (1.0 rests since asked) |
| き · Typing | 0.5 | day 97 | 3.87 days | day 100.87 (≈ 9 pm) | yes (later today; 0.90 rests, asked last) |
| く · Writing | 0.9 | day 90 | 11.4 days | day 101.4 | no |
| け · Reading | 0.9 | day 80 | 11.4 days | day 91.4 | yes (1.79 rests since asked: first) |
| こ · Listening | never tried | - | - | - | no (new, not review) |

### Open question answered overnight

1. **Notifications at all?** *Recommendation:* opt-in, one gentle daily reminder at a time you choose. Decided by agent overnight, pending owner confirmation: **yes, opt-in, but in round 2**. It needs WorkManager, the Android 13 notification permission and a time picker; this round makes the "due today" count it would remind you about.

### Decisions

- 2026-12-18: The review reads the S-028 schedule (rest = 15^score days) instead of adding SM-2/FSRS: one schedule for Auto and review, no new saved fields. FSRS can replace `rest()` later if the owner wants. (decided by agent overnight, pending owner confirmation)
- 2026-12-18: "Due today" means due before midnight, so a morning review catches the day's cards. (agent overnight)
- 2026-12-18: A review is per tab: the Kana tab reviews the script it shows, the Words tab reviews every section's phrases. One review mixing kana and phrase questions would need a new lesson screen. (agent overnight)
- 2026-12-18: The review ignores the Customise sheet's Style and question types (only its length): it asks each due card in its own skill. (agent overnight)

## Checklist

- [x] Flesh out this story (scope, checklist); open question answered with the recommendation overnight
- [x] `lesson/Review.kt`: due dates, due cards in order, the review queue; unit tests with fixed clocks and seeded `Random` (`DailyReviewTest`)
- [x] Kana review lesson (`LessonOptions.review`, `SessionBuilder.reviewLesson`), falls back to Auto when nothing is due
- [x] Words review (`PhraseReview`, `PhraseSession`)
- [x] Review rows on the Kana and Words tabs
- [x] Golden snapshot unchanged (Auto, Stages, custom lessons untouched) (`GoldenBehaviourTest`)
- [x] Emulator (`emulator-test` skill): the row and a review played with `tools/lesson_bot.py --review`, at default and large text (font scale 1.3, density 480)
- [x] Docs: `CLAUDE.md` (`lesson/` bullet), glossary ("due", "review"), `decisions.md`
- [x] Tests and lint pass (no new lint warnings)
- [ ] Round 2 (later): opt-in daily reminder (WorkManager + notification permission), note quizzes (S-012) once they exist

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Stub written while setting up stories.
- 2026-12-18: Round 1 grounded in the code (S-028 schedule, Words tab) and planned; building on `feat/daily-review`.
- 2026-12-18: Built. `DailyReviewTest` (15 tests, fixed clocks, seeded Random) green; golden snapshot and `PhrasesTest` unchanged; lint has only the 3 known warnings.
- 2026-12-18: First queue version took cards strictly in order and bunched one kana's last cards at the end (あ あ in a row); now the item with the most cards left goes next, never the same twice if avoidable.
- 2026-12-18: Muting mid-review left a due Listening card as a sound question you can't hear; it's now asked as Recall and stays due.
- 2026-12-18: Emulator (shared, under the lock; emulator progress shifted 4 days back, then restored): the line at default and large text (font 1.3, density 480) on Kana and Words; `lesson_bot.py --hiragana --review --perfect` played a 20-card review (+3 re-asks of listening misses: the bot can't hear), "Review done", 3 left due after it (more than 20 were due); a katakana review (3 cards) left "Nothing to review today ✓"; a Words review opened at 1 / 5. The bot drew hiragana を for katakana ヲ without `--katakana` (old bot limit, not this story). Screenshots in `/data/android-dev/worktrees/s010-shots/`.
- 2026-12-18: PR #16 opened, not merged; CI green, preview `v0.1.46-pr16`. Awaiting the owner's sign-off.
- 2026-12-18: Review of PR #16 found three things, all fixed with tests in `DailyReviewTest`:
  1. The Words review read "listening" once at the start, so muting mid-review still asked "Which phrase did you hear?" silently (and a miss booked a re-ask). `PhraseReview` now takes `listeningNow` and asks a Listening card as Recall while muted; it stays due.
  2. A score-0 card rests 1 day and "today" runs to midnight, so a kana missed at 23:30 was "to review today" at 00:05. A card now also needs `REVIEW_MIN_GAP_HOURS` (8) since it was last asked.
  3. Muted, a known kana (≥ 60%) got the easy romaji → kana choice for its Listening card, against S-025. It's now typed instead; the test also checks the Listening card is still due after unmuting.
  Also: the CLAUDE.md note moved to its own line, and the review's kana list is no longer worked out twice (`Lesson.kana`).
- 2026-12-23: Status corrected: PR #16 was merged into `main` on 2026-12-18 (`4a81fec`) but this file still said "awaiting sign-off". The owner's sign-off words weren't recorded here, so the sign-off boxes are left as they were.

# S-028: Auto picks from every kana by likelihood, with a rotating working set

| | |
|---|---|
| **Platform** | Android |
| **Status** | done |
| **Branch** | `feat/likelihood-auto` (from `main`) |
| **PR** | - |
| **Related** | S-024 (MasteryEngine, `LessonFocus` re-asks, `likelihood`), S-025 (question types by mastery, `CHOICE_UNTIL`), S-026 (reading runs use `likelihood`), S-010 (spaced repetition + reminders: this story is its spacing part for kana; reminders stay in S-010), S-007 (Words: words should become cards with the same formula later) |

## Goal

The owner, 2026-12-16 (verbatim, three messages):

> "Also for the auto algorithm, what do we do for right now? It kind of seems like we just pick five, six characters and run license based on that. Walk through what happens to me."

> "Having a small group isn't bad, but I think we should have a pool of characters that we are learning. And rather than just hard selecting the small group of Kana, we could have a likelihood for the Kana just to turn up in the next question. And how well we know that Kana will determine what type of question it is more likely to turn up as, where the Auto mode has chosen for us, because we have so many that we know very well already   And the likelihood of a Canada to turn up is based on a probably a formula which takes into account how long ago it has turned up, if it's been like a week since we've even seen it, maybe we just want to pop it up, say that we've done it, and then maybe put away this for, you know, reading, writing, listening, every type of category of learning.  the likelihood should also take into account how well we understand it. If we do just completely understand something, make it less likely to turn up. Think about this, propose a formula and maybe add some logic for just bringing up characters that you think we may just want to bring up and that this formula may neglect and not bring up."

> "Also, we want to take into account that this learning based on likelihood could potentially make it so that lessons just have lots of random canons, which could be good if you do actually if we have like a big base of canons that we don't understand.  But at the same time, just having random can turn up the whole time may not be the most effective way to learn. For instance, you might just if you don't understand something you'd want to see it, answer the question and then it maybe answer one or two other ones and then bring it up again. You want to like see it quite soon afterwards, especially if you don't actually understand it that well. But maybe this process might automatically come up with the probability way of doing things that we are suggesting."

> "I like everything you're suggesting. Turn this to a story."

("canons"/"Canada" = kana; voice typing.)

Done looks like:
- Auto no longer locks a lesson to the same 8 kana. Over a lesson it touches more of your kana, drawn from **everything you've started**, weak and long-unseen ones most.
- A kana you don't know well comes back **within a few questions**, then less often as it sticks (it doesn't vanish into a big random pool).
- Kana you know very well rarely come up, but come back after a long gap (about a week+), and anything you haven't seen at all for 7 days gets a quick check-up.
- Each question's type follows how well you know that kana in that skill (Writing weak → drawing questions).
- New kana come in sooner than today (the bottleneck was needing 80% in **all six** skills).

## Scope

**May change:**
- `lesson/SessionBuilder.kt` (`autoPool`, `Lesson`, `mixed()`, `pickWeak`, `likelihood`, `single()`), `lesson/LessonFocus.kt` (becomes or feeds the working set + learning steps), a new `lesson/CardPicker.kt` (or similar) for the formula, `Tuning.kt` (every new number)
- `ui/lesson/LessonViewModel.kt` (pool no longer fixed at start for Auto Mixed; the "N kana" counter/summary if it lists the pool)
- `data/Progress.kt` only for the mix-ups field (see Design §3.4)
- Tests, golden snapshot, docs (`CLAUDE.md`, glossary, `decisions.md`, `add-exercise` skill)

**Must not change:**
- Saved progress format, except one new field with a default for mix-ups, plus a load-old-file test (S-017: the owner must not lose progress). Per-skill `lastPracticed` already exists in `SkillStat`; no other new saved data is needed.
- Scoring (`MasteryEngine`): this story changes **what is asked**, not how answers score.
- Stages mode, custom lessons with picked types (S-020) and Choose-kana lessons keep their behaviour, except as open question 1 says. Code layout: Design §4 (split `SessionBuilder` into `CardWeights`, `WorkingSet`, `QuestionPicker`, `ExerciseFactory`).
- Drawing marking, signing key, `applicationId`, rising `versionCode`.

## Context (how Auto works today, v0.1.25, 2026-12-16)

- **Key finding:** Auto picks a **fixed group once per lesson** and only changes it between lessons. `LessonViewModel` (line ~41) calls `builder.autoPool(SessionBuilder.poolSizeFor(options.length))`: 8 kana for 10/20/30-question lessons, 10 for 50 (`Tuning.IN_PROGRESS = 8`, `MAX_POOL = 10`).
- `SessionBuilder.autoPool(size)`:
  1. *learning* = started kana with `overallFor < KNOWN (0.8)`, weakest first, `take(size + 1)`.
  2. *fresh* = next new kana in table order that are `unlocked` (base kana ≥ `UNLOCK` 0.6), `take((size − learning).coerceIn(0, MAX_NEW 3 / MAX_NEW_LONG 5))`.
  3. If still short, top up with known kana (*review*), weakest first.
- From scratch: lesson 1 = あいう; 2 = +えおか; 3 = +きく; from lesson 4 the same 8 until one passes 80%.
- **Why it feels stuck:** "known" = weighted average of **all six skills** (Reading 2, Recall 2, Typing 1.5, Listening 1, Tracing 0.5, Writing 1.5; `Skill.weight`). One skill needs ~5 rights in a row from 0 to pass 80% (S-024 worked example 0→20→40→58→73→84). So ~25 right answers per kana; at 2–3 questions per kana per 20-question lesson, that's roughly 8–10 lessons before the first kana graduates, and the weakest skill (usually Writing) sets the pace.
- **Within a lesson** (`Lesson.mixed()`): slot % 5 → Pairs (kana under `CHOICE_UNTIL` only), slot % 7 → word (every 14th a long run of 8), slot % 3 == 2 → drawing (traced until Tracing ≥ `GHOST_UNTIL` 0.5), else `pickWeak` → `single()` picks the skill by `(1.05 − score) × weight` among unlocked skills (S-025: no Reading/Recall past 60%).
- `likelihood(k) = (1.1 − overallFor) × focus.boost × staleness` (staleness ×1.5 after 3+ days, `MasteryEngine.staleness`). Used by `pickWeak` and reading runs (`runToken`).
- `LessonFocus`: a missed kana is due again 2–4 questions later (`REASK_GAP`), boosted ×4 (`MISSED_BOOST`) until right twice (`RIGHTS_TO_CLEAR`), re-asks ≥ 3 apart (`REASK_SPACING`). Only reacts to **wrong** answers. Not saved.
- `SkillStat` has `score`, `attempts`, `correct`, `lastPracticed`, `streak`, `misses`, `lapses` (S-024). `lapses` counts falls from ≥ 80%.
- Lessons are built one question at a time (`Lesson.next()`), so the working set can change mid-lesson without UI changes. `Lesson.intros` are built up front from the pool: new kana that join mid-lesson need their "New kana!" card inserted when they join (look at how `LessonViewModel` appends questions).
- Golden snapshot (`GoldenBehaviourTest`, `app/src/test/resources/golden/lessons.txt`) plays lessons as if every answer is right; it will change a lot. Regenerate with `-Pgolden.update=true` and describe the diff.

## Design (agreed with the owner 2026-12-16)

### 1. Cards and the likelihood formula

A **card** is one kana in one skill (`か · Writing`). Every started kana has a card for each skill it has (combinations have no drawing skills; no Listening cards without a voice). Past `CHOICE_UNTIL` (60%) a kana has no Reading/Recall cards; its Typing/Writing cards credit those skills (S-025, already built).

```
w(card) = (1.1 − s)² × focus  +  OVERDUE_WEIGHT × max(0, t / rest(s) − 1)      capped at W_MAX

rest(s) = REST_BASE ^ s  days
```

- `s` = the card's skill score; `t` = days since that skill of that kana was last asked (`SkillStat.lastPracticed`); `focus` = in-lesson boost (×4 after a miss, as now).
- Starting numbers (`Tuning`): `REST_BASE = 15` (s 0 → 1 day, 0.5 → 3.9, 0.8 → 8.7, 0.9 → 11.4, 1.0 → 15 days), `OVERDUE_WEIGHT = 0.5`, `W_MAX = 2`, exponent `WEAKNESS_POWER = 2`.
- Squared weakness so 40 known kana don't drown out the ones being learned; the overdue term is 0 until a card has rested longer than its score earns, then grows with time.

Worked examples (make these a table-driven test; arithmetic checked):

| Card | s | t (days) | rest | w |
|---|---|---|---|---|
| new-ish | 0.2 | 0 | 1.7 | 0.81 |
| learning | 0.5 | 1 | 3.9 | 0.36 |
| known | 0.9 | 1 | 11.4 | 0.04 |
| known, left a month | 0.9 | 30 | 11.4 | 0.04 + 0.5 × 1.62 = **0.85** |
| mastered | 1.0 | 7 | 15 | 0.01 |
| mastered, left 45 days | 1.0 | 45 | 15 | 0.01 + 0.5 × 2 = **1.01** |
| known, missed this lesson | 0.9 | 0 | 11.4 | 0.04 × 4 = 0.16 (plus learning steps, §2) |

A kana's weight (for the working set, Pairs, runs) = the sum of its cards' weights. This replaces `likelihood()`/`staleness` (the overdue term does staleness's job); reading runs (`runToken`) switch to the kana weight too.

### 2. Working set + learning steps (so weak kana come back soon)

Pure likelihood spreads thin: with 30 weak kana of similar weight, each comes back about every 30 questions. So:

- **Working set** of `WORKING_SET = 5` kana per lesson. About `1 − OUTSIDE_SHARE` (80%) of questions come from it, so each member comes up every few questions.
- **Joining:** when the set has room, the next kana is drawn by kana weight from the **whole started pool** (+ new kana, §3.6). The set starts empty and fills from the pool at the lesson start.
- **Leaving:** a kana leaves once settled: `RIGHTS_TO_SETTLE = 2` right in a row this lesson at its learning-step gaps. Its place goes to the next draw. A 20-question lesson should touch ~10–12 kana (measure it, §Checklist).
- **Learning steps:** a new kana, or any kana answered wrong, comes back after `LEARNING_STEPS = [2, 4, 8]` questions (± 1 jitter); a wrong answer restarts its steps. This generalises `LessonFocus` (today: wrong → back in 2–4 until right twice) to new and shaky kana too. Keep "never the same kana twice in a row" and the re-ask spacing guard.
- **Outside the set:** `OUTSIDE_SHARE = 0.2` of questions pick a card from the whole pool by `w` (check-ups, overdue known kana), so review keeps flowing without breaking the rhythm.
- **Inside the set,** which card (so which question type) is drawn by card `w` among that kana's cards; drawing still has its own slot rhythm (§3.7).

Example rhythm the owner agreed to: `あ(new) · か · あ · き · か · あ · く(missed) · き · く · あ · け · く · か (settled → こ joins) · …`

### 3. Rules for things the formula would miss

1. **Weekly check-up:** a kana not asked in **any** skill for `CHECKUP_DAYS = 7` gets one quick question (its weakest card) early in the next lesson, at most `MAX_CHECKUPS = 2` per lesson. Right → its cards rest (lastPracticed updates); wrong → it joins the working set with learning steps.
2. **Never-tried skill:** a kana ≥ `CHOICE_UNTIL` with a skill never attempted (`attempts == 0`, e.g. never drawn from memory, never heard) gets that card asked once (priority like a check-up).
3. **Recent slip:** a kana whose skill lapsed (fell from ≥ 80%) gets ×`LAPSE_BOOST = 2` on its weight for the next `LAPSE_LESSONS = 2` lessons. Needs "when did it lapse": use the lapsed skill's `lastPracticed` + `lapses` change, or store a timestamp (open question 2).
4. **Mix-ups:** when a choice answer picks the wrong kana (さ when it was ち), record the pair; both get a boost for a while and are offered as each other's options (`SessionBuilder.options`). Needs one new saved field with a default (e.g. `KanaProgress.confusedWith: Map<String, Int>`), plus a load-old-file test.
5. **Lucky dip:** `LUCKY_DIP = 0.1` of questions pick any started kana uniformly (a floor so nothing is ever unreachable).
6. **New kana:** a new kana joins (shown with its "New kana!" card first) when **fewer than `IN_PROGRESS` = 8 kana are under `CHOICE_UNTIL` (60%)** (today: under 80% in all six skills). Not when more than `MAX_OVERDUE_FOR_NEW = 10` cards are overdue (`t > rest`), so new kana don't pile on while old ones slip. Still at most `MAX_NEW` 3 per lesson (5 in 50). Unlock rule for が/きゃ unchanged.
7. **Fixed slots stay as a safety net:** drawing at least 1 in 5 and at most 1 in 3 questions (`DRAW_MIN_EVERY = 5`, `DRAW_MAX_EVERY = 3`), Pairs every 5th from set/pool kana under 60%, word every 7th, long run every 14th (both from working set + pool weights).

All numbers above live in `Tuning.kt`, one line each with a comment (the owner's rule).

### 4. Code structure: a proper question picker

The owner (2026-12-16): "is this a question picker generator thing? Is this like a good made object in the programming language we are using?" Today `SessionBuilder` (~300 lines) does four jobs in one class: choosing kana (`autoPool`, `pickWeak`), choosing the question type (`single`, slots in `Lesson.mixed`), building the `Exercise` with options (`options`, `pairs`, `word`, `longRun`), and reading runs (`runPool`, `runToken`). This story would roughly double it, so split it into small Kotlin pieces, each unit-tested on its own:

- `lesson/Card.kt`: `data class Card(val kana: Kana, val skill: Skill)` and **`CardWeights`**, pure functions with no state: `weight(card, stat, now, focus)`, `rest(s)`, `kanaWeight(...)`. The worked-example table tests this directly.
- `lesson/WorkingSet.kt`: **`WorkingSet`**, the in-lesson state (members, learning steps, settling, re-ask spacing). It replaces `LessonFocus`, with `onAnswer(kana, correct)` and `nextDue(question)`. It isn't saved.
- `lesson/QuestionPicker.kt`: **`QuestionPicker`**, which decides *which card comes next*. It combines the slot rhythm (drawing/Pairs/word/run), the working set, the outside share, check-ups, the lucky dip and new-kana joining. It returns a `Card` or a slot kind, never UI. It takes a `Random` and a clock, so tests are repeatable.
- `lesson/ExerciseFactory.kt`: **`ExerciseFactory`**, which turns a card or slot into an `Exercise` (`options`, `pairs`, `word`, `longRun`, the ghost rule), moved out of `SessionBuilder` unchanged.
- `SessionBuilder` stays as the thin entry point that the view model and tests already use (`lesson()`, `customLesson()`, `build()`, `stageExercise()`, `runPool()`/`runToken()`), delegating to the pieces above. Existing tests keep compiling.
- Kotlin style: data classes for values, pure functions for maths, one small stateful class per lesson behind a plain `next()`, and no Android types in `lesson/`, so it all runs in fast JVM tests. Do the move-only refactor (ExerciseFactory) as its **own commit first**, with the golden snapshot unchanged, then the new behaviour.

### 5. Where it applies

- Auto practice, Mixed style: fully.
- Choose-kana (picked rows), Mixed: same working set + steps, but the pool is only the chosen kana (no new kana beyond them, as today).
- Stages, custom lessons with picked types, reading runs: see open question 1.

## Open questions (each with a recommendation)

1. **Reading runs and custom lessons:** use the new kana weight (§1) for picking there too? *Recommendation:* yes for reading runs (replace `likelihood` so there's one formula); custom lessons pick kana by the same weight but keep their own type choice; Stages unchanged. (answer 2026-12-16: "Yes, one formula", as recommended)
2. **Recent-slip rule (§3.3)** needs to know when a lapse happened. Store a `lastLapse` timestamp per skill (new field, default 0), or approximate from `lastPracticed`? *Recommendation:* store it; it's one defaulted field and the load-old-file test covers it together with mix-ups. (answer 2026-12-16: "Store lastLapse", as recommended)

Everything else was agreed by the owner ("I like everything you're suggesting", 2026-12-16): the formula and numbers, the six rules, the working set and learning steps, ~20% outside the set, 7-day check-ups, mix-ups with a new saved field.

## Decisions

- 2026-12-16: Owner agreed the whole design above (likelihood per kana × skill, overdue term, working set of ~5 that rotates, learning steps 2/4/8, check-ups, never-tried skills, slips, mix-ups, lucky dip, new kana when < 8 are under 60%, fixed slots as safety net). Why: Auto felt like "pick five, six characters" on repeat; the owner wants the whole pool in play, but weak kana seen again "quite soon afterwards".

## Checklist

- [x] Ask the two open questions (with recommendations); record answers
- [x] Refactor first, behaviour unchanged (Design §4): move exercise building into `ExerciseFactory`; golden snapshot **unchanged**; own commit
- [x] `Tuning.kt`: every number in Design (REST_BASE, OVERDUE_WEIGHT, W_MAX, WEAKNESS_POWER, WORKING_SET, RIGHTS_TO_SETTLE, LEARNING_STEPS, OUTSIDE_SHARE, CHECKUP_DAYS, MAX_CHECKUPS, LAPSE_BOOST, LAPSE_LESSONS, LUCKY_DIP, MAX_OVERDUE_FOR_NEW, DRAW_MIN_EVERY/MAX_EVERY), each with a comment
- [x] Card weight formula as a pure function (e.g. `lesson/CardPicker.kt`) + table-driven test from the worked examples (`./gradlew testDebugUnitTest`)
- [x] Working set + learning steps (rework `LessonFocus`); tests with a seeded `Random`: a missed kana is back within 2–3 questions, then 4, then 8; a settled kana leaves and another joins; never the same kana twice running
- [x] Rules §3.1–3.7, each with a unit test (check-up after 7 days; never-tried Writing card asked once; slip boost; mix-up pair offered as options; lucky dip reaches a known kana; new kana gating by under-60% count and overdue count; drawing between 1-in-5 and 1-in-3)
- [x] New saved fields (mix-ups, maybe lastLapse) with defaults + load-old-file test (copy the S-024 v1-file test in `MasteryEngineTest`)
- [x] **Simulation test** (JVM, < 30 s): a simple simulated learner (right with probability ≈ its score + 0.2) plays ~30 Auto lessons of 20 from scratch. Report and assert loosely: kana started after 10 and 30 lessons (should beat today's, measure today's first), distinct kana per lesson (~10–12), median gap between repeats of a weak kana (≤ 4), review share of questions on kana ≥ 80% (≈ 15–30%). Write the numbers in the context log
- [x] `CustomLessonsTest`, `LearningLogicTest`, `ReadingRunTest`, `QuestionsByMasteryTest` updated where behaviour intentionally changed; golden snapshot regenerated, diff **reviewed and described** in the PR
- [x] Emulator (`emulator-test` skill, keep runs short: 1–2 lessons of 20, seed progress with `run-as` rather than playing for ages): a lesson with seeded progress (some kana known, some weak, one not seen for 10 days) shows the check-up early, the weak kana coming back within a few questions, and new kana joining; default and large text sizes (font scale 1.3, density 480) if any UI changed
- [x] Docs: `CLAUDE.md` (`lesson/` bullet: how Auto picks), glossary (card, working set, learning steps, check-up, rest), `decisions.md`, `add-exercise` skill (new skills get cards), S-010 story (note that kana spacing is done here)
- [x] Ship with the `ship-release` skill (branch, PR, preview APK)
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "merge in. I want everything pushed and to see everything in the apk" (2026-12-16)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written from a conversation with the owner (quoted in Goal) right after v0.1.25. Grounded in `SessionBuilder` (`autoPool`, `Lesson.mixed`, `pickWeak`, `likelihood`, `single`), `LessonFocus`, `LessonViewModel` (pool chosen once at lesson start), `Tuning.kt`, `Progress.kt` (`SkillStat` already has per-skill `lastPracticed`, `streak`, `lapses`). Worked-example arithmetic checked (rest = 15^s; e.g. 15^0.9 = 11.44). The ~20–25% review share and "10–12 kana per lesson" are estimates: the simulation test must measure them.
- 2026-12-16 (build): Owner picked the recommended answers to both open questions. Built on `feat/likelihood-auto` in two commits: `refactor(lesson)` (ExerciseFactory, golden unchanged) then the behaviour.
  - Code: `lesson/Card.kt` (`Card`, `CardWeights`), `lesson/WorkingSet.kt`, `lesson/QuestionPicker.kt` (`Pick` = Single card / Pairs / Word / LongRun), `ExerciseFactory`; `SessionBuilder.autoLesson`/`autoCandidates`/`buildAuto`; `Lesson.next()` slips a "New kana!" card in front of a kana that joins mid-lesson (so `total` can grow). `LessonFocus` stays for Stages, custom lessons and runs. Saved data: `SkillStat.lastLapse`, `KanaProgress.mixUps` (char → time), both defaulted; test loads a v0.1.25 file.
  - Choices a later session might question: slip boost lasts `LAPSE_DAYS = 2` days (we don't count lessons); mix-ups are recorded from choice questions only (not Pairs); the new-kana overdue gate counts only overdue **known** (≥ 80%) cards, because weak cards go "overdue" after a day and blocked new kana for any learner still learning; check-ups go before due working-set kana (otherwise due kana starved them); the first drawing can come at question 3 and comes by question 5; Stages keeps its old rule and the 3-day stale boost (`stagesLikelihood`), so its golden lines are unchanged; the working set has no global re-ask spacing guard (gaps are at least 2 and never the same kana twice running instead).
  - Simulation (`AutoSimulationTest`, 3 seeds, 20-question lessons every 12 h; before = v0.1.25 code, same test):
    | Learner | Before | After |
    |---|---|---|
    | slow (right ≈ score + 0.2): kana started after 10 / 30 lessons | 8 / 8 | 8 / 12 |
    | quick (score + 0.4): kana started after 10 / 30 | 8 / 13 | 10 / 20 |
    | quick: distinct kana per lesson | 7.8 | 10.5 |
    | established (46 kana, ⅓ known, ⅓ half, ⅓ weak): distinct kana per lesson | 8.9 | 15.6 |
    | established: share of one-kana questions on kana ≥ 80% | 0% | 10% |
    | median questions until a weak kana is asked again | 2–3 | 3 |
    The slow learner barely gets past 60% in any skill with this scoring, so the 60% gate (not Auto) is its limit. Established learners touch more than the estimated 10–12 kana because Pairs (5 kana), words and long runs (8) count too.
  - Golden snapshot: grids, items, auto pools and every Stages line unchanged; chosen-kana Mixed sessions changed (working set + steps), and a new `autolesson` section shows Auto lessons for each learner.
  - Scope: besides the listed files, `ui/lesson/Exercises.kt` (`ChoiceExercise` reports a wrong pick as a mix-up) and `ui/lesson/LessonScreen.kt` (passes that on; the summary lists only kana asked in Auto lessons, since the pool is now every started kana).
  - Emulator (1 bot lesson of 20, seeded: あ–こ at 90% (う last seen 10 days ago), さ row at 30%): 3 "New kana!" cards (た ち つ, since only 5 kana were under 60%); う came up as question 2 (check-up); the bot's typo sent it into the working set and it came back at questions 4 and 7; the summary listed the 12 kana asked. No layout changed, so no large-font pass.
- 2026-12-16: Owner signed off ("merge in. I want everything pushed and to see everything in the apk") and asked to merge without waiting for a preview; merged after the PR checks passed, together with `chore/one-release` (one release kept on the Releases page).
- 2026-12-16 (follow-up, `feat/slower-new-kana`): Owner: "I feel like we should be able to write and recall words somewhat before we say yup and bring on the next character. Make introducing new characters slightly, very slightly slower." A kana now also counts as in progress until Recall ≥ 40% and Tracing ≥ 20% (`Tuning.NEW_NEEDS`). Simulation (30 lessons, after 10 / 30): quick learner 10 / 21 → 10 / 18, slow 8 / 13 → 8 / 11. Tried and rejected as too slow: Recall + Writing from memory at 15–40% (quick → 13–16), Recall + Tracing at 40% (→ 16). Golden: one learner's Auto lesson introduces 1 new kana instead of 2.
- 2026-12-22 (`feat/in-progress-5`): Owner: "I think we are learning 8 new chars at a time now no? ... can we decrease this again to was it 5?" — yes, it was `TARGET_POOL = 5` until the 2026-12-16 bump. Reverted `Tuning.IN_PROGRESS` 8 → 5 (one number). New kana still come in; simulation (after 10 / 30 lessons): quick learner 8 / ~14 (was 10 / ~18 at 8), slow 5 / ~8. Updated the golden snapshot (`-Pgolden.update=true`; same exercise vocabulary, tighter working-set ordering, 67 intro markers) and the AutoSimulation / LikelihoodAuto "fewer than 8" assertions to 5. Full unit suite + lint green (13 pre-existing lint findings, no new).

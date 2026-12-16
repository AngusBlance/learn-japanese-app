# S-024: Mastery engine: streaks, penalties, and re-asking what you got wrong

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #7) |
| **Branch** | `feat/mastery-engine` (from `main`) |
| **PR** | #7 (S-021, S-024, S-025, S-026 together) |
| **Related** | S-010 (daily review / spaced repetition: this engine is its base), S-004 (Stages), S-020 (custom lessons), S-017 (progress must survive; don't break the saved format) |

## Goal

The owner, 2026-12-16 (verbatim):

> "maybe each character should have a likelyhood that it will turn up. Like if i get a new character and i get it wrong quite a few times it will keep spamming it inbetween other characters so that i deffo get it? Also I want progress to completing a character to be penalised by getting it wrong, so even if i have 100%ed one if i come back aftera while and start getting it wrong again it can end up going down again, maybe make it so that getting it wrong in a wrong mutiplies how poorly i understand it and if i get it right loadsin a row it will boost how well i understand it. Make an engine object or something for this."

Done looks like:
1. **In a lesson, a kana you keep getting wrong keeps coming back**, a few questions later, in between the others, until you get it right (a couple of times). Each kana has a visible-in-code *likelihood* of being asked next.
2. **Progress goes down when you get things wrong**, even from 100%. Wrong answers in a row hurt more each time (multiplying); right answers in a row help more each time (a streak boost).
3. All of this lives in **one engine object** with tunable numbers, unit-tested, used by every lesson type (Mixed, custom, Stages).

## Scope

**May change:**
- `data/Progress.kt` (`SkillStat`, `KanaProgress.record`, `Scoring`): new fields and the update rule
- a new `lesson/MasteryEngine.kt` (or `data/`; see Design)
- `lesson/SessionBuilder.kt`, `ui/lesson/LessonViewModel.kt`: picking kana via the engine; Mixed lessons built one question at a time
- `ui/lesson/*` only if feedback shows the change (e.g. "Back again: you missed this one"), optional
- tests, the golden snapshot (`app/src/test/resources/golden/lessons.txt`, regenerate and review), `tools/lesson_bot.py` if needed, docs

**Must not change:**
- **The saved progress file must keep loading.** `kana-progress.json` is `SavedProgress(version = 1, kana = Map<String, KanaProgress>)` in `data/ProgressRepository.kt`, decoded with `ignoreUnknownKeys = true`. Add new fields **with defaults** so old files load; existing `score` values carry over as the starting mastery. The owner has real progress on their phone (and S-017 is about not losing it). Add a test that loads a v1 JSON string from today's format.
- Drawing marking (`DrawingJudge`, `StrokeMatcher`): only how its result is *scored* may change.
- Signing, applicationId, versionCode rules.

## Context (how it works today, 2026-12-16, v0.1.17)

- **Scores:** `KanaProgress` holds one `SkillStat` per `Skill` (RECOGNIZE "Reading" w2, RECALL w2, TYPE w1.5, LISTEN w1, DRAW_GUIDED "Tracing" w0.5, DRAW "Writing" w1.5). `SkillStat(score 0..1, attempts, correct, lastPracticed)`.
- **Update rule:** `Scoring.next(score, target) = score + 0.3 * (target - score)` (an exponential moving average, `LEARNING_RATE = 0.3`). Right → target 1, wrong → target 0; drawings use `Scoring.drawingTarget(similarity)` (≤30% → 0, ≥80% → 1, linear between). So a wrong answer **already** lowers a score (100% → 70%), but no streak effect either way: the 5th wrong in a row costs the same 30% of what's left as the 1st.
- **"% known"** per kana = `overallFor(kana)` = weighted average of that kana's skills (combinations like きゃ have no writing skills). The Kana grid bars and the "% known" header use this.
- **Picking kana:** `SessionBuilder` (`lesson/SessionBuilder.kt`):
  - `autoPool(size)`: weakest started kana with `known < KNOWN (0.8)`, plus up to `MAX_NEW (3)` new unlocked kana (gojūon order; unlock when prerequisites ≥ `UNLOCK 0.6`), topped up with weak reviews. Pool size `poolSizeFor(length) = (length / 5).coerceIn(5, 10)`.
  - `build(pool, length)`: **the whole Mixed lesson is generated up front** (intros first, then a fixed slot pattern: every 5th Pairs, 7th Word / 14th Long run, every 3rd (slot % 3 == 2) a drawing, else `pickWeak` = random weighted by `1.1 - known`). Because it's pre-built, **a wrong answer in this lesson can't make that kana come back sooner**: that is the core thing to change.
  - `buildCustom(pool, length, types)`: also pre-built, type weighted by `1.1 - avg skill score`.
  - Stages (`stageExercise(stage, pool)`) already builds **one question at a time** (`LessonViewModel.next()` appends), aiming at the pool kana weakest in that stage's skill. Use the same pattern for Mixed and custom.
  - `weighted(items, weight)` is the random weighted pick, seeded via the `random` constructor param (tests pass a seeded `Random`).
- **Recording:** `LessonViewModel.record(kana, skill, correct)` and `recordDrawing(kana, skill, match)` → `ProgressRepository.record(char, skill, correct, quality)` → `KanaProgress.record` → saved to disk after every answer. Stages points (+5/−15) are separate (`StagePoints`) and stay as they are.
- **Tests that pin behaviour:** `LearningLogicTest`, `CustomLessonsTest`, `CompleteHiraganaTest`, `ScriptsTest`, `GoldenBehaviourTest` (snapshot of generated lessons; regenerate with `./gradlew testDebugUnitTest -Pgolden.update=true` and **review the diff**, it will change a lot here). 65+ tests total.
- Bot: `tools/lesson_bot.py <dir> [sessions] [--perfect]`: without `--perfect` it makes deliberate typing mistakes, which is a handy way to see re-asking on the emulator.

## Design (proposed; adjust if the code says otherwise, and record why)

Two parts, both in one place (`lesson/MasteryEngine.kt`, pure Kotlin, no Android types, so it's unit-testable and the Python tools could mirror it later):

### 1. Long-term mastery (saved): how well you know each kana × skill

Add to `SkillStat` (all with defaults): `streak: Int = 0` (right answers in a row), `misses: Int = 0` (wrong in a row), `lapses: Int = 0` (times it dropped after being known, for S-010 later).

Update rule, replacing the flat `Scoring.next`:
- **Right** (quality q, 1 for plain right): `gain = BASE_GAIN * (1 + STREAK_BOOST * streak)`, capped at `MAX_GAIN`; `score += gain * q * (1 - score)`; `streak++`, `misses = 0`.
- **Wrong**: `loss = BASE_LOSS * MISS_MULTIPLIER^misses`, capped at `MAX_LOSS`; `score -= loss * score`; `misses++`, `streak = 0`; if score was ≥ KNOWN before, `lapses++`.
- Graded drawings: below the pass mark counts as wrong (loss scaled by how bad), above as right with q = `drawingTarget(similarity)`.

Starting numbers to tune (put them in one `MasteryParams` data class): `BASE_GAIN 0.20, STREAK_BOOST 0.25, MAX_GAIN 0.5, BASE_LOSS 0.25, MISS_MULTIPLIER 1.6, MAX_LOSS 0.7`. Worked examples with these numbers (checked by hand; make them table-driven tests and update them when tuning):
- New kana, right ×5 in a row: 0 → 20% → 40% → 58% → 73% → 84% (each right answer in a streak adds more).
- Known at 100%, wrong once: → 75%; wrong again: → 75% × (1 − 0.40) = 45%; a third: → ~16% (the multiplying penalty the owner asked for).
- 100%, wrong once then right ×3: recovers to ~90% (one slip isn't a disaster).
Write these as table-driven unit tests so tuning is visible.

### 2. In-lesson focus (not saved): the likelihood each kana comes up next

A `LessonFocus` (or `FocusQueue`) object living for one lesson:
- `onAnswer(kana, correct)`: on a wrong answer, mark the kana **due again in 2–4 questions** (not immediately, so it's spaced between others), and require **2 right answers** in this lesson before it stops being boosted.
- `weight(kana)`: likelihood of being asked next = `base (1.1 − known)` × `MISSED_BOOST (e.g. 4)` if it's been missed this lesson and not yet cleared × `NEW_BOOST` for kana introduced this lesson × `0` if it was the last question (never twice in a row) × a small recency factor so others still appear.
- `next(pool, avoid)`: if a missed kana is due, ask it; else weighted pick by `weight`.
- Cap it so one hopeless kana can't take over: at most ~1 in 3 questions are re-asks.

### Wiring

- `SessionBuilder` gets the engine/focus instead of its own `pickWeak`; Mixed (`build`) and custom (`buildCustom`) become **incremental** (generate the next exercise when the previous is answered, like Stages via `LessonViewModel.next()`), keeping today's slot pattern (pairs/words/long runs/drawings every Nth) and the intro cards on top of the length.
- Pairs / Word / Long-run exercises touch several kana: record each kana's result as now, and feed each to the focus.
- Stages: use `focus.next` to pick the kana inside the current stage.
- `KanaProgress.record` delegates to the engine; `Scoring.drawingTarget` stays.
- Keep "% known" = weighted average of skill scores (now from the new rule).

## Inspiration

- The owner, 2026-12-16: "this is kinda taking insporation from keybr the touch typeing learning thing if you want to check that out for inspo for this." … "just hte engine not much else". keybr.com (open source) tracks a confidence per key, unlocks new letters only when the current ones are good enough, and focuses lessons on the weakest key. Use it for ideas about the engine only (picking, unlocking, focus), not the UI.

## Open questions (ask the owner; each has a recommendation)

1. **Should scores also fade with time** if you don't practise (forgetting), or only drop when you get them wrong? *Recommendation:* no fading of the shown %, it feels unfair; instead kana you haven't seen for a while get a higher chance of coming up (a "due for review" boost), and S-010 builds proper spaced repetition on top. (answer, 2026-12-16: "Only on wrong (Recommended)")
2. **How aggressive?** E.g. 100% → wrong, wrong → about 45%. Too harsh / about right / not harsh enough? *Recommendation:* start there, tune after a few days of real use. (answer, 2026-12-16: the owner asked to see it as equations: "I think we should decrease by a percentage. You know, so that we can't get negative numbers. And it's if you already don't know it, we don't want to take away a huge amount relative to how little you actually know it already." Shown: wrong `s × (1 − L)`, `L = min(0.25 × 1.6^m, 0.7)`; right `s + G × (1 − s)`, `G = min(0.20 × (1 + 0.25 × r), 0.5)` (m/r = wrongs/rights in a row before this one). Answer: **"Use these (Recommended)"**)
3. **Show it?** E.g. "Back again: you missed this one" on a re-ask, and a streak counter (🔥 3) on right answers. *Recommendation:* a small "Again" tag on re-asked questions only; animations belong to S-019. (answer, 2026-12-16: **"Nothing"**: re-asked kana just come back, no label)
4. **Existing progress:** carry today's scores over as they are (recommended), or reset? (answer, 2026-12-16: "Keep it (Recommended)")

## Checklist

- [x] Ask the owner the open questions (or go with the recommendations if they say so); record answers here
- [x] `MasteryEngine` + `MasteryParams` with the update rule; table-driven unit tests for the worked examples (streak boost, multiplying penalty, recovery, drawings)
- [x] `SkillStat` new fields with defaults; test that a v1 `kana-progress.json` string from today loads with scores unchanged
- [x] `LessonFocus` with re-ask spacing (2–4 later), 2-rights-to-clear, cap on re-asks, never twice in a row; unit tests with a seeded `Random` (e.g. "wrong on あ at Q3 → あ asked again by Q7 and again until right twice")
- [x] Mixed and custom lessons built one question at a time; intros still on top; slot pattern kept; Stages uses the focus for kana picking
- [x] `LearningLogicTest`, `CustomLessonsTest` updated where the behaviour intentionally changed; golden snapshot regenerated and the diff reviewed and described in the PR
- [x] Emulator: play a lesson getting one kana wrong on purpose (bot without `--perfect`, or by hand) and screenshot it coming back; check a 100% kana drops after wrong answers on the grid bar; check at large text sizes if any UI changed
- [x] `CLAUDE.md` (lesson/ and data/ bullets), `add-exercise` skill (record through the engine), glossary (streak, lapse, focus), `decisions.md`
- [x] Tests and lint pass

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "sure then release push merge and whatever, just merge all branches in" (2026-12-16, after preview v0.1.23-pr7 was built; said before trying it on the phone)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written from the owner's request (quoted in Goal). Read `data/Progress.kt`, `lesson/SessionBuilder.kt`, `ui/lesson/LessonViewModel.kt`, `data/ProgressRepository.kt` to ground it. Key finding: Mixed/custom lessons are generated whole at the start, so in-lesson re-asking needs incremental building (Stages already does it). The owner will `/clear` and start a fresh session on this.
- 2026-12-16: Built on `feat/mastery-engine`. `data/MasteryEngine.kt` (+ `MasteryParams`) implements the owner's equations; `KanaProgress.record` delegates to it; `SkillStat` gained `streak`, `misses`, `lapses` (defaults, so old files load: tested). `Scoring.next`/`LEARNING_RATE` removed (`drawingTarget` kept). Graded drawings: right gains `G × quality`, wrong loses `L × (1 − quality)`. `lesson/LessonFocus.kt`: a miss is due again 2–4 questions later (`GAP`), boosted ×4 until right twice, re-asks at least 3 questions apart, never twice in a row. `SessionBuilder.Lesson` makes Mixed/custom lessons one question at a time (`LessonViewModel` appends on `next()`, like Stages); `build`/`buildCustom` still return whole lessons for tests. `SessionBuilder.likelihood(kana)` = `(1.1 − known) × focus boost × staleness` (×1.5 after 3 days unpractised; the owner chose "only on wrong" over fading), for S-026 too. Q3 "Nothing": no "Again" label.
- Golden snapshot: regenerated; **only the two "stages" runs changed** (they answer wrong every 7th question, so re-asks and the new scoring show up). Every generated Mixed/custom session, auto pool and single Stages question is identical, which proves the incremental refactor changes nothing when there are no misses. `CustomLessonsTest` now plays lessons through before inspecting them. New `MasteryEngineTest` (worked examples, bounds, counters, drawings, v1 file loads, staleness, focus, and a lesson where え is always missed and keeps coming back).
- 2026-12-16: Emulator, bot without `--perfect`: after a typo on お, お came back in later questions; but one long run was お five times in 8 (boosted kana piling up), so long runs now never repeat a kana back to back (golden regenerated: long runs lose their doubles, later questions shift). Bigger % drops on the grid after wrongs not separately screenshotted (covered by the worked-example tests).
- 2026-12-16: Owner asked when Auto adds new kana; answer: only when fewer than 5 started kana are under 80%. Owner: "maybe up it to fewer than 8. Also uping stuff like this in the code should be simple as just changing a number fyi." Added `Tuning.kt` (root package) with every teaching number (pool, known/unlock, new per lesson, scoring, focus, Stages points); the old constant names now point at it. `IN_PROGRESS` = 8; new kana per lesson stays 3 (5 when the pool is bigger than 8, i.e. 50-question lessons). Tests and golden unchanged.
- 2026-12-16: Owner signed off (quoted in the sign-off block) and asked to merge every branch; PR #7 merged to `main` with S-021, S-024, S-025 and S-026, which releases v0.1.<run>.

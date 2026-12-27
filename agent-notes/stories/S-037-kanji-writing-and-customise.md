# S-037: Kanji get writing practice and the Customise sheet

| | |
|---|---|
| **Platform** | Android |
| **Status** | in review: built, waiting for the owner to try it |
| **Branch** | `feat/kanji-writing` (stacked on S-036's `feat/session-change-bars`: both edit the kanji summary; merge S-036 first) |
| **PR** | - |
| **Related** | S-033 (kanji; this is its unbuilt "increment 3"), S-034 (generic study engine), S-020 + S-023 (question types, Customise sheet), S-002 + S-031 (drawing marking), S-004 (Stages), S-036 (summary bars) |

## Goal

As the learner, I want to practise kanji the way I practise kana: write them as well as read them, and choose what a lesson contains.

Owner, 2026-12-27: "Also kanji doesn't have the customize stuff that hirigana and katakana have, and it doesn't practice writing, just reading."

Done looks like:
- Kanji lessons include tracing (with the ghost guide), then drawing from memory.
- The Kanji and Radicals sections have the same settings line as kana ("Mixed · Everything · 20 questions · Customise ›").
- I can do a writing-only kanji lesson.
- Kana lessons work exactly as before.

## Scope

**May change:**
- `lesson/KanjiLesson.kt`, `lesson/StrokeMatcher.kt`, `lesson/DrawingJudge.kt`, `Tuning.kt`
- `ui/kana/` (`CharacterScreen`, `KanjiLessonScreen`, `KanjiLessonViewModel`, `LessonSettingsSheet`, `KanaScreen` only to share `SettingsLine`), `ui/lesson/DrawExercise.kt`, `Navigation.kt`, `ui/HomeScreen.kt`
- `LearnJapaneseApp.kt` (strokes, new settings), `tools/`, `assets/strokes/kanji.json` (new), tests, docs

**Must not change:**
- How kana drawings are marked (changed later by the owner, see Decisions: order and direction): `HandwritingRegressionTest`, `PerfectKanaTest` and `WrongStrokeOrderTest` stay green.
- Kana lessons: the golden snapshot (`GoldenBehaviourTest`) stays identical.
- Saved progress: same `kanji:<char>` keys, no new fields. `Skill.DRAW_GUIDED` and `Skill.DRAW` already exist, so old files load.
- The saved kana settings and what they mean.
- Readings stay playable but not tested (owner's decision, S-033 Round 2).
- Signing key, `applicationId`, rising `versionCode`.

## Context

**Today**
- `KanjiLesson` asks two choice questions: kanji → meaning (`CharMode.MEANING`, `Skill.RECOGNIZE`) and meaning → kanji (`CharMode.RECALL`, `Skill.RECALL`). `CharItem.allSkills` is those two.
- `CharacterScreen` has only an "Auto practice" button. The lesson length is secretly the kana one: `Navigation.kt` passes `app.sessionLength`.
- Writing was planned: S-033 left "Drawing/writing on the kanji side" and `kanji.json` unticked.
- Radicals are 18 of the 80 kanji and share their progress, so they get all of this too.

**Stroke data is available** (checked 2026-12-27)
- KanjiVG has all 80 kanji. A trial conversion with the functions in `tools/kanjivg_to_json.py` worked for every one: 459 strokes, about 112 KB of JSON (hiragana and katakana are about 51 KB each).
- Source: `https://raw.githubusercontent.com/KanjiVG/kanjivg/master/kanji/<5-digit hex codepoint>.svg`
- The script's `main` only takes kana scripts today. `app.strokes` only loads `Scripts.shown`.

**Marking needs work first: this is the hard part**
- `StrokeMatcher` checks stroke order only up to 7 strokes (`MAX_ORDER_STROKES`), by trying every order. **20 of the 80 kanji have 8 to 14 strokes** (語 has 14), so wrong order would pass unnoticed. Raising the limit won't work: 14 strokes have about 87 billion orders.
- The order check compares **averages** over all strokes with a fixed `ORDER_MARGIN` of 0.12. Two swapped strokes out of 14 barely move an average, so the margin must be rethought too.
- `DrawingJudge.judge` takes a `Kana` and only looks at ML Kit guesses from that kana's script. Kanji guesses would be thrown away and every drawing called "hard to read".
- Some kanji look the same as katakana (二/ニ, 口/ロ, 八/ハ, 一/ー). ML Kit may give the katakana first; that must not fail a good drawing.
- `DrawExercise` takes `Exercise.Draw` (kana), shows romaji and says "kana" in its text. So does the matcher's "This kana has N strokes".

**Settings**
- `LessonSettingsSheet` is written for kana: `Stage` holds the types and their names ("Kana → romaji").
- Kana types are saved as `lessonTypes`; `settingsSnapshot` / `restoreSettings` in `LearnJapaneseApp` carry settings in backups.

## Design

Build in this order. Parts 1 and 2 can ship without part 3.

**1. Stroke data and marking**
- `kanjivg_to_json.py` accepts `kanji` and reads its characters from `tools/kanji_table.json`; output `assets/strokes/kanji.json`. `app.strokes` loads it too.
- `StrokeMatcher`, for more than 7 strokes: find the best stroke-to-stroke match with an assignment algorithm (Hungarian) on shape + position, instead of trying every order. Up to 7 strokes keeps today's code, so kana can't change.
- Judge order by how much better the **moved strokes** fit, not the average over all strokes. Pick the margin from tests.
- `DrawingJudge`: a kanji version that accepts the target among single-character guesses, with a small table of identical-looking katakana. Stroke count, order and direction must still be right.
- The Python copy of the matcher (`ours_v2` in `tools/handwriting_bench/markers.py`) is kept in step.

**2. Writing questions**
- New `CharExercise.Draw(target, ghost)`. The prompt is the **meaning** ("day, sun"), with ▶ for the reading.
- `DrawExercise` takes plain values (prompt, reference strokes, judge) so kana and kanji share it.
- Same rules as kana: trace until Tracing reaches 50% (`Tuning.GHOST_UNTIL`), then from memory. Drawing comes at least every 5th and at most every 3rd question (`DRAW_MIN_EVERY`, `DRAW_MAX_EVERY`).
- A new kanji gets a meaning question before its first drawing.
- Drawings score through `Scoring.drawingTarget`, as kana do.
- New kanji keep unlocking on meaning + recall only, so adding writing doesn't freeze them (see question 1).

**3. Customise**
- `CharacterScreen` shows the same `SettingsLine`, opening the same sheet with kanji content:

| Setting | Kana | Kanji / Radicals |
|---|---|---|
| Style | Mixed, Stages, Reading run | Mixed, Stages (question 2) |
| Questions | 10 / 20 / 30 / 50 | same, shared `sessionLength` as today |
| Reading types | Kana → romaji, Romaji → kana, Pairs | Kanji → meaning, Meaning → kanji |
| Writing types | Trace, Draw from memory | Trace, Draw from memory |
| Typing, Listening | yes | no: readings aren't tested |

- New `CharType` enum (`MEANING`, `RECALL`, `TRACE`, `DRAW`) rather than reusing `Stage`, whose names and rules are kana ones.
- Saved separately from kana, as `charTypes` and `charStagesMode`, so writing-only kanji doesn't change kana lessons. Defaults: everything, Mixed. Both added to backup and restore.
- If only Draw is picked, always draw from memory; if Trace and Draw are, use the 50% rule (as S-020).

**Not in this story:** typing or listening to readings, kanji in the daily review, the shared study engine (S-034).

## Open questions

1. **Should writing count towards a kanji's "% known"?** It does for kana. But every kanji you've studied would drop: one at 80% / 80% goes to 53%, because it has never been written. *Recommendation:* yes, count it, so 100% means you can write it too. The drop is one-off and no progress is lost. (answer, 2026-12-27: "Yes, count it")
2. **Stages for kanji too, or only Mixed?** Reading runs are left out either way, as they're about typing romaji. *Recommendation:* include Stages, so the sheet matches kana. (answer, 2026-12-27: "Mixed and Stages")
3. **A "Choose kanji" button too, like "Choose kana"?** *Recommendation:* yes; with 80 kanji, picking a few to drill is useful. Tapping still plays the reading when you're not choosing. (answer, 2026-12-27: "Yes")

## Decisions

- 2026-12-27: Reuse the kana writing code rather than writing a second version - owner: "Could probs use the same writing logic from hirigana for kanji, or some code object?" Shared: `DrawingCanvas`, `DrawExercise`, `StrokeMatcher`, `DrawingJudge`, `Scoring.drawingTarget`. Extended for kanji: order above 7 strokes, and which ML Kit guesses count.
- 2026-12-27: One story for both requests - the writing choices in the sheet need writing to exist. (Agent's call.)
- 2026-12-27: Kanji settings are saved apart from kana ones, except length, which is already shared. (Agent's call.)

- 2026-12-27: **The score is for the finished character; how the strokes were made only gives a message.** Kana and kanji. Owner: "Could we make stoke order a warning, but not affect the score on each character?", "Make this for kanji and hirigana", then: "we just want to hand the finished character to the scorer not one stroke at a time ... we could at the same time also be judging each individual stroke, but an error here will just display a pop-up or some sort of message saying "stroke order may be wrong" or "stroke order maybe be wrong but shape is good"." This replaces S-031's rule that a wrong order fails. The order check itself is reused ("The current logic we have for "stroke order" is fine we can just reuse it").
- 2026-12-27: So a backwards stroke only gets a message too, and katakana works the same as hiragana. A missing or extra stroke still fails, as the finished character is different. (Agent's reading of the owner's rule.)

## Checklist

**Marking**
- [x] Questions 1–3 answered
- [x] `assets/strokes/kanji.json` made; a test checks every `Characters.kanji` has strokes, so a new kanji without them fails the build
- [x] KanjiVG credit still covers the new file (`licenses/`)
- [x] Order check works above 7 strokes (`KanjiDrawingTest`): all 80 drawn perfectly pass, and swapping any two neighbouring strokes of any of them is noticed, no exceptions (a message now, not a fail: see Decisions). (Neighbours only; not every possible pair)
- [ ] Marking a 14-stroke kanji is fast enough not to notice (time it)
- [ ] ML Kit answers recorded for all 80 on the emulator (as `MlKitInkBenchTest` does for kana); look-alike table filled from the results
- [ ] Handwriting bench re-run; kana results unchanged

**Writing**
- [x] `CharExercise.Draw` in `KanjiLesson`, with `KanjiLessonTest` cases: trace before memory, drawing spacing, no drawing before the first meaning question
- [x] New kanji still unlock for someone with good meaning scores and no writing (test)
- [x] An old progress file loads with kanji scores intact (test)
- [x] `DrawExercise` shared; no "kana" wording in kanji lessons

**Customise**
- [ ] Settings line and sheet on Kanji and Radicals; choices survive a restart and a backup + restore (`ProfileSettingsTest` / `ProgressBackupTest`)
- [ ] Every type alone builds a lesson (tested, all 15 combinations); changing kanji types leaves kana types alone (separate settings in the code, no test)
- [x] Stages and Choose kanji (if questions 2 and 3 = yes)

**Finish**
- [ ] `lesson_bot.py` can play a kanji lesson, including drawing
- [ ] `emulator-test` skill: play Everything and Writing-only kanji lessons, and one kana lesson; look at the screenshots
- [x] A dense kanji (語) is readable while tracing: stroke numbers and arrows don't pile up
- [ ] Checked at default and large text (font scale 1.3, density 480), then both reset
- [x] Golden snapshot unchanged
- [x] Docs: `CLAUDE.md`, `add-character` skill (new kanji need strokes), S-033's drawing items point here, `decisions.md`
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-27: Story written from the owner's message. Code read and stroke data trial-converted outside the repo; nothing built. Main finding: the drawing screen is easy to reuse, but stroke-order marking doesn't work above 7 strokes, which affects 20 of the 80 kanji.
- 2026-12-27: Built in a cloud session with no emulator (no `/dev/kvm`). How it works now:
  - **Order for kanji of any length:** `StrokeMatcher.match(kanji = true)` pairs strokes with the Hungarian algorithm (`assign`) on shape and position. The order is wrong when moving strokes would gain more than `KANJI_ORDER_MARGIN` (0.25) **in total**, not on average. Kana keep the old code. In a Python prototype with simulated handwriting: about 96% of neighbour swaps caught, about 0.3% false alarms. Real handwriting hasn't been measured.
  - **ML Kit:** `DrawingJudge.judgeKanji`. The look-alike katakana table (`KANJI_TWINS`) was chosen by eye.
  - **Screens** were rendered with Robolectric in a throwaway setup (not committed) at default and 1.3 text, with ML Kit switched off: `images/27-kanji-writing-and-customise.png`. The sheet itself wasn't checked at large text.
- 2026-12-27: **Still open:** a run on a device or emulator; ML Kit's answers for the 80 kanji (record them, then correct `KANJI_TWINS`); timing on a phone; `lesson_bot.py` can't play drawing in kanji lessons; the Python bench copy (`ours_v2`) has no kanji order check; restart and backup of the new settings aren't tested.
- 2026-12-27: Stroke order and direction became messages, for kana and kanji:
  - `StrokeMatcher` finds which correct stroke each drawn one was meant to be and scores it against that, whichever way it was drawn. Messages come from `DrawingJudge`; strokes that don't fit where they were drawn still show in brown.
  - **ML Kit reads stroke order too:** it misread 69 of the bench's 254 kana with two strokes swapped. The app now puts the strokes in the right order before ML Kit reads them (`StrokeMatcher.inOrder`). Backwards strokes are *not* turned round for it, as that could make ソ read as ン: it misread 105 of 284 of those, so a backwards stroke can still fail that way.
  - Before ML Kit's model has downloaded, a drawing with a wrong order or direction needs 70% rather than 60%, so other characters don't slip through.
  - Measured on all 2,683 bench drawings: no clean, natural, messy, missing or extra-stroke drawing changed result. Wrong kana passing both checks: 0 → 1 of 426 (ML Kit reads that one as チ). Without ML Kit: 33 → 38.
  - **Not checked on a device:** what ML Kit reads once the strokes are put in order.

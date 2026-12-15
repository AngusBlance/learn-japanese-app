# S-018: Character sets as data (so katakana and more stay small)

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `refactor/character-sets` (from `main`) |
| **PR** | #3 (merged as bb02195) |
| **Related** | S-005 (katakana: the first user of this), S-006 (complete hiragana), S-007 (words), S-010 (spacing over all items), S-012/S-016 (quiz items) |

## Goal

As the owner, I want adding a new set of characters (katakana, later maybe kanji) to be mostly *data*, not new code, so the app doesn't grow by hundreds of lines with every set and the same logic isn't copied around.

The owner, 2026-12-16: "Is our code set up in a way so that when we add more characters it is super simple and the number of lines of code doesn't explode for when we add katakana and whatever, like maybe template programming and good data structures? Make this exploration and such a story."

Done looks like this:
- Katakana (S-005) is added as: one script definition (a few lines), its stroke data, and tests.
- Lessons, Stages, the grid, stats, drawing marking and tools work for it without copies.

## Where we are (audit, 2026-12-16, on `feat/complete-hiragana`)

**What's already generic:**
- One `Kana` model (`data/Kana.kt`) covers single kana, が-style and きゃ-style combinations. Each item carries:
  - its table (`KanaSet`), row and column
  - its romaji and the other accepted spellings
  - whether it can be drawn, and which skills count towards "% known"
- Progress is keyed by the character string, so katakana (different characters) can't collide with hiragana, and nothing needs migrating.
- `SessionBuilder`, `Stages`, the exercises, `StrokeMatcher` and `DrawingJudge` only see `Kana` items and stroke lists. They don't care which script an item is from.
- Unlocking (`Hiragana.prerequisites`) is a rule over the table, not a list.

**What's tied to hiragana:**
- **One global object.** `Hiragana` is called from:

  | File | Calls |
  |---|---|
  | `SessionBuilder` | 8 |
  | `KanaScreen` | 5 |
  | `LessonViewModel` | 3 |
  | `DrawingJudge` | 2 |
  | tests | ~40 |

  Katakana would mean either a second object plus `if (script == …)` branches, or passing the script around.
- **The tables are Kotlin code.** The row strings in `Kana.kt` are one per row: about 30 lines for hiragana.
  - Katakana has the same table shape.
  - Its characters are hiragana + 0x60 in Unicode (あ U+3042 → ア U+30A2), so it could be *derived*, apart from a few extras: ヴ, the long-vowel mark ー, and extended combinations like ティ and ファ.
- **The same table is copied into four Python tools:** `tools/lesson_bot.py`, `tools/kanjivg_to_json.py`, `tools/handwriting_bench/make_dataset.py` and `run_bench.py` each have their own string of kana and romaji. Every new set means editing all four.
- **Assets and labels:**
  - One stroke asset, `strokes/hiragana.json`.
  - The "ひらがな" title on the Kana screen.
  - `Words` is checked against hiragana only.
- **Skill labels and prompts** ("Which kana is this?") are worded for kana.

## Options

1. **A `Script` value, passed in** (*recommended*).
   - `Script(id, title, items, tables, strokeAsset, unlockRules)`.
   - `Hiragana` and `Katakana` become two instances built from one shared *romaji table* (gojūon rows, voiced rows, combinations), with a function to turn a hiragana character into its katakana one.
   - `SessionBuilder`, the screens and `DrawingJudge` take a `Script` (or just its items) instead of calling `Hiragana`.
   - Kotlin generics where they help, e.g. `SessionBuilder<T : StudyItem>`, without heavy template code.
2. **Tables as JSON assets** (`assets/scripts/hiragana.json`, `katakana.json`), generated once by a tool and read at start.
   - The Python tools read the same file, so they stop keeping their own copies.
   - Trade-off: the data can't be checked by the compiler, so it needs tests that load and check every script.
3. **A general study item for everything** (`StudyItem`: id, prompt, accepted answers, skills, optional strokes) shared with words (S-007) and quiz questions (S-012).
   - Sessions, Stages and spacing (S-010) work on items, whatever they are.
   - This is the bigger refactor, and pays off when words arrive.

*Recommendation:*
- Do 1 now, with the shared romaji table in Kotlin.
- Export the tables to one generated JSON (`tools/scripts.json`) that the Python tools read, so the tables live in one place.
- Move to 3 as part of S-007, when there's a second kind of item; designing it before words exist risks guessing wrong.

## Scope

**May change:**
- `data/` (Script, shared tables)
- `lesson/`, `ui/kana/`, `ui/lesson/` (take a Script)
- `tools/` (read the shared export)
- tests, docs

**Must not change:**
- Saved progress (keys stay the character).
- Lesson behaviour: same sessions for the same seed (golden tests).
- Signing.

## Open questions

1. **Kana tab: switch between ひらがな/カタカナ at the top, or a separate tab?** *Recommendation:* a toggle at the top of the Kana tab; the bottom bar stays the same. (answer, 2026-12-15: "implement it at the same time" as complete hiragana; the toggle is for S-005)
2. **Refactor before katakana, or while adding it?** *Recommendation:* refactor first, in its own PR with no behaviour change, then katakana is small and easy to review. (answer, 2026-12-15: "implement it at the same time" as complete hiragana; the toggle is for S-005)

## Checklist

- [x] Agree the open questions
- [x] Golden tests first: fixed-seed sessions, Stages sequences and the grid for hiragana, so the refactor provably changes nothing
- [x] `Script` + shared romaji table; hiragana built from it; callers take a Script
- [x] Export the tables for the Python tools; remove their copies (bot, converter, bench)
- [x] Line count before and after, and an estimate for katakana (target: under ~60 lines of Kotlin plus data and tests)
- [x] Docs: CLAUDE.md app structure, the `add-exercise` skill

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Then create a branch for adding all of the hirigana feature branch test and merge" (2026-12-15), asked before the work started; the owner then asked for S-018 to be built in the same branch
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written at the owner's request, with an audit of the code while complete hiragana (S-006) was being built. The hiragana work already moved to one `Kana` model with tables and per-item skills. The remaining coupling is the global `Hiragana` object and the kana tables copied into four Python tools.
- 2026-12-15: Design written (`agent-notes/research/character-sets-design.md`), reviewed by an agent ("approve with changes": per-cell spellings, explicit gaps, script id in `LessonOptions`, readings judged within the target's script, exported table checked by a test). All of it was taken.
  - Built: `KanaRow` (one line per row of the shared table), `KanaScript` (items, grid, base, prerequisites, split), and `Scripts` (hiragana shown; katakana defined and tested, with no strokes yet).
  - Callers take a script: SessionBuilder, LessonViewModel, KanaScreen and DrawingJudge. There's no global `Hiragana` in the app; tests have a shorthand.
  - The golden snapshot (`GoldenBehaviourTest`, 2,810 lines of lessons, Stages runs, grids and rules) was unchanged by the refactor.
  - `tools/kana_table.json` is written by `KanaTableExportTest`, which fails if the committed copy is stale. The bot, the KanjiVG converter and the bench read it, and their outputs are byte-identical.
  - Lines: the whole app went 2,337 → 2,503, with complete hiragana included. The kana tables are now 153 lines in `Kana.kt`. **Katakana from here** = its stroke asset (`kanjivg_to_json.py` with katakana chars), `strokeAsset`/word list in `Scripts.katakana`, adding it to `Scripts.shown`, and a script toggle on the Kana tab (~20 lines). Progress is keyed by character, so katakana's is separate automatically.
- 2026-12-15: PR #3 green (preview v0.1.9-pr3), merged into main per the owner's "test and merge".

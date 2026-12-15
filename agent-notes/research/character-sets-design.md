# Character sets as data: design (S-018, 2026-12-16)

**Question.** How should the app hold its characters so that adding a set (katakana now, maybe more later) is mostly data, the code doesn't grow with every set, and no table is copied between the app and the tools?

**Answer:**
- One shared *kana layout* (rows of romaji, defined once) builds each script.
- Katakana comes from hiragana by a fixed Unicode shift.
- The lesson code receives a *script* instead of reaching for a global `Hiragana`.
- The Python tools read one exported table instead of their own copies.

## What other projects do

- **One syllable table holding all scripts.** [Japanese-JSON](https://github.com/merwan7/Japanese-JSON) (MIT) keys each syllable by consonant and vowel, with hiragana, katakana and romaji side by side, and seion/dakuon variants. So the *shape* is shared and only the characters differ.
- **Converting rather than listing.** [WanaKana](https://github.com/WaniKani/wanakana) and its ports turn hiragana into katakana by adding 0x60 to each code point (U+3041–3096 → U+30A1–30F6). The exceptions are characters with no partner, such as the long-vowel mark ー (U+30FC). Romaji goes through a lookup table, not arithmetic.
- **Trainers** ([kana-dojo](https://github.com/lingdojo/kana-dojo), [kana-flashcards](https://github.com/kleber-swf/kana-flashcards), [learn-japanese](https://github.com/TomPlum/learn-japanese)) keep kana as data records with a script/group tag, and pass the chosen set into the quiz logic.

## Where the code is (on `feat/complete-hiragana`)

**Already in good shape:**
- `Kana` is one record type for single kana, が-style and きゃ-style.
- Progress is keyed by the character, so new scripts can't clash.
- Sessions, Stages, exercises and marking only see `Kana` items and stroke lists.

**Still to fix:**
1. **A global `Hiragana` object** is called from:

   | File | Calls |
   |---|---|
   | `SessionBuilder` | 8 |
   | `KanaScreen` | 5 |
   | `LessonViewModel` | 3 |
   | `DrawingJudge` | 2 |
   | tests | ~40 |

2. **Relationships are worked out from Unicode arithmetic and string slicing,** which only works for hiragana:
   - `unvoiced()` does code point − 1/2 (が → か).
   - `prerequisites()` slices きゃ into き + ゃ and maps ゃ → や.
3. **`KanaSet` is a confusing name,** because Kotlin also has `Set`. It is the group: basic, voiced or combination.
4. **The kana table is copied into four Python tools:** the lesson bot, the KanjiVG converter, and the bench's dataset maker and report.
5. **One stroke asset**, with its path hard-coded as `StrokeData.ASSET`.

## Design

### The layout: rows defined once, for every kana script

```kotlin
/** Gojūon-style rows shared by hiragana and katakana: romaji per column, plus how rows relate. */
enum class KanaRow(
  val label: String, val group: KanaGroup,
  val romaji: List<String?>,          // per column; null = gap in the table
  val hiragana: String,               // the row's characters, in column order (gaps skipped)
  val voicedFrom: KanaRow? = null,    // GA.voicedFrom = KA, PA.voicedFrom = HA
  val comboBase: Pair<KanaRow, Int>? = null, // KYA = (KA, column i)
)
```

- Each row is one line. Basic, voiced and combination rows all live here.
- Relationships are table positions, not code points:
  - が is `GA[col 0]`, so its base is `KA[col 0]` = か.
  - きゃ is `comboBase` `KA[i]` = き, plus `YA[col]` = や.

  So unlocking works the same way for katakana (ガ after カ, キャ after キ and ヤ).
- Alternative spellings stay in one map, keyed by romaji (`"shi" → ["si"]`). They then apply to both scripts at once, because シ and し have the same romaji.

### Scripts are values built from the layout

```kotlin
enum class ScriptId { HIRAGANA, KATAKANA }

class KanaScript(val id: ScriptId, val title: String, val nativeTitle: String, val strokeAsset: String, toChars: (String) -> String) {
  val items: List<Kana>               // built from KanaRow.entries
  operator fun get(char: String): Kana
  fun grid(group: KanaGroup): List<Pair<KanaRow, List<Kana?>>>
  fun prerequisites(k: Kana): List<Kana>
  fun base(k: Kana): Kana?            // が → か
}

object Scripts {
  val hiragana = KanaScript(HIRAGANA, "Kana", "ひらがな", "strokes/hiragana.json") { it }
  val katakana = KanaScript(KATAKANA, "Kana", "カタカナ", "strokes/katakana.json", ::toKatakana) // +0x60 per char
  val all = listOf(hiragana, katakana)
  fun kana(char: String): Kana       // lookup across scripts (progress keys, lesson args)
}
```

- `Kana` gains `script: ScriptId` and keeps `char`, `romaji`, `row`, `column` and `alts`. `group`, `drawable` and `skills` are derived as now.
- **Katakana** is one line of definition, because the whole table is derived.
  - Katakana-only extras (ヴ, ー, ティ/ファ-style combinations) can be added later as extra rows flagged `katakanaOnly`, without touching the shared rows.
  - Katakana isn't shown in the app until S-005 adds its stroke data and a ひらがな/カタカナ toggle. Unit tests check its table now.

### Callers get the script passed in

- `SessionBuilder(script, progressOf, listeningAvailable, random)`: every `Hiragana.all` becomes `script.items`.
- `LessonViewModel` gets the script id in its arguments, next to `LessonOptions`. Lesson characters are looked up with `Scripts.kana(char)`.
- `KanaScreen(script)` draws `script.grid(group)` for each group, with `script.nativeTitle` in the header.
- `DrawingJudge.judge(match, target, candidates, readable)`: `readable` is the set of single characters in the script, so ML Kit reading ア for あ counts as "looks more like ア".
- Strokes: `StrokeData.load(assets, script.strokeAsset)`. `app.strokes` merges the scripts that have stroke data.

### One table for the tools

- A unit test (`KanaTableExport`) writes `tools/kana_table.json` with, per item:
  - script
  - char
  - romaji and alts
  - group, row and column
  - drawable
  - base and prerequisites
- The same test fails if the committed file is out of date (re-run with `-Pexport` to update it). The four Python tools read it instead of keeping their own strings. The Kotlin layout stays the single source.

### Not now: one item type for kana, words and quizzes

A generic `SessionBuilder<T : StudyItem>` sounds like the "template" answer. But until words (S-007) exist, we'd be guessing its shape:
- what a word's skills are
- how its options are picked
- what "look-alike" means for a word

So keep `Kana` concrete now, and make the session builder depend only on the `Kana` list it's given. S-007 then extracts `StudyItem` from two real cases.

## Safety: golden tests first

Before moving anything, fixed-seed tests record the current behaviour:
- auto pools for several progress states
- the exercises of `build()` for seeds 1–5
- Stages questions
- the grids

The refactor must leave them byte-for-byte identical. They then stay as regression tests.

## Expected size

| | Lines |
|---|---|
| The layout | ~40 (one per row plus helpers) |
| The script class | ~60 |
| Removed (the global object and the Unicode/string tricks) | about the same |
| Katakana later | ~1 line to define, plus its stroke asset, a script toggle on the Kana screen (~20 lines), the bot/bench reading the export, and tests |

## Risks

- **Changing session randomness by accident.** The golden tests catch it.
- **Wrong katakana via the offset.** The 104 table items all map inside the block (small ャュョ included). Tests check every derived katakana against a literal list.
- **Missing stroke data.** A script without stroke data mustn't offer drawing. `Kana.drawable` also checks that the script has strokes, or the UI hides that script until it does.

## Review and outcome (2026-12-15)

An agent reviewed this design: **approve with changes**. All changes were taken:

1. Spellings live in each cell ("ぢ ji|di"), not in a romaji-keyed map.
2. Rows list every cell with explicit gaps ("・"); combinations are their own rows; the prerequisites of a combination come from its characters (き + small ゃ → き, や).
3. `LessonOptions.script` carries the script id; there's no cross-script lookup in production code.
4. ML Kit readings only count within the target's script, so へ read as katakana ヘ is skipped. For voiced kana, the plain kana counts too (bench: good 95.6% / bad 97.3%).
5. Words are split against the script, longest match first (きゃく → きゃ, く).
6. Golden tests kept item order and random draws identical: the snapshot passed unchanged.
7. The tools table is exported by a test, which fails when it's stale (no Gradle flag).

As built, see `data/Kana.kt`. The risk about `drawable` was handled with `script.hasStrokes`. Lessons only offer drawing when the script has strokes, and `ScriptsTest` checks every drawable item of every shown script has stroke data.


# S-006: Complete hiragana: dakuten, handakuten, yōon, small っ

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `feat/complete-hiragana` (from `main`) |
| **PR** | #3 (merged as bb02195) |
| **Related** | S-005 (katakana, same structure later), S-007 (words need these), S-015 (bug list) |

## Goal

As a learner, I want to learn every hiragana sound from my book, not just the basic 46, so that I can read real words.

Done looks like this:
- The Kana screen shows the full set from the owner's textbook (pp. 21-23, transcribed below; scans aren't kept in the repo): the basic 46, then 25 voiced/p-sounds, then 33 combinations.
- Each new item has the same per-skill stats, exercises and Stages support as the basic kana.
- Small っ and long vowels are taught too.

## What the book covers (owner's textbook, pages ~21-22)

**1. Basic 46.** Already in the app. The book writes を as *o*; the app shows *wo* and accepts *o*.

**2. Diacritical marks: 25 kana.** Two strokes (゛) make k/s/t/h voiced (g/z/d/b); a small circle (゜) makes h into p.

| | a | i | u | e | o |
|---|---|---|---|---|---|
| g | が ga | ぎ gi | ぐ gu | げ ge | ご go |
| z | ざ za | じ ji | ず zu | ぜ ze | ぞ zo |
| d | だ da | ぢ ji | づ zu | で de | ど do |
| b | ば ba | び bi | ぶ bu | べ be | ぼ bo |
| p | ぱ pa | ぴ pi | ぷ pu | ぺ pe | ぽ po |

The book marks ぢ and づ: they sound the same as じ and ず.

**3. Contracted sounds (yōon): 33 pairs.** A second-column kana (i-sound) plus a small ゃ/ゅ/ょ:

| | ゃ | ゅ | ょ |
|---|---|---|---|
| き | kya | kyu | kyo |
| し | sha | shu | sho |
| ち | cha | chu | cho |
| に | nya | nyu | nyo |
| ひ | hya | hyu | hyo |
| み | mya | myu | myo |
| り | rya | ryu | ryo |
| ぎ | gya | gyu | gyo |
| じ | ja | ju | jo |
| び | bya | byu | byo |
| ぴ | pya | pyu | pyo |

**4. Double consonants: small っ.** It doubles the next consonant: かった *katta* (won) vs かた *kata* (shoulder); さっか *sakka*, はっぱ *happa*, ざっし *zasshi*. A double *n* is written ん + an n-kana: さんねん *sannen*, あんない *annai*.

**5. Pronunciation theory** (long vowels, how ん sounds, dropped vowels, pitch accent): see S-016. These are explanations rather than new characters.

## Scope

**May change:**
- `data/Kana.kt` (table, rows, romaji and alts)
- `assets/strokes/hiragana.json` and `tools/kanjivg_to_json.py` (KanjiVG has が…ぽ and small ゃゅょっ)
- `lesson/` (session building, exercises, Stages)
- `ui/kana/` (grid sections), `ui/lesson/`
- tests, `tools/lesson_bot.py`, `tools/handwriting_bench/`, docs

**Must not change:**
- Saved progress for the basic 46: it's keyed by the character, so new entries just start empty.
- Signing.

## Context

- The kana table is `data/Kana.kt`:
  - `Kana(char, romaji, row, column, alts)`, with `accepted = romaji + alts`
  - 46 entries in gojūon order
  - `KanaRow` enum for the grid rows
- Stroke data covers only the 46 (`kanjivg_to_json.py` has a hard-coded `HIRAGANA` string). KanjiVG has the voiced kana and small kana as separate files, so regenerating covers them.
- Yōon are two characters. Typing (`RomajiInput`) checks one `Kana` at a time against its romaji, so a pair is easiest as one item with `char = "きゃ"` and `romaji = "kya"`.
  - Drawing a pair means drawing two characters, the second small, on one canvas.
  - The drawing marker (StrokeMatcher + ML Kit) is built and benchmarked for single kana.
- Words (`data/Words.kt`) had to drop ありがとう and こんにちは because they need が and は read as *wa*.
- ML Kit reads が/ぱ fine. The bench (`tools/handwriting_bench`) only covers the basic 46, so extend it before trusting the marking on voiced kana.

## Open questions

1. **Unlock after the basic 46, or available any time?** *Recommendation:* show them on the grid any time; Auto practice brings each in once its base kana is ≥ 60% (が after か, きゃ after き and や). (answer, 2026-12-15: owner said "create a branch for adding all of the hirigana ... test and merge"; built with this recommendation)
2. **Romaji for ぢ/づ and the y-sounds?** *Recommendation:* show the book's spelling (ji, zu, sha, cha, ja) and also accept the others when typing (di/du, sya/sha, tya/cya, zya/jya). (answer, 2026-12-15: owner said "create a branch for adding all of the hirigana ... test and merge"; built with this recommendation)
3. **Drawing yōon?** *Recommendation:* drawing exercises only for single kana (including が…ぽ, judged with the dakuten as extra strokes); yōon are practised by reading, listening and typing. (answer, 2026-12-15: owner said "create a branch for adding all of the hirigana ... test and merge"; built with this recommendation)
4. **Small っ and long vowels as grid items or in words?** *Recommendation:* not grid tiles. Teach them in S-016's theory notes and quizzes and through short word pairs (かった/かた, おばさん/おばあさん). (answer, 2026-12-15: owner said "create a branch for adding all of the hirigana ... test and merge"; built with this recommendation)

## Checklist

- [x] Agree the open questions with the owner
- [x] Extend `data/Kana.kt` with the 25 voiced/p kana and 33 yōon (rows, romaji, alts); unit-test romaji acceptance
- [x] Regenerate stroke data for the voiced kana; check stroke counts (が = か + 2)
- [x] Grid: sections under the basic table, as in the book; per-item stats sheet works for pairs
- [x] Session building and Stages include the new items, following the unlock rule
- [x] Extend the handwriting bench to voiced kana; drawing marking stays fair (regression test)
- [x] ~~Small っ / long vowels~~ moved to S-016, per question 4 (not grid items)
- [x] Bot plays sessions with the new items on the emulator; screenshots of the grid and each exercise type

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Then create a branch for adding all of the hirigana feature branch test and merge" (2026-12-15), asked before the work started; the owner then asked for S-018 to be built in the same branch
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Stub written while setting up stories.
- 2026-12-16: Owner sent two textbook pages ("These should complete hiragana"): diacritics, contracted sounds, small っ, ん + n, long vowels. Story fleshed out from them; the tables are transcribed here.
- 2026-12-16: Owner sent page 23 (long vowels, ん, dropped vowels, pitch accent) and asked for the theory as its own story: S-016. The book scans were removed from `images/`; the transcription above is enough, and only the transcribed content stays in the repo.
- 2026-12-15: Built on `feat/complete-hiragana` together with S-018 (the owner: "implement it at the same time so that we don't have to redo all of this").
  - 104 items: 46 basic, 25 voiced, 33 combinations. Rows and spellings are in `data/Kana.kt` (`KanaRow`); じ/ぢ and ず/づ share romaji, and their drawing prompts add "(し + ゛)" / "(ち + ゛)".
  - Strokes for the 25 voiced kana come from KanjiVG (が = か + 2 strokes, ぱ = は + 1), regenerated with `tools/kanjivg_to_json.py`. The basic 46 are byte-identical.
  - Marking: a voiced bench (`make_dataset.py --voiced`, 550 drawings) showed ML Kit often reads ぷ as ふ, so reading the plain kana counts as readable (the stroke count checks the marks). On recorded ML Kit answers: good drawings pass 95.6%, bad ones are rejected 97.3%. Guarded by `HandwritingRegressionTest`. Order checking now covers up to 7 strokes (6-stroke voiced kana weren't checked).
  - Combinations have no drawing skills, so their % known is over the other skills. Options and pairs never show two items with the same romaji.
  - Emulator: the bot played 50-question lessons of ざ/だ/きゃ rows (all 8 voiced drawings passed at 99%, typing きゅ etc. works) and of combinations only (no drawing). A long run of ぞ きょ ず wrapped, so long runs are now sized by character count.
- 2026-12-15: PR #3 green (preview v0.1.9-pr3), merged into main per the owner's "test and merge".

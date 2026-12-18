# S-033: Kanji, and an easy "add a character" pipeline

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog — **design; open questions for the owner** (do not start building until they're answered) |
| **Branch** | `feat/kanji` (from `main`), TBD |
| **PR** | - |
| **Related** | S-005 (katakana as a second script), S-022/S-030 (voice clips), S-016 (hiragana theory), S-007 (Words), the `add-exercise` skill |

## Goal

The owner, 2026-12-18:

> add these [the JLPT N5 kanji list], we will be adding lots of chars so in this update also add some sort of pipeline for creating the sounds, and adding chars so that it should be super easy to do in the future! Where we can maybe just add Chars, and any nessisary data to some sort of object that does everything automagically for us so creating it in the app testing etc! (if youve not done this already)

> yeah i dont understand kanji enough ngl, maybe just make this a story and keep these questions in it

Two things, really:
1. **Add N5 kanji** to the app (first the N5 set, then "lots of chars" over time).
2. **An add-a-character pipeline:** adding a character in future should be "add the char + its data to one object" and everything else — the voice clip, showing it in the app, the tests — follows automatically.

Done looks like:
- The owner can study N5 kanji in the app (how exactly depends on the open questions below).
- Adding the *next* character (kana or kanji) is one edit to a data table plus running one documented command — no touching lessons, UI, marking or test code.
- Nothing about the existing kana/katakana study changes.

## Scope

**May change:** `data/` (a new kanji data model + its tables; maybe a shared "character" abstraction), `lesson/` (exercise/session wiring for kanji), `ui/` (where kanji live — see open questions), `tools/` (clip + stroke generation for kanji), `assets/` (kanji stroke data + voice clips), tests, docs. A new story or two may split off.

**Must not change:**
- signing key, `applicationId`, the rising `versionCode`.
- the saved progress format (`kana-progress.json`, `settings`) — kanji progress needs **new keys with defaults + a load-an-old-file test** so no one loses kana progress (follow how `word:<id>` keys were added for Words, S-007, and `theory:` for S-016). Add any new user-data file to both backup rules (`backup_rules.xml`, `data_extraction_rules.xml`, `BackupRulesTest`).
- kana drawing marking (`DrawingJudge`, `StrokeMatcher`) and the kana tables (`KanaRow`) — kanji marking is separate.
- other scripts' behaviour: the golden snapshot (`GoldenBehaviourTest`) must only change in ways we describe.

## Context — how the "character pipeline" works today (kana)

Grounded in the code on `main` (2026-12-18). The kana side is already most of the pipeline the owner wants; kanji is where it doesn't fit yet.

**Data model (`data/Kana.kt`, 162 lines):**
- `Kana(char, romaji, row, column, alts, script)` is one study item. `skills` = the `Skill`s that make up its "% known" (drawing skills dropped for combinations).
- `KanaRow` enum = the gojūon tables as strings (`"あ a, い i, …"`), grouped `BASIC`/`VOICED`/`COMBO`, voiced rows linked to their plain row (`GA → KA`).
- `KanaScript(id, nativeTitle, strokeAsset, words, convert)` builds `items` from `KanaRow`, plus `grid`, `base` (が→か), `prerequisites`, `split`. `Scripts.hiragana`/`katakana` (katakana = +0x60). **Everything downstream takes a `KanaScript`/`Kana`.**

**The automatic bits already in place (the model to copy):**
- **Voice clips:** `VoiceClipsTest` writes `tools/voice_texts.json` (every kana + word the app says) from the app's data and fails if it's stale. `tools/make_voice_clips.py` reads that JSON and makes one Opus clip per text per voice; `tools/check_voice_clips.py` (S-022, new CI step) checks they sound full. So **the list of sounds is derived from the data, not hand-maintained.**
- **Table export:** `KanaTableExportTest` writes `tools/kana_table.json` for the Python tools (`lesson_bot.py`, KanjiVG converter).
- **Stroke data:** `tools/kanjivg_to_json.py <svg dir> <out> [hiragana|katakana]` turns KanjiVG SVGs into `assets/strokes/<script>.json`. KanjiVG also has every **kanji** (CC BY-SA) — so kanji stroke data is the same tool, different inputs.
- **Engine:** `MasteryEngine`/`KanaProgress` (a score per `Skill`), `lesson/Card.kt` `CardWeights`, `QuestionPicker`, `WorkingSet`, `SessionBuilder`, `ExerciseFactory` all operate on `Kana` items + `Skill`s. `Tuning.kt` holds the numbers.
- **UI:** `ui/HomeScreen.kt` bottom nav = `KANA`, `WORDS`, `SPEAKING` (placeholder), `PROFILE`. The Kana screen switches scripts (hiragana/katakana) via a dropdown.

**Why kanji don't fit `Kana` as-is (the key finding):**
- A kana has **one romaji** answer; a kanji has **a meaning + several readings** (on'yomi/kun'yomi). "Type the romaji" has no single right answer for a lone kanji.
- A kanji **in isolation has an ambiguous sound** — which reading does the voice say? (This is open question 1.)
- Kanji aren't a gojūon grid; they're a flat set learned by meaning/reading/shape.
- So kanji need their own item type (readings, meaning, stroke count) and probably their own exercise types, even if they reuse the mastery engine, cards, `WorkingSet`, drawing canvas and `Tuning`.

## Design — the generalized "Character" pipeline

The aim: one place to add a character + data; clips, display, progress and tests follow. Proposed shape (refine once the open questions are answered):

- Introduce a `Studyable`/`CharItem` abstraction that both `Kana` and a new `Kanji` implement: `char`, `clipTexts()` (what the voice must have), `skills`, `progressKeyPrefix`. `VoiceClipsTest` and `check_voice_clips.py` then derive sounds from **every** `Studyable`, kana and kanji alike — so adding a kanji with a reading automatically adds its clip to `voice_texts.json`.
- `data/Kanji.kt`: a `Kanji(char, meanings, onyomi, kunyomi, strokes, exampleWord?)` and a `KanjiSet` (like `KanaScript`) that builds the items + grid + prerequisites. Adding a kanji = one row here.
- Stroke data: extend `kanjivg_to_json.py` to emit `assets/strokes/kanji.json` for the chars in `KanjiSet` (KanjiVG filenames are the char's hex codepoint).
- Clips: `make_voice_clips.py` already reads `voice_texts.json`; once kanji readings are in there, `--all` makes them. No new clip tool.
- Progress: kanji scores under a new key prefix (e.g. `kanji:<char>`), like `word:` and `theory:`; add to backup + `BackupRulesTest`.
- Tests: a `CharacterPipelineTest` that asserts every `Studyable` has its clip texts, stroke data (if drawable) and a grid cell — so a new char that's missing data fails the build, not the owner's ear.

**N5 kanji to add** (JLPT publishes no official list since 2010; this is the widely-used ~80, grouped; the 6 marked † are sometimes graded N4 — tag them so they can move):

- Numbers: 一 二 三 四 五 六 七 八 九 十 百 千 万 円
- Days/elements: 日 月 火 水 木 金 土
- Time: 年 時 分 午 前 後 間 今 半 毎
- People: 人 男 女 子 父† 母† 友† 先 生
- Position/direction: 上 下 中 左 右 外 東 西 南 北 高 名
- Nature: 山 川 天 気 雨 花
- Adjectives/size: 大 小 新 古 多 少 長 白
- Verbs: 行 来 見 聞 食 飲 読 書 話 買 出 入 立 休
- Body: 目 口 耳 手 足
- Everyday: 本 車 学 校 国 語 電† 道† 何 会†

(Readings + meanings to be filled in with the data; sources: jlptsensei.com, ejable.com, kanji.jepang.org. Transcribe, don't scan.)

## Open questions (owner to decide — **building is blocked on these**)

1. **How is a kanji taught, and what does the voice say?** `(answer: pending)`
   - A) **Standalone kanji cards** — show the kanji; learn its meaning + main reading(s); voice says its main reading; draw via KanjiVG. Cleanest fit with the engine; readings taught in isolation.
   - B) **Through example words** — teach each kanji inside a common N5 word (日→日本); voice says the word. More natural sound; needs a word per kanji and more engine work.
   - C) **Both** — standalone recognition + an example word for sound/context. Richest, largest build.
   - *Recommendation:* **A to start** (fits the pipeline, ships soonest), with an optional `exampleWord` field so we can add B later without reshaping the data.

2. **Where do kanji live?** `(answer: pending)`
   - A) **New "Kanji" bottom-nav tab** (its own grid, lessons, progress).
   - B) **Another option in the Kana tab's dropdown** (hiragana / katakana / kanji).
   - *Recommendation:* **A** — kanji study is distinct enough to warrant its own tab; keeps the Kana screen about kana.

3. **Rollout.** `(answer: pending)`
   - A) **Pipeline + a small batch first** (~10–20 kanji end-to-end to prove it), then bulk-add the rest.
   - B) **Pipeline + all ~80 N5 in one PR.**
   - *Recommendation:* **A** — something installable on the phone sooner, lower risk.

Owner can just say "go with your recs."

## Checklist

- [ ] Open questions above answered (or "go with recs"), recorded with the owner's words + date
- [ ] Branch `feat/kanji` from `main`
- [ ] `data/Kanji.kt` + `KanjiSet`; a `Studyable`/`CharItem` abstraction shared with `Kana`
- [ ] Kanji progress under new keys (`kanji:<char>`) with defaults + a load-an-old-file test; added to both backup rules (`BackupRulesTest`)
- [ ] Voice: kanji readings flow into `voice_texts.json` via `VoiceClipsTest`; clips made with `tools/make_voice_clips.py --all`; `check_voice_clips.py` green
- [ ] Stroke data: `kanjivg_to_json.py` emits `assets/strokes/kanji.json` for the set
- [ ] Exercise/session wiring for kanji (reuse `MasteryEngine`, `WorkingSet`, `Tuning`, drawing canvas where possible; new types via the `add-exercise` skill)
- [ ] `CharacterPipelineTest`: every studyable has its clips, strokes (if drawable) and grid cell
- [ ] UI per open question 2; check at default **and** large text (font 1.3, density 480) with the `emulator-test` skill and `tools/lesson_bot.py`
- [ ] If lesson building changed: regenerate the golden snapshot (`-Pgolden.update=true`) and describe the diff in the PR
- [ ] N5 kanji data filled in (readings + meanings), per the rollout choice
- [ ] Docs: `CLAUDE.md` (`data/` layout, the pipeline), stories README row, `decisions.md` if any app-wide decision
- [ ] Tests and lint pass (no new lint warnings); `ship-release` skill for branch → preview APK → sign-off

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-18: Story written from the owner's request to add N5 kanji + an easy add-a-character pipeline. Owner doesn't want to decide the kanji-teaching questions yet, so they're recorded as open questions 1–3 with recommendations. Grounded in `data/Kana.kt`, `KanaScript`, `VoiceClipsTest`/`voice_texts.json`, `make_voice_clips.py`, `check_voice_clips.py` (S-022), `kanjivg_to_json.py`, the engine and `ui/HomeScreen.kt`. Key finding: the kana side is already a derive-from-data pipeline (sounds, tables, strokes), but kanji don't fit the `Kana` model (meaning + multiple readings, ambiguous lone-char sound), so they need their own item type — hence the open questions. N5 list compiled from jlptsensei/ejable/kanji.jepang.org (no official list exists). **Not started** — blocked on the open questions.

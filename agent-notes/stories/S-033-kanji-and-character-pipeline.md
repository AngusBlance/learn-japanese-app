# S-033: Kanji, and an easy "add a character" pipeline

| | |
|---|---|
| **Platform** | Android |
| **Status** | **Round 2 merged & shipped in v0.1.90** (2026-12-21): character tab now teaches **meaning** (shape↔meaning), reading kept as an optional ▶ play button. Shipped on PR #25 with the S-035 Azure voice swap; owner: "just merge all changes". Emulator-verified both facets at default + large text. |
| **Branch** | `feat/kanji` (from `main`) |
| **PR** | #25 (preview) |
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

## Research: how kanji is taught (apps, forums, intro guides) — 2026-12-18

Done at the owner's request ("What does Duolingo do for kanji? Look at a few popular apps… Read 4 good internet forums… find one or two Japanese learning websites that has the introduction to kanji page"). Key takeaway: **almost every serious kanji tool separates three layers — radicals/components → kanji → vocabulary — and teaches readings mostly through words, because a lone kanji usually has several readings.** That maps cleanly onto the owner's tab split (below).

**What the apps do:**
- **Duolingo** — teaches kanji **as parts of whole words**, drip-fed: a kanji enters its "kanji tab" only once it shows up in a word. First exercise is **pronunciation-matching** (match the kanji to its hiragana reading), then recognition (tap character → hear sound → 3 choices), newer **tracing/freehand writing** and **component ("build the kanji")** exercises, then reading/typing in context. Criticised for too many kanji too fast, and for weak writing. ([Duolingo blog](https://blog.duolingo.com/learning-to-read-japanese-characters), [LingoDeer review](https://blog.lingodeer.com/duolingo-japanese-review/))
- **WaniKani** (the most-recommended kanji app) — strict **radicals → kanji → vocabulary** order with SRS. A **kanji is reviewed as two separate questions: meaning AND reading**, both must be right. It teaches **one** reading per kanji (usually the on'yomi) and the rest through vocabulary. Radicals ask only for a **name**. No stroke-order teaching. ([WaniKani: radicals/kanji/vocab](https://knowledge.wanikani.com/getting-started/wanikani/japanese/radicals-kanji-vocab/), [readings vs meanings](https://knowledge.wanikani.com/wanikani/japanese/readings-vs-meanings))
- **Heisig / Remembering the Kanji (RTK)** — **meaning + writing only**, kanji in **isolation**, via component breakdown + invented mnemonic stories; readings saved for later. External SRS (Anki). ([Tofugu programs](https://tofugu.com/japanese/best-kanji-learning-programs))
- **Kodansha KLC** — meaning **+ readings**, with a **few example words per kanji** (each using only already-learned kanji). **Kanji Damage** — component mnemonics for meaning **and** reading, vocabulary per kanji, look-alike hints. **Kanji Study / Skritter** — handwriting/stroke-order practice (tracing + grading). **Renshuu** — flexible input: **multiple choice, typing, or drawing**. ([Tofugu programs](https://tofugu.com/japanese/best-kanji-learning-programs), [Renshuu](https://apps.apple.com/us/app/renshuu/id1542730063))

**What learners say (forums):**
- **Recognition-first is common**: learn to recognise the kanji + its meaning (and stroke order if you want), then pick up readings through vocabulary/immersion + SRS. ([r/LearnJapanese via mirror](https://reddit.rtrace.io/r/LearnJapanese/comments/gcqmed/))
- **Writing vs recognition is contested**: handwriting aids retention and tells look-alikes apart, but costs time you could spend recognising more kanji — worth it mainly if you need handwriting or a test like Kanji Kentei. ([WaniKani: To Write or Not To Write](https://community.wanikani.com/t/to-write-or-not-to-write/67621))
- **Study in context, not isolation**: learners who drill kanji alone often hit a wall before reading fluency; readings stick when attached to real words. ([italki](https://www.italki.com/en/blog/best-way-to-learn-kanji), [Tofugu how-to](https://tofugu.com/japanese/how-to-learn-kanji))

## The fundamentals a learner needs (intro-page checklist)

Two good "intro to kanji" overview pages to lean on (and to echo in our own Words-tab theory, in our own words):
- **Tofugu — Learn Kanji** ([guide](https://www.tofugu.com/japanese/learn-kanji/) + [radicals](https://www.tofugu.com/japanese/kanji-radicals-mnemonic-method/)): friendliest full overview — what kanji are, radicals, readings, how to learn.
- **Tae Kim — Guide to Japanese: Kanji** ([guidetojapanese.org](https://guidetojapanese.org/learn/grammar/kanji)): concise, authoritative fundamentals (readings, okurigana, why readings vary). Also clear: [Fluent in 3 Months "What is Kanji?"](https://www.fluentin3months.com/what-is-kanji/).

The things you actually have to learn about kanji (what every intro covers):
1. **What kanji are** — logographic characters from Chinese; ~2,136 everyday "jōyō" kanji; our N5 set ≈ 80.
2. **Radicals / components (部首)** — the recurring building-block symbols; each kanji = **1–4 radicals**. Learned first in the best apps. ← **the owner's instinct is right; this is its own layer.**
3. **Readings** — **on'yomi** (音読み, from Chinese) vs **kun'yomi** (訓読み, native Japanese); common kanji have several of each.
4. **Meaning(s)** — the English gloss(es).
5. **Okurigana (送り仮名)** — kana tails that show inflection (会**う** au) and transitive/intransitive.
6. **Furigana (振り仮名)** — small kana beside/above a kanji giving its reading.
7. **Stroke order & count** — how to write it; our drawing marking already grades this for kana.
8. **Compounds (熟語 jukugo)** — kanji combine into words; which reading applies depends on the word (roughly: on'yomi in 2-kanji compounds, kun'yomi alone/with okurigana).
9. **Look-alikes** — telling similar kanji apart (土/士, 休/体) — we already do this for kana strokes (S-031).

## Every kanji "question type" — our 8 kana types, extended

The kana engine has ~8 exercise types (today): kana→romaji (choice), romaji→kana (choice), **Pairs** (match), **type the romaji**, **listening** (hear→choose/type), tap-to-hear (model audio), **drawing traced** (ghost), **drawing from memory**. A kana has one "noise"; a kanji has three facets — **shape, meaning, reading** — plus a **components** layer, so the type list grows:

**Character tab (kanji in ISOLATION — the "noise + shape", no word around it):**
| # | Type | Facet / our Skill |
|---|---|---|
| 1 | Kanji → meaning (see 水 → "water"; choice/typed) | **Meaning** (new) |
| 2 | Meaning → kanji (pick/write 水 from "water") | Meaning / Recall |
| 3 | Kanji → reading (see 水 → say/type みず・スイ) — **the "noise"** | **Reading** |
| 4 | Reading → kanji (kana/sound → pick 水) | Recall |
| 5 | **Listening**: hear the reading → pick/write the kanji | **Listening** ("hear it, write it down") |
| 6 | Tap-to-hear model audio (hear the reading spoken) | (model audio) |
| 7 | Drawing — traced with ghost | **Draw-guided** |
| 8 | Drawing — from memory (meaning/reading → draw 水) | **Draw** |
| 9 | Look-alike "which is it?" (土/士, 休/体) | discrimination |

**Radicals layer (own section — see below):** radical → name/meaning; name → radical; spot the radical inside a kanji; (optionally) draw the radical.

**Words tab (CONTEXT — everything that needs a word around the kanji):** reading-in-a-word (on vs kun chosen by the compound), okurigana, furigana reading of a sentence, meaning-in-context, example sentences, the theory pages. This is where "learn kanji through words" lives.

→ **The owner's split (2026-12-18, verbatim):** "the leftmost learning place for our hiragana and katakana and some kanji, it should just be like the noises. So you see it and you know what noise to make, or you hear the noise and you can write it down… Whilst our words tab… that's where we will learn the words, the theory, so on and so forth." So: **character tab = shape ↔ reading ↔ meaning (+ radicals) in isolation; Words tab = words/context/theory.**

## Radicals: likely a new section in the character ("leftmost") tab

Owner, 2026-12-18: "kanji['s] made out of different symbols… if there are symbols to memorize before even learning kanji, this in itself could be its own section." Correct, and well-supported (WaniKani teaches radicals first). Likely shape: the leftmost tab holds **hiragana · katakana · radicals · kanji** as sections/scripts, learned roughly in that order; a kanji's `prerequisites` include its radicals (reuse the `KanaScript.prerequisites` idea). Open question how big the radical set is (classical 214 vs a curated ~80–120 that only covers the N5 kanji's parts — probably the latter, to stay small).

## Open questions (owner to decide — **building is blocked on these**)

1. **How is a kanji taught, and what does the voice say?** `(answer: 2026-12-18 — split by tab.)` The owner decided: the **character ("leftmost") tab teaches kanji in isolation** — shape ↔ reading ↔ meaning, "just the noises… you see it and know what noise to make, or you hear the noise and write it down" — **no word context**; **the Words tab teaches the words, readings-in-context and theory.** So "standalone" (old option A) in the character tab, and "through words" (old option B) in the Words tab — not either/or. The voice in the character tab says the **kanji's taught reading** (pick one primary reading per kanji, WaniKani-style, usually on'yomi — see Q4).

2. **Where do kanji live?** `(answer: 2026-12-18 — the leftmost character tab, as sections.)` Not a new bottom-nav tab. The owner wants kanji (and radicals) in the same leftmost tab as hiragana/katakana, as **sections/scripts** (likely hiragana · katakana · radicals · kanji). Words/context stay in the Words tab.

3. **Rollout.** `(answer: 2026-12-20 — A, go with recs. Owner: "Carry on I gues".)` Pipeline + a small batch first (~15 kanji + their radicals) end-to-end, then bulk-add the rest.

4. **Which reading does the character tab teach (and voice) for each kanji?** `(answer: 2026-12-20 — rec: one primary reading per kanji.)` Store all readings; teach/voice **one** (usually on'yomi, or the kun'yomi when the kanji stands alone, e.g. 水→みず). Other readings come through words in the Words tab.

5. **Radicals: own section, and how many?** `(answer: 2026-12-20 — rec: yes, curated set.)` A radicals section in the character tab, learned before kanji; a **curated set covering only the batch's kanji's parts** (grows with the kanji), not the classical 214. Each kanji's radicals become its `prerequisites`.

6. **Do we teach kanji *writing* (drawing) in the character tab, or recognition only?** `(answer: 2026-12-20 — rec: recognition+reading first, drawing gated like kana.)` Drawing behind a Tracing-style gate (owner's "hear it and write it down" says writing matters, but not as the first thing). Can revisit once it's on the phone.

All answered on the owner's "carry on" — **pending their override** if any feels wrong once it's on the phone.

## Checklist

- [ ] Open questions above answered (or "go with recs"), recorded with the owner's words + date
- [ ] Branch `feat/kanji` from `main`
- [x] `data/Kanji.kt` (increment 1) + a `CharItem` study view (increment 2, `lesson/KanjiLesson.kt`); a **Radicals** section in the character tab = the foundational-kanji subset (`Characters.radicalChars`, ~18 of the 80), taught by sound like the rest. (A *shared* `Studyable` over the whole engine was **not** done — it would mean refactoring the load-bearing kana engine; kanji instead run a parallel `KanjiLesson` like `PhraseLesson`. Making that cheap is S-034.)
- [x] Facets are **sound only** (owner, 2026-12-20: "we are just memorizing the characters and sounds at this point without meaning, meaning and such is in the other section") — Reading (char→reading) / Recall (reading→char) / Listening, reusing `Skill.RECOGNIZE`/`RECALL`/`LISTEN`, so **no new Skill** and kana are untouched. **No Meaning facet** (an earlier draft added `Skill.MEANING`; reverted). Meaning/words live on the Words tab. Drawing is a later increment.
- [ ] Words-tab side (separate PR/story if large): reading-in-context, okurigana, example words/sentences, kanji theory in our own words (lean on the Tofugu/Tae Kim intro pages)
- [x] Kanji progress under new keys (`kanji:<char>`; radicals share the kanji key, being a subset) in the same `kana-progress.json` (so the existing backup rules already cover it); `KanjiLessonTest` has a load-an-old-file guard (kanji start fresh, kana untouched)
- [x] Voice: kanji readings flow into `voice_texts.json` via `VoiceClipsTest`; clips made with `tools/make_voice_clips.py --all`; `check_voice_clips.py` green (increment 1)
- [x] (done in S-037) Stroke data: `kanjivg_to_json.py` emits `assets/strokes/kanji.json` for the set (increment 3 — needs the KanjiVG kanji SVGs on /data; drawing exercises then)
- [x] Exercise/session wiring for kanji (increment 2): `KanjiLesson` reuses `MasteryEngine`, `WorkingSet`, `CardWeights`, `Tuning`; `CharExercise` (Intro + Choice: `CharMode` reading/recall/listen); `KanjiLessonViewModel` + `KanjiLessonScreen`; nav `CharLesson`
- [x] UI (open question 2): leftmost tab now has a 4-way section picker (hiragana · katakana · radicals · kanji); `CharacterScreen` grid + Auto practice. Checked on the emulator at default **and** large text (font 1.3, density 480) — grid, intro cards (with audio), meaning/reading choices, feedback and scoring all render and work
- [x] Lesson building: kanji run their own loop (`KanjiLesson`), separate from the kana `SessionBuilder`, so the kana **golden snapshot is unchanged** (`GoldenBehaviourTest` green); kana unit tests all green
- [x] **All 80 N5 kanji** in `Characters` (jlptsensei order; `agent-notes/reference/n5-kanji-curriculum.md` is the source of truth), each with one taught hiragana reading (guarded to be one of its own on/kun readings) + full on/kun for later. No non-N5 characters.
- [x] Docs: `CLAUDE.md` `data/Kanji.kt` bullet updated for sound-only / 80 N5 / radicals-as-subset; `agent-notes/reference/n5-kanji-curriculum.md` added as the N5 source of truth
- [ ] Tests and lint pass (no new lint warnings); `ship-release` skill for branch → preview APK → sign-off

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Round 2 (2026-12-20): teach kanji by **meaning**, not an isolated sound

Increments 1–2 shipped the character tab as **shape ↔ one isolated reading, no meaning**. Trying the preview, the owner questioned that, and he's right: it's the least standard way to learn kanji. This round pivots the character tab to **shape ↔ meaning** and pushes readings-in-context to the Words tab. Supersedes the "sound only" facet decision in increments 2–2b (the pipeline, the 80-kanji data, the 4 sections, the voice fix all stand).

### Goal

Owner, 2026-12-20 (verbatim):
> How is kanji usually learned? Through reading and in context? Is just memorizing symbols and sounds not usual?

> But kanji also has different meaning depending on the kanji around it, so this also doesn't work perfectly.

> If a kanji has a few meaning add them all

He approved the two-layer model after I explained it (below), then: **"Yes! Do this story next."**

Done looks like:
- The character tab asks **"what does this kanji mean?"** (shape → meaning) and **"which kanji means X?"** (meaning → shape) — not an isolated reading.
- **All** of a kanji's core meanings are taught and shown (日 = "day, sun"; 本 = "book, origin").
- The tab is framed honestly as the **building-block meaning**; real readings and real (compound) meanings are learned in words on the Words tab.
- Readings stay in the data (for the Words tab and any audio); kana study is untouched.

### Why this model (the discussion, for a fresh session)

- Pure "symbol → one sound" is the least common method: a lone kanji has several readings, so the one you drill often isn't the contextual one.
- The owner's deeper point: **meaning is contextual too** (大 "big" → 大人 "adult", 大家 "landlord"). Nothing in isolation is "perfect."
- Resolution (mainstream, Heisig / WaniKani / Genki): the isolated kanji is a **scaffold / mnemonic**, not the source of truth. A kanji has a stable *core sense* that makes compounds *learnable*; the real meaning + reading always live in the **word**. So every serious method is two layers:
  - **Kanji layer = character tab**: shape ↔ core meaning(s). A hook, labelled as such.
  - **Vocabulary layer = Words tab**: real readings and meanings in context (later work / its own story).
- Core meaning is a far stronger isolated hook than an isolated reading, which is why meaning (not sound) is the character-tab facet.

### Design / plan

- **Data (`data/Kanji.kt`):** add `meanings: List<String>` to `Kanji` (all core meanings, taken from the Meaning column of `agent-notes/reference/n5-kanji-curriculum.md`). Keep `taughtReading` / `onYomi` / `kunYomi` (Words tab + audio). This re-adds the field removed in 2b, now as a list.
- **Facets (`lesson/KanjiLesson.kt`):** `CharMode` becomes meaning-based — `MEANING` = shape → meaning, `RECALL` = meaning → shape. **Drop the listening facet.** Reuse `Skill.RECOGNIZE` (shape→meaning) and `Skill.RECALL` (meaning→shape) so there's still **no new Skill** and kana are untouched; progress stays under `kanji:<char>`. (Impl note: `Skill.RECOGNIZE`'s label is "Reading" — only shown on the *kana* Progress tab, which ignores `kanji:` keys, so the mismatch is invisible; don't rename it.)
- **All meanings:** the intro and feedback show every meaning ("day, sun"). For shape→meaning the options are meaning-strings (target = its full meaning list); for meaning→shape the prompt is the meaning list and the options are kanji. Options must not be **ambiguous**: no two choices may share a shown meaning in one question (guard in `KanjiLessonTest`).
- **Radicals section:** now teaches each foundational kanji's **meaning / name** (一 "one", 人 "person", 口 "mouth") — the classic radical approach. Same `Characters.radicalChars` subset, same `kanji:` keys.
- **UI (`ui/kana/CharacterScreen.kt`, `KanjiLessonScreen.kt`):** tiles show kanji + meaning(s); intro/choice/feedback cards show meaning(s). Tab subtitle names it the *building-block meaning*, with "real meanings & readings are in words (Words tab)".
- **Docs:** flip the "How the app uses this" section of the curriculum MD to the two-layer model (meanings are taught content now); update the `data/Kanji.kt` bullet in `CLAUDE.md`.

Worked examples (become table-driven tests):
- 日 `meanings=["day","sun"]`: shape→meaning shows "day, sun" as the right option among 3 other kanji's meanings; meaning→shape prompts "day, sun" with 日 among 3 other kanji.
- 大 `meanings=["large","big"]`; its options never include another kanji also showing "big/large".

### Open questions (Round 2)

1. **Keep the reading audio on the character tab?** A play button that says the kanji's `taughtReading` as *supplementary* exposure (we have the clips), vs. dropping sound from this tab entirely (readings are the Words tab's job). *Recommendation:* keep it as an optional play button, not a tested facet. `(answer: 2026-12-21 — kept, built: ▶ on the intro/meaning cards and tap-to-play on grid cells; not a question. Done on my recommendation since the owner said "just merge all changes" — owner can switch to meaning-only if preferred.)`
2. **Drawing/writing on the kanji side** — unchanged from increment 3 (later, behind a Tracing-style gate). `(answer: built in S-037, 2026-12-27)`
3. **Which meanings?** `(answer: 2026-12-20 — all of them, owner: "If a kanji has a few meaning add them all".)` Use every meaning the curriculum MD lists, verbatim.

### Decisions (Round 2)

- 2026-12-20: Character-tab core = shape ↔ meaning(s); readings move to the Words-tab layer. The tab is a scaffold, not the source of truth. (owner approved)
- 2026-12-20: Teach **all** of a kanji's core meanings. (owner)

### Checklist (Round 2)

- [x] `Kanji.meanings: List<String>` filled from the curriculum MD (all meanings); `KanjiDataTest` asserts every kanji has ≥1 non-blank meaning, and no two kanji share a meaning string
- [x] `CharMode` → meaning facets (`MEANING` shape→meaning, `RECALL` meaning→shape); listening dropped; reuse `Skill.RECOGNIZE`/`RECALL`; `kanji:` keys unchanged
- [x] Options never ambiguous (no shared shown meaning in a question); `KanjiLessonTest` updated for the meaning model
- [x] `CharacterScreen` tiles + `KanjiLessonScreen` intro/choice/feedback show meaning(s); meaning framing in the tab subtitle
- [x] Open question 1 (audio) answered — kept as an optional ▶ play button (intro/meaning cards) + tap-to-play on grid cells; not a tested facet
- [x] Radicals section teaches the kanji's meaning, same as the kanji section (radical = one of the N5 kanji)
- [x] Curriculum MD "How the app uses this" + `CLAUDE.md` `data/Kanji.kt` bullet + `add-character` skill updated to the meaning model
- [x] Emulator-tested at default **and** large text (grid shows meanings, intro char+meaning+▶, "What does it mean?" + "Which character means this?" choices, feedback "Nice! 一 one / いち") — `emulator-test` skill
- [x] Full unit suite + lint green (13 pre-existing lint findings, no new); kana golden snapshot unchanged
- [x] `ship-release`: merged on PR #25, shipped in **v0.1.90** (owner: "just merge all changes")

### Sign-off — Round 2 (do not remove)

- [ ] Everything in the Round 2 checklist is ticked, and the whole test suite and lint pass
- [ ] CI green on PR #25
- [ ] Nothing outside *Scope* changed (`git diff --stat`)
- [ ] Branch pushed, PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-20 (Round 2 planned, branch `feat/kanji`): trying the preview, the owner asked whether "memorizing symbols and sounds" is really how kanji is learned, and noted meaning is context-dependent too (大 big → 大人 adult). Discussed the mainstream **two-layer model**: the isolated kanji is a scaffold (core meaning + shape), real readings/meanings live in words. Owner approved pivoting the character tab from sound → **meaning**, teaching **all** of a kanji's meanings, and said "Do this story next." Wrote the Round 2 section above (goal, why, design, one open question — whether to keep supplementary reading audio, checklist, fresh sign-off). **Not built yet** — awaiting the owner's answer on the audio question, then build. The sound-only increments 1–2b stay on the preview until Round 2 replaces the facet.

- 2026-12-20 (increment 2b — reworked after owner feedback, branch `feat/kanji`): two corrections from the owner while trying the preview. (1) *"we are just memorizing the characters and sounds at this point without meaning, meaning and such is in the other section"* → **dropped the whole Meaning facet**: reverted `Skill.MEANING` out of `Progress.kt`/`Kana.kt`/`ProgressScreen`/`ExerciseFactory`; kanji now use only `Skill.RECOGNIZE`/`RECALL`/`LISTEN`, so there's no new Skill at all and kana are literally unchanged. `CharItem` is now `(char, reading)` with no meaning; `CharMode` = reading / recall / listen; the grid tiles and intro/choice/feedback cards show char + reading only. (2) *"radicals and kanji consist of only N5 curriculum content … take away radical and kanji that is not in N5"* + the AskUserQuestion answer **"Radicals = N5 kanji only"** → dropped the separate `Radical(char, name, altNames)` class; `Characters` is now **all 80 N5 kanji** (jlptsensei order, saved as `agent-notes/reference/n5-kanji-curriculum.md`), and the **radicals section = `Characters.radicalChars`**, the ~18 foundational kanji (一 二 十 … 雨), a subset taught by the same sound facets. Radicals share the `kanji:<char>` progress key (a radical *is* one of the kanji). Added 48 new reading clips in all 3 voices via `make_voice_clips.py --all` (also fixed its reading-validator to accept 2-char long vowels like こう→コオ, which it had only allowed for words); clip check green; bumped the per-voice/total size caps in `VoiceClipsTest` for the bigger set. Rewrote `KanjiDataTest`/`KanjiTableExportTest`/`KanjiLessonTest` for the sound-only model. Full unit suite + lint green (same 13 pre-existing findings); **re-verified on the emulator**: kanji grid (char+reading, "know the sound it makes"), radicals grid (the 18 foundational kanji), intro card (char+reading+audio, no meaning), recall choice (reading→character), feedback "Nice! 日 ひ". Next: owner tries the updated preview; then drawing (increment 3) + Words-tab meaning side.

- 2026-12-20 (increment 2, branch `feat/kanji`): **kanji & radicals are now studiable in the app.** Added `Skill.MEANING` (kanji-only; contained its ripple by excluding it from `Kana.skills`, `ProgressSummary.skillStrengths` and the kana Progress tab, so kana %/golden snapshot are unchanged). Built `lesson/KanjiLesson.kt` (a `CharItem` study view over kanji + radicals, a near-copy of `PhraseLesson` on the mastery engine — `WorkingSet`/`CardWeights`/`Tuning`), `CharExercise` (Intro + 4 choice modes: meaning, recall, reading, listening). UI: the leftmost tab's picker now has four sections (hiragana · katakana · radicals · kanji, `ui/kana/Sections.kt`); `CharacterScreen` is the radicals/kanji grid + "Auto practice"; `KanjiLessonScreen`/`KanjiLessonViewModel` mirror the Words tab; nav key `CharLesson`. Progress saved under `kanji:`/`radical:` keys in the existing file (backup already covers it). Tests: `KanjiLessonTest` (facets, gating, options never ambiguous, % known, **load-an-old-file guard**). Full unit suite + lint green; **verified on the emulator** (section switch, grid, intro cards with audio, meaning/reading choices, feedback, scoring) at default and large text (font 1.3 / density 480). **Decision:** did *not* refactor the whole engine to a shared `Studyable` (too risky for the load-bearing kana engine) — kanji run a parallel loop; S-034 researches making that cheap. **Not done this increment:** kanji *writing/drawing* (increment 3, needs KanjiVG kanji SVGs on /data), the Words-tab context side, and bulk N5 (still the 16-kanji seed). Next: owner tries the preview APK; if good, bulk-add N5, then drawing.

- 2026-12-20 (increment 1, branch `feat/kanji`): built the data layer + audio pipeline. `data/Kanji.kt` = `Radical`, `Kanji`, `Characters` (seed: 15 pictographic N5 kanji that double as the foundational radicals + 丨; meanings, one taught hiragana reading each, on/kun, radical links). Taught readings now flow into `voice_texts.json` (VoiceClipsTest) and have clips in all 3 voices; `tools/kanji_table.json` exported for the Python tools; `KanjiDataTest` guards the data. Tests + clip check green. **Next (increment 2):** a `Studyable`/`CharItem` interface over the `Kana`-typed engine (Progress/MasteryEngine/cards/picker/exercises all take `Kana` today) so kanji + radicals can be studied; then the character-tab sections (dropdown: hiragana/katakana/radicals/kanji), the Meaning facet/Skill, and kanji exercises. Strokes (increment 3) need the KanjiVG kanji SVG set downloaded to /data.

- 2026-12-20: Owner said "Carry on I gues" (carry on) and chose to build S-033. Adopted the recommended answers to Q3–Q6 (small batch first; one primary reading per kanji; radicals as a curated section learnt first; recognition+reading before writing), pending owner override. Branch `feat/kanji`. Starting with grounding + the data model.

- 2026-12-18 (research round, owner asked how other apps/forums/intro-pages handle kanji): added the Research, fundamentals, question-type and radicals sections. Owner decisions recorded: character ("leftmost") tab teaches kanji in **isolation** (shape↔reading↔meaning, "just the noises"), Words tab teaches words/context/theory (Q1); kanji + radicals are **sections in the leftmost tab**, not a new bottom-nav tab (Q2); **radicals are their own section** learned before kanji (owner: "symbols to memorize before even learning kanji… could be its own section"). New open questions: which single reading to teach/voice per kanji (Q4), radical set size (Q5), writing vs recognition-only (Q6). Sources in the Research section (Duolingo blog, WaniKani knowledge base + forum, Tofugu, Tae Kim, italki, Fluent in 3 Months). Still **not started** — blocked on Q3–Q6.
- 2026-12-18: Story written from the owner's request to add N5 kanji + an easy add-a-character pipeline. Owner doesn't want to decide the kanji-teaching questions yet, so they're recorded as open questions 1–3 with recommendations. Grounded in `data/Kana.kt`, `KanaScript`, `VoiceClipsTest`/`voice_texts.json`, `make_voice_clips.py`, `check_voice_clips.py` (S-022), `kanjivg_to_json.py`, the engine and `ui/HomeScreen.kt`. Key finding: the kana side is already a derive-from-data pipeline (sounds, tables, strokes), but kanji don't fit the `Kana` model (meaning + multiple readings, ambiguous lone-char sound), so they need their own item type — hence the open questions. N5 list compiled from jlptsensei/ejable/kanji.jepang.org (no official list exists). **Not started** — blocked on the open questions.

- 2026-12-21 (Round 2 built, branch `feat/kanji`): owner — "change the kanji so that it gives us a general meaning to individual kanji rather than sounds … just merge all changes". Built the meaning pivot: `Kanji.meanings` filled for all 80 from the curriculum MD (all meanings, most common first); `CharItem(char, reading, meaning)`; `CharMode` = `MEANING` (see→meaning) + `RECALL` (meaning→shape), `LISTEN` dropped; `allSkills`/`skills` now `[RECOGNIZE, RECALL]`; `options()` dedups by meaning. The reading is kept as an optional ▶ play button (intro + meaning cards) and tap-to-play on grid cells — not a question (open-Q1 resolved on my recommendation, owner said merge). UI: grid cells show meaning, lesson prompts "What does it mean?" / "Which character means this?", summary/feedback show char + meaning. Tests rewritten (`KanjiDataTest` adds meaning guards incl. no-shared-meaning; `KanjiLessonTest` meaning facets; `KanjiTableExportTest` exports `meanings`). Docs updated (CLAUDE.md, curriculum MD, add-character skill). Still to do: regenerate `tools/kanji_table.json` (export test), full suite + lint, emulator check, preview. Ridealong with S-035 (Azure voices) on the same PR.

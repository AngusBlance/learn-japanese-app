# S-007: Words tab (beginner vocabulary from the owner's book)

| | |
|---|---|
| **Platform** | Android |
| **Status** | section 1 (Greetings) merged (PR #11); rest in backlog |
| **Branch** | `feat/words-greetings` (from `main`) |
| **PR** | - |
| **Related** | S-010 (spacing, shared with kana), S-012 (notes and quizzes), S-005/S-006 (katakana, dakuten: many book words need them) |

## Goal

As a learner working through a beginner Japanese book, I want its vocabulary in the app, practised in every direction with the same per-skill scoring as the kana, so that the words I study in the book actually stick.

The owner, 2026-12-15: "add a story for the words section I give you begginer words from a book for you ... It will also have some sort of spaced repition thing again, same system as for memorising the hirigana for reading writing both ways etc."

Done looks like:
- The Words tab lists the book's words grouped by chapter/lesson, each with a % known and a stats sheet like the kana.
- Auto practice works on the weakest words.
- "Choose words" lets you pick a chapter.
- Lessons and Stages work for words just like for kana.

## First words: greetings (owner's textbook, p. 32)

The owner, 2026-12-16: "This is also the very first words we will add."

| Kana | Book romaji | Meaning |
|---|---|---|
| おはよう。 | Ohayoo. | Good morning. |
| おはよう ございます。 | Ohayoo gozaimasu. | Good morning. (polite) |
| こんにちは。 | Konnichiwa. | Good afternoon. |
| こんばんは。 | Konbanwa. | Good evening. |
| さようなら。 | Sayoonara. | Good-bye. |
| おやすみ(なさい)。 | Oyasumi (nasai). | Good night. |
| ありがとう。 | Arigatoo. | Thank you. |
| ありがとう ございます。 | Arigatoo gozaimasu. | Thank you. (polite) |
| すみません。 | Sumimasen. | Excuse me.; I'm sorry. |
| いいえ。 | Iie. | No.; Not at all. |
| いってきます。 | Itte kimasu. | I'll go and come back. |
| いってらっしゃい。 | Itterasshai. | Please go and come back. |
| ただいま。 | Tadaima. | I'm home. |
| おかえり(なさい)。 | Okaeri (nasai). | Welcome home. |
| いただきます。 | Itadakimasu. | Thank you for the meal. (before eating) |
| ごちそうさま(でした)。 | Gochisoosama (deshita). | Thank you for the meal. (after eating) |
| はじめまして。 | Hajimemashite. | How do you do? |
| 〜です。 | ... desu. | I am .... |
| よろしく おねがいします。 | Yoroshiku onegai shimasu. | Nice to meet you. |

Notes for building this set:
- **The book's note:** the last syllable of こんにちは and こんばんは is written は but read *wa*.
- **Kana these need:** が/ご/ざ/だ/ば/じ/で, small っ and small ゃ (いってらっしゃい). So S-006 lands first, or these show romaji under kana not learnt yet (question 3).
- **Long vowels:** the book writes them doubled (*ohayoo*, *arigatoo*, *sayoonara*). Typing should accept *ohayoo*, *ohayou* and *ohayō*.
- **Optional parts in brackets:** (なさい) and (でした) are optional. Store a short and a long form, and accept either.
- **No `meaning` gaps:** 〜です is a pattern, not a word. Treat it as a phrase card ("I am …"), or move it to a grammar note (S-012).
- **What goes in the repo:** only this transcribed list; book scans stay out.

## Section 1: Greetings (built 2026-12-16)

The owner, 2026-12-16, sending the greetings page and its explanation page: "this can be the content for the first word section. Add this as maybe section 1? Greetings with a reading and practice section. Make practice run on the same engine as our hirigana memorisation section".

What was built:
- **Words tab** (`ui/words/WordsScreen.kt`): one card per section, "1 · Greetings", with % known, **Read** and **Practise**.
- **Read** (`SectionReadScreen`): every phrase with kana, book romaji, meaning, a one-line note, its % and a speaker button. Below them are the explanation-page notes as cards, written in our own words: short or long forms, は said "wa", long vowels, saying good-bye (じゃあ、また / しつれいします), すみません and いいえ, leaving and coming home, meals and meeting people. "Practise these" starts a lesson.
- **Practise** (`lesson/PhraseLesson.kt`, `ui/words/PhraseLesson*.kt`) uses the kana engine's parts:
  - the same `WorkingSet`, with learning steps 2/4/8 and a missed phrase coming back;
  - the same `CardWeights` card weight and lapse boost;
  - the same check-ups and new-item gates from `Tuning` (8 in progress, 60% choice line, 3 new per lesson);
  - the same `MasteryEngine` scoring through `ProgressRepository.record`.
  - Each new phrase gets a "New phrase!" card first.
  - Questions: kana → meaning (Reading), meaning → kana (Recall), type the romaji (Typing, from 30% Reading) and hear it → kana (Listening, from 50% Reading, only with a Japanese voice).
  - Length is the Kana tab's session length.
- **Data** (`data/Phrases.kt`): `WordBook.sections`, with each `Phrase` keeping kana, book romaji, meaning and note. Typing accepts the book's spelling, "ou"/"ō" for long vowels, any spacing or capitals, and the short or long form of the bracketed parts.
- **Progress** is saved in the same file as the kana under `word:<id>` keys, so there's no migration, old files load unchanged, and backups include it. Kana scores, the Auto picker and the golden lessons are untouched.

Defaults used for the open questions (owner can change any):
- **Q2 kanji:** none, since the page has none.
- **Q3 unknown kana:** phrases are shown with romaji from the start. The engine is the kana one, but phrases don't wait for their kana to be learnt.
- **Q4 starter words:** untouched; they still feed the kana lessons' word questions.
- **Format:** the list lives in Kotlin (`WordBook`) rather than a JSON asset and importer. This is simpler at 19 phrases; revisit when chapters pile up.
- Small っ (いってきます, いってらっしゃい) isn't taught on the Kana tab yet. It shows up here anyway.

Not done yet (rest of this story): per-phrase stats sheet, choosing phrases, Stages for words, the `lesson_bot.py` words mode (a scratch bot played a full lesson for this PR).

## Scope

**May change:**
- `data/` (a word model, a word-list asset, and progress generalised from kana to "items")
- `lesson/` (word exercises and stages)
- `ui/words/` (new)
- `ui/HomeScreen.kt` (replace the placeholder)
- tests
- `tools/` (a word-list importer)
- docs

**Must not change:**
- Kana behaviour and scores.
- Existing saved progress must load unchanged. Migrate the saved file format, never reset it.

## Context

- **Today**: `data/Words.kt` has 57 hand-picked words using only the 46 basic hiragana. Each word is just `kana` + `meaning`. They're used by the "type words" exercise and the Words Stages stage.
- **Progress is kana-only**:
  - `ProgressRepository` saves `Map<String, KanaProgress>` (keyed by the kana character).
  - `KanaProgress` holds a `SkillStat` (score, attempts, correct, lastPracticed) per `Skill`.
  - Words need the same idea under their own key, e.g. `word:<id>`, with their own skills.
- **Proposed word skills**, mirroring the kana:
  - Reading: word → meaning
  - Recall: meaning → word
  - Typing: type the romaji of the word
  - Listening: hear it → pick the word
  - Writing (later): draw it, kana only
  - Kanji reading, if the book uses kanji
- **"Same system as hiragana"**:
  - Today that means weakest-first practice with a score per skill that moves 30% toward right/wrong.
  - Scores don't fade with time yet, so it isn't true spaced repetition.
  - S-010 adds time-based spacing. Build words on the shared item model so S-010 covers kana, words and note quizzes in one go.
- **Word data**:
  - Store it as an asset, e.g. `assets/words/<book>.json`, with these fields:
    - id
    - kana
    - kanji (optional)
    - romaji
    - meaning(s)
    - part of speech
    - book chapter/lesson
    - optional example sentence
  - A small `tools/` script turns whatever the owner sends (pasted list, CSV, photos transcribed) into that JSON, so new chapters are easy to add.
  - Keep book content to the word list itself: no scanned pages or long passages in the repo.
- **Words with katakana, dakuten or small kana** (most real book words) can't be typed or read with only basic hiragana yet. Either show them with a "learn ご first" hint, or bring forward S-005/S-006.

## Open questions

1. **Which book, and in what form will the words come?** (answer, 2026-12-16: photos of the textbook pages; greetings first. I transcribe, the owner checks.)
2. **Kanji: show them, quiz them, or ignore them for now?** *Recommendation:* show kanji beside the kana for reference, but quiz only kana/romaji/meaning until kanji is its own story. (answer: pending)
3. **Words with kana you haven't learnt** (katakana, が, きゃ): hide them, or allow them with the reading shown? *Recommendation:* allow them, with romaji shown under unknown kana. Hiding would gut the book list until S-005/S-006 are done. (answer: pending)
4. **Keep the current 57 starter words?** *Recommendation:* keep them as a "Starter" set under the book chapters. (answer: pending)

## Checklist

- [x] Owner sends the first words (greetings, 2026-12-16)
- [ ] Owner checks the transcription above; open questions 2-4 answered (defaults used for section 1, see above)
- [x] Progress for words: `word:<id>` keys in the same file, no migration needed; kana progress unaffected (`PhrasesTest`)
- [x] Section 1 Greetings data (`data/Phrases.kt`) with notes from the explanation page
- [ ] Owner checks the section 1 text on the phone
- [x] Word skills and exercises: word→meaning, meaning→word, type the romaji, sound→word
- [x] Words tab: sections, per-phrase % known, Read page, Practise on the kana engine
- [ ] Later: stats sheet, Choose words, Stages
- [x] Unit tests for phrase lessons (`PhrasesTest`); emulator run: Words tab, Read, a full 20-question lesson with misses, summary
- [ ] Docs: CLAUDE.md, vision.md (Words tab), decisions.md

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Rewritten from the backlog stub after the owner described it: words come from a beginner book they're using, practised in every direction with the same scoring as the kana. Waiting for the word list.
- 2026-12-16: Owner sent the greetings page as the very first words. Transcribed above (19 phrases). Most need dakuten or small kana, which ties this to S-006.
- 2026-12-16: Owner sent the explanation page too and asked for section 1 with Read and Practise on the kana engine. Built on `feat/words-greetings` (see "Section 1"). On the emulator a full lesson went: 3 new phrases with intro cards, choice questions first, typing once Reading passed 30%, missed phrases back 2-4 questions later, and the summary showed 0% → 35/37/19%. The counter first read 1/25 instead of 1/23 because queued intro cards were counted twice. Fixed, with a test.
- 2026-12-17: Brought up to date with `main` (S-022 voice work). Phrases now have recorded clips too (18 more, all 214 clips are 407 KB; `make_voice_clips.py` accepts long vowels like さようなら = sayōnara and は said "wa" inside phrases). The phrase screens use `play` for tapped speaker buttons and `speak` for automatic sound, and the lesson bar has the mute button; muting leaves out listening questions mid-lesson (`PhraseLesson.listeningNow`). Checked on the emulator with Google's speech engine off: phrase speaker buttons play the clips. Owner signed off, 2026-12-17: "can you merge and build everything that is not pushed/merged yet and put it into the big main apk pls".

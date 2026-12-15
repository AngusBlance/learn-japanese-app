# S-007: Words tab (beginner vocabulary from the owner's book)

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog (first words received) |
| **Branch** | `feat/words-tab` (from `main`) |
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
- [ ] Owner checks the transcription above; open questions 2-4 answered
- [ ] Generalise progress from kana to items (kana + words) with a saved-file migration; existing kana progress loads unchanged (unit test with an old file)
- [ ] Word list asset + importer script; first chapter imported and checked by the owner
- [ ] Word skills and exercises: word→meaning, meaning→word, type the romaji, sound→word
- [ ] Words tab: chapters, per-word % known, stats sheet, Auto practice, Choose words, Mixed/Stages
- [ ] Unit tests for word sessions and stages; emulator run with `lesson_bot.py` (taught to answer word exercises)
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

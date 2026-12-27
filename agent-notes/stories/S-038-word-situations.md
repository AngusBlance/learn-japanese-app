# S-038: Words in real situations: what would you say?

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog (questions 1–5 need the owner) |
| **Branch** | `feat/word-situations` (from `main`) |
| **PR** | - |
| **Related** | S-007 (Words tab, section 1 Greetings), S-010 (daily review), S-008 (Speaking: could reuse these), S-012 (notes with quizzes), S-014 (listen and type) |

## Goal

As the learner, I want to be put in a situation, or spoken to by someone, and have to reply with the right phrase, so I know I can use a phrase and not just recognise it.

Owner, 2026-12-27, with a photo of their textbook's practice page for the greetings:

> add a story to add these questions to the words section. Make it so that they make sense in context with the app, where the answers are for section 1 greetings. Question B could be a fake person we make in the app says one of the things to us and we have to reply. These are harder and may be handed to a user to answer later on, once they have learned the word, if they get it wrong maybe they did not learn the word. Easy could be multiple choice hard is typing it with no hints, maybe some in-between?

Done looks like:
- While practising Greetings, a phrase I've learned comes back as a situation: "It's 1 pm and you bump into your neighbour. What do you say?"
- Sometimes a made-up person says something to me, out loud and in a speech bubble, and I reply.
- It starts as multiple choice, then typing with a hint, then typing with no help.
- Getting one wrong lowers that phrase's score and brings the phrase back in normal practice.

## Scope

**May change:**
- `data/Phrases.kt` or a new `data/Situations.kt`, `lesson/PhraseLesson.kt`, `Tuning.kt`
- `ui/words/` (`PhraseLessonScreen`, `PhraseLessonViewModel`; `WordsScreen` only if question 3 = yes)
- Voice clips for new lines, `VoiceClipsTest`, `tools/voice_texts.json`, tests, docs

**Must not change:**
- The four phrase questions there today, and what a phrase's "% known" is made of.
- The saved progress format (`kana-progress.json`): new keys only, no new fields and no new `Skill`.
- Kana and kanji lessons; the golden snapshot stays identical.
- Signing key, `applicationId`, rising `versionCode`.
- **The textbook page stays out of the repo.** The situations below cover the same cases in our own words.

## Context

- Section 1 has 19 phrases (`WordBook.greetings` in `data/Phrases.kt`). **Every situation on the owner's page can be answered with one of them.**
- `PhraseLesson` asks: kana → meaning (`RECOGNIZE`), meaning → kana (`RECALL`), type the romaji (`TYPE`, once Reading is 30%), hear it → pick it (`LISTEN`, once Reading is 50%).
- **Typing today isn't recall:** `TypeCard` shows the phrase in kana and you type its romaji. Nothing yet asks you to produce a phrase from nothing, which is what "no hints" adds.
- `Phrase.accepts` allows any long-vowel spelling, spaces, capitals, and the short or long form of (なさい) / (でした). It only reads romaji: kana typed on a Japanese keyboard is always wrong.
- Scores: `MasteryEngine`. From 0, right answers go 20 → 40 → 58 → 73 → 84%. A first wrong answer takes 25% of the score.
- Other keys can live in the same progress file: theory quizzes save under `theory:…`, and the Progress tab ignores keys it doesn't know.
- Every spoken line needs a clip in both voices (`VoiceClipsTest` fails without one). Making clips needs the Azure key on the owner's machine, **not available in a cloud session**.

## Design

### The situations

`accepts` = right. `close` = right idea, wrong form: gets its own explanation (see Marking).

**A. Situations**

| id | Shown to the learner | Accepts | Close |
|---|---|---|---|
| `neighbour-afternoon` | It's 1 pm. You bump into your neighbour, Ogawa-san. | こんにちは | - |
| `teacher-morning` | You walk into class in the morning. Your teacher, Mori-sensei, is there. | おはよう ございます | おはよう |
| `friend-morning` | Your friend Yuki sits down next to you before the first lesson. | おはよう | おはよう ございます |
| `train-foot` | The train is packed, and you step on someone's foot. | すみません | - |
| `dropped-book` | You drop your book. A stranger picks it up and hands it to you. | ありがとう ございます, すみません | ありがとう |
| `teacher-evening` | It's 8 pm. You run into Mori-sensei at the convenience store. | こんばんは | - |
| `bedtime` | You've been watching TV with your host family, and now you're off to bed. | おやすみ(なさい) | - |
| `leaving-home` | You're at the front door, on your way out. Your host mother is in the kitchen. | いってきます | - |
| `back-home` | You open the front door after a long day. | ただいま | - |
| `before-eating` | Dinner is on the table, and you're about to start. | いただきます | - |
| `after-eating` | You've finished the last bite. | ごちそうさま(でした) | - |

**B. Someone speaks to you.** The page has only the introduction. The other rows are added so that phrases that are *replies* get used too.

| id | Who, and what they say | You reply | Close |
|---|---|---|---|
| `reply-thanks` | Ogawa-san, after you hold the door: ありがとう ございます | いいえ | - |
| `reply-leaving` | Your host mother, at the door: いってきます | いってらっしゃい | - |
| `reply-home` | Your host mother, coming in: ただいま | おかえり(なさい) | - |
| `reply-goodbye` | Mori-sensei, on the last day of school: さようなら | さようなら | - |
| `meet-someone` | Someone new: はじめまして。(name)です。よろしく おねがいします。 | three steps, below | - |

`meet-someone` is one conversation in three short replies, each marked by itself:
1. はじめまして
2. (your name)です. Any name counts: at least one letter, then *desu*.
3. よろしく おねがいします

Together, A and B use all 19 phrases.

**The people** are ours, not the book's: Mori-sensei (teacher), Ogawa-san (neighbour), Yuki (friend), a host mother, and one new person to meet. Each is a name and a simple drawn avatar in the Matcha Garden colours (question 5).

### Three levels

| Level | What you do | When (score for this situation) |
|---|---|---|
| Easy | Pick from 4 phrases | under 35% |
| Medium | Type it, with a hint: the first letter and a blank for each other letter (こんばんは: `k _ _ _ _ _ _ _`) | 35% to under 70% |
| Hard | Type it with no hint | 70% and up |

- With today's scoring that's 2 right at Easy, 2 at Medium, then Hard. A wrong answer lowers the score, so it can drop you back a level by itself.
- Wrong options never include another accepted answer: no すみません when the answer to `dropped-book` is ありがとう ございます. The *close* one is always an option when there is one.
- For step 2 of `meet-someone`, Easy uses a sample name in the right option; Medium hints only `_ desu`.
- The meaning in English never shows before you answer: the situation is the question.
- Kana typed on a Japanese keyboard counts as well as romaji (new, for these questions only).

### When they come up

- A situation unlocks when its phrase is learned: the average of **Reading and Recall is 60% or more** (`Tuning.UNLOCK`). Not "% known", because that includes Listening, which never rises for someone who keeps the app muted. `meet-someone` needs all three of its phrases; a situation with two accepted answers needs the first.
- They're mixed into normal Practise: at most every 4th question, and never the same situation twice in one lesson, except once more after a miss.
- Which one: by `CardWeights` on the situation's own score, so weak ones and ones not seen for a while come first.
- New numbers go in `Tuning.kt`: `SITUATION_EVERY = 4`, `SITUATION_HINT = 0.35f`, `SITUATION_HARD = 0.7f`.

### Marking

| Answer | Situation's score | The phrase's score | Feedback |
|---|---|---|---|
| Right | up | unchanged | the phrase, and why it fits |
| Close | down | unchanged (you know the phrase, not when to use it) | "Right greeting, but too casual for a teacher" |
| Wrong | down | **Recall goes down**, as a normal miss, and the phrase returns to practice within a few questions | the right phrase, and why |

- Situation scores are saved under `situation:<id>` with `Skill.RECALL`. That needs no new `Skill` or fields, and old progress files load.
- A wrong answer also calls `PhraseLesson.onAnswer(phrase, false)`, which already brings a missed phrase back.
- If Recall drops enough, the situation locks again until the phrase is relearned. That's the owner's "maybe they did not learn the word".

### Code

- `Situation(id, scene, speaker, says, accepts, close, why)` as data next to its `WordSection`, so later sections add their own without new code.
- `PhraseExercise.Situation(situation, step, level, options)`, a new card in `PhraseLessonScreen`. Share the text field with `TypeCard` rather than copying it.
- The person's line plays automatically unless muted, with ▶ to replay. It's always written in the bubble too, so it works on mute.
- The person's lines reuse phrase clips that exist. **Only the new person's "(name)です" needs a new clip.**

**Not in this story:** answering by voice (S-008), free conversation or AI marking, situations in the daily review, other Words sections.

## Open questions

1. **Does a wrong answer lower the phrase's own score?** *Recommendation:* yes, but not when you were only too casual or too polite. (answer: pending)
2. **What should the in-between level be?** (a) type with the first letter and blanks, or (b) build the phrase from shuffled kana tiles. *Recommendation:* (a), as it leads straight into typing with no hint. (answer: pending)
3. **Only mixed into Practise, or also a "Situations" button on the Greetings card?** *Recommendation:* only mixed in at first, since you wanted them to turn up once a phrase is learned. (answer: pending)
4. **Should using phrases show anywhere, like "Situations: 6 of 16"?** *Recommendation:* yes, one small line on the Greetings card. "% known" stays as it is. (answer: pending)
5. **Who are the people?** *Recommendation:* the names above with simple drawn faces. Happy to use your own names. (answer: pending)

## Decisions

- 2026-12-27: Situations unlock after a phrase is learned, get harder in steps from multiple choice to typing with no hints, and a miss counts against the phrase - owner's request.
- 2026-12-27: Four replies added beyond the textbook page, and all situations written in our own words - otherwise phrases like いってらっしゃい and いいえ would never be used, and book text stays out of the repo. (Agent's call.)

## Checklist

**Data**
- [ ] Questions 1–5 answered
- [ ] Owner has checked the two tables of situations
- [ ] Situations added; tests: every answer is a real phrase id, ids are unique, `accepts` and `close` don't overlap, and every phrase in the section is used
- [ ] Clip made for the new line in both voices; `VoiceClipsTest` covers the people's lines; `tools/check_voice_clips.py` passes

**Lesson** (unit tests with a seeded `Random`, next to `PhrasesTest`)
- [ ] Locked until Reading and Recall average 60%; also unlocks for someone who always has the app muted
- [ ] At most every 4th question; no repeats in a lesson except after a miss
- [ ] Levels change at 35% and 70%, up and down
- [ ] Options never contain a second right answer, and include the close one
- [ ] Right / close / wrong move the scores as in the Marking table; a wrong phrase comes back in the same lesson
- [ ] Typing accepts romaji and kana; the name step accepts any name + *desu*, and not *desu* alone
- [ ] A progress file from before this story loads unchanged

**Screens**
- [ ] Situation card, speech bubble with avatar, and all three levels (`add-exercise` skill)
- [ ] `emulator-test` skill: play a Greetings lesson with learned phrases, including one close and one wrong answer and the introduction; look at the screenshots
- [ ] Typing with the keyboard open doesn't hide the situation text
- [ ] Muted: nothing plays, and every question can still be answered
- [ ] Checked at default and large text (font scale 1.3, density 480), then both reset

**Finish**
- [ ] Golden snapshot unchanged
- [ ] Docs: `CLAUDE.md` (Words tab), `glossary.md` ("situation"), `decisions.md`, S-007 links here
- [ ] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-27: Story written from the owner's message and their photo of the practice page (the photo isn't in the repo). Words code read, nothing built. Every situation on the page maps to a section 1 phrase. Main finding: today's typing question shows the phrase, so nothing yet makes you recall one from scratch.

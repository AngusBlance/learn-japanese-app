# S-040: What Words can do next to kana, and filling its gaps

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog (questions 1–3 need the owner) |
| **Branch** | `feat/words-customise` (from `main`, after PR #28 is merged) |
| **PR** | - |
| **Related** | S-007 (Words tab), S-038 (situations: "what would you say?"), S-039 (the same comparison for characters), S-014 (listen and type), S-012 (notes with quizzes) |

## Goal

As the learner, I want Words to have the practice options kana have, so that I can choose how I learn phrases.

Owner, 2026-12-27, with a screenshot of the kana Customise sheet (`agent-notes/images/28-customise-sheet-kana-types.png`):

> Compare features for hiragana options, reading typing... Then compare it to katakana kanji and radicals. Create a table in a story comparing which feature is in each bit, then in words too make a story.

Done looks like:
- The tables below are right, and each ❌ is either built or has a reason.
- Words has the Customise sheet, Stages, Pairs, and a way to choose phrases.

**Not the same as S-038.** That one adds a new kind of question, where you're put in a situation and have to reply. This one gives Words the options kana already have. They can be built in either order.

## The comparison

Read from the code on 2026-12-27, with PR #28 included. Hiragana and katakana are the same, so they share a column, as do kanji and radicals (see S-039).

✅ has it · ❌ doesn't · ➖ can't apply

### Question types

| Question | Kana | Kanji and radicals | Words |
|---|---|---|---|
| See it, pick the answer | ✅ romaji | ✅ meaning | ✅ meaning |
| See the answer, pick it | ✅ | ✅ | ✅ |
| Pairs | ✅ | ❌ S-039 | ❌ |
| Type the romaji you see | ✅ | ❌ | ✅ from Reading 30% |
| Type long runs | ✅ | ❌ | ❌ |
| Hear it, pick it | ✅ | ❌ | ✅ from Reading 50% |
| Hear it, type it | ❌ S-014 | ❌ | ❌ |
| See the meaning, type it | ➖ | ❌ | ❌ S-038's hardest level is close |
| Situations: what would you say? | ➖ | ➖ | ❌ S-038 |
| Trace, and draw from memory | ✅ | ✅ | ❌ |

### Lessons and settings

| Feature | Kana | Kanji and radicals | Words |
|---|---|---|---|
| Customise sheet on its screen | ✅ | ✅ | ❌ |
| Mixed | ✅ | ✅ | ✅ always |
| Stages | ✅ | ✅ | ❌ |
| Reading run | ✅ | ❌ | ❌ |
| Pick the question types | ✅ | ✅ | ❌ |
| Number of questions | ✅ | ✅ | ❌ uses the number set for kana |
| Practise what you know least | ✅ all | ✅ all | ✅ one section at a time |
| Choose your own | ✅ | ✅ | ❌ whole sections only |
| Daily review | ✅ | ❌ S-039 | ✅ |
| Page to read first, with notes | ❌ | ❌ | ✅ |
| Page for one item: score per skill, practise just this | ✅ | ❌ S-039 | ❌ |
| Remembers what you mix up | ✅ | ❌ S-039 | ❌ |
| Progress tab: known / learning / new | ✅ | ❌ S-039 | ✅ |
| Progress tab: skills, and "Work on these" | ✅ | ❌ | ❌ |
| Red and green bars after a session | ✅ | ✅ | ✅ |

### What it shows

- **Words asks four kinds of question, but you can't choose between them.** There is no Customise sheet at all.
- **One hidden link:** the number of questions in a Words lesson is the one last picked for characters, and nothing on the Words tab says so.
- Words already has what kanji lack: a daily review and a Progress card.
- There's one section with 19 phrases, so choosing phrases matters more as sections are added.

## Scope

**May change:**
- `lesson/PhraseLesson.kt`, a new `lesson/PhraseStages.kt`
- `ui/words/` (`WordsScreen`, `PhraseLessonScreen`, `PhraseLessonViewModel`), `ui/kana/LessonSettingsSheet.kt`, `PairsExercise` in `ui/lesson/Exercises.kt`
- `LearnJapaneseApp.kt` (new settings with defaults, in the backup too), `Navigation.kt`, tests, docs

**Must not change:**
- Kana and kanji lessons: the golden snapshot stays identical.
- What a phrase's "% known" is made of, and which spellings `Phrase.accepts` takes.
- Mixed with everything picked asks the same questions as today, plus Pairs.
- Signing key, `applicationId`, rising `versionCode`.
- The saved progress format (`kana-progress.json`): no new fields. Old settings and old backups still load.
- How drawings are marked (`DrawingJudge`, `StrokeMatcher`).

## Design

In this order. Each part works by itself.

1. **Customise sheet.** The settings line and sheet that kana and kanji have, on the Words screen.
   - Types, as a new `PhraseType`: **Reading** (phrase → meaning, meaning → phrase, Pairs), **Typing** (type the romaji), **Listening** (sound → phrase).
   - Saved as `wordTypes` and `wordStagesMode`, apart from the kana and kanji ones, as S-037 did. The number of questions stays shared, but now it's shown.
   - With everything picked, typing and listening still wait for Reading 30% and 50%. If only those are picked, they come straight away, or there'd be nothing to ask.
   - Listening only while muted or with no voice: say so and turn off Practise, rather than starting an empty lesson.
2. **Pairs.** Match 5 phrases to their meanings, never two with the same meaning. Uses the shared `PairsExercise` from S-039; whichever story comes first makes it general. ごちそうさま(でした) with "Thank you for the meal. (after eating)" has to fit on a phone at large text: go down to 4 pairs if not.
3. **Stages.** One stage per type picked, with the same points as kana (+5, −15, 100 to clear). Follow `KanjiStages`.
4. **Choose phrases.** Tick phrases on a section's Read page, then "Study N".

**Left out, with reasons:**
- Situations: S-038. Hear it, type it: S-014, which should cover Words too.
- Long runs and Reading runs: phrases are long already, and typing them one after another adds little.
- Writing: a phrase is up to 11 kana, each drawn separately, and kana writing is practised on its own tab (question 2).
- A page per phrase, mix-ups and "Work on these": worth more once there are more sections.

## Open questions

1. **Which first: this or S-038 (situations)?** *Recommendation:* S-038. It teaches you to use the phrases; this one gives you more control over practice you already have. (answer: pending)
2. **Do you want to write words by hand?** *Recommendation:* not now. Short words would suit it better than greetings, once the book gets to them. (answer: pending)
3. **Choose single phrases, or are whole sections enough?** *Recommendation:* single phrases, last, as there's only one section today. (answer: pending)

## Decisions

- 2026-12-27: Kept apart from S-038, which is about a new kind of question. (Agent's call.)

## Checklist

- [ ] Questions 1–3 answered

**Logic** (unit tests with a seeded `Random`, next to `PhrasesTest`)
- [ ] Only the picked types are asked, in Mixed and in Stages
- [ ] Typing only and Listening only work on brand-new phrases
- [ ] Muted partway through a listening-only lesson: it can still be finished
- [ ] Pairs: no two with one meaning
- [ ] Stages: +5 / −15 / 100; a stage that can't be asked is skipped
- [ ] Settings are saved, go in the backup, and an old backup without them loads
- [ ] Choose: only the chosen phrases are asked

**Screens**
- [ ] Settings line, sheet, Pairs, Stages and Choose
- [ ] `emulator-test` skill: play each one; look at the screenshots, at default and large text (font scale 1.3, density 480), then reset both

**Finish**
- [ ] Golden snapshot unchanged
- [ ] The tables above updated to what was built
- [ ] Docs: `CLAUDE.md` (Words tab), `decisions.md`, S-007 links here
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

- 2026-12-27: Story written from the owner's screenshot, alongside S-039. The tables were read from the code of PR #28 (`PhraseLesson`, `WordsScreen`, `Navigation`, `ProgressSummary`), not tried on a device. Nothing built.

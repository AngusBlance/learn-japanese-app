# S-039: What each character section can do, and filling kanji's gaps

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog (questions 1–3 need the owner) |
| **Branch** | `feat/kanji-parity` (from `main`, after PR #28 is merged) |
| **PR** | - |
| **Related** | S-037 (kanji writing and Customise, PR #28), S-033 (kanji by meaning), S-010 (daily review), S-009 (Progress tab), S-014 (listen and type), S-040 (the same comparison for Words) |

## Goal

As the learner, I want to see what each section can and can't do, so that kanji and radicals get what kana have where it makes sense.

Owner, 2026-12-27, with a screenshot of the kana Customise sheet (`agent-notes/images/28-customise-sheet-kana-types.png`):

> Compare features for hiragana options, reading typing... Then compare it to katakana kanji and radicals. Create a table in a story comparing which feature is in each bit, then in words too make a story.

Done looks like:
- The tables below are right, and each ❌ is either built or has a reason.
- Kanji and radicals have Pairs, a daily review, a place on the Progress tab, and a page for each character.

## The comparison

Read from the code on 2026-12-27, **with PR #28 included** (preview v0.1.94-pr28). On `main`, kanji and radicals have only the two reading questions, and no Customise sheet or Choose. The red and green bars (S-036, PR #27) aren't on `main` yet either.

✅ has it · ❌ doesn't · ➖ can't apply

### Customise sheet

| Option | Hiragana | Katakana | Kanji | Radicals |
|---|---|---|---|---|
| **Style:** Mixed | ✅ | ✅ | ✅ | ✅ |
| **Style:** Stages | ✅ | ✅ | ✅ | ✅ |
| **Style:** Reading run | ✅ | ✅ | ❌ | ❌ |
| **Reading:** see it, pick the answer | ✅ romaji | ✅ romaji | ✅ meaning | ✅ meaning |
| **Reading:** see the answer, pick it | ✅ | ✅ | ✅ | ✅ |
| **Reading:** Pairs | ✅ | ✅ | ❌ | ❌ |
| **Typing:** type the romaji | ✅ | ✅ | ❌ | ❌ |
| **Typing:** type words | ✅ 57 words | ✅ 35 words | ❌ | ❌ |
| **Typing:** type long runs | ✅ | ✅ | ❌ | ❌ |
| **Listening:** sound → character | ✅ | ✅ | ❌ | ❌ |
| **Writing:** trace | ✅ | ✅ | ✅ | ✅ |
| **Writing:** draw from memory | ✅ | ✅ | ✅ | ✅ |
| Number of questions (Mixed) | ✅ | ✅ | ✅ | ✅ |

### Everything else

| Feature | Hiragana | Katakana | Kanji | Radicals |
|---|---|---|---|---|
| Auto practice, and Choose your own | ✅ | ✅ | ✅ | ✅ |
| Take a whole row at once in Choose | ✅ | ✅ | ❌ | ❌ |
| Daily review ("to review today") | ✅ | ✅ | ❌ | ❌ |
| Tap a character: its page (strokes, score per skill, practise just this) | ✅ | ✅ | ❌ plays the sound | ❌ plays the sound |
| Remembers what you mix up, and asks those together | ✅ | ✅ | ❌ | ❌ |
| Progress tab: known / learning / new, skills, "Work on these" | ✅ | ✅ | ❌ | ❌ |
| Theory lessons (on the Words tab) | ✅ | ❌ ー only mentioned | ❌ | ❌ |
| Hear it | ✅ | ✅ | ✅ | ✅ |
| Red and green bars after a session | ✅ | ✅ | ✅ | ✅ |

### What it shows

- **Hiragana and katakana are the same.** They run the same code and share their settings. Only the theory lessons differ.
- **Kanji and radicals are the same.** The radicals are 18 of the 80 kanji, with the same scores: learn 日 in one and it's learned in both.
- Kanji miss **six question kinds or styles** that kana have. Pairs works with meanings today. The other five test a sound, and the owner decided on 2026-12-20 that kanji here are learned by meaning, with readings in words (S-033 round 2).
- **The biggest gap isn't in the sheet:** kanji are never due for review and don't show on the Progress tab.

## Scope

**May change:**
- `lesson/KanjiLesson.kt`, `lesson/KanjiStages.kt`, `lesson/Review.kt`
- `ui/kana/` (`CharacterScreen`, `KanjiLessonScreen`, `KanjiLessonViewModel`, `LessonSettingsSheet`, `KanaDetailSheet`), `PairsExercise` in `ui/lesson/Exercises.kt`
- `data/ProgressSummary.kt`, `ui/progress/ProgressScreen.kt`, `Navigation.kt`, tests, docs

**Must not change:**
- Kana lessons: the golden snapshot stays identical.
- What a kanji's "% known" is made of. Pairs count towards the skills it already has.
- Signing key, `applicationId`, rising `versionCode`.
- The saved progress format (`kana-progress.json`): no new fields. Old settings and old backups still load.
- How drawings are marked (`DrawingJudge`, `StrokeMatcher`).

## Design

In this order. Each part works by itself, so it can stop after any of them.

1. **Pairs.** Match 5 meanings to 5 kanji. Add `CharType.PAIRS` after `RECALL`, in the sheet's Reading group; scored as kana Pairs are: on Reading (`Skill.RECOGNIZE`) only, and wrong if you slipped on it.
   - Never two kanji with the same meaning in one set, the rule the wrong options already follow.
   - `PairsExercise` takes `Kana` today. Make it take any item with two labels, rather than copying it.
   - Radicals or Choose can leave fewer than 5 kanji to match: use what there is, and skip Pairs under 3.
   - **Watch out:** the picked types are saved by name (`charTypes`). Someone saved as "Everything" has the four old names, so Pairs would be off and the sheet would say "4 types". Read exactly those four as everything.
2. **Daily review.** `Review.dueCards` already works for any item, so add `charCards` next to `kanaCards` and `phraseCards`. Show the same "to review today" row on both screens. A kanji counts once, though it can be in both sections.
3. **Progress tab.** One "Kanji" card like the Words card: known / learning / new. Radicals aren't counted again.
4. **Character page.** Tapping a kanji opens the kana sheet's layout: strokes, meanings, ▶ for the reading, score per skill, Practise. The tap plays the sound as well, so nothing is lost.
5. **Mix-ups.** Save the wrong kanji you picked (`KanaProgress.mixUps` exists already) and use it for later wrong options, as kana do.

**Left out, with reasons:**
- Typing, Listening and Reading runs: they need readings (question 1).
- Whole rows in Choose: kanji have no rows.
- Katakana theory: a content job, for S-016 (question 3).

## Open questions

1. **Should kanji test readings at all?** That would allow Listening and typing. A kanji often has several readings, and the right one depends on the word, which is why it was left out. *Recommendation:* no, keep readings for words. (answer: pending)
2. **Is that the right order: Pairs, review, Progress, character page, mix-ups?** *Recommendation:* yes, or review first if you use it daily. (answer: pending)
3. **Do you want katakana theory (long ー, small ッ, sounds like ファ and ティ)?** *Recommendation:* yes, as its own story. (answer: pending)

## Decisions

- None yet.

## Checklist

- [ ] Questions 1–3 answered

**Logic** (unit tests with a seeded `Random`, next to `KanjiLessonTest`)
- [ ] Pairs: no two with the same meaning, works with 3–5 kanji, skipped under 3, scored on Reading only
- [ ] Pairs in Mixed and as a stage; "Reading only" includes it
- [ ] Saved types: the four old names load as everything; a real choice such as "Trace, Draw" is kept
- [ ] Review: due kanji come up, most overdue first; new ones never do; none counted twice
- [ ] Progress counts add up to 80
- [ ] Mix-ups are saved and used in later options; a progress file from before this story loads

**Screens**
- [ ] Pairs with long meanings ("day, sun") fits at large text
- [ ] Review row, Progress card and character page on Kanji and Radicals
- [ ] `emulator-test` skill: play Mixed, Stages and a review; look at the screenshots, at default and large text (font scale 1.3, density 480), then reset both

**Finish**
- [ ] Golden snapshot unchanged
- [ ] The tables above updated to what was built
- [ ] Docs: `CLAUDE.md`, `decisions.md`, S-033 and S-037 link here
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

- 2026-12-27: Story written from the owner's screenshot. The tables were read from the code of PR #28 (`Stage`, `CharType`, `KanaScreen`, `CharacterScreen`, `Review`, `ProgressSummary`), not tried on a device. Nothing built.

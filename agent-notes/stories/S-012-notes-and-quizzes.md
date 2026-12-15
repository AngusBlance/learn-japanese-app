# S-012: Notes with quizzes

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/notes` (from `main`) |
| **PR** | - |
| **Related** | S-007 (words), S-010 (spacing), S-016 (hiragana theory: first content) |

## Goal

As a learner, I want a place for study notes (grammar points, explanations from my book, my own reminders) with quiz questions attached to each note, so that I can read a note and then test myself on it, and the quiz questions come back for review like the kana and words do.

The owner, 2026-12-15: "as well as notes where we can have some notes and quizes together."

Done looks like:
- A Notes section lists notes, e.g. "は vs が", "Counting things", "Chapter 3 grammar".
- Opening a note shows the text, then a "Quiz me" button with its questions.
- Each question is scored and brought back for review over time, the same way as kana and words.

## Scope

**May change:**
- `data/` (notes + quiz model, saved as items in the shared progress)
- `ui/notes/` (new)
- home navigation
- tests
- docs

**Must not change:** kana and word behaviour or saved progress.

## Context

- There's nowhere for notes today. The bottom nav has Kana, Words, Speaking and Progress (the last three are placeholders).
- **Quiz question types** that fit the existing exercises:
  - multiple choice
  - type the answer (romaji or English)
  - fill in the blank
  - match pairs
- Each question would be an item in the shared progress model from S-007/S-010, so S-010's spacing schedules it like everything else.
- **Notes could be written by the owner in the app, by an agent from what the owner sends, or both.**
  - The simplest start is Markdown files in `assets/notes/`, with questions in front matter or a small JSON block. Agents can add them, and they ship with each build.
  - Editing in the app needs a text editor, plus somewhere to keep notes outside the APK: local storage, or the S-011 sync.

## Open questions

1. **Where do notes live in the app: their own bottom tab, or inside Words?** *Recommendation:* inside Words as a second section ("Words · Notes"), since both come from the book. That keeps the bottom nav at four. (answer: pending)
2. **Who writes them?** *Recommendation:* start with notes I write from what you send (bundled in the app). Add in-app editing later if you want to jot things down on the phone. (answer: pending)
3. **Can a note link to words or kana** (e.g. a grammar note pulling in its chapter's words)? *Recommendation:* yes, optionally. "Quiz me" then mixes in those words too. (answer: pending)

## Checklist

- [ ] Open questions answered
- [ ] Note + question format (Markdown + questions) with a parser and tests
- [ ] Notes list and note screen with "Quiz me"
- [ ] Quiz questions recorded as items in the shared progress, so S-010 can schedule them
- [ ] First notes written from the owner's material and checked by the owner
- [ ] Emulator run; docs

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Written from the owner's request.

# S-007: Words tab

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-006 |

## Goal

As a learner, I want to practise reading and typing whole beginner words with their meanings, so that kana turn into vocabulary.

## Context

- The tab is a placeholder in `ui/HomeScreen.kt`.
- `data/Words.kt` has a small list of basic-hiragana words with meanings, already used by the "type words" exercise.
- Needs a bigger word list. Its source and licence need checking (e.g. JMdict is CC BY-SA).

## Open questions

1. **Which words: a fixed beginner list, or only words made of kana you already know?** *Recommendation:* only known kana, so it grows with you. (answer: pending)

## Checklist

- [ ] Flesh out this story (scope, checklist) and agree the open questions with the owner

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Stub written while setting up stories.

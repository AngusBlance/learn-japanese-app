# S-006: Dakuten, handakuten and yōon

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-005 |

## Goal

As a learner, I want to learn が/ぱ-style voiced kana and combinations like きゃ, so that I can read real words (which the word list currently has to avoid).

## Context

- `data/Words.kt` had to drop ありがとう and こんにちは because they need が and the は-as-wa reading.
- The grid would need extra sections below the gojūon (like the Duolingo reference).
- Yōon are two characters, so typing checks and stroke data need to handle pairs.

## Open questions

1. **Unlock after basic hiragana, or available any time?** *Recommendation:* show it any time, but auto practice only brings these in once their base kana are ≥ 60%. (answer: pending)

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

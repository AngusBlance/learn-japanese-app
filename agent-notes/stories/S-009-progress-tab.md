# S-009: Progress tab

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-010 |

## Goal

As a learner, I want to see my progress over time (kana known, streak, practice per day, weakest skills), so that I stay motivated and know what to work on.

## Context

- The tab is a placeholder (庭 "garden"). The vision's garden metaphor could show kana as plants growing.
- `ProgressRepository` stores current scores and `lastPracticed`, but no history. A daily log is needed for charts and streaks.

## Open questions

1. **A literal growing garden, or plain charts?** *Recommendation:* simple charts plus a streak first; a garden later if wanted. (answer: pending)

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

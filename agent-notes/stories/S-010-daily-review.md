# S-010: Daily review and spaced repetition

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-009 |

## Goal

As a learner, I want the app to bring back kana just before I'd forget them, and remind me to do my five minutes, so that I keep what I've learned.

## Context

- Scores never decay today, and auto practice only looks at low scores.
- `SkillStat.lastPracticed` exists, which is enough to add time-based decay or due dates.
- Reminders need a notification permission (Android 13+) and WorkManager.

## Open questions

1. **Notifications at all?** *Recommendation:* opt-in, one gentle daily reminder at a time you choose. (answer: pending)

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

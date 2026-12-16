# S-010: Daily review and spaced repetition

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-007, S-009, S-011, S-012 |

## Goal

As a learner, I want the app to bring back kana, words (S-007) and note quiz questions (S-012) just before I'd forget them, all on one schedule, and to remind me to do my five minutes, so that I keep what I've learned.

## Context

- Scores never decay today. **Kana spacing is done in S-028** (2026-12-16): each kana × skill is a card with a rest of 15^score days; overdue cards weigh more, kana unseen for 7 days get a check-up, and Auto picks from every started kana. What's left here: the same for words and note quizzes (S-007, S-012), and reminders.
- The owner expects words and note quizzes to use "the same system as for memorising the hiragana". So build this on the shared item model from S-007, with one schedule per item **and skill** (reading and writing both ways are tracked separately).
- Candidate algorithms: SM-2 (simple, Anki's classic) or FSRS (more accurate, open source). Either fits on top of the existing per-skill stats, plus a due date.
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

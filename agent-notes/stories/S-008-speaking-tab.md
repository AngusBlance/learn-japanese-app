# S-008: Speaking tab

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-007 |

## Goal

As a learner, I want to say kana and words out loud and be told if I got them right, so that I practise pronunciation, not just reading.

## Context

- The tab is a placeholder.
- Android `SpeechRecognizer` with `ja-JP` can transcribe. Whether it works offline depends on the phone.
- Listening already uses TextToSpeech (`data/Speaker.kt`) and could play the model answer.

## Open questions

1. **Is pass/fail from speech recognition good enough, or does it need finer pronunciation scoring?** *Recommendation:* start with recognition pass/fail, then see if it's useful. (answer: pending)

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

# S-005: Katakana

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | - |
| **PR** | - |
| **Related** | S-018 (do first: character sets as data), S-006 |

## Goal

As a learner who knows some hiragana, I want to learn katakana the same way (grid, stats, lessons, stages), so that I can read loanwords.

## Context

- `data/Kana.kt` only has `Hiragana`. The grid, the stats sheet and `SessionBuilder` assume one script.
- KanjiVG has katakana. Extend `tools/kanjivg_to_json.py` (codepoints 30A2–30F3) to produce `strokes/katakana.json`.
- Progress is keyed by the kana character, so katakana won't collide with hiragana.

## Open questions

1. **One Kana tab with a ひらがな/カタカナ switch, or a separate tab?** *Recommendation:* a switch in the Kana header. The bottom nav stays as is. (answer: pending)
2. **Mix both scripts in auto practice?** *Recommendation:* no, practise the script being shown. (answer: pending)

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

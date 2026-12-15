# S-003: Regular writing practice and session length

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (shipped before the stories process existed) |
| **Branch** | committed to `main` as `ccad512` |
| **PR** | - |
| **Related** | S-002, S-004 |

## Goal

The owner said: "when im learning hirigana the writing practice never comes up", and "is there an option to add more questions so i can do 50 in a row".

## What shipped

- Every 3rd slot in a mixed session is a drawing:
  - traced with the ghost straight after a kana is introduced
  - drawn from memory once Tracing ≥ 50%
- Questions picker 10/20/30/50 (default 20), saved in SharedPreferences. Sessions have exactly that many questions.
- Long sessions bring in up to 5 new kana.

## Sign-off

Not gated: shipped as v0.1.3 before stories existed.

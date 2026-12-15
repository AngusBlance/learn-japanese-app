# S-001: Hiragana trainer

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (shipped before the stories process existed) |
| **Branch** | committed to `main` as `da917fc` |
| **PR** | - |
| **Related** | S-002, S-003 |

## Goal

As a beginner, I want to learn the 46 basic hiragana with short varied lessons, and see how well I know each one, so that I build a daily habit and know what to work on.

## What shipped

- Matcha Garden look (`ui/theme/Theme.kt`) and bottom nav: Kana, Words, Speaking, Progress (only Kana is real).
- Gojūon grid with a progress bar per kana. Tap a kana for its stats sheet: overall %, each skill's score and right/attempts, sound, "Practice this".
- Auto practice (weakest kana + up to 3 new) and Choose kana (tap cells or a whole row).
- Exercises:
  - intro
  - kana→romaji
  - romaji→kana
  - sound→kana
  - pairs (2 columns)
  - type romaji / word / long run
  - trace
  - draw
- Per-skill scores (`data/Progress.kt`), saved as JSON after every answer.

## Sign-off

Not gated: built and shipped before stories existed. The owner has used builds v0.1.1 onwards.

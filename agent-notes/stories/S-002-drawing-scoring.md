# S-002: Score drawings against KanjiVG stroke order

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (shipped before the stories process existed) |
| **Branch** | committed to `main` as `3186bea` |
| **PR** | - |
| **Related** | S-001 |

## Goal

As a learner, I want my handwriting scored like "82% match", with what I got wrong (a backwards stroke, the wrong order, a missing stroke), so that drawing practice actually teaches stroke order.

## What shipped

- `lesson/StrokeMatcher.kt` scores a drawing 0..1:
  - normalises the drawing to its bounding box
  - resamples each stroke to 24 points
  - compares the strokes in order
- Pass mark is 0.6. A wrong stroke count, a backwards stroke or the wrong order caps the score at 0.55.
- Stroke data: `assets/strokes/hiragana.json`, from KanjiVG (CC BY-SA 3.0, credited in the stats sheet). Regenerate it with `tools/kanjivg_to_json.py`.
- The ghost shows numbered start dots and arrows.
- Strokes are recorded from touch-down. Drag detection clipped the starts, so a perfect trace only scored 82%.
- Measured in a Python prototype:
  - careful simulated handwriting passes 98%
  - sloppy handwriting passes ~51%
  - wrong kana pass 0% (closest pair わ/れ, 0.60)
- On the emulator, a correct お scored 99%.

## Decisions

- 2026-12-15: own matcher over Google ML Kit. The owner chose it ("option 2"), because ML Kit only recognises the character and doesn't judge stroke order or direction.

## Sign-off

Not gated: shipped as v0.1.1 before stories existed.

# Product vision & design notes

Written from the owner's brief (2026-12-15). Reference images are in `images/`. Read this before building UI or lesson features.

## Vibe

`images/01-vibe-matcha-garden.png` is the target feel: **"Matcha Garden"**. Soft, airy and unhurried. Rounded cards, gentle greens, plenty of space. A five-minute daily habit rather than a grind. Calm, low pressure.

| Token | Hex |
|---|---|
| Rice (background) | `#F6F4EC` |
| Matcha (accent) | `#6E8B3D` |
| Moss (text, primary buttons) | `#2F3B24` |
| Sand (secondary surfaces, chips) | `#DCD3BF` |
| Hojicha (warm accent) | `#9A6B43` |

Type: **Zen Kaku Gothic New**, bold for display, regular for body.

## App structure

- Bottom navigation bar with sections: **Kana, Words, Speaking**, etc.
- **Only Kana is being built for now.** The other tabs are placeholders.
- Kana overview inspiration: `images/02-hiragana-grid-inspiration.png`. It's a gojūon grid (5 columns: a/i/u/e/o), and each cell shows the kana, its romaji and a small progress bar. Empty cells are left where the gojūon has gaps (ya/yu/yo, wa/wo).

## Lesson exercise types (in rough order of difficulty)

1. **Kana → romaji, multiple choice** (`03`). Show a kana and pick from 4 romaji. The first time a character appears, the answer is shown.
2. **Romaji → kana, multiple choice** (`04`). The reverse.
3. **Pairs** (`05`). Match romaji to kana. The owner wants it **Duolingo-style: just 2 columns** (left romaji, right kana), not two grids.
4. **Write the romaji** (`06`). Show a kana and type the answer.
5. **Write a word** (`07`). The same as 4, but with a short word (いいえ) and its meaning shown.
6. **Write a long string** (`08`). A long run of kana, typed through in order with the current one highlighted.
7. **Sound → kana** (`09`). Play audio and pick the kana from 4.
8. **Draw** (`10`). Draw the kana on a grid canvas, first with a **ghost stroke** hint (stroke order arrows), then **with no ghost hint**.

The eye icon (top right of each prompt) reveals the answer.

## Knowledge model

- Each character has a **percent-known score**.
- The score is made up of **separate per-skill scores**, one per direction of recall. For example:
  - see kana → produce romaji (recognition/reading)
  - see romaji → pick kana (recall)
  - hear sound → pick kana (listening)
  - write/type the romaji
  - draw the kana (with and without the ghost hint)
- The overall score combines these skill scores.

## Study modes

- **Automatic mode**: picks the characters you know least, so you work on weaknesses.
- **Manual selection**: choose exactly what to study, e.g. the vowel row (a i u e o) or the ka row (ka ki ku ke ko). Selecting by row (and probably by individual character) is needed.

## Decisions & status (2026-12-15)

- Owner picked **direction A, Matcha Garden** (light gojūon grid with per-kana progress bars) from the three concepts on the design canvas (claude.ai artifact "Learn Japanese app directions").
- Built: Kana tab with grid, **Auto practice**, **Choose kana** (tap cells or row letters), and a **per-kana stats sheet** (tap any kana: overall % + each skill's score and right/attempt counts, sound button, "Practice this").
- Exercise types built: intro (answer shown first time), kana→romaji, romaji→kana, sound→kana, pairs (2 columns), type romaji (single / word with meaning / long run), trace with ghost, draw from memory.
- Drawing is **scored automatically** by `StrokeMatcher` against KanjiVG stroke data (owner chose this over Google ML Kit, because it also checks stroke order and direction). The ghost shows numbered start dots and direction arrows. The score feeds the Tracing/Writing skills as a sliding value (80%+ match counts as perfect).
- Not done yet: katakana, dakuten (が etc.), the Words/Speaking/Progress tabs.

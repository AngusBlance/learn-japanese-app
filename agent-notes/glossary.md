# Glossary

**Japanese**

| Term | Meaning |
|---|---|
| kana | The two Japanese syllabaries, hiragana and katakana |
| hiragana | Rounded kana for native words and grammar (あいう…). What the app teaches first |
| katakana | Angular kana for loanwords (アイウ…). Not built yet |
| kanji | Chinese-derived characters. Out of scope for now |
| gojūon | The 5-column kana table (a i u e o × k s t n h m y r w), with gaps at yi, ye, wu, wi, we. The Kana grid follows it |
| romaji | Japanese written in Latin letters (ka, shi, tsu). We use Hepburn spelling and accept common alternatives (si, ti, tu, hu, o for を) |
| dakuten / handakuten | The ゛ and ゜ marks that voice a kana (か→が, は→ば/ぱ). Not built yet |
| yōon | Combined kana with a small ゃゅょ (きゃ kya). Not built yet |
| stroke order | The fixed order and direction each stroke is written in. The drawing scorer checks it |

**In the code**

| Term | Meaning |
|---|---|
| Skill | One way of knowing a kana: Reading (kana→sound), Recall (sound→kana), Typing, Listening, Tracing (with ghost), Writing (from memory) |
| score | A skill's 0–1 value, moved by `MasteryEngine` (S-024): up by a share of what's left, down by a share of what you have |
| overall / % known | Weighted average of a kana's skill scores |
| pool | The kana a session draws questions from (auto-picked or chosen) |
| intro | The first time a kana is seen: the answer is shown, nothing is scored |
| ghost | The faint correct strokes, with numbered start dots and arrows, shown when tracing |
| Mixed mode | A fixed number of varied questions (10/20/30/50) |
| Stages mode | One stage per question type, 100 points each, +5 / −15 |
| streak / misses | Right / wrong answers in a row for one skill of one kana. Streaks make right answers gain more; misses make wrong answers cost more (S-024) |
| choice line | `Tuning.CHOICE_UNTIL` (60% known). Below it a kana gets the easy multiple-choice questions (kana → romaji, romaji → kana, Pairs); at or above it, typing, listening and drawing instead (S-025) |
| lapse | A skill score falling from known (≥ 80%) after a wrong answer; counted for spaced review later (S-010) |
| focus | `LessonFocus`: within one lesson, a missed kana is boosted and comes back a few questions later until it's right twice |
| reading run | The Reading run style (S-026): one continuous stream of kana (and a few words) to type, by count or time |
| likelihood | How likely a kana is to be asked next (`SessionBuilder.likelihood`); reading runs (S-026) use it too |

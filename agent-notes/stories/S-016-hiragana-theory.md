# S-016: Hiragana theory lessons

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog ("at some point") |
| **Branch** | `feat/hiragana-theory` (from `main`) |
| **PR** | - |
| **Related** | S-012 (notes with quizzes: the theory is notes + quizzes), S-006 (complete hiragana), S-007 (words show these rules in use), S-008 (speaking) |

## Goal

As a learner, I want the textbook's "how hiragana works" rules as short lessons with a few quiz questions each, so that I understand why words are spelled and said the way they are, not only the individual kana.

The owner, 2026-12-16, about the textbook pages: "the last 2 photos could be hirigana theory which we can add at some point, these can be story's too".

Done looks like:
- A "Theory" list (in Notes, or a section on the Kana tab) with one lesson per topic below.
- Each lesson is a short explanation, the book's examples with audio (TTS), and 3-5 quiz questions that come back for review like everything else.

## Content (owner's textbook pp. 22-23, transcribed; scans aren't kept in the repo)

1. **Double consonants: small っ.** It doubles the next consonant.
   - Examples: かった *katta* (won), cf. かた *kata* (shoulder); さっか *sakka* (writer); はっぱ *happa* (leaf); ざっし *zasshi* (magazine).
   - A double *n* is ん + an n-kana (な に ぬ ね の): さんねん *sannen* (three years), あんない *annai* (guide).
2. **Long vowels.** The same vowel twice is held about twice as long, and that can change the word.
   - aa: おばあさん *obaasan* (grandmother), cf. おばさん *obasan* (aunt).
   - ii: おじいさん *ojiisan* (grandfather), cf. おじさん *ojisan* (uncle).
   - uu: すうじ *suuji* (number).
   - ee: usually e-kana + い: えいが *eega* (movie). A few words use え: おねえさん *oneesan* (big sister).
   - oo: usually o-kana + う: ほうりつ *hooritsu* (law). Some use お, for historical reasons: とお *too* (ten).
3. **How ん sounds.** It's a full syllable in length, and its sound depends on what follows. You don't need to worry much about it.
   - Before n, t, d, s, z it's "n": おんな *onna* (woman).
   - Before m, p, b it's "m": さんぽ *sampo* (stroll).
   - Before k, g it's "ng" as in "song": まんが *manga* (comics).
   - Before a vowel or at the end, the vowel before it is long and nasal: れんあい *rēai* (romance), ほん *hō* (book).
4. **Dropped vowels.** *i* and *u* are often silent between voiceless consonants (k, s, t, p, h) or at the end after one: すきです *s(u)kides(u)* (I like it).
5. **Pitch accent.** Each syllable is high or low pitch, all about equal in length and stress (unlike English stress). Patterns vary by region.

## Scope

**May change:**
- the notes/quiz feature from S-012 (or a small theory screen if S-012 isn't built yet)
- a theory content asset
- tests
- docs

**Must not change:** kana, word or progress behaviour.

## Context

- There's no notes or theory screen yet; S-012 plans notes with attached quizzes, which is the natural home.
- **Quiz ideas that fit existing exercise types:**
  - Hear a word and pick かった or かた (listening).
  - Type the romaji of おばあさん, with the long vowel (typing; `RomajiInput` must accept *obaasan*).
  - "Which ん sound is in さんぽ?" (multiple choice: n / m / ng).
  - Is えいが read *eiga* or *eega*? (multiple choice: both are accepted, and the note explains why).
- Audio comes from the existing Japanese TTS (`data/Speaker.kt`). Devoicing and pitch depend on the TTS voice, so lessons 4-5 are explanation-first, with few quiz questions.
- Lessons 1-2 need small っ and the voiced kana from S-006 to be learnable first.

## Open questions

1. **Where does theory live?** *Recommendation:* as the first notes in S-012's Notes section ("Hiragana theory" group), with a link from the Kana tab once S-006 is done. (answer: pending)
2. **One story or one per topic?** *Recommendation:* one story with a lesson per topic; it's mostly content once the notes feature exists. (answer: pending)

## Checklist

- [ ] Open questions agreed with the owner
- [ ] Theory content asset: the 5 lessons above with examples and quiz questions; owner checks the wording
- [ ] Shown in the notes/theory screen with TTS for each example
- [ ] Quiz questions scored and reviewed like other items
- [ ] Unit tests for the content (every example has kana + romaji; quiz answers valid); emulator screenshots

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Written from the owner's textbook pages 22-23. Content transcribed above.

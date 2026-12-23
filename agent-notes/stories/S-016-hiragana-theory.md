# S-016: Hiragana theory lessons

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #17, 2026-12-18) |
| **Branch** | `feat/hiragana-theory` (from `main`) |
| **PR** | #17 (merged) |
| **Related** | S-012 (notes with quizzes: the theory is notes + quizzes), S-006 (complete hiragana), S-007 (words show these rules in use), S-008 (speaking) |

## Goal

As a learner, I want the textbook's "how hiragana works" rules as short lessons with a few quiz questions each, so that I understand why words are spelled and said the way they are, not only the individual kana.

The owner, 2026-12-16, about the textbook pages: "the last 2 photos could be hirigana theory which we can add at some point, these can be story's too".

Owner, 2026-12-17, picking it as priority #3 for the night: "Do 2 3 4 5 8 ... <- do these whilst I sleep".
The same day's bug reports show why it matters: "ohiyogozaimasu has a silent u but when the guy says it he pronounces the u, get rid of this" (dropped vowels) and "iie sounds robotic as there is a slight pause between the e's" (long vowels).

Done looks like:
- A "How hiragana works" card on the Words tab with one row per topic below.
- Each lesson is a few short rules, the book's examples with a speaker button each, and 3-5 "Check yourself" questions, scored and saved like everything else.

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
- new: `data/Theory.kt` (content), `lesson/TheoryQuiz.kt`, `ui/theory/TheoryScreens.kt`, `TheoryTest`
- `ui/words/WordsScreen.kt` (one card), `ui/HomeScreen.kt` and `Navigation.kt` (one callback, two nav keys)
- voice clips: new entries in `assets/voice/` + `index.json`, `tools/voice_texts.json`, `VoiceClipsTest` (lists `Theory.spoken`)
- this story, `stories/README.md` row, `CLAUDE.md` (one line)

**Must not change:** kana, word or progress behaviour; the progress file format (theory answers are ordinary entries under new keys); lesson building (golden snapshot unchanged); signing key, `applicationId`, `versionCode`.

## Context

- **No notes screen exists** (S-012 is backlog). The Words tab (S-007) already has the pattern to copy: a card per section, a Read page (`ui/words/WordsScreen.kt` `SectionReadScreen`: rows with a speaker button calling `app.speaker.play`, then note cards).
- **Voice:** `Speaker.play` plays the bundled clip for the text (`VoiceClips`, `assets/voice/index.json`, 青山龍星 from VOICEVOX), else TTS. `VoiceClipsTest` lists every text the app says and fails without a clip; `tools/make_voice_clips.py --speaker 13` makes the missing ones.
- **VOICEVOX devoices** i/u (vowel "U"/"I" in the audio query) when given the text as written: checked 2026-12-18 with `/audio_query`: すきです → ス°キデス°, です, ます, ひと, した, ちかい, つくえ, きく all devoiced; すし is not. All 22 new clips were made "as written" (no katakana fallback note), so the dropped-vowel examples really drop the vowel.
- **On `main` the おはよう ございます clip still says the u, and いいえ sounds choppy**; both are fixed by PR #15 (`fix/devoiced-masu`), which this branch is rebased on, so this PR merges after #15.
- **The voice can say only one pitch per spelling** (clips are keyed by text), so pitch pairs (はし chopsticks/bridge) can't be heard. VOICEVOX says はし high-low (= chopsticks); `Words.hiragana` listed it as "bridge", now "chopsticks" (review fix).
- Progress is a `Map<String, KanaProgress>`; nothing iterates every key (checked with grep), so extra `theory:` keys don't touch kana or word stats, and backups carry them.

## Design (as built)

- **Content: `data/Theory.kt`.** `Theory.lessons` = 5 `TheoryLesson`s (id, number, title, one-line summary, `parts`, `questions`). A `TheoryPart` is one rule (a short paragraph) plus its `TheoryExample`s (kana, romaji, meaning, note; `pitch = "HL"/"LH"` for a pitch pair, which has no sound). Our own words throughout; topics and most example words follow the book.
  1. Small っ: さっか, はっぱ, ざっし, いってきます; かった/かた; まっちゃ (tch); double n = ん + n-kana: さんねん, あんない.
  2. Long vowels: おばあさん/おばさん, おじいさん/おじさん; すうじ, いいえ; えいが, せんせい, おねえさん; ありがとう, おはよう, おおい; romaji spellings and katakana ー.
  3. How ん sounds: a full beat (ほん, みかん); n before n/t/d (おんな, あんない); m before m/p/b (さんぽ, しんぶん); ng before k/g (まんが); nasal at the end or before a vowel/s/h/y/w (でんわ, せんせい); ren'ai apostrophe (れんあい).
  4. Dropped vowels: between voiceless sounds (ひと, した, ちかい, つくえ); です/ます (です, すきです, いってきます), with the ございます bug as the example; the beat stays and spelling keeps the vowel; varies by region and speed.
  5. Pitch accent: stress vs pitch, even beats; pairs はし (HL chopsticks / LH bridge), あめ (HL rain / LH candy) drawn as raised/lowered kana; first two beats differ in Tokyo speech; regions vary, don't worry yet.
- **Quiz: `lesson/TheoryQuiz.kt`.** "Check yourself": every question of the lesson once, weakest first (never-asked = 0%), options shuffled, a missed question asked once more at the end; listening questions (`hear`) left out while there's no voice or sound is muted. 3-4 questions a lesson (multiple choice; one listening question each in lessons 1-2).
- **Scoring:** each question is saved with `ProgressRepository.record` under `theory:<lesson>/<question>` (Listening for `hear` questions, else Reading), so it uses `MasteryEngine` like kana and words. A lesson's "% known" = the average of its questions' scores, shown on the Words card, the Read page and the quiz summary.
- **Screens: `ui/theory/TheoryScreens.kt`.** `TheoryCard` (Words tab, below the sections), `TheoryReadScreen` (rule cards with example rows and speaker buttons, "Check yourself · N questions" button), `TheoryQuizScreen` (+ `TheoryQuizViewModel`: reuses `OptionButton`, `FeedbackBanner`, `PromptHeader`, `MuteButton`; summary with "Done" and "Next: <lesson>"). Nav keys `TheoryReading(lessonId)`, `TheoryCheck(lessonId)`.

## Open questions

1. **Where does theory live?** *Recommendation:* as the first notes in S-012's Notes section ("Hiragana theory" group), with a link from the Kana tab once S-006 is done. (answer: decided by agent overnight, pending owner confirmation: S-012 isn't built, so it's a "How hiragana works" card on the **Words tab**, below the word sections; it can move into Notes when S-012 is built. No Kana-tab link, to keep the Kana screen as it is.)
2. **One story or one per topic?** *Recommendation:* one story with a lesson per topic; it's mostly content once the notes feature exists. (answer: decided by agent overnight, pending owner confirmation: one story, five lessons.)
3. **Review "like everything else":** the quiz answers are scored and saved, and missed ones come back within the quiz; they don't yet come back by themselves elsewhere. (decided by agent overnight, pending owner confirmation: S-010 daily review can add theory questions later, they're ordinary progress entries.)

## Decisions

- 2026-12-18: Theory answers live in the existing progress file under `theory:` keys (no new file, no format change, backed up already). Why: same engine and backup as words, nothing to migrate.
- 2026-12-18: Pitch pairs are shown, not played: one clip per spelling can only carry one pitch. Why: a wrong-pitch recording would teach the wrong thing.
- 2026-12-18: ん before s/h/y/w is described as nasal (not "n" as the book has it). Why: that's how it's said; the book simplifies. Owner can veto.

## Checklist

- [x] Open questions: recommendations taken overnight, pending owner confirmation
- [x] Theory content asset: the 5 lessons with examples and quiz questions (`data/Theory.kt`); **owner checks the wording**
- [x] Shown on a theory screen with a speaker button per example (22 new VOICEVOX clips, `VoiceClipsTest` green)
- [x] Quiz questions scored and saved like other items (`theory:` keys, MasteryEngine), missed ones asked again
- [x] Unit tests: `TheoryTest` (5 lessons, 3-5 questions each; every example is taught hiragana with matching romaji, checked by romanising the kana; pitch marks; answers among options; anything shown or heard has a clip; quiz order, muting, retry; answers saved and backed up)
- [x] Emulator screenshots at default and large text (font 1.3, density 480): Words card, Read pages, quiz, feedback, summary
- [x] Tests and lint pass (no new lint warnings); golden snapshot unchanged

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
- 2026-12-18 (overnight agent): Grounded in the code (Words Read page, Speaker/VoiceClips, ProgressRepository), built the five lessons, quiz, screens and tests; made 22 clips with VOICEVOX speaker 13 (all read as written; devoicing checked with `/audio_query`). Found: Words lists はし as "bridge" but the clip says it high-low (chopsticks). Screenshots in `/data/android-dev/worktrees/s016-shots/` (not committed).
- 2026-12-18: Emulator (medium phone, default and font 1.3 + density 480): Words card, Read pages for lessons 1, 3, 4 and 5 (pitch marks drawn as raised/lowered kana), a full quiz on lesson 1 with misses (feedback, retries at the end, counter), summary with "Next: Long vowels". Nothing clipped; at large text the romaji of いってきます wraps onto two lines, which reads fine. PR #17.
- 2026-12-18 (review): A reviewer checked PR #17 and found the Japanese right throughout. Fixed: (0) rebased onto `fix/devoiced-masu` (PR #15), so the いいえ and おはよう ございます clips are the corrected ones; this PR now contains #15 and merges after it. (1) VOICEVOX said えいが and せんせい as "e-i" (audio_query: エ e, イ i), but the lesson teaches えい as a long e: new `OVERRIDES` entries set that mora's vowel to e (`"vowels": {index: "e"}`), clips remade with `--only えいが せんせい`; `--list-devoiced` unchanged. (2) `Phrase.normalise` now reads ei as ee, as the long-vowel lesson promises (PhrasesTest). (3) `TheoryLesson.known`/`askable(listening)` count only questions that can be asked, so muted learners can reach 100% and the "Check yourself · N questions" count is right (TheoryTest). (4) `Words.kt` はし is now "chopsticks", matching its high-low clip.
- 2026-12-23: Status corrected: PR #17 was merged into `main` on 2026-12-18 (`a01891b`) but this file still said "awaiting sign-off". The owner's sign-off words weren't recorded here, so the sign-off boxes are left as they were.

# S-022: Bug fixes, round 3

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `fix/kana-screen-layout` (with S-023) |
| **PR** | #5 (merged 2026-12-16, release v0.1.17) |
| **Related** | S-015 (round 2, merged in PR #4 as v0.1.13), S-023 (lesson settings take less room) |

## Goal

The running list of bugs and small polish the owner finds after v0.1.13. **Add every new bug here** with the owner's words, a screenshot in `images/` if there is one, and the likely cause. Fix them in a batch on one branch. Bigger changes get their own story.

## Scope

**May change:**
- whatever each bug needs inside `app/`
- `tools/`
- tests
- docs

**Must not change:** the saved progress format, signing, or how drawings are marked.

## Bugs

- **す and つ sound the same (the man's and woman's voices)** (owner, 2026-12-18: "Su and tsu sounds exactly the same"): the clip pipeline's leading silence trim cut at -50 dB, which ate つ's quiet affricate onset — VOICEVOX renders つ as [~90 ms silent /t/ closure → quiet burst (~-65 dB) → /s/ → /u/], and the -50 dB trim removed the closure *and* the burst, so つ started straight into the frication like す. The energy check (`check_voice_clips.py`) can't catch this: both clips are "full"; it's a *content* error. Found and verified by **listening with speech AI** (the owner's idea): a wav2vec2 phoneme recogniser heard raw た as /t ɑ/ but the shipped た as just /ɑ/ — the onset was gone. Fixed by making the **leading** trim -70 dB (keeps the burst; trailing stays -50 dB) in `make_voice_clips.py` and regenerating every clip; after the fix た/か/こ regain their stop onset and つ/す have distinct onsets again. New dev tool `tools/listen_check.py` transcribes clips to phonemes (local AI on `/data`) so this class of bug is debuggable in future. Fixed on `fix/affricate-onset-trim`.

- **The woman's voice (九州そら) cuts single kana short** (owner, 2026-12-18, on v0.1.76: the female voice's chars "are still cut off a lot", み sounded like "i", む like "mu-", よ like "oh"): 九州そら renders い/う and vowels after a nasal with much less energy than the men's voices, so the vowel faded out on short clips (VOICEVOX reports normal vowel *lengths*, so it was energy, not length or devoicing). Fixed by an `acompressor` before `loudnorm` in `tools/make_voice_clips.py` (lifts the quiet vowel to the consonant's level; benign for the men's voices) and regenerating every clip. New guard `tools/check_voice_clips.py` (CI step) measures each clip's voiced length and fails if any kana's vowel is swallowed. Fixed on `fix/voice-vowel-energy`.

- **Kana tile text overlaps the progress bar** (owner, 2026-12-16, on v0.1.13: "Characters and such are overlapping make sure they don't"; screenshots `images/17-kana-tiles-overlap-voiced.png`, `images/18-kana-screen-settings-space.png`):
  - On the phone, the bar covers the bottom of the romaji: "ga" reads "ɑa", "ji" reads "ii", "pa" loses its tail.
  - Cause: `KanaCell` (`ui/kana/KanaScreen.kt`) has a fixed shape (`aspectRatio(0.95f)`) but its text is sized in sp, so it grows with the phone's font size and display size. The bar is pinned to the bottom (S-015), so the text runs under it. The emulator uses default sizes, so it fit there.
  - Fix: let the tile grow with its text (no fixed aspect ratio). Stack kana, romaji and bar so they can't overlap, with tiles in a row kept the same height. Check on the emulator with large font and display sizes.

- **Buttons cut words off and "% known" broke across lines at large sizes** (found reproducing the bug above, 2026-12-16; `images/19-kana-screen-large-text-before.png`): "Auto practice" showed as "Auto", "Choose kana" as "Choose", and "2% known" wrapped onto three lines. Cause: `PrimaryButton`/`SecondaryButton` (`ui/Components.kt`) had a fixed 52 dp height with 24 dp side padding, and the header row had no room left. Fix: buttons have a minimum height and grow (label wraps, centred, 16 dp padding); the header got room with the script dropdown (S-023).

- **"Dakuten ゛ and handakuten ゜" heading has odd gaps** (same screenshot): the stand-alone marks ゛゜ draw as floating dots with uneven spacing. Fix: write the heading with example kana instead.

- **Stages "Type words" repeats the same word** (owner, 2026-12-16, on v0.1.29: "this part of the test just repeats summer over and over again"; `images/24-stages-words-repeat-natsu.png`, なつ = summer):
  - Cause: `ExerciseFactory.word` (before: `SessionBuilder.word`) only used words made entirely from the lesson's ~8 kana and picked one at random each time, with no memory. With few kana, なつ was often the only word that fit. The golden snapshot even had "house" twice in a row.
  - Fix (branch `fix/repeated-words`): words can use any kana you've started, as long as they include at least one of the lesson's kana; a word isn't asked again until up to `Tuning.WORD_NO_REPEAT` (5) others have been; with only one word available it takes turns with a short typing run. Test in `StagesTest`. PR #10; owner signed off 2026-12-16: "branch fix bug and just merge and update the apk".

- **No sound on a Samsung tablet** (owner, 2026-12-17: "My tablet does not make noises from the app, my pixel does"; Galaxy Tab S6 SM-T860, Android 12, One UI 4.1.1):
  - Cause: `data/Speaker.kt` used the phone's preferred speech engine only and asked it for `Locale.JAPANESE`. Samsung tablets default to Samsung's engine, which often has no Japanese voice or wants `ja_JP`. With no voice the app went quiet with no message and also dropped the listening questions. The engine started lazily on first use, so the first lesson could also start before it was ready.
  - The owner asked for, 2026-12-17: "go to the default text to speach if it doesnt have googles one so samsung should work even without it. Also make it so that there is a voice for nearly every question for saying each character. Also add a mute button."
  - Fix (branch `fix/speech-engine`):
    - `Speaker` tries Google's engine, then the phone's default (e.g. Samsung's), then any other installed engine, asking each for `ja_JP` and then `ja`. It starts at app launch.
    - No Japanese voice anywhere: the Kana screen shows a note with "Get a voice ›" (opens the text-to-speech settings) and looks again when you come back.
    - Speech on every question type: "New kana!" cards on show, choices after the answer (and on the eye), Pairs on each match, typing per kana (a word is said whole at the end), drawings after checking, each kana in reading runs. Reading questions still wait for your answer, so the sound doesn't give it away.
    - Mute button on the Kana header and the lesson bar, saved (`muted` in settings and backups). While muted the app's own speech stops and new Mixed questions leave out listening (`SessionBuilder.listeningNow`, also mid-lesson). Tapped speaker buttons still play.
  - **Bundled voice clips** (owner, 2026-12-17, after asking whether our own recordings would sound the same on every device and be more platform agnostic: "add this to this story/branch then just PR and merge it so i can download it to my phone pls"):
    - Every kana (one clip per hiragana; katakana kana reuse them) and every starter word, hiragana and katakana: 196 Opus clips, 334 KB, in `assets/voice/` with `index.json`. `data/VoiceClips.kt` finds them; `Speaker.play` uses a clip first and the speech engine only for text without one (the Greetings phrases, PR #11, until they get clips). With clips, there's always a voice, so listening questions work on any device.
    - Made by `tools/make_voice_clips.py --speaker 13` with a local VOICEVOX engine 0.26.2 (`/data/android-dev/voicevox/linux-cpu-x64/run`, 4 GB, not in the repo), voice 青山龍星 ノーマル, speed 0.9, trimmed and loudness-matched by ffmpeg. The script checks what the engine will say against the kana: は and へ alone were read as particles ("wa", "e"), so it sends those as katakana.
    - `VoiceClipsTest`: `tools/voice_texts.json` is current (every kana and word), every one has a clip, katakana kana share the hiragana clip, all clips stay under 2 MB. Re-run the script after adding kana or words.
    - Licence: the engine's terms for 青山龍星 (`GET /speaker_info`) say "個人が青山龍星の音声ライブラリを用いて生成した音声は、「VOICEVOX:青山龍星」とクレジットを記載すれば、商用・非商用で利用可能です" (an individual may use it commercially or not, with that credit; companies must ask first). The credit is under the KanjiVG one in each kana's sheet. The detailed terms page (virvoxproject.com) was down (HTTP 503) on 2026-12-17: read it before any store release.
    - Since S-030 (2026-12-18) these clips live in `assets/voice/ryusei/` (same files), next to the other voices the learner can pick.
    - Checked on the emulator with Google's engine disabled: a lesson played 49 clips, asked 5 listening questions, made 0 speech-engine requests.
  - Checked: `MuteTest`; on the emulator, Google's engine found; Google disabled showed the note, re-enabled picked up the voice on return; a lesson made 52 speech requests across every type; muted, a lesson made 0 and had no listening questions; header fits at font scale 1.3 / density 480. Not checked: a real Samsung engine (none on the emulator).

- **A perfect katakana ヲ always scored 59% and failed** (owner, 2026-12-17: "Wo gives me 59% every time for katakana. Can you check for bugs like this rn, do exploration"; then "Check this for every kana" and "Turn this bug into logic, create a test that tests all of our kana to see if this bug exists for any of them and then make this a test that has to run before merges. This could work by imputing a perfect kana and seeing if it gives 100%?"):
  - Cause: a drawing passes only if ML Kit reads it as the kana. ML Kit's Japanese model has no ヲ: a perfect ヲ comes back テ, チ or シ, with no ヲ in any of its guesses (bench: 0 of 9 good ヲ drawings). The judge then caps the score at 59% (`PASS − 0.01`). The whole-script rate test still read 95%, so one stuck kana didn't show.
  - Fix: `DrawingJudge.UNREADABLE` (ヲ) is judged by StrokeMatcher alone, with its own pass mark `UNREADABLE_PASS` = 70%. At the usual 60%, a hiragana を drawn for ヲ passed at 61% on the emulator. Good ヲ drawings score 71–97%; on the emulator a perfect ヲ now gets "Nice! 99% match".
  - Found by the new per-kana test: a perfect り failed 2 times in 3 (ML Kit reads い first, り second). `DrawingJudge.READ_FIRST_AS` accepts り when い is the first kana guess and り the very next. Bench: hiragana good drawings accepted 96.1% → 97.1%, bad rejected 99.5% → 99.0% (the 2 are り in the wrong stroke order, which StrokeMatcher misses anyway, see below). Katakana accepted 95.3% → 96.7%.
  - `PerfectKanaTest` (runs in CI on every PR): for every drawable kana in both scripts, its strokes match themselves exactly, ML Kit's answers for a perfect drawing are recorded, every perfect drawing passes, and each scores at least 90%. "Perfect" = the bench's clean drawings (reference strokes with a tiny wobble), with ML Kit's answers recorded on the emulator, because ML Kit can't run on the JVM. It doesn't ask for exactly 100%: StrokeMatcher scores a perfect drawing about 96–99%.
  - CI no longer skips `tools/**` changes: these tests read `tools/handwriting_bench/data/`.
  - Merges: GitHub branch protection and rulesets aren't available for a private repo on the free plan (HTTP 403 "Upgrade to GitHub Pro or make this repository public"), so the `ship-release` skill now says never to merge unless `gh pr checks` is green.
- **お and を could both be options in one question** (found exploring the bug above, 2026-12-17): options and Pairs were kept apart by romaji, but を is "wo" and お "o". The voice says お for both, and "o" is accepted for を. So a listening question for ヲ could offer オ, with two right answers. The old golden snapshot had 7 such questions. Fix: `Kana.soundsLike` (any shared accepted spelling: じ/ぢ, ず/づ, お/を) in `ExerciseFactory.options` and `pairs`. `SoundAlikeTest` checks every kana in both scripts, with its sound-alikes forced to the front, and that kana with identical clips count as sound-alikes. The golden snapshot changed for this (different options, then the rest of each seed shifts).
- **Known, not fixed: StrokeMatcher misses some wrong stroke orders** (found 2026-12-17): swaps of look-alike strokes (ニ's two lines, ヲ's two across strokes) aren't flagged. On the bench it misses 31 of 134 wrong-order katakana, 5 of 70 hiragana and 8 of 50 voiced. ML Kit ignores order, so these pass. Fixed in [S-031](S-031-stroke-order-lookalikes.md) (order check also compares layout; misses now 2 of 134 katakana, 0 of 70 hiragana, 0 of 50 voiced).

- **おはよう ございます said with a full "u" at the end** (owner, 2026-12-17: "ohiyogozaimasu has a silent u but when the guy says it he pronounces the u, get rid of this"):
  - Cause: Japanese drops or whispers the u in ます/です (and the vowel in ひと, した…). VOICEVOX marks these as devoiced (vowel "U"/"I", pitch 0), but only when given the text as written; read as katakana, it says them in full. That clip was made while the script still fell back to katakana for that phrase. Later runs skip clips that already exist, so it never got remade. Measured: the old clip ended with about 100 ms of loud low-frequency sound (a voiced u) after the "s"; the new one ends on the hiss.
  - Fix: remade the 17 clips with a devoiced vowel (`tools/make_voice_clips.py --list-devoiced`, then `--only …`). 10 files changed: おはよう ございます plus 9 words whose old files only differed in encoding. ありがとう ございます and です were already right (remade byte-identical).
  - The script gained `--only TEXT…` (remake just these) and `--list-devoiced`. `--force` changes every file, because the oldest clips predate the encoder settings, so don't use it to fix a few.
  - Not checked by ear by us: needs the owner's listen on the preview.

- **いいえ sounded robotic** (owner, 2026-12-17: "iie sounds robotic as there is a slight pause between the e's"):
  - Cause: VOICEVOX timed it 0.05 s, 0.41 s, 0.33 s (a stretched second い, almost flat pitch). The clip dipped 6–7 dB for 40 ms before the え, and lasted 0.87 s.
  - Fix: `OVERRIDES` in `tools/make_voice_clips.py`, per-word timing and pitch where VOICEVOX's own sound is wrong. いいえ gets vowel lengths 0.12/0.14/0.22 s and the pitch accent on the second い (low-high-low). The new clip has no dip and lasts 0.53 s.
  - Checked all 214 clips for dips inside vowel runs. Only いいえ had broken timing; あおい and タオル dip a little at the vowel change but are timed normally (median dip 1.2 dB).

## Checklist

- [x] Reproduce the overlap on the emulator (font scale 1.3, larger display size)
- [x] Kana tiles grow with their text; no overlap at default and large sizes; screenshots before and after
- [x] Buttons show their whole label at large sizes
- [x] Voiced heading without the loose marks
- [x] Tests and lint pass (no new lint warnings)
- [x] `emulator-test` skill and CLAUDE.md say to check layouts at large sizes too

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Push and merge so I can test the apk" (2026-12-16)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story opened after the owner's screenshots of v0.1.13 showing overlapping text on the kana tiles.
- 2026-12-16: Reproduced on the emulator with `font_scale 1.3` and `wm density 480` (the owner's phone uses large text). It was worse than the screenshot: the romaji was hidden completely, the buttons showed one word each and "known" wrapped. Fixed:
  - `KanaCell` is now a Column with no fixed aspect ratio (min 68 dp), so it grows with its text. Each grid row uses `IntrinsicSize.Min` so its tiles share the tallest height.
  - Buttons use `heightIn(min = 52.dp)` and a centred label that wraps.
  - Voiced heading is now "Dakuten and handakuten (が, ぱ)".
  - Checked at large and default sizes: basic, voiced and combination rows (g/j/p/y descenders clear), choose mode, katakana. Screenshots `images/19`–`21`.
  - `lesson_bot.py`: the row-letter search area starts higher (the grid moved up).
- 2026-12-16: Owner said "Push and merge so I can test the apk". PR #5 merged into `main` (merge commit `086aa12`); release v0.1.17.
- 2026-12-17: No sound on the Samsung tablet: engine fallback, speech on every question, mute button, then bundled VOICEVOX clips (all in PR #12). The owner said "add this to this story/branch then just PR and merge it so i can download it to my phone pls". CI green, merged (`84d610c`), release v0.1.36. Still to do: read the detailed 青山龍星 terms once virvoxproject.com is back up; give the Greetings phrases clips once PR #11 is merged; try it on the real tablet.
- 2026-12-17: ヲ always 59%: ML Kit can't read ヲ. Explored every kana: per-kana drawing test (found り too), sound-alike options (お/を), CI runs on tools changes. Branch `fix/wo-marking-and-sound-alikes`.
- 2026-12-17: Owner said "Can you merge it in pls" for PR #14 (ヲ/り marking, お/を options, PerfectKanaTest). CI green, merged (`ee1bc1e`), release v0.1.42.
- 2026-12-17: おはよう ございます voiced its final u: remade the devoiced-vowel clips. Branch `fix/devoiced-masu`.
- 2026-12-17: いいえ re-timed by hand (`OVERRIDES` in the clip script), on the same branch and PR #15.

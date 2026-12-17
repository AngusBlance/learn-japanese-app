# S-029: Silent travel mode (no listening questions)

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/silent-mode` (from `main`) |
| **PR** | - |
| **Related** | S-028 (Auto picker, whose `listening` flag this drives), S-020/S-023 (Customise sheet), S-007 (Words practice, PR #11, also has listening questions) |

## Goal

As a learner practising on a train or in a quiet place, I want a silent mode that leaves out questions I'd need sound for, so that I can keep practising without headphones.

The owner, 2026-12-16: "Add story for silent travel mode where question that rely on listening won't turn up"

Done looks like:
- A **Silent** switch the owner can flip quickly before a lesson, which stays on until they turn it off.
- With it on, no "Sound → kana" (kana) or "Which phrase did you hear?" (Words) questions come up. The rest of the lesson is the same length.
- Turning it on doesn't make Listening scores drop or block new kana from coming in.
- Turned off again, listening questions come back as before.

## Scope

**May change:**
- `LearnJapaneseApp.kt`: a new saved setting `silentMode`, added to `settingsSnapshot` / `restoreSettings`
- `ui/kana/LessonSettingsSheet.kt` and the summary line on the Kana screen
- `ui/lesson/LessonScreen.kt`, `ui/words/PhraseLessonScreen.kt` (where the `listening` flag is read)
- maybe `data/Speaker.kt` (see question 2)
- tests, docs

**Must not change:**
- The saved progress file: this is a setting, not progress.
- Scoring, the picker's numbers and lessons with silent mode off. The golden snapshot (`GoldenBehaviourTest`) must stay unchanged, since it never uses silent mode.
- Signing key, `applicationId`, rising `versionCode`.

## Context

The key finding is that the app already has a single "no listening" switch. It's just tied to whether the phone has a Japanese voice:
- `data/Speaker.kt`: `available: StateFlow<Boolean>` is false if there's no Japanese TTS voice.
- `ui/lesson/LessonScreen.kt:45`: `LessonViewModel(app.progress, chars, options, app.speaker.available.value)`, which is the lesson's `listening` flag.
- That flag flows to:
  - `SessionBuilder(listeningAvailable)`
  - `QuestionPicker(listening)`
  - `CardWeights.skills(kana, p, listening)` (`lesson/Card.kt:55`: Listening is a card only if `listening && reading ≥ 0.5`)
  - `Stage.forLesson(…, listeningAvailable, …)` (`lesson/Stages.kt:36`: no LISTEN stage in Stages mode)
- So with `listening = false`, the kana lessons already:
  - skip Listening cards in Mixed/Auto (picker, check-ups, weights);
  - skip the LISTEN stage in Stages and custom lessons ("types a lesson can't do fall back to the ones it can", S-020);
  - leave out Listening cards from the "≤ 10 known cards overdue" new-kana gate (`QuestionPicker.kt:168`), so overdue listening cards don't block new kana.
- The Words practice (S-007, PR #11) does the same: `PhraseLessonViewModel(…, listening = app.speaker.available.value)` → `PhraseLesson.skills` (`lesson/PhraseLesson.kt:96`).
- **Audio that plays even on non-listening questions:**
  - Kana choice questions speak the kana after you answer (`ui/lesson/Exercises.kt:112`).
  - Phrase questions speak after you answer, and the "New phrase!" card speaks on open (`ui/words/PhraseLessonScreen.kt:115/147/190`).
  - The speaker buttons on the Read page, the kana stats sheet and intro cards only play when tapped.
- **Scores:** Listening counts in a kana's % known (`Skill.LISTEN` weight 1). In silent mode it simply isn't practised. Scores don't fade with time (S-028 uses an "overdue" weight, not decay), so nothing drops while silent. Listening cards go overdue and get extra weight once silent mode is off again.
- Settings live in SharedPreferences `settings` (`LearnJapaneseApp`), with a backup snapshot. New settings go in the Customise sheet, not as more rows on the Kana screen (S-023 rule in `CLAUDE.md`).

## Design / plan

- `LearnJapaneseApp.silentMode: Boolean` (prefs key `silentMode`, default false), in `settingsSnapshot` / `restoreSettings`.
- One helper so every lesson asks the same question: `val listeningOn get() = speaker.available.value && !silentMode`. Use it at:
  - `LessonScreen.kt:45` (kana lessons)
  - `PhraseLessonScreen` (Words practice, once PR #11 is merged)
  - the reading-run path, if it ever adds sound
- **UI:**
  - A "Sound" row in `LessonSettingsSheet`: `Silent (no listening questions)` as a switch.
  - The Kana summary line gains "· Silent" when it's on (e.g. "Mixed · Everything · 20 questions · Silent").
  - The Words section card gets the same "Silent" chip, which taps to turn it off.
- **Questions picked in Practise but impossible in silent mode** (e.g. a custom lesson of Listening only): the existing fallback already handles this. Show a one-line note in the sheet: "Listening is skipped while Silent is on".
- **Worked examples (for tests):**
  - Silent on, Auto Mixed 50 questions, every kana at Reading 0.9: no `ChoiceMode.SOUND_TO_KANA`. Off, same seed: at least one.
  - Silent on, Stages: `Stage.forLesson(…, listeningAvailable = false)` has no LISTEN.
  - Silent on, custom types = {LISTEN}: falls back to the types it can do (test what `forLesson` gives today).
  - Settings round trip: `settingsSnapshot()["silentMode"] == "true"` restores to true; a backup without the key leaves it false.

## Open questions

1. **Where does the switch live?** Options: (a) in the Customise sheet only; (b) a quick toggle icon (🔇) by the Kana title and on the Words tab, plus the sheet. *Recommendation:* (b), because it's meant to be flipped as you sit down on a train, and opening a sheet is two taps more. (answer: pending)
2. **Should silent mode also stop the app speaking after answers and on "New phrase!" cards?** Options: (a) yes, no sound at all unless you tap a speaker button; (b) no, only remove listening questions. *Recommendation:* (a). "Silent travel mode" suggests no surprise sound on a train, and it's one check in `Speaker.speak` for automatic playback (tapped buttons still play). (answer: pending)
3. **Turn it on automatically?** e.g. when the phone is on silent/vibrate, or off when headphones connect. *Recommendation:* not now: a manual switch is predictable. Revisit if the owner forgets to flip it. (answer: pending)

## Decisions

- (none yet)

## Checklist

- [ ] Open questions answered
- [ ] `silentMode` setting, saved, in the backup snapshot and restore (unit test: round trip, missing key → off)
- [ ] One `listeningOn` used by kana lessons and Words practice
- [ ] Customise sheet row and summary-line "Silent" label (plus the quick toggle if Q1 = b)
- [ ] Auto-speak muted if Q2 = a (tapped speaker buttons still play)
- [ ] Unit tests: the worked examples above (seeded `Random`); `./gradlew testDebugUnitTest`; golden unchanged (`GoldenBehaviourTest`)
- [ ] Emulator (`emulator-test` skill): turn Silent on, play an Auto lesson with `tools/lesson_bot.py` and check the screenshots have no "Sound → kana"; at font scale 1.3 / density 480 check the sheet row and summary line fit
- [ ] Docs: `CLAUDE.md` (settings, `listeningOn`), glossary ("Silent mode")
- [ ] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-17: Most of this was built under S-022 (no sound on a Samsung tablet, branch `fix/speech-engine`). The owner asked for a mute button: it's on the Kana header and lesson bar, it's saved, it stops automatic speech (tapped speaker buttons still play), and new Mixed questions leave out listening while muted. That answers Q1 (quick toggle) and Q2 (mute automatic speech). Left: the Words practice (PR #11) needs to read `speaker.listening` once both are merged; Stages keeps a LISTEN stage chosen at lesson start.

- 2026-12-16: Story written from the owner's request. Found that the lesson code already turns listening off when the phone has no Japanese voice (one `listening` flag from `Speaker.available` through `SessionBuilder`, `QuestionPicker`, `CardWeights.skills` and `Stage.forLesson`). Silent mode can reuse that flag, so the picker logic barely changes; the work is the setting, the UI and the automatic speech.

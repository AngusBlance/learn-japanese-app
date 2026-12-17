# S-030: Choose the voice (keep 青山龍星, add a woman's voice)

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/voice-choice` (from `main`) |
| **PR** | - |
| **Related** | S-022 (bundled VOICEVOX clips, "No sound on a Samsung tablet", PR #12), S-029 (silent mode / mute), S-007 (Words: phrases have clips too) |

## Goal

As a learner, I want to pick the voice that says the kana and words, a man's or a woman's, so that I can practise with the one I like, and hear both if I want.

The owner, 2026-12-17, after trying the bundled voice: "it works great! keep this." Then: "also new story for new voices for this, keep this one but have a lady voice we can add if we want."

Done looks like:
- 青山龍星 (today's voice) stays the default.
- A **Voice** setting in the Customise sheet: today's man's voice, or a woman's voice, saved.
- Every kana, word and book phrase sounds right in either voice, on every device.
- Each voice's credit is shown in the kana sheet.

## Scope

**May change:**
- `tools/make_voice_clips.py` (a `--voice` folder), `assets/voice/` (one folder per voice)
- `data/VoiceClips.kt`, `data/Speaker.kt` (which voice's clips to load)
- `LearnJapaneseApp.kt` (a saved `voice` setting, in `settingsSnapshot` / `restoreSettings`)
- `ui/kana/LessonSettingsSheet.kt` (the Voice row, with a play-sample button), `ui/kana/KanaDetailSheet.kt` (credit)
- `VoiceClipsTest`, docs

**Must not change:**
- The default voice: anyone who doesn't change the setting keeps 青山龍星.
- The saved progress file (this is a setting only).
- Signing key, `applicationId`, rising `versionCode`.

## Context

- **How the voice works today (S-022):**
  - `assets/voice/` holds one Opus clip per text plus `index.json` (text → file).
  - `VoiceClips.pathFor(text)` finds a clip; a single katakana kana uses its hiragana's clip.
  - `Speaker.play` plays the clip, or the phone's speech engine if there's none.
  - `tools/voice_texts.json` (written by `VoiceClipsTest`) lists every kana, word and book phrase; `tools/make_voice_clips.py --speaker 13` makes the clips with a local VOICEVOX engine 0.26.2 (`/data/android-dev/voicevox/linux-cpu-x64/run`, started by hand, port 50021).
  - Size: about 0.35 MB for all clips of one voice (196 clips were 334 KB), so a second voice adds about 0.4 MB to the 45 MB APK.
- **Voice terms**, read from the engine (`GET /speaker_info?speaker_uuid=…`, `policy`) on 2026-12-17:
  - 青山龍星 (today, style id 13): individuals, commercial or not, credit "VOICEVOX:青山龍星"; companies ask first.
  - Women's voices with the same simple terms (commercial or not, with the credit):
    - **冥鳴ひまり** (uuid `8eaad775-…`, style 14): "柔らかく温かい声" (soft, warm). Credit "VOICEVOX:冥鳴ひまり".
    - **九州そら** (uuid `481fb609-…`, ノーマル style 16): "気品のある大人な声" (dignified, adult). Credit "VOICEVOX:九州そら".
    - **東北イタコ** (uuid `ab4c31a3-…`, style 109). Credit "VOICEVOX:東北イタコ".
    - 春日部つむぎ (style 8) and 波音リツ (style 9) also allow it, but sound younger.
  - Avoid for this: No.7 (commercial use needs permission), もち子さん (excludes voice material and games), ずんだもん / 四国めたん (childlike or teen voices).
  - The detailed terms pages linked from each policy should be read before any store release (the 青山龍星 page was down on 2026-12-17).

## Design / plan

- Clips per voice: `assets/voice/<voice id>/` with its own `index.json`, e.g. `ryusei/`, `himari/`. Move today's clips into `ryusei/` (same files, no regeneration needed).
- `tools/make_voice_clips.py --speaker 14 --voice himari` writes that folder; the reading check stays the same.
- `enum class VoiceChoice(id, label, credit) { RYUSEI("ryusei", "Man · 青山龍星", "VOICEVOX:青山龍星"), … }`; `LearnJapaneseApp.voice` (prefs `voice`, default RYUSEI); `Speaker.setVoice(choice)` loads that folder's index.
- Customise sheet: a **Voice** row with the two choices and a ▶ to hear a sample (e.g. 「こんにちは」).
- `VoiceClipsTest`: every voice folder covers every text in `voice_texts.json`.
- Worked examples (tests): `VoiceClips` for `himari` gives `voice/himari/<file>` for あ and ア; switching the setting changes the folder; a backup without `voice` restores as RYUSEI.

## Open questions

1. **Which woman's voice?** 冥鳴ひまり (soft, warm), 九州そら (adult, dignified) or 東北イタコ. *Recommendation:* send the owner the same few clips in each (あ, き, しゃ, こんにちは, ありがとう ございます) to listen to on the phone, and let them pick. 九州そら is my guess for clear teaching. (answer: pending)
2. **Ship both voices, or only the chosen one?** *Recommendation:* ship both (about 0.4 MB each) so switching works offline. (answer: pending)
3. **Should listening questions sometimes use the other voice** (practice with more than one speaker)? *Recommendation:* not now; maybe later as an option. (answer: pending)

## Decisions

- 2026-12-17: 青山龍星 stays the default voice (owner: "keep this one").

## Checklist

- [ ] Owner picks the woman's voice from samples (Q1); Q2 and Q3 answered
- [ ] Clips per voice folder; today's clips moved into `ryusei/`; script takes `--voice`
- [ ] Second voice generated for every text; the script's reading check passes
- [ ] `voice` setting (saved, in backups), `Speaker` loads the chosen voice, credit per voice in the kana sheet
- [ ] Voice row with a sample button in the Customise sheet; checked at font scale 1.3 / density 480
- [ ] `VoiceClipsTest` covers every voice; `./gradlew testDebugUnitTest`; golden unchanged
- [ ] Emulator (`emulator-test` skill): switch voice, play a lesson, check clips come from the new folder (and with Google's speech engine disabled)
- [ ] Docs: `CLAUDE.md` (voices), S-022 notes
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

- 2026-12-17: Story written after the owner liked the bundled voice and asked for a woman's voice as an option. Women's voices with the same simple terms as 青山龍星 found in the engine's own policies: 冥鳴ひまり, 九州そら, 東北イタコ.

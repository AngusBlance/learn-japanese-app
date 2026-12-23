# S-035: Native Japanese voices (Microsoft Azure)

| | |
|---|---|
| **Platform** | Android |
| **Status** | **merged & shipped in v0.1.90** (2026-12-21) — owner: "yup make this the new voices! Go for it make this work and push merge and make a pre" / "just merge all changes" |
| **Branch** | `feat/kanji`, PR #25 (shares the branch with S-033; the voice fixes already lived here) |
| **PR** | #25 |
| **Related** | S-030 (voice choice, the VOICEVOX voices this replaces), S-022 (clip pipeline & the つ/す onset bug), S-032 (voice picker in Settings), S-036 (the clips still sound bad: stray sounds) |

## Goal

Owner, 2026-12-21, after rejecting every VOICEVOX voice and then ElevenLabs:

> "is there not a 'japanese tts model' out there?" … "yup make this the new voices! Go for it"

The owner heard a taster of Azure's native ja-JP neural voices and picked **Nanami (female) + Masaru (male)**, both Azure's newest "DragonHD" tier ("1f and 2m… 3m").

**Done looks like:**
- Every kana/word/phrase clip in the app is an Azure native Japanese voice.
- つ sounds like a real "tsu" (not a grunt), り like "ri" (not "ni") — the sounds the old engines mangled.
- The Settings voice picker offers exactly two voices: Nanami (Woman) and Masaru (Man), Nanami default.
- Someone upgrading from a VOICEVOX build keeps a working voice (old saved id falls back to the default).

## Scope

**May change:**
- `tools/make_voice_clips.py` (engine swapped VOICEVOX → Azure).
- `app/src/main/assets/voice/` (old folders `ryusei`/`sora`/`takehiro` removed; new `nanami`/`masaru`).
- `data/VoiceClips.kt` (`VoiceChoice` enum), `VoiceClipsTest`, `ProfileSettingsTest`.
- `CLAUDE.md`, this story, README index.

**Must not change:**
- Signing key, `applicationId`, rising `versionCode`.
- The saved-progress format. The `voice` setting key is unchanged; only its allowed values changed. `VoiceChoice.fromId` already falls back to the default for an unknown id, and `fromSettings` returns null (keep current) — so no migration and no progress loss. Covered by `ProfileSettingsTest` and `VoiceClipsTest`.
- The clip lookup contract: `index.json` maps text → filename, app never parses the name. Unchanged.
- `VoiceClips.kt` / `Speaker.kt` playback, `check_voice_clips.py` gate (voice-agnostic — reads whatever folders exist).

## Context

- The app plays **bundled** clips (`assets/voice/<voice>/*.ogg`), one folder per `VoiceChoice`, resolved by `index.json`. The TTS model runs **only** on the dev box to generate those files once; nothing runs on the phone. So engine weight/licensing is a build-time concern, not runtime.
- Earlier engines were not Japanese-native: VOICEVOX (S-030) and then a trial of ElevenLabs (multilingual, English-first). Both struggled with the /ts/ affricate つ and the tap in り — we chased it with trim thresholds, per-row compressor attack and lead-in silence (S-022, and commits `8b0c3ed`, `c46bd9d`, `e01d4c1` on this branch) and never got つ clean in isolation. Root cause: the model isn't built around Japanese.
- Azure Speech ja-JP neural voices are native, so those sounds are correct with no patching. Confirmed on a taster the owner approved (つ clean, り clean, きゅう/がっこう fine).

## Decisions

- 2026-12-21: Engine = **Microsoft Azure Speech**, ja-JP neural, voices **Nanami HD + Masaru HD** — owner picked from a taster; native engine ends the つ/り fight. Replaces all three VOICEVOX voices.
- 2026-12-21: **Drop the per-sound processing** (compressor, per-row attack, affricate lead-in, reading-check, pitch overrides). Azure clips are clean; processing is now just silence-trim + loudnorm. (Owner: "the processed current makes no difference remove".)
- 2026-12-21: Credentials in `/data/android-dev/keys/azure-speech.{key,region}` (chmod 600, never committed), like the signing key. Generation uses the **free F0 tier** (paced + 429-retry for its rate limit).
- 2026-12-21: Credit line changed from "VOICEVOX:<name>" to "Microsoft Azure Neural (七海, 勝)" in the kana stats sheet.

## Open questions

1. **Playback pace.** The owner approved the taster at Azure's normal speed. The old VOICEVOX voices ran ~0.9×. Left at normal for now; a learner-slowdown can be added later as one SSML `prosody rate` number if asked. (answer: pending — ship normal, revisit if it feels fast on-device)
2. **Licensing for a wider release.** This is the owner's personal app, installed only from their own GitHub releases, so bundling Azure output is fine. If it ever goes public/commercial, confirm Azure TTS output terms and whether F0 (free) output is allowed in production, or move to S0. (answer: pending — not a blocker for personal use)

## Checklist

- [ ] `tools/make_voice_clips.py` rewritten for Azure (romaji filenames & index kept; VOICEVOX patching removed)
- [ ] All 290 texts × 2 voices generated; `check_voice_clips.py` passes (vowels full)
- [ ] `VoiceChoice` = Nanami (default) + Masaru; old ids fall back to default
- [ ] Old voice folders removed; new folders committed
- [ ] `VoiceClipsTest`, `ProfileSettingsTest` updated and green
- [ ] `./gradlew testDebugUnitTest` and lint pass (no new lint warnings)
- [ ] Emulator check (`emulator-test`): pick each voice in Settings, hear the ▶ sample, play つ/り in a lesson, default + large text
- [ ] `CLAUDE.md` + README index updated
- [ ] Preview APK built on PR #25

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-21: Taster journey — rejected all VOICEVOX voices and ElevenLabs (English-first; つ a grunt). Owner asked for a native Japanese model; compared Azure ja-JP voices; owner picked Nanami HD + Masaru HD. Stood up Azure CLI on `/data` (venv), device-code login, created `learnjp-rg` + `learnjp-speech` (F0, eastus), saved key/region. Revoked the ElevenLabs key (confirmed 401).
- 2026-12-21: Rewrote the generator for Azure; smoke-tested つ/り; removed old folders; generating 290×2 clips (F0 rate-limited → paced at 3.5s + 429 backoff). Updated the enum, tests and docs.

- 2026-12-21 (merged & shipped): full suite + lint green (13 pre-existing lint findings, no new); clip gate green (580 clips, min 90ms / median 160–190ms voiced); emulator-verified both voices resolve (voice READY, ▶ plays). Owner approved the voice pair from a taster and said to merge; squashed into PR #25, CI green, merged to main, released as v0.1.90. **Could not hear the voice on the emulator** (no audio capture) — the clips are bundled and resolve from the nanami/masaru folders; if anything sounds off on the phone, regenerate with `tools/make_voice_clips.py`.
- 2026-12-23: Owner: the voices "do not sound good still". Measured: about half the single-kana clips have a second, stray sound after a gap. Carries on in S-036.

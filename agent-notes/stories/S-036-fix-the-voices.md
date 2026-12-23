# S-036: Actually fix the voices (stray sounds in the clips)

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog (ready to start; step 1 needs no answers and no Azure key) |
| **Branch** | `fix/voice-stray-sounds` (from `main`) |
| **PR** | - |
| **Related** | S-035 (the Azure voices this fixes, PR #25, v0.1.90), S-022 (clip pipeline, the つ/す onset bug), S-030 (voice choice), S-034 |

## Start here

- **Key finding (measured 2026-12-23): many clips have a second, stray sound after the kana.** The kana is said, there's about half a second or more of silence, then another noise. It's in **149 of the 580 clips**, and in **about half of the single kana** in both voices.
- The CI check passes all of them, because it only checks that a clip has *enough* sound, never that it has *too much*.
- So start with the clips and the check (steps 1–2), and only then decide whether the voice itself has to change (step 3).
- What the stray sounds *are* (breath, click, half a syllable) is **not known**: the measuring session couldn't listen. Play `nanami/su.ogg` and `masaru/ga.ogg` first.

## Goal

The owner, 2026-12-23, on the voices shipped in v0.1.90:

> "Also add a story for actually fixing the voices, they do not sound good still"

Done looks like:
- Tapping a kana says that kana once, cleanly, and stops. No extra noise after it.
- つ and す, り and に, は and わ are easy to tell apart.
- Kana come out at about the same loudness and pace as each other.
- The owner has **listened on their phone** and said the voices are good, before the story is called done.

## Scope

**May change:**
- `tools/make_voice_clips.py`, `tools/check_voice_clips.py`, `tools/listen_check.py`
- `app/src/main/assets/voice/`
- `data/VoiceClips.kt` (`VoiceChoice`) and `VoiceClipsTest` / `ProfileSettingsTest`, only if a voice is swapped
- docs

**Must not change:**
- Signing key, `applicationId`, rising `versionCode`.
- The saved progress format. If a voice is swapped, its old saved id must still fall back to a working voice (`VoiceChoice.fromId`, tested in `VoiceClipsTest`).
- The clip lookup: `index.json` maps text → file, and `VoiceClipsTest` requires every text in every voice.
- `Speaker.kt` playback, unless step 1 shows a clean clip still sounds wrong on the phone.

## Context

### What's in the clips today

Measured on `main` at `9675aea` by decoding every clip with ffmpeg and taking the loudness every 20 ms. A "sound" is a stretch within 30 dB of the clip's peak. "Stray" means another sound at least 300 ms after the previous one ended.

| | Nanami | Masaru |
|---|---|---|
| Single kana (incl. きゃ etc.) with a stray sound | 46 of 104 | 51 of 104 |
| Words and phrases with one | 25 of 186 | 27 of 186 |
| Single kana clips longer than 1 s | 22 | 28 |
| Typical loudness of the stray sound (basic and voiced kana) | 3 dB under the clip's peak | 5 dB under |

- The stray sounds are therefore usually about as loud as the kana itself, not faint background noise.
- Worst examples (sound from–to, in ms):
  - Nanami す: 0–220, then 2560–2600. Clip is 2.7 s long.
  - Nanami ゆ: 0–200, then 2740–3020.
  - Nanami び: 0–180, then 780–1440.
  - Masaru が: 0–180, then 840–1820. The stray part is five times longer than the が.
  - Masaru つ: 0–220, then 700–780.
  - Words: Nanami ピザ 0–280 then 2980–3280, はい 0–200 then 1780–1940; Masaru えん 0–260 then 1680–2020.
- Every clip starts straight on the sound, so there's no dead air at the *start*.

### Why the pipeline lets it through

- `make_voice()` in `tools/make_voice_clips.py` trims silence from both ends (`silenceremove` at -50 dB). A stray sound at the end counts as "not silence", so the trim stops there and keeps it **and** the gap before it.
- `tools/check_voice_clips.py` only fails clips that are too *short* (under 80 ms voiced). Stray sounds make the voiced length look *better*: Masaru が scores 910 ms.
- S-035 was merged with "Could not hear the voice on the emulator". The owner had approved a taster, not the finished clips.

### Other suspects, not proven

- **The onset fix was undone.** S-022 found that trimming the *start* at -50 dB cut off the quiet start of つ, so it sounded like す, and changed it to -70 dB. S-035 rewrote the script and put the start trim back to -50 dB. The energy numbers don't show the damage in Azure's clips, but they couldn't show it last time either.
- **は and へ may be read as "wa" and "e".** VOICEVOX did this when they were sent alone (S-022), so the old script sent them as katakana. The Azure script sends plain hiragana. Same question for を.
- **Loudness is uneven:** single kana span about 9 dB from quietest to loudest in each voice (measured on each clip's loud part). `loudnorm` is meant for long audio and has little to work with in a 0.2 s clip.
- **Kana are very short:** the kana itself is typically 0.12–0.28 s. S-035's open question 1 (normal speed vs the old, slower 0.9×) was never answered.
- **The voice tier.** Both voices are Azure's "DragonHD" tier. HD voices are, as far as we know, generative and tuned for whole sentences, so a lone kana may be a bad fit and every run may come out different. **Not checked against Microsoft's docs** (blocked in the session that wrote this).

### Stale things in the tools

- `listen_check.py` defaults to `--voice ryusei`, a folder S-035 deleted.
- Its docstring says `check_voice_clips.py` has an onset check. It doesn't.

## Plan

1. **Make the check fail first.** Add a stray-sound rule to `check_voice_clips.py`:
   - a single kana (one character, or two ending in ゃゅょ) must be **one** sound: fail if another starts 300 ms or more after the last ended;
   - words: the same rule, but allow a pause where the text has a space (おはよう ございます);
   - put the numbers (30 dB, 300 ms) with the other constants at the top;
   - it should report **149 clips** on today's assets, give or take any phrase with a space. If not, find out why before going on.
2. **Cut the stray sounds.** In `make_voice()`, before the ffmpeg filters: find the sounds the same way and drop everything after the first gap of 300 ms or more (skip texts with a space), with a short fade so the cut doesn't click.
   - Worked examples: Nanami す [0–220, 2560–2600] → keep 0–220. Nanami ろ [0–180, 380–400] → gap is only 200 ms, so the rule keeps it: listen and decide if 300 should be lower for single kana. っ words (まっちゃ, さっか, ざっし) must keep both halves.
   - The original Azure WAVs weren't kept, so either cut the existing `.ogg` files (quick, needs no key, one extra Opus re-encode) or regenerate (needs the key on the laptop). Cut the existing ones first, so the owner can judge soon.
   - From now on, save the raw WAVs outside the repo (`/data/android-dev/voice-raw/<voice>/`), so trims can be redone without asking Azure again.
   - In the same pass: start trim back to -70 dB (only helps on regenerated clips).
3. **Let the owner listen before going further.** Preview APK with step 2 in it. If it's good, stop here.
4. **Only if it still sounds bad: compare engines on the hard sounds.** Make つ す り に は わ へ え を み む ん きゃ りゅ がっこう こんにちは with:
   - (a) today's HD voices, 3 takes each, keeping the best;
   - (b) Azure's **standard** (non-HD) ja-JP neural voices (list them with `GET /cognitiveservices/voices/list`), with は/へ sent as katakana;
   - (c) the kana placed in a short carrier sentence and cut out.
   - Send the owner one page or file with the options side by side, labelled, and regenerate everything only for the winner.

## Open questions

1. **What sounds bad to you: the extra noise after the sound, the wrong sound, too quiet or fast, or the voice itself?** And in Nanami, Masaru or both? *Recommendation:* don't wait for this; do steps 1–3, then ask on the cleaned-up clips. (answer: pending)
2. **Slow the kana down a little for learning?** The old voices ran at about 0.9×. *Recommendation:* decide on the clean clips. (answer: pending)
3. **If the voices have to be swapped, keep one man and one woman?** *Recommendation:* yes. (answer: pending)

## Decisions

- 2026-12-23: a new story, not a Round 2 of S-035: the owner asked for one, and S-035 is shipped.

## Checklist

- [ ] `nanami/su.ogg`, `masaru/ga.ogg` and a few others from the list listened to; what the stray sound is written in the log
- [ ] `check_voice_clips.py` has the stray-sound rule and **fails on today's clips** (count noted here)
- [ ] Stray sounds cut from every clip in both voices; the check passes; っ words and spaced phrases still whole
- [ ] Clip lengths before/after compared: no single kana over about 0.6 s
- [ ] `tools/listen_check.py` default voice and docstring fixed; run on つ す り に は へ を in both voices (laptop: needs the `/data` venv), results in the log
- [ ] Raw WAVs kept outside the repo on the next regeneration; start trim -70 dB
- [ ] Step 4 done, or marked not needed with the owner's words
- [ ] If a voice changed: `VoiceChoice`, credits, `VoiceClipsTest`, `ProfileSettingsTest`; old saved ids fall back
- [ ] `./gradlew testDebugUnitTest` (including the size limits in `VoiceClipsTest`)
- [ ] Emulator (`emulator-test`): both voices load and play from Settings and in a lesson. It can't judge the sound
- [ ] Docs: `CLAUDE.md` (Speaker / voice clips), S-022, S-035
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

- 2026-12-23: Story written from the owner's request. Measured all 580 shipped clips in a cloud session (ffmpeg + numpy; no way to listen there): found the stray sounds, and why neither the trim nor the CI check catches them. No clip or code changed. `check_voice_clips.py` passes on the same clips ("580 clips across 2 voices sound full").

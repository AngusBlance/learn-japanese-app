# S-030: Choose the voice (keep 青山龍星, add a woman's voice)

| | |
|---|---|
| **Platform** | Android |
| **Status** | awaiting sign-off |
| **Branch** | `feat/voice-choice` (from `fix/devoiced-masu`, PR #15, so the PR contains #15 too) |
| **PR** | [#19](https://github.com/AngusBlance/learn-japanese-app/pull/19) (contains #15) |
| **Related** | S-022 (bundled VOICEVOX clips, "No sound on a Samsung tablet", PR #12), S-029 (silent mode / mute), S-007 (Words: phrases have clips too) |

## Goal

As a learner, I want to pick the voice that says the kana and words, a man's or a woman's, so that I can practise with the one I like, and hear both if I want.

The owner, 2026-12-17, after trying the bundled voice: "it works great! keep this." Then: "also new story for new voices for this, keep this one but have a lady voice we can add if we want."

The owner, 2026-12-17 night (overnight list, item 8): "use a famous anime voice one piece or Jojo as well, so woman voice + famous voice".

Done looks like:
- 青山龍星 (today's voice) stays the default.
- A **Voice** setting in the Customise sheet: today's man's voice, or a woman's voice, saved.
- Every kana, word and book phrase sounds right in either voice, on every device.
- Each voice's credit is shown in the kana sheet.
- A third, lively "anime-style" voice (owner's item 8), but not a copy of any real show's character (see Decisions).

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
- 2026-12-18, **no One Piece / JoJo voice** (decided by agent overnight, pending owner confirmation). The owner asked for "a famous anime voice one piece or Jojo". We don't copy or imitate those characters or their voice actors: their voices belong to real people, and the characters, names and catchphrases are copyrighted. That rules out voice cloning, sound-alikes and character names or lines. Instead the app gets an energetic, anime-style VOICEVOX character whose own terms allow this use with a credit: **玄野武宏, style 喜び (joy, id 39)**, shown as "Lively · 玄野武宏". If the owner wants a closer match to a particular feel (e.g. more dramatic), other cleared VOICEVOX voices are listed below.
- 2026-12-18, Q1 **woman's voice: 九州そら ノーマル (style 16)** (decided by agent overnight, pending owner confirmation): the story's recommendation for clear teaching. Samples of all three shortlisted voices (and the two shipped male voices) saying あ, き, しゃ, こんにちは, ありがとう ございます, いいえ are in `/data/android-dev/worktrees/s030-shots/samples/` (himari.ogg, itako.ogg, sora.ogg, ryusei.ogg, takehiro.ogg) for the owner to compare; switching is one line in `tools/make_voice_clips.py` `VOICES` + `VoiceChoice` and a `--voice` run.
- 2026-12-18, Q2 **ship every voice** (recommendation; pending owner confirmation): switching works offline. Clips: 青山龍星 405 KB, 九州そら 523 KB, 玄野武宏 320 KB (1.25 MB in all; the APK grows by about 0.85 MB).
- 2026-12-18, Q3 **listening questions keep one voice** (recommendation; pending owner confirmation): maybe later as an option.
- 2026-12-18: 九州そら speaks about a third slower than 青山龍星 by herself (こんにちは: 1.10 s vs 0.81 s in the engine's timing at speed 0.9), so she is made at speed 1.0 and the others at 0.9; the two then come out about as fast. Each voice's speed is in the script's `VOICES` table.
- 2026-12-18: the Voice section sits at the bottom of the Customise sheet, under the lesson settings, for every style (Reading runs too). Picking a voice also plays its sample, and each voice has a speaker button to hear it without picking.
- 2026-12-18: the kana sheet credits every bundled voice ("Voices: VOICEVOX:青山龍星, VOICEVOX:九州そら, VOICEVOX:玄野武宏"), since the app ships all three.

## Voice terms (read from the engine, VOICEVOX 0.26.2, 2026-12-18)

`GET /speakers`, then `GET /speaker_info?speaker_uuid=…`, `policy` field:

- 青山龍星 (`4f51116a-…`, style 13, default): 「個人が青山龍星の音声ライブラリを用いて生成した音声は、「VOICEVOX:青山龍星」とクレジットを記載すれば、商用・非商用で利用可能です。ただし企業が携わる形で利用する場合は、「ななはぴ」に対し事前確認を取る必要があります。」 (individuals: with the credit; companies ask first.)
- **九州そら** (`481fb609-6446-4870-9f46-90c4dd623403`, ノーマル style 16): 「九州そらの音声ライブラリを用いて生成した音声は、「VOICEVOX:九州そら」とクレジットを記載すれば、商用・非商用で利用可能です。」 Details: https://zunko.jp/con_ongen_kiyaku.html
- **玄野武宏** (`c30dc15a-0992-4f8d-8bb8-ad3b314e6a6f`, 喜び style 39): 「玄野武宏の音声ライブラリを用いて生成した音声は、「VOICEVOX:玄野武宏」とクレジットを記載すれば、商用・非商用で利用可能です。」 Details: https://www.virvoxproject.com/voicevoxの利用規約 (a young adult man; not childlike; no prior permission, no exclusion of apps or games in the policy).
- Same simple terms, not chosen: 冥鳴ひまり (14), 東北イタコ (109), †聖騎士 紅桜† (51, dramatic), 剣崎雌雄 (21), 雀松朱司 (52), 麒ヶ島宗麟 (53).
- Still to do before any store release: read each linked detailed terms page (not fetched overnight).

## Checklist

- [ ] Owner picks the woman's voice from samples (Q1); Q2 and Q3 answered (agent picked the recommendations overnight; samples ready)
- [x] Clips per voice folder; today's clips moved into `ryusei/` (pure renames); script takes `--voice` / `--all`
- [x] Second (and third) voice generated for every text; the script's reading check passes; `--list-devoiced` gives the same 17 texts in all three voices; the いいえ override applies to every voice
- [x] `voice` setting (saved, in backups), `Speaker` loads the chosen voice, credit per voice in the kana sheet
- [x] Voice section with a sample button per voice in the Customise sheet; checked at font scale 1.3 / density 480
- [x] `VoiceClipsTest` covers every voice; `SoundAlikeTest` checks every voice; `./gradlew testDebugUnitTest`; golden unchanged (lesson building untouched)
- [x] Emulator: switch voice, check clips come from the new folder
- [x] Docs: `CLAUDE.md` (voices), S-022 notes
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged** (#19)
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-17: Story written after the owner liked the bundled voice and asked for a woman's voice as an option. Women's voices with the same simple terms as 青山龍星 found in the engine's own policies: 冥鳴ひまり, 九州そら, 東北イタコ.
- 2026-12-18 (overnight, agent): built it.
  - `assets/voice/{ryusei,sora,takehiro}/` each with `index.json`; `tools/make_voice_clips.py` has a `VOICES` table (folder → style, speed), `--voice`, `--all`; `--only`, `--force`, `--list-devoiced` and `OVERRIDES` work per voice.
  - `data/VoiceClips.kt`: `VoiceChoice` (id, label, speaker, about; `credit`, `dir`, `index`, `fromId`, `SAMPLE` = こんにちは, `CREDITS`); `VoiceClips` takes its folder. `Speaker`: `choice` flow, `setVoice`, `playSample`, indexes loaded per voice on first use; `adb shell setprop log.tag.Speaker D` logs each clip path.
  - `LearnJapaneseApp`: prefs `voice` (id; missing/unknown → 青山龍星), in `settingsSnapshot` / `restoreSettings` (unknown ids skipped).
  - Customise sheet: Voice section (card per voice = radio, speaker button = sample). Kana sheet: all voices credited.
  - Checked: `./gradlew testDebugUnitTest lintDebug assembleDebug` pass, no new lint warnings. Emulator (logcat with `log.tag.Speaker` = D): each sample button played `voice/ryusei/…`, `voice/sora/…`, `voice/takehiro/…`; after picking Woman and restarting the app, a 20-question lesson with Google's speech engine disabled played 50 clips, all from `voice/sora/`; picking Man went back to `voice/ryusei/`. Sheet looked right at default and at font scale 1.3 / density 480; the kana sheet shows all three credits. Screenshots in `/data/android-dev/worktrees/s030-shots/`.
  - Not checked: how the voices actually sound (no ears; the owner should listen to the samples), a real phone, a Reading run with another voice (same `Speaker.play` path).
  - Size: clips 405 + 523 + 320 KB; debug APK 50.3 MB (about +0.85 MB).

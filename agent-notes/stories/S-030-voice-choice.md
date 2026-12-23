# S-030: Choose the voice (keep 青山龍星, add a woman's voice)

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (round 1: PR #19, 2026-12-18); round 2 dropped: S-035 replaced every voice, including 九州そら, in v0.1.90. Voice quality carries on in S-036 |
| **Branch** | round 1: `feat/voice-choice` (merged, PR #19); round 2: never started |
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
- 2026-12-18, Q2 **ship every voice** (recommendation; pending owner confirmation): switching works offline. Clips: 青山龍星 405 KB, 九州そら 417 KB, 玄野武宏 366 KB (1.19 MB in all; the APK grows by about 0.8 MB).
- 2026-12-18, Q3 **listening questions keep one voice** (recommendation; pending owner confirmation): maybe later as an option.
- 2026-12-18: **every voice at about the same pace.** 青山龍星 at speed 0.9 sets it. Measured on the finished clips (after trimming): at 1.0, 九州そら's came out 34% longer; at 0.9, 玄野武宏's were 15% shorter. They're now made at **1.3** and **0.75**, so all 214 clips together are +6% and −2% (こんにちは 0.90 s / 0.83 s vs 0.80 s; ありがとう ございます 1.99 / 1.97 vs 1.95 s). The いいえ override's hand-set lengths are scaled by each voice's speed so it sounds as long in every voice. Speeds are in the script's `VOICES` table.
- 2026-12-18: the Voice section sits at the bottom of the Customise sheet, under the lesson settings, for every style (Reading runs too). Picking a voice also plays its sample unless sound is muted (it's the app's own sound); each voice's speaker button plays it even when muted, like every tapped speaker button.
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
- 2026-12-18 (review of PR #19): 九州そら was still ~22% slower and 玄野武宏 ~13% faster than 青山龍星, so speeds are now measured on the finished clips (1.3 / 0.75, see Decisions; clips 417 + 366 KB). Picking a voice card no longer plays while muted (`Speaker.speakSample`). Tests: every voice's clips come from its own folder and differ, `VoiceChoice` and the script's `VOICES` name the same speakers, the kana sheet shows `VoiceChoice.CREDITS`, the voice round-trips through a backup (`VoiceChoice.SETTING`, `fromSettings`).
- 2026-12-18, owner: "want to have a settings tab, or my profile with a settings in it that you can choose the voices in it for now. Progress could also be my profile." The voice choice moves to a new Profile tab's Settings section in a follow-up PR on top of this one (S-032); it stays in the Customise sheet here.
- 2026-12-18 (round 2): owner — "my fiance says the female voice is a fetish voice, change it". 九州そら is breathy/sultry; replacing it. Sent four neutral-women samples (四国めたん / 春日部つむぎ / 雨晴はう / 冥鳴ひまり) as MP3 for the fiancé to pick. Not started — waiting on the pick. See Round 2 below.

## Round 2: replace the woman's voice (九州そら)

> **Dropped, 2026-12-21:** S-035 replaced all three VOICEVOX voices with Azure's Nanami and Masaru, so 九州そら is gone. Kept below for the history; don't work from it.

**Goal.** The owner, 2026-12-18: "my fiance says the female voice is a fetish voice, change it". Replace 九州そら (the shipped woman's voice, `sora`, style 16) with a clean, neutral woman's voice. 九州そら is notably breathy/sultry (the same breathiness that made its vowels drop out and needed the S-022 compressor fix), which is why it reads that way.

**Done looks like:**
- The woman's voice option is a clear, neutral voice the owner + fiancé approve — not breathy/sultry.
- 青山龍星 (man) and 玄野武宏 (lively) are unchanged.
- The `sora` folder is gone; the new voice has clips for every text; the voice picker + credits show the new name.
- Anyone who had the woman's voice selected still gets *a* woman's voice (migrate the saved `voice` id, or fall back cleanly).

**Candidates (samples sent to the owner 2026-12-18, as MP3):** avoiding every breathy/sultry/sweet style (no セクシー/あまあま/ささやき). Each says あいうえお / みず / はな / ありがとうございます:
- 1 · 四国めたん ノーマル (style 2) — standard, popular, slightly bright/young.
- 2 · 春日部つむぎ ノーマル (style 8) — bright, friendly.
- 3 · 雨晴はう ノーマル (style 10) — gentle, soft.
- 4 · 冥鳴ひまり ノーマル (style 14) — calm, even, more grown-up.
- (冥鳴ひまり and 春日部つむぎ were already licence-cleared in round 1's terms list; 四国めたん and 雨晴はう need their `policy` re-checked before shipping — see below.)

**Open question (R2).** Which voice replaces 九州そら? `(answer: pending — samples with the owner/fiancé 2026-12-18)` *Recommendation:* 4 (冥鳴ひまり, calm/clear) or 1 (四国めたん, standard).

**Licence note.** Round 1 flagged 四国めたん as a "teen voice" to avoid on *sound*, not licence — if the fiancé picks it, re-read its `policy` (`GET /speaker_info`) and the linked terms page, and 雨晴はう's too, before shipping. 冥鳴ひまり and 春日部つむぎ already have the simple "credit → commercial/non-commercial OK" terms.

**Plan (once picked):**
- `tools/make_voice_clips.py` `VOICES`: replace the `"sora": (16, 1.0)` entry with the new voice's folder + style id; re-measure its pace against 青山龍星 (round 1 found 九州そら 34% slower at 1.0 — set the new speed so all voices come out about the same length, see the 2026-12-18 pace Decision).
- Regenerate: `tools/make_voice_clips.py --voice <new> --force`; delete `assets/voice/sora/`.
- `data/VoiceClips.kt` `VoiceChoice`: rename the SORA entry (id/folder, `label`, `credit`, `fromId`); update `CREDITS` and the kana-sheet credit line.
- Migration: map a saved `voice = "sora"` to the new id in `restoreSettings` / `fromSettings` so existing selections don't break (unknown ids already fall back to 青山龍星 — decide whether a former Sora user should land on the new woman's voice instead).
- `VoiceClipsTest` + `check_voice_clips.py` cover the new voice; `SoundAlikeTest` too.
- Docs: this story, `CLAUDE.md` (voice names), S-022 notes if the credit string changes.
- Ship like the S-022 voice fix: branch → PR → CI green (incl. the clip check) → owner/fiancé approve on the preview → merge → new main release.

**Checklist (R2):**
- [ ] Owner/fiancé pick the replacement voice from the samples
- [ ] Re-check the chosen voice's licence `policy` + linked terms page
- [ ] `VOICES` + regenerate clips at a matched pace; drop `assets/voice/sora/`
- [ ] `VoiceChoice` renamed; credits updated; saved `voice="sora"` migrates cleanly (test)
- [ ] `VoiceClipsTest`, `check_voice_clips.py`, `SoundAlikeTest` green; `testDebugUnitTest` + lint pass
- [ ] Emulator: pick the woman's voice, confirm clips load from the new folder; font scale 1.3 / density 480
- [ ] PR; CI green; owner/fiancé approve the sound on the preview APK

### Sign-off — Round 2 (do not remove)

- [ ] Everything in the R2 checklist is ticked, tests + lint pass
- [ ] CI green on the R2 PR
- [ ] Nothing outside *Scope* changed (`git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Owner/fiancé confirmed the new voice sounds right on the preview
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged only after the line above is ticked

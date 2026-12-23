# S-032: Profile tab with Settings (voice choice, sound, backup)

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #22, 2026-12-18) |
| **Branch** | `feat/profile-settings`, from `feat/progress-tab` with `feat/voice-choice` merged in (stacked: merge order #15 → #19 → #20 → this) |
| **PR** | [#22](https://github.com/AngusBlance/learn-japanese-app/pull/22) |
| **Related** | S-009 Progress tab (PR #20), S-030 voice choice (PR #19), S-029 silent travel mode (its switch should live here too), S-023 Customise sheet |

## Goal

The owner, 2026-12-18, about the voice choice being in the lesson's Customise sheet: "want to have a settings tab, or my profile with a settings in it that you can choose the voices in it for now. Progress could also be my profile."

Done looks like:
- The bottom-nav "Progress" tab is called **Profile**. Top: the progress from PR #20 (streak, kana known/learning/new, skills, "Work on these", Words).
- Below it, a **Settings** section (or a "Settings ›" row opening a page): **Voice** (the three voice cards with sample buttons, moved out of the Customise sheet), **Sound** (the mute switch; later the S-029 travel-mode switch), **Back up / Restore progress** (moved from the old Progress screen layout).
- The Customise sheet keeps only per-lesson things: Style, Questions, Practise (S-023).

## Scope

**May change:** `ui/HomeScreen.kt` (tab name/icon), `ui/progress/ProgressScreen.kt` (becomes the Profile screen, or split into `ui/profile/`), `ui/kana/LessonSettingsSheet.kt` and `ui/kana/KanaScreen.kt` (remove the Voice section, keep its composable for reuse), tests, docs.

**Must not change:** saved progress format (incl. PR #20's `days`), the `voice` and `muted` setting keys (#19, S-022), backup/restore behaviour, signing key / applicationId / versionCode.

## Context (as of 2026-12-18)

- PR #19 (`feat/voice-choice`): voices `ryusei` (青山龍星, default), `sora` (九州そら), `takehiro` (玄野武宏); clips in `assets/voice/<id>/`; Voice section in the Customise sheet; setting `voice`; credits in `KanaDetailSheet`. Review fixes (per-voice speed, no sample while muted on select, stronger tests) were being pushed on 2026-12-18.
- PR #20 (`feat/progress-tab`): `ui/progress/ProgressScreen.kt` + `data/ProgressSummary.kt`; Back up / Restore at the bottom. Review fixes (travel-day fill-in, restore replaces day log, "Work on these" picks an unlocked skill, refresh script/today) were being pushed on 2026-12-18.
- Mute button lives on the Kana header and lesson bar (`Speaker.setMuted`); keep those, and add the switch in Settings bound to the same state.
- `preview/overnight` (draft PR #21, do not merge) shows how #15–#20 combine: conflicts were only in Navigation/HomeScreen/WordsScreen parameters, CLAUDE.md, stories README, VoiceClipsTest imports, and the theory clips needing moving into `voice/ryusei/` plus making for sora/takehiro.

## Decisions

- **Layout: a "Settings" button at the top right of the Profile tab opens a Settings page** (back arrow or Back returns), rather than a Settings section below the progress. Decided by agent, pending owner confirmation. Why: at the owner's large text the progress (streak, kana, skills, "Work on these", Words) is several screens long, so a section at the bottom would bury the voice choice; the button keeps progress at the top and Settings one tap away. Page state is local to the tab (`ProfileScreen`, `BackHandler`), so `Navigation.kt` is untouched.
- Tab glyph 私 ("me") replaces 庭 for Profile.
- The Sound switch is the same `Speaker.muted` as the Kana-header and lesson-bar buttons; tapped speaker buttons (voice samples) still play while it's off, picking a voice card says its sample only when sound is on (#19's `speakSample`).

## Checklist

- [x] Branch as above; merge `origin/feat/voice-choice` into it; resolve like PR #21
- [x] Rename the tab to Profile; Settings section with Voice, Sound (mute), Back up / Restore
- [x] Remove Voice from the Customise sheet (and its summary line if any)
- [x] Tests: settings still saved/restored (`voice`, `muted`); existing ProgressSummary tests green
- [x] `emulator-test` skill: Profile at default and large text (font_scale 1.3, density 480), pick each voice, mute switch matches the lesson-bar button
- [x] Docs: CLAUDE.md `ui/` line, stories README row
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-18: Story written from the owner's request above, at the end of the overnight session; not started.
- 2026-12-18 (agent): Branch from `feat/progress-tab` (#20), merged `feat/voice-choice` (#19) cleanly, then again after #19's review fixes (conflicts only in comments, the stories README row and the removed Voice line in `KanaScreen`). New `ui/profile/ProfileScreen.kt` (tab + Settings page switch) and `ui/profile/SettingsScreen.kt` (Voice via `VoicePicker`, moved from the Customise sheet; Sound switch; Back up / Restore moved out of `ProgressScreen`). `ProgressScreen` keeps the progress cards with a "Profile" title and the Settings button. Customise sheet: Voice removed. Keys `voice`/`muted`, progress file and backup unchanged. `ProfileSettingsTest`: tab label, an S-030-era backup still restores voice and mute, every voice survives a backup.
- 2026-12-18 (agent): PR #22 CI green, preview `v0.1.63-pr22`. `testDebugUnitTest lintDebug assembleDebug` pass (167 tests; lint only the 3 known warning types). Emulator, at default and large text (font_scale 1.3, density 480; reset after): Profile → Settings; picked Woman, Lively, Man (saved `voice` followed each tap); Sound switch off → Kana header and lesson bar both showed "Sound off"; turning sound on from the lesson bar → Settings switch showed On. Customise sheet has no Voice. Screenshots in `/data/android-dev/worktrees/s032-shots/`. Not checked on the emulator: Back up / Restore (the code moved unchanged; the file picker isn't scripted), hearing the samples (the emulator has no ears here).
- 2026-12-23: Status corrected: PR #22 was merged into `main` on 2026-12-18 (`a6fb563`) but this file still said "awaiting sign-off". The owner's sign-off words weren't recorded here, so the sign-off boxes are left as they were.

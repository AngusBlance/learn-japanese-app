# S-023: Lesson settings take less room

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged |
| **Branch** | `fix/kana-screen-layout` (with S-022) |
| **PR** | #5 (merged 2026-12-16, release v0.1.17) |
| **Related** | S-020 (custom lessons, added the Practise row), S-004 (Stages), S-003 (length picker), S-022 |

## Goal

As the learner, I want the Kana tab to show the kana, not a wall of settings, so I can start a lesson and see my progress without scrolling.

Owner, 2026-12-16: "Need to rethink the lesson choosing customisation stuff it takes up a lot of space, so many buttons." (screenshot `images/18-kana-screen-settings-space.png`: with the header, two buttons, a hint line and the Style, Practise and Questions rows, the grid starts about 40% of the way down the screen.)

Done looks like: the header, the two lesson buttons and **one** line that sums up the settings ("Mixed · Everything · 20 questions"). Tapping it opens one sheet with all the lesson settings. The grid starts much higher.

## Scope

**May change:** `ui/kana/KanaScreen.kt`, `ui/kana/QuestionTypesSheet.kt` (renamed `LessonSettingsSheet.kt`), `tools/lesson_bot.py` (if the picker moves), docs.

**Must not change:** what the settings mean or how they are saved (`LearnJapaneseApp` prefs), lesson building, marking.

## Context

- Top of `KanaScreen` today: header (Kana, script tabs, % known); Auto practice / Choose kana; a hint line; `Pills` rows for Style (Mixed/Stages), Practise (opens `QuestionTypesSheet`) and Questions (10/20/30/50, hidden in Stages, replaced by a description).
- Settings are saved in SharedPreferences: `app.stagesMode`, `app.sessionLength`, `app.lessonTypes`.
- `tools/lesson_bot.py` taps the Practise row / sheet only in manual runs; check it still finds what it taps.

## Decisions

- 2026-12-16: One summary line + one bottom sheet (Style, Questions, Practise), rather than collapsing the header on scroll: least code, and every setting stays one tap away. The hint "Auto works on what you know least…" moves into the sheet; the choose-mode hint stays, shown in place of the summary line.

- 2026-12-16: The script switch is a dropdown button ("ひらがな ▾" opening ひらがな Hiragana / カタカナ Katakana) - owner: "Picking hirigana and katakana is not clear, it is not clearly a button. Maybe a drop down menu?" It also frees room in the header at large text sizes.
- 2026-12-16: The line and the sheet are called "Custom lesson" - owner: "For the choosing what to do it could be "custom lessons" or similar".
- 2026-12-16: ~~"Custom lesson" label~~ → the line shows the settings with "Customise ›" on the right, and the sheet is "Customise lessons". Owner, on the emulator screenshot: "this makes it look like custom lesson is selected is this right?" It did: the label was there even with Everything picked. A verb reads as an action, not a state.

## Checklist

- [x] One settings line under the lesson buttons ("… · Customise ›"), opens the sheet
- [x] Customise lessons sheet: Style with a one-line explanation, Questions (hidden for Stages), Practise groups and types (as toggle chips instead of checkboxes); changes save as before
- [x] Script dropdown instead of the two coloured words
- [x] Choose mode still shows its hint and the Study button states
- [x] Emulator screenshots: Kana tab before/after, the sheet, the dropdown, at default and large sizes
- [x] `lesson_bot.py --katakana` uses the dropdown; a writing-only katakana lesson played through it
- [x] Tests and lint pass

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Push and merge so I can test the apk" (2026-12-16)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story opened from the owner's feedback on v0.1.13.
- 2026-12-16: Built. The Kana tab top is now: title + script dropdown + % known; Auto practice / Choose kana; one "Custom lesson" line ("Mixed · Writing only · 20 questions", Change). The grid starts at about 25% of the screen height at default size, down from about 40% (`images/21-kana-screen-default-after.png`). `QuestionTypesSheet.kt` became `LessonSettingsSheet.kt` (`LessonSettingsSheet`, `describeSettings`); `QuestionGroup` and `describeTypes` are unchanged. The "Auto works on what you know least…" hint moved into the sheet; "Tap any kana for its stats" was dropped.
- 2026-12-16: Owner said "Push and merge so I can test the apk". PR #5 merged into `main` (merge commit `086aa12`); release v0.1.17.

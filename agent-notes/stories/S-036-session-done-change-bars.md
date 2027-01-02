# S-036: Session done bars show what changed (green up, red down)

| | |
|---|---|
| **Platform** | Android |
| **Status** | in review: built, waiting for the owner to try it |
| **Branch** | `feat/session-change-bars` (from `main`) |
| **PR** | - |
| **Related** | S-019 (animations: the summary screen may animate later), S-024 (how scores move), S-004 (Stages), S-007 (Words), S-016 (theory quizzes), S-033 (kanji) |

## Goal

As the learner, I want each bar on "Session done" to show how far it moved, so I can see at a glance what I gained and what I lost.

Owner, 2026-12-27: "make a story for editing this ux. Increases can be shown as bright green from before to after and decreases can be in red from before to after" (screenshot: `images/25-session-done-before.png`).

Done looks like:
- Score went up: the bar is the usual matcha up to the old score, then **bright green** from old to new.
- Score went down: the bar is matcha up to the new score, then **red** from new to old (the part you lost).
- No change: a plain matcha bar, as today.
- The "19% → 74%" text stays, in a colour that matches the bar.

## Scope

**May change:**
- `ui/Components.kt` (new `ChangeBar`), `ui/theme/Theme.kt` (two new colours)
- The summary screens in `ui/lesson/LessonScreen.kt`, `ui/words/PhraseLessonScreen.kt`, `ui/kana/KanjiLessonScreen.kt`, `ui/theory/TheoryScreens.kt` (the last three depend on question 1)
- A new unit test, docs

**Must not change:**
- `ScoreBar` itself: the grid, stats sheet, Progress tab and lesson top bars all use it.
- Scoring, lesson building and saved progress (`kana-progress.json`, `settings`). This is display only.
- The headings "Session done" / "Review done" and the "Keep going" button text: `tools/lesson_bot.py` looks for them.
- Signing key, `applicationId`, rising `versionCode`.

## Context

- **The data is already there.** Each summary has both the old and new score; only the drawing is missing. Today the bar draws the new score alone, so 19% → 74% looks the same as 70% → 74%.
- Four near-identical summaries draw "before → now" text plus `ScoreBar(now, height = 6.dp)`:

| Screen | Where | Before / now |
|---|---|---|
| Kana: Mixed, Stages, reviews, reading runs (the screenshot) | `LessonScreen.kt` `Summary` | `vm.before[kana.char]` / `vm.overallNow(kana.char)` |
| Words | `PhraseLessonScreen.kt` `Summary` | `vm.before[ph.id]` / `vm.known(ph)` |
| Kanji and radicals | `KanjiLessonScreen.kt` `Summary` | `vm.before[item.char]` / `vm.known(item)` |
| Theory quiz | `TheoryScreens.kt` `QuizSummary` | `vm.before` / `vm.known` |

- `ScoreBar(fraction, modifier, height, color, track)` in `ui/Components.kt`: one fill on a `Garden.Track` background, at least 3% wide when above 0.
- The text is `DarkMatcha` for up **or unchanged**, and `DarkHojicha` (brown) for down.
- `Float.asPercent()` cuts off decimals (0.749 → "74%").
- The palette (`Garden` in `Theme.kt`) has no bright green and no red.

## Design

**Colours** (new in `Garden`, starting values to check on screen):
- `Gain = 0xFF4CC338` (bright green)
- `Loss = 0xFFC8372D` (red; 5.2:1 on the white card, so it also works for the text)
- The green is only 2.3:1 on white: use it for the bar, never for text. "Up" text stays `DarkMatcha`.

**Text:** up = `DarkMatcha`, down = `Loss`, unchanged = `MossMuted`.

**Logic:** a pure function in `ui/Components.kt`, so it can be unit tested:
- `changeSpan(before: Float, now: Float): ChangeSpan?`, where `ChangeSpan(start, end, up)` is the coloured part. Matcha fills 0 → `start`.
- Returns `null` (plain `ScoreBar(now)`) when both show the same percent, so the bar never disagrees with the text.
- `end = max(before, now)`, raised to 0.02 if smaller.
- `start = min(before, now, end − 0.02)`, never below 0. The 2% minimum keeps a 1% change visible.

| Before → now | Matcha | Coloured part |
|---|---|---|
| 0.19 → 0.74 | 0 – 0.19 | green 0.19 – 0.74 |
| 0.80 → 0.60 | 0 – 0.60 | red 0.60 – 0.80 |
| 0.00 → 0.20 (new kana) | none | green 0 – 0.20 |
| 0.20 → 0.00 | none | red 0 – 0.20 |
| 0.74 → 0.75 | 0 – 0.73 | green 0.73 – 0.75 (minimum width) |
| 0.504 → 0.508 | 0 – 0.508 | none (both "50%") |
| 1.00 → 1.00 | 0 – 1.00 | none |

**Drawing:** `ChangeBar(before, now, modifier, height = 6.dp)`:
- Same track, height and rounded ends as `ScoreBar`.
- A thin gap (about 1.5 dp, track colour) between matcha and the coloured part. Matcha and this red are almost equally dark (1.3:1), so red-green colour-blind users need the gap as well as the colour.

**Not in this story:** animating the bars (S-019), re-sorting the list, changing the Done / Keep going buttons.

## Open questions

1. **Only the kana summary in the screenshot, or all four summaries?** *Recommendation:* all four. They have the same bar, and one shared `ChangeBar` keeps them matching. (answer: not asked directly; the owner said on 2026-12-27 to build this story, so it was built with the recommendation. Easy to narrow if they want.)

## Decisions

- 2026-12-27: Gains are bright green and losses are red, drawn between the old and new score - owner's request.
- 2026-12-27: A separate `ChangeBar` rather than extra options on `ScoreBar` - every other bar in the app shows one score and must stay as it is. (Agent's call.)

## Checklist

- [x] Question 1: built with the recommendation (all four)
- [x] `Garden.Gain` and `Garden.Loss` added
- [x] `changeSpan` written, with `ChangeSpanTest` covering every row of the table above (`./gradlew testDebugUnitTest`)
- [x] `ChangeBar` built and used in the kana `Summary`, with the text colours above
- [x] Used in the Words, kanji and theory quiz summaries (if question 1 = all four)
- [ ] `emulator-test` skill: play a lesson with `tools/lesson_bot.py` **without** `--perfect`, then look at the summary screenshot. It must include at least one gain and one loss; if no score drops, answer a well-known kana wrong by hand
- [ ] Summary also checked after a Stages lesson and a reading run
- [ ] Checked at default and large text (font scale 1.3, density 480), then both reset
- [x] After image saved: `images/26-session-done-after.png` (default and large text; rendered off-device with Robolectric, not an emulator)
- [x] `CLAUDE.md` mentions `ChangeBar`; new colours logged in `decisions.md`
- [x] Tests and lint pass (no new lint warnings)

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-27: Story written from the owner's screenshot of a finished Stages lesson. Code read, nothing built. Contrast ratios calculated with the WCAG formula; the colours haven't been seen on a screen yet.
- 2026-12-27: Built in a cloud session with no emulator (no `/dev/kvm`). The kana summary was rendered with Robolectric in a throwaway setup (not committed) at default and 1.3 text: gain, loss, unchanged, new kana and 100% all draw as designed. **Not checked:** a real device or emulator, the Words and theory quiz summaries on screen, and the summary after a played Stages lesson or reading run (same `Summary` code).

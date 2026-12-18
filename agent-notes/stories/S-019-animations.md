# S-019: Animations and touch feedback

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/animations` (from `main`) |
| **PR** | - |
| **Related** | `agent-notes/vision.md` ("Matcha Garden" look), S-004 (Stages), S-015 (progress bars) |

## Goal

As a learner, I want the app to *feel* alive: a little celebration when I get something right, a satisfying moment when I finish a lesson or clear a stage, and a response to everything I touch, so practice feels rewarding and the app feels polished.

The owner, 2026-12-15: "Add an animation story for adding animations for getting something correct completing a test and such, maybe think about animations for anything we touch too."

Done looks like:
- Right and wrong answers, clearing a stage, finishing a lesson and levelling up a kana each have their own short animation.
- Every button, tile and option responds to touch.
- Nothing slows down fast answering, and everything respects Android's "Remove animations" setting.

## Ideas, by moment

**Answering:**
- **Right answer:** the chosen option fills matcha green with a quick scale "pop" (1.0 → 1.06 → 1.0, ~180 ms), plus a short haptic tick. The feedback panel slides up from the bottom instead of appearing.
- **Wrong answer:** a gentle horizontal shake of the chosen option (3 small swings, ~250 ms), and the right answer glows. Use a different, softer haptic.
- **Typing:** each kana in a long run turns green with a small bounce as it's checked. The cursor highlight glides to the next kana instead of jumping.
- **Drawing:** strokes fade in as you draw (ink-like). On "Check", the correct green strokes are drawn in order with their arrows (a stroke-order replay, which also teaches). A pass gets a small ink "stamp" (〇) over the canvas.
- **Pairs:** a matched pair flies together and fades out.

**Progress:**
- **Progress bars** (lesson top bar, kana tiles, the stats sheet) animate to their new value instead of jumping. This is a natural fit for S-015's thicker bars.
- **Stages:** points count up (+5) or down (−15) next to the bar. Clearing a stage plays a short banner, "Stage cleared!", with falling sakura petals or leaves, then the next stage slides in.
- **Lesson complete:** the summary screen staggers in each kana's before → after score. Petals fall, and there's a "kana levelled up" moment for any kana that crossed 80%.
- **Kana grid:** after a lesson, tiles that improved briefly glow as their bar fills.

**Big "well done" moments (owner, 2026-12-18 — the Duolingo / Polymarket idea):**
- A proper, playful **character celebration** at genuinely good moments: a little mascot (owner's example: a bird) flies up, smiles, gives a thumbs up — a "big congratulations" — and/or **confetti** bursts (owner's example: Polymarket's confetti when you win).
- **The key constraint, in the owner's words: don't do it constantly or it's "in the way and annoying" — only at "good points."** So this is reserved for real milestones, not ordinary right answers:
  - clearing a Stage, finishing a lesson, a kana crossing 80% (levelled up), a long typing/reading streak, finishing a table, a daily-goal/streak hit.
  - Ordinary right answers keep the *subtle* pop/haptic only (see Answering above). Confetti/mascot must feel earned and rare.
- Needs a reusable mascot asset (a simple character with a few poses: idle, cheer, thumbs-up) and a confetti particle composable. Keep it skippable (respects "Remove animations") and never blocks "Continue".
- Decide a frequency cap so even milestones don't fire too often (e.g. at most one big celebration per lesson, or a cooldown) — see open question 1.

**Touch (everything you touch):**
- Every button and tile presses down slightly (scale ~0.96) with a soft ripple in the theme colour.
- Pills (Mixed/Stages, 10/20/30/50) slide their selected background between options.
- Bottom-nav tabs cross-fade and lift the selected icon.
- The stats sheet springs up, and the kana in it is drawn stroke by stroke when it opens.
- Screen changes (Home → lesson → summary) use shared-axis slides instead of hard cuts.

## Scope

**May change:**
- `ui/` (components, lesson screens, kana grid, theme: shared motion tokens)
- maybe a small particle composable for petals
- tests (UI tests where practical), docs

**Must not change:** lesson logic, scoring or saved progress. Animations are presentation only.

## Context

- **Today:** almost nothing animates. `LessonScreen.kt` has a couple of `animate*` calls; everything else, including feedback, progress bars and option states, changes instantly.
- **Tools, all in Compose already:**
  - `animate*AsState` and `updateTransition` for colour, scale and progress
  - `AnimatedVisibility` and `AnimatedContent` for the feedback panel and question changes
  - `Animatable` for the shake and for the stroke-replay path progress
  - `rememberInfiniteTransition` (sparingly)
  - `Modifier.graphicsLayer` for cheap scale
  - `HapticFeedback` / `View.performHapticFeedback`
  - Navigation 3 supports transition specs on `NavDisplay`
- **Respecting system settings:** read `Settings.Global.ANIMATOR_DURATION_SCALE`. Compose already follows it for most animations, but custom `Animatable` loops and particles should check it and skip.
- **Keep it fast:**
  - Feedback must appear within one frame.
  - The answer is recorded immediately, and the animation never blocks "Continue".
  - Test on a mid-range phone; the owner has a Pixel 8.
- **Shared motion tokens** (durations and easing in `ui/theme`) keep it consistent and easy to tune.

## Open questions

1. **How much celebration, and how often?** Subtle (pops and slides only) or playful (petals, stamps, level-up banners, **mascot + confetti**)? And how rare should the big ones be? *Recommendation:* subtle for every answer; the big playful celebrations (mascot cheer, confetti) for milestones only (stage cleared, lesson done, kana levelled up, streak/goal) with a frequency cap (e.g. ≤1 per lesson or a cooldown) so they stay earned — the owner was explicit they must not be constant or annoying. (answer: pending — owner leaning playful-but-rare, 2026-12-18)
2. **Haptics on every answer?** *Recommendation:* yes, light ticks, with an off switch later if it's annoying. (answer: pending)
3. **Sound effects** (a soft chime for right answers)? *Recommendation:* not now; it competes with the Japanese TTS. Maybe later as an option. (answer: pending)

## Checklist

- [ ] Agree the open questions
- [ ] Motion tokens in the theme; a press-scale modifier applied to all buttons, options, tiles and pills
- [ ] Right/wrong animations + haptics for every exercise type; feedback panel slides in
- [ ] Animated progress bars (with S-015's thicker bars); Stages points count up/down
- [ ] Stage cleared and lesson complete celebrations; levelled-up kana
- [ ] Big "well done" moments (mascot cheer + confetti) at milestones only, with a frequency cap so they're not constant (owner, 2026-12-18); reusable mascot asset + confetti composable
- [ ] Drawing: stroke-order replay on Check; pass stamp
- [ ] Screen transitions (Navigation 3 transition specs)
- [ ] Respect "Remove animations"; no extra delay before Continue (checked with the lesson bot's timing)
- [ ] Screen recordings on the emulator (`adb shell screenrecord`) for the owner to see

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-15: Story written at the owner's request, while S-006/S-018 were being built.
- 2026-12-18: Owner added the big-celebration idea (verbatim): "Did we do a animation type story? Like a having stuff kind of like Julengo [Duolingo] if you get a question right? It's like a bibbing congratulations. Bird flies up, smiles, gives you those thumbs up and shit. Stuff like that or like polymarkets. You give them money and you get like confetti and shit. Something like that could be good, but don't like constantly do it. So it's like in the way and annoying. Do it at like good points to do it at make this a story. Or add to an already existing story if we've if this is a story already." Added to the "Big well done moments" ideas + open question 1: playful mascot/confetti, but milestones only and capped so it's never annoying. Still backlog, not started.

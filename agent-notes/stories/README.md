# Stories

One file per feature: goal, scope, context, open questions, a checklist, and a context log any session can resume from. The workflow is the `story` skill (`~/.claude/skills/story/SKILL.md`). In this repo, stories live here and are committed, so cloud sessions see them too. Copy [template.md](template.md) for new ones. IDs count up and are never reused.

**Sign-off gate:** a story's branch merges into `main` only after the owner has tried the PR's preview APK and said so in their own words. `main` is what's on their phone. See the `ship-release` skill.

| ID | Title | Status | Branch / PR |
|---|---|---|---|
| [S-001](S-001-kana-trainer.md) | Hiragana trainer: grid, per-skill progress, lessons | merged (before stories) | `da917fc` |
| [S-002](S-002-drawing-scoring.md) | Score drawings against KanjiVG stroke order | merged (before stories) | `3186bea` |
| [S-003](S-003-writing-and-length.md) | Regular writing practice + session length picker | merged (before stories) | `ccad512` |
| [S-004](S-004-stages-mode.md) | Stages mode | merged | `feat/stages-mode` |
| [S-005](S-005-katakana.md) | Katakana | merged | PR #4, v0.1.13 |
| [S-006](S-006-dakuten-yoon.md) | Complete hiragana: が/ぱ, きゃ-style pairs, small っ (from the owner's book) | merged | #3 |
| [S-007](S-007-words-tab.md) | Words tab: beginner vocab from the owner's book (greetings first) | backlog (first words received) | - |
| [S-038](S-038-word-situations.md) | Words in real situations: say the right greeting, or reply to a made-up person; multiple choice, then a hint, then no help | backlog (questions pending) | - |
| [S-039](S-039-character-feature-parity.md) | Table of what hiragana, katakana, kanji and radicals can each do; give kanji Pairs, daily review, Progress and a character page | backlog (questions pending) | - |
| [S-040](S-040-words-feature-parity.md) | Table of what Words can do next to kana; give Words the Customise sheet, Pairs, Stages and choosing phrases | backlog (questions pending) | - |
| [S-008](S-008-speaking-tab.md) | Speaking tab | backlog | - |
| [S-009](S-009-progress-tab.md) | Progress tab | awaiting sign-off | #20 |
| [S-010](S-010-daily-review.md) | Daily review and spaced repetition (kana, words, quizzes) | awaiting sign-off (round 1) | PR #16 |
| [S-011](S-011-server-sync.md) | Sync progress to gus-server | backlog (parked) | - |
| [S-012](S-012-notes-and-quizzes.md) | Notes with quizzes | backlog | - |
| [S-013](S-013-bug-fixes.md) | Bug fixes, round 1: typing repeated letters, drawing marking | merged | PR #2 (v0.1.8) |
| [S-014](S-014-listen-and-type.md) | Listen-and-type stage | backlog | - |
| [S-015](S-015-bug-fixes-2.md) | Bug fixes, round 2 | merged | PR #4, v0.1.13 |
| [S-016](S-016-hiragana-theory.md) | Hiragana theory lessons: small っ, long vowels, ん, dropped vowels, pitch | awaiting sign-off | `feat/hiragana-theory` |
| [S-017](S-017-app-updates.md) | Update the app in place (no delete + reinstall), and keep progress | merged (round 2: PR #6, v0.1.20; round 1: PR #4, v0.1.13) | `feat/app-updates` |
| [S-018](S-018-character-sets-as-data.md) | Character sets as data (katakana etc. without code bloat) | merged | #3 |
| [S-019](S-019-animations.md) | Animations and touch feedback (right answers, milestones, everything you touch) | backlog | - |
| [S-020](S-020-custom-lessons.md) | Custom lessons: pick the question types (e.g. only writing) for the kana you choose | merged | PR #4, v0.1.13 |
| [S-021](S-021-app-icon.md) | App icon (Matcha Garden adaptive icon, themed, splash) | merged (PR #7) | `feat/reading-runs` |
| [S-022](S-022-bug-fixes-3.md) | Bug fixes, round 3 (running list, add new bugs here; reopen for the next batch) | merged | PR #5, v0.1.17 |
| [S-023](S-023-compact-lesson-settings.md) | Lesson settings take less room (one line + one sheet) | merged | PR #5, v0.1.17 |
| [S-024](S-024-mastery-engine.md) | Mastery engine: streak boosts, multiplying penalties for wrong answers, re-asking missed kana in a lesson | merged (PR #7) | `feat/reading-runs` |
| [S-025](S-025-questions-by-mastery.md) | Questions fit how well you know a kana: easy kana ↔ romaji choices only while learning, back when you slip | merged (PR #7) | `feat/reading-runs` |
| [S-026](S-026-reading-runs.md) | Reading runs: a one-tap mode that streams kana to type, no stop between them | merged (PR #7) | `feat/reading-runs` |
| [S-027](S-027-performance-tracking.md) | Track speed and size across releases: APK size and timings of each step, compared with the last few releases | backlog | - |
| [S-028](S-028-likelihood-auto.md) | Auto picks from every kana by likelihood (per skill, with an overdue term), with a rotating working set and learning steps so weak kana come back soon | done | `feat/likelihood-auto` |
| [S-029](S-029-silent-mode.md) | Silent travel mode: a switch that leaves out listening questions (and maybe automatic speech) | backlog | - |
| [S-030](S-030-voice-choice.md) | Choose the voice: keep 青山龍星, add a woman's voice as an option | awaiting sign-off | `feat/voice-choice`, PR #19 |
| [S-031](S-031-stroke-order-lookalikes.md) | Catch wrong stroke order between look-alike strokes (ニ's bottom line first passed) | awaiting sign-off | `fix/stroke-order-lookalikes` |
| [S-032](S-032-profile-settings.md) | Profile tab: progress + Settings (voice choice, sound, backup) | awaiting sign-off | `feat/profile-settings`, #22 |
| [S-033](S-033-kanji-and-character-pipeline.md) | Add N5 kanji + an easy "add a character" pipeline (clips/UI/tests auto); Round 2: teach by **meaning** not isolated sound | **merged, shipped v0.1.90** | `feat/kanji`, PR #25 |
| [S-034](S-034-generic-study-engine.md) | Research: make adding a new *kind* of character cheap (a generic study engine) | backlog (research/spike) | - |
| [S-035](S-035-azure-voices.md) | Swap the voices to Microsoft Azure's native ja-JP neural (Nanami + Masaru) — fixes つ/り | **merged, shipped v0.1.90** | `feat/kanji`, PR #25 |
| [S-036](S-036-session-done-change-bars.md) | Session done bars show what changed: bright green for gains, red for losses | in review | - |
| [S-037](S-037-kanji-writing-and-customise.md) | Kanji get writing practice (trace, then from memory) and the Customise sheet, like kana | backlog (questions pending) | - |

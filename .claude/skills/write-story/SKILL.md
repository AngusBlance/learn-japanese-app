---
name: write-story
description: How to write a good story for the Learn Japanese app - grounded in the code, in bullet points, with the owner's words, a plan a fresh session can follow after /clear, and a checklist that points at the right testing skills. Use whenever the owner asks for a story, a plan, or to "dump everything into agent-notes" before clearing, and when reopening a story.
---

# Writing a story for this app

The owner's global `story` skill sets the rules: one feature, one platform, a checklist ending in the sign-off gate, nothing merges without the owner's own words. This skill is about writing stories **well for this app**. The test is simple: **a fresh session after `/clear` can do the work from the story alone**, without asking what was meant or rediscovering the code.

Stories live in `agent-notes/stories/` (committed). Copy `template.md`, take the next free ID from `README.md` (IDs are never reused), and add a row to the index.

## Before writing: ground it

Read before you write; never write a story from memory.

- **The code it touches.** Open the files and note what they actually do today, with paths and function names (`lesson/SessionBuilder.kt` `build()`, `data/Progress.kt` `Scoring.next`). Include the numbers that matter (constants, weights, thresholds) so the next session can see what changes.
- **Related stories, PRs and decisions.** Check `stories/README.md`, `decisions.md` and `gh pr list --state all`. Link them under *Related*.
- **Facts you can check cheaply, check now** and write down how you checked (e.g. "all releases signed with SHA-256 `9f8d…` (`apksigner verify --print-certs`)"). A verified fact saves the next session an hour.
- If an existing story covers it (even a merged one), **reopen it** with a "Round 2" section and a fresh sign-off block rather than starting a duplicate. Bugs go in the running bug list (see `CLAUDE.md`).

## What each section should hold

Write in **short bullet points**, plain words, one idea per bullet. The owner reads quickly on a phone; agents skim. Avoid walls of prose.

- **Header table:** status, branch name (`feat/…` or `fix/…` from `main`), PR, related stories. When several stories share a branch, say so in each.
- **Goal:**
  - Quote the owner **verbatim** with the date (typos and all). Their words are the spec; your paraphrase isn't.
  - Then "Done looks like:" as 2–4 bullets the owner would recognise on their phone, not implementation details.
- **Scope:**
  - *May change:* folders/files.
  - *Must not change:* always consider these for this app:
    - signing key, `applicationId`, rising `versionCode` (updates would break);
    - the saved progress format (`kana-progress.json`, SharedPreferences `settings`): new fields need defaults and a load-old-file test, or the owner loses progress;
    - drawing marking (`DrawingJudge`, `StrokeMatcher`) unless the handwriting bench is re-run;
    - other stories' behaviour (say how you keep it, e.g. the golden snapshot).
- **Context:** how it works today, as facts with paths. Put the key finding first if there is one (e.g. "Mixed lessons are built whole at the start, so they can't react to a wrong answer").
- **Design / plan:** what to build, named concretely (classes, functions, where they live). Give starting numbers in one tunable place and **worked examples** (inputs → outputs) that can become table-driven tests. Check your own arithmetic.
- **Open questions:** only what the owner must decide. Each has options and *Recommendation:* so the owner can just say "go with your recs". Mark `(answer: pending)` and record answers with their words and the date.
- **Decisions:** dated, each with why. Copy app-wide ones to `agent-notes/decisions.md`.
- **Checklist:** see below.
- **Sign-off block:** copy from `template.md` unchanged, every time.
- **Context log:** dated, newest last; what was found, tried, failed and why.

## The checklist: concrete and pointing at the right skills

Each box is one checkable step, ticked only when done **and verified**. Point each test step at the skill or tool that does it, so the next session doesn't have to work out how:

- **Logic:** unit tests named by behaviour (`./gradlew testDebugUnitTest`). Use a seeded `Random` for lesson building. Say which existing tests are expected to change (`LearningLogicTest`, `CustomLessonsTest`, …).
- **Generated lessons:** if lesson building changes, regenerate the golden snapshot (`-Pgolden.update=true`) and **review and describe the diff** in the PR (`GoldenBehaviourTest`).
- **Anything on screen:** the `emulator-test` skill: run it with the bot (`tools/lesson_bot.py`, with flags like `--choose=…` and `--katakana`, or without `--perfect` to make mistakes), take screenshots and look at them. Check at **default and large text sizes** (font scale 1.3, density 480; the owner's phone uses large text).
- **New exercise types, skills or stages:** the `add-exercise` skill.
- **Drawing marking:** re-run the handwriting bench (`tools/handwriting_bench/`, see `CLAUDE.md`) and keep `HandwritingRegressionTest` green.
- **Kana table changes:** `KanaTableExportTest` (regenerates `tools/kana_table.json`).
- **Shipping:** the `ship-release` skill (branch, PR, preview APK, sign-off, merge, release).
- **Docs:** `CLAUDE.md` (if code layout or behaviour changed), skills, glossary, `decisions.md`.
- End with "Tests and lint pass (no new lint warnings)".

## Screenshots and images

- The owner's screenshots and before/after shots go in `agent-notes/images/`, numbered on from the last one, named by what they show (e.g. `17-kana-tiles-overlap-voiced.png`). Reference them in the story.
- Never commit copyrighted scans (e.g. the owner's textbook): transcribe what's needed into the story.

## Handing off for /clear

When the owner says they'll clear the session, before they do:

- The story has a **"start here" section** with the plan, verified facts, likely causes, testing notes and the questions for the owner.
- `agent-notes/README.md` "Current state" is up to date (what's on the phone, what's next, what's waiting on the owner).
- The index row and status are current, decisions are logged, and everything is **committed and pushed** (docs-only changes may go straight to `main`).
- Tell the owner the one-line prompt to start with (e.g. "Work on S-024") and the questions they'll be asked.

## Common mistakes

- Paraphrasing the owner instead of quoting them.
- Plans that say "improve X" with no file, function or number.
- Ticking a box because the code compiles, not because it was seen working.
- Forgetting the saved-progress format or large text sizes.
- Starting work that depends on an unanswered open question.
- Dropping or weakening the sign-off block.

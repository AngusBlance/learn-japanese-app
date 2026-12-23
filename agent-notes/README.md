# Agent notes

Working notes for coding agents (and the owner) on the Learn Japanese Android app. `CLAUDE.md` at the repo root is loaded every session and covers the toolchain, commands and code layout. This folder holds everything else: what the app is for, what's been decided, and what's being worked on.

## Start here

1. Read `CLAUDE.md` (it's already in your context).
2. Skim [vision.md](vision.md) for what the owner wants and how it should feel.
3. Open [stories/README.md](stories/README.md) and find the story for your task. If there isn't one, write one from [stories/template.md](stories/template.md) before writing code (except for tiny fixes). If a story is `in progress`, read its whole file and context log before touching anything.
4. Use the skills in [skills/](skills/) for the how-to.

## Current state (2026-12-23)

- **Latest release:** **v0.1.90** (main, 2026-12-21): N5 kanji by meaning (S-033) and the Azure voices (S-035). PRs #15–#20 and #22–#25 are all merged; #21 was only a combined preview and is closed.
- **Open PR awaiting the owner's sign-off:** #26 `feat/in-progress-5` (S-028): kana in progress 8 → 5. Preview `v0.1.91-pr26`.
- **Next:** S-036, fix the voices (owner, 2026-12-23: "they do not sound good still"). About half the single-kana clips have a stray second sound; the first steps need no answers from the owner.
- **Then, not started:** S-029 silent travel mode (owner: listen-then-type must be excluded too), S-019 animations (owner: "don't auto merge"), S-027 speed and size tracking, S-014 listen-and-type, S-034 generic study engine (research).
- **Worktrees** for the overnight stories are on `/data/android-dev/worktrees/<story>` (s009 s010 s016 s019 s027 s029 s030 s031; as of 2026-12-18, not re-checked since), with `BRIEF.md` (rules for agents) and `PLAN.md`. s009, s010, s016, s030 and s031 are merged, so those can go. s019, s027 and s029 were clean branches from main, now behind it: update before reusing. Remove with `git worktree remove`.
- **Owner decisions pending:** the stories built overnight on 2026-12-18 (S-009, S-010, S-016, S-030, S-031) still list choices marked "decided by agent overnight, pending owner confirmation". They shipped that way. No One Piece / JoJo voice (real voice actors, copyrighted characters).
- **Bugs** go in `stories/S-022-bug-fixes-3.md` (the running list).
- **Working with the owner:** they review on the phone from preview APKs (a PR builds `v0.1.<run>-pr<N>`; only the newest preview is kept, so re-run a PR's CI to rebuild its preview). Keep sessions focused: they watch their usage. For multi-story work use agents in `/data` worktrees, 2 builders at a time (15 GB RAM), Gradle with `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`, emulator under `flock /data/android-dev/emulator.lock`, and a reviewer agent per PR.

## Layout

| Path | What it is | When to update it |
|---|---|---|
| [vision.md](vision.md) | The owner's product brief: vibe and palette, app structure, exercise types (mapped to reference images), knowledge model, study modes | Only when the owner changes what they want. Don't "fix" it to match the code |
| [decisions.md](decisions.md) | Dated log of product and technical decisions, each with why | Whenever the owner decides something, or you make a call a later session might second-guess |
| [glossary.md](glossary.md) | Japanese terms (gojūon, dakuten…) and the app's own terms (skill, pool, intro, ghost, Stages) | When a new term shows up in code or conversation |
| [images/](images/) | The owner's reference screenshots and bug/before-after shots, `01`–`23`, named by what they show. `01` is the target vibe | When the owner sends new references; number them on |
| [stories/](stories/) | One file per feature: goal, scope, open questions, checklist, context log. `README.md` is the index | Constantly while working: tick boxes when verified, append to the context log, keep the status current |
| [research/](research/) | Write-ups of investigations, e.g. `handwriting-marking.md` (which tools mark drawings best, with data) | When you compare options or measure something a later session would otherwise redo |
| [skills/](skills/) | Link to `.claude/skills/`: step-by-step skills Claude Code loads automatically (see below) | When you learn a procedure a future session would otherwise rediscover the hard way |

Outside this folder:
- `tools/` has scripts agents use: `lesson_bot.py` plays lessons on the emulator, and `kanjivg_to_json.py` regenerates the stroke data.
- `licenses/` holds third-party credits.

## Skills

| Skill | Use it for |
|---|---|
| `emulator-test` | Boot the emulator, install, play lessons with the bot, read screenshots. Needed for any UI or lesson change |
| `ship-release` | Branch, PR, preview APK, the owner's sign-off, merging, and checking the release on GitHub |
| `add-exercise` | Adding or changing an exercise type, skill or stage without missing a layer |
| `android-cli` | Full reference for the `android` command (emulator, screen, UI inspection, SDK, docs) |
| `write-story` | Writing a good story for this app: grounded in the code, bullet points, the owner's words, a checklist that points at the testing skills, ready for `/clear` |
| `story` (owner's global skill) | How stories are written and worked, and the sign-off gate |

## Ground rules

- **The owner signs off before anything merges to `main`.** `main` builds the release they install on their phone. A PR builds a preview APK for them to try first.
- **Test like a user.** Run the unit tests, then use the app on the emulator and look at the screenshots. Say plainly what you verified and what you didn't.
- **Commits look like the owner's.** Use Conventional Commits, with no `Co-Authored-By: Claude` or `Claude-Session:` lines.
- **Big tooling goes on `/data`**, never the main drive.
- **Never change the signing key or the app id.** Updates would break and the owner would lose their progress.
- The owner writes casually and quickly. Read for intent, and ask only when a decision is really theirs. Record their answers in the story or in `decisions.md`.

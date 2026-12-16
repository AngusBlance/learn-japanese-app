# Agent notes

Working notes for coding agents (and the owner) on the Learn Japanese Android app. `CLAUDE.md` at the repo root is loaded every session and covers the toolchain, commands and code layout. This folder holds everything else: what the app is for, what's been decided, and what's being worked on.

## Start here

1. Read `CLAUDE.md` (it's already in your context).
2. Skim [vision.md](vision.md) for what the owner wants and how it should feel.
3. Open [stories/README.md](stories/README.md) and find the story for your task. If there isn't one, write one from [stories/template.md](stories/template.md) before writing code (except for tiny fixes). If a story is `in progress`, read its whole file and context log before touching anything.
4. Use the skills in [skills/](skills/) for the how-to.

## Current state (2026-12-16)

- **On the owner's phone (once installed):** release **v0.1.25** (S-024 mastery engine, S-025 questions by mastery, S-026 reading runs, S-021 app icon, 8 kana in progress). v0.1.20 added update in place, Auto Backup and Back up / Restore.
- **Done:** complete hiragana and katakana (basic, voiced, combinations) with per-skill progress, drawing marked by ML Kit + our stroke matcher, Mixed and Stages lessons, custom question types, a Customise lessons sheet, a script dropdown, and the version under the grid.
- **Just merged (2026-12-16):** PR #7 with S-024 (mastery engine), S-025 (question types by mastery), S-026 (reading runs) and S-021 (app icon). Gaps: timed runs untested on the emulator; `tools/lesson_bot.py` can't play reading runs (switch Style back to Mixed first).
- **Merged (2026-12-16):** S-028 (likelihood-based Auto with a rotating working set), and CI now keeps only the newest release and preview. Nothing in review. Backlog: S-027 (speed and size tracking), S-019 (animations), S-007 (Words tab), S-016 (hiragana theory).
- **Waiting on the owner:** check the S-007 greetings transcription; say whether drawing marking feels fair now (S-015 carried over).
- **Bugs** go in `stories/S-022-bug-fixes-3.md` (the running list).
- **Working with the owner:** they review on the phone from preview APKs (a PR builds `v0.1.<run>-pr<N>`). Show screenshots when the look matters, and keep sessions focused: they watch their usage.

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

# Decision log

Product and technical decisions, newest last, each with why. Add one whenever the owner decides something or you make a call that a later session could second-guess. Story-specific decisions go in the story; copy them here if they affect the whole app.

| Date | Decision | Why |
|---|---|---|
| 2026-12-15 | Native Android: Kotlin + Jetpack Compose, built with the command-line SDK (no Android Studio) | Agents can build, run and test it unattended; the owner has an Android phone |
| 2026-12-15 | All tooling lives on `/data/android-dev`, never the main drive | The main drive (`/`) had only ~33 GB free; `/data` has ~850 GB |
| 2026-12-15 | Ship via GitHub Releases: every push to `main` builds a signed APK the owner installs on the phone | No Play Store needed; each build installs as an update |
| 2026-12-15 | One signing key forever (`/data/android-dev/keys/`, mirrored in GitHub secrets) | Changing it breaks updates and would make the owner wipe their progress |
| 2026-12-15 | Look: **direction A, "Matcha Garden"** (light gojūon grid with progress bars), chosen from three concepts | Owner's pick ("freak it do the first one") |
| 2026-12-15 | Progress is per kana **per skill** (Reading, Recall, Typing, Listening, Tracing, Writing); overall % is a weighted average | Owner wants to see how well each way of knowing a kana is going |
| 2026-12-15 | Drawings are scored by our own stroke matcher against KanjiVG, not Google ML Kit | Owner chose it: it checks stroke order and direction and gives a real 0–1 score |
| 2026-12-15 | Listening uses Android's built-in text-to-speech | Free and offline; exercises are skipped if the phone has no Japanese voice |
| 2026-12-15 | Writing gets every 3rd slot in mixed sessions, starting with tracing straight after a kana is introduced | Owner noticed writing never came up |
| 2026-12-15 | Session length 10/20/30/50, remembered | Owner wants to be able to do 50 in a row |
| 2026-12-15 | **Stages mode**: a stage per question type, +5 / −15, 100 to clear, ends when all are cleared; Mixed stays the default | Owner's idea, modelled on a kana website they like |
| 2026-12-15 | Work is planned as stories in `agent-notes/stories/` (committed, not the gitignored `.agent/`) and merged only after the owner signs off on a preview APK | Owner asked for a stories dir in agent-notes; sign-off keeps them in control of what reaches their phone |
| 2026-12-15 | Words come from the beginner book the owner is using, practised in every direction with the same per-skill scoring as kana | Owner's request (S-007) |
| 2026-12-15 | Notes with attached quizzes, reviewed on the same schedule as kana and words | Owner's request (S-012) |
| 2026-12-15 | Cloud sync, if ever: the owner's own gus-server over Tailscale (no accounts, no Firebase); parked for now | Owner wants everything saved on their server "if anything", but not now (S-011) |
| 2026-12-15 | Drawings pass when ML Kit reads them as the kana **and** our stroke matcher (v2) finds the right stroke count, order and direction; v2 alone until ML Kit's model downloads | Compared 7 markers on dummy + real handwriting (`agent-notes/research/handwriting-marking.md`); the owner suggested using both |
| 2026-12-15 | Ship Google ML Kit Digital Ink in the app (~20 MB Japanese model downloaded once at launch) | Only tool that read all of the owner's real drawings; on-device and free |
| 2026-12-16 | Kana scripts are data (`KanaRow` table → `KanaScript`); hiragana and katakana share one table, katakana derived (+0x60) | Adding a script shouldn't multiply code (S-018) |
| 2026-12-16 | Katakana shipped with its own strokes, words (loanwords) and progress; switched on the Kana tab | Owner: "Do all except the icon one" (S-005) |
| 2026-12-16 | Custom lessons pick question types; with "Everything" lessons stay the normal adaptive kind | Owner wanted e.g. writing-only lessons (S-020) |
| 2026-12-16 | Updates via Obtainium (read-only token on the phone), no token or updater inside the APK | Repo is private; a token in the APK would leak (S-017 round 1) |
| 2026-12-16 | Lesson settings live in one "Customise lessons" sheet behind a single line ("Mixed · Everything · 20 questions · Customise ›"); hiragana/katakana is a dropdown button | Owner: settings took "a lot of space, so many buttons"; the coloured script words didn't look tappable; "Custom lesson" as a label looked like a mode was on (S-023) |
| 2026-12-16 | Every UI change is checked at large text sizes (font scale 1.3, density 480) as well as default | The owner's phone uses large text; fixed-size tiles overlapped there (S-022) |
| 2026-12-16 | Keep the owner's progress safe across reinstalls (S-017 round 2: find why they uninstall; add backup/restore) | Owner keeps losing progress by uninstalling before each update |
| 2026-12-16 | Progress survives an uninstall through Android Auto Backup only: `kana-progress.json` + `settings` prefs listed in both backup rule files, `restoreAnyVersion`. Plus Back up / Restore progress buttons on the Progress tab (a JSON file the owner keeps); no in-app updater | Owner chose "Auto Backup only", then asked for a save button on Progress (S-017 round 2). Updating in place already works (verified on the emulator); the owner had just never tried it |
| 2026-12-16 | Scoring equations (S-024): right `s + G(1−s)`, `G = min(0.2(1+0.25r), 0.5)`; wrong `s(1−L)`, `L = min(0.25×1.6^m, 0.7)`; scores never fade with time (unpractised kana just come up more); re-asked kana show no label; existing scores carry over | Owner: "decrease by a percentage… so that we can't get negative numbers… if you already don't know it, we don't want to take away a huge amount"; picked the recommended numbers, "Only on wrong", "Nothing", "Keep it" |
| 2026-12-16 | Auto works on up to 8 kana in progress (was 5); new kana come in when fewer than 8 started kana are under 80%. All teaching numbers live in `Tuning.kt` | Owner: "maybe up it to fewer than 8. Also uping stuff like this in the code should be simple as just changing a number fyi." |
| 2026-12-16 | Reading runs are a third Style in Customise; length by kana count or minutes; kana picked by per-kana likelihood (weak more likely, a bit of everything); words mixed in; no speed shown (S-026) | Owner's answers to the S-026 questions |
| 2026-12-16 | Progress moves by streaks: right answers in a row boost it more, wrong ones in a row cut it more (multiplying), even from 100%; missed kana come back within the same lesson. One engine object owns these rules (S-024) | Owner's request, so they "deffo get it" and old progress can't hide forgotten kana |
| 2026-12-16 | Easy choice questions (kana → romaji, romaji → kana, Pairs) only for kana under 60% known; above it typing also scores Reading and drawing from memory scores Recall; Listening stays; Stages unchanged; custom lessons with only easy types still ask every kana (S-025) | Owner: these are "super slow for when you already kinda know it"; picked every recommendation |
| 2026-12-16 | App icon: あ drawn with its KanjiVG strokes in rice on matcha, made by `tools/make_icon.py`; app name unchanged (S-021) | Owner: "just slap on an app icon whilst youre at it", so no options round |

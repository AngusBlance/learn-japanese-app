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

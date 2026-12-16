# Learn Japanese (Android)

Native Android app for learning Japanese. Kotlin + Jetpack Compose (Material 3, Navigation 3), single `app` module.

## Toolchain (all on the /data drive; main drive is nearly full)

Env vars are set in `~/.zshrc`. Run `source ~/.zshrc` first in non-interactive shells.

| What | Where |
|---|---|
| JDK 21 (Temurin) | `/data/android-dev/jdk` (`JAVA_HOME`) |
| Android SDK | `/data/android-dev/sdk` (`ANDROID_HOME`) |
| Emulators (AVDs) | `/data/android-dev/avd` (`~/.android/avd` symlinks here) |
| Gradle cache | `/data/android-dev/gradle-home` (`GRADLE_USER_HOME`) |
| Release keystore + passwords | `/data/android-dev/keys/` (never commit; mirrored in GitHub secrets) |

Versions: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.3.20, compileSdk/targetSdk 37, minSdk 24.
SDK package names use the new form, e.g. `platforms/android-37.0` (not `android-37`).

Do not install anything onto the main drive (`/`). Put new tooling under `/data/android-dev`.

## Commands

```sh
./gradlew assembleDebug                 # debug APK -> app/build/outputs/apk/debug/
./gradlew testDebugUnitTest             # JVM unit tests
./gradlew connectedDebugAndroidTest     # instrumented tests (needs emulator running)

android emulator start --headless medium_phone   # boot emulator (~2 min cold)
android run --apks=app/build/outputs/apk/debug/app-debug.apk
android screen capture -o <file>.png    # screenshot (use this, `adb exec-out screencap` can hang)
android emulator stop medium_phone

# Local signed release build
set -a; source /data/android-dev/keys/signing.env; set +a; ./gradlew assembleRelease
```

See `.claude/skills/android-cli/SKILL.md` for the full `android` CLI (UI inspection, input, Compose previews, docs search).

## Shipping to the phone

Every push to `main` runs `.github/workflows/build.yml`: unit tests → signed release APK → GitHub Release `v0.1.<run>` with the APK attached. The owner installs it from the repo's Releases page on their phone. `versionCode` = CI run number, so each build installs as an update. Never change the signing key, or the installed app can't be updated.

PRs build a signed **preview pre-release** `v0.1.<run>-pr<N>` the owner can install to try a change. **Work goes on a branch + PR, and merges to `main` only after the owner signs off** (see the `ship-release` and `story` skills). Docs-only changes (`agent-notes/`, `*.md`, `.claude/`) skip CI.

## Agent notes, stories and skills

Start every task with `agent-notes/README.md`: it explains the layout (vision, decisions log, glossary, reference images, **stories** with checklists and context logs, skills). Feature work has a story in `agent-notes/stories/`. Bugs the owner reports go in the running list in `agent-notes/stories/S-022-bug-fixes-3.md` (S-013 and S-015 were rounds 1 and 2). Keep it updated as you go. Project skills live in `.claude/skills/`: `write-story` (how to write a story here), `emulator-test`, `ship-release`, `add-exercise`, `android-cli`.

## App structure

Product vision, reference screenshots and the chosen look ("Matcha Garden", direction A) are in `agent-notes/vision.md` and `agent-notes/images/`.

- `data/Kana.kt`: the kana tables as data. `KanaRow` is one line per table row (basic, voiced が…ぽ, combinations きゃ…; cells with spellings and gaps), shared by every script. `KanaScript` builds its items, grid, base kana (が → か) and prerequisites from them; `Scripts.hiragana` and `Scripts.katakana` (derived, +0x60) are both shown; the Kana tab switches between them with a dropdown by the title (saved), and each has its own stroke asset and word list. Screens, lessons and marking take a script (the id travels in `LessonOptions`); never add a global kana object. `KanaTableExportTest` writes `tools/kana_table.json` for the Python tools.
- `data/`: `Skill` enum, `KanaProgress` (a score per skill; `overallFor(kana)` = weighted average of that item's skills: combinations aren't drawn), `MasteryEngine` (S-024: how one answer moves a score, in percentages: right `s + G(1−s)` with a streak boost, wrong `s(1−L)` multiplying with wrongs in a row; tunable numbers in `MasteryParams`; `SkillStat` keeps streak/misses/lapses), `ProgressRepository` (JSON file in app storage, saved after every answer; it and the `settings` prefs are kept across reinstalls by Auto Backup, `res/xml/backup_rules.xml` + `data_extraction_rules.xml`: add any new user-data file to both), `Words`, `Speaker` (Japanese TTS).
- `data/Strokes.kt` + `assets/strokes/{hiragana,katakana}.json` (per script: `KanaScript.strokeAsset`): correct strokes per single kana, basic and voiced, from KanjiVG (CC BY-SA, credit shown in the stats sheet; regenerate with `tools/kanjivg_to_json.py <svg dir> <out> [hiragana|katakana]`).
- Drawing marking: `lesson/DrawingJudge` passes a drawing when ML Kit (`data/HandwritingReader`, on-device, model downloads at launch) reads it as the kana (for が-style kana, the plain kana か also counts; only the target's script counts) **and** `lesson/StrokeMatcher` (v2: per-stroke shape on its own scale + lenient layout; flags wrong count, order, direction) finds it written right; StrokeMatcher alone until the model is there. Chosen by comparing 7 markers in `tools/handwriting_bench/` (see `agent-notes/research/handwriting-marking.md`); `HandwritingRegressionTest` guards it, including the owner's real drawings. Re-run the bench when changing marking.
- **`Tuning.kt` holds every number that shapes teaching** (kana in progress before new ones come in = 8, known = 80%, unlock = 60%, new per lesson, scoring equations, re-ask spacing, Stages points). The owner expects "upping stuff like this" to be one number there: add new knobs to it, never bury them in code.
- `lesson/`: `SessionBuilder` (auto pool = weakest started kana under 80% (`Tuning.IN_PROGRESS` = 8 of them) + new ones in gojūon order only when fewer than 8 are in progress (up to 3 per lesson, 5 in 50-question sessions); every 3rd slot is a drawing (traced with the ghost until Tracing ≥ 50%, then from memory), other slots pick by `likelihood(kana)` (weakness × in-lesson focus × a boost for kana unpractised for 3+ days), unlocking Reading → Recall/Typing → Listening; lessons are made one question at a time (`SessionBuilder.Lesson`, `next()` when you move on) so `LessonFocus` can bring a missed kana back 2–4 questions later until it's right twice; `build`/`buildCustom` make a whole lesson up front for tests; session length 10/20/30/50 is chosen on the Kana screen and saved in SharedPreferences), `Exercise` types, `RomajiInput` (checks as you type).
- Lesson settings (S-023): the Kana screen shows one line with the current settings (e.g. "Mixed · Writing only · 20 questions", "Customise ›"); tapping it opens `ui/kana/LessonSettingsSheet.kt` with Style, Questions and Practise. Keep new settings in that sheet, not as more rows on the Kana screen. Kana tiles and buttons grow with the phone's font size; check UI changes with `adb shell settings put system font_scale 1.3` and `adb shell wm density 480` (the owner's phone uses large sizes), then reset both.
- Custom lessons (S-020): the sheet's Practise section chooses question types (`Stage`s), saved and passed in `LessonOptions.types`. Mixed lessons with a subset use `SessionBuilder.buildCustom`; Stages only runs the picked stages; types a lesson can't do fall back to the ones it can. "New kana!" cards come on top of the chosen length.
- Reading runs (S-026): a third Style in the Customise sheet (`LessonStyle.RUN`, saved as `readingRun` + `runLength` "100"/"2m"). `LessonOptions.run` → `Exercise.Run`; `ui/lesson/ReadingRun.kt` streams kana from `SessionBuilder.runToken` (one kana by `likelihood`, about every 10th a word from the run's kana) with no stops, by count or by time; the pool is every started kana (`runPool`). The current kana has content description "current kana X" for test scripts.
- `lesson/Stages.kt`: Stages mode (owner's idea, inspired by a kana site): one stage per question type in order, +5 right / −15 wrong (floor 0), 100 points clears a stage, lesson ends when all are cleared. `LessonViewModel` appends one question at a time in this mode; points are scored in `record`/`recordDrawing`. Style (Mixed/Stages) is picked on the Kana screen and saved.
- `ui/`: `HomeScreen` (bottom nav; Words/Speaking are placeholders), `progress/ProgressScreen` (Back up / Restore progress as one JSON file, `data/ProgressBackup`; add new settings to `LearnJapaneseApp.settingsSnapshot`/`restoreSettings`), `kana/` (grid, choose mode, per-kana stats sheet), `lesson/` (one composable per exercise type, drawing canvas, summary).

UI testing on the emulator: `tools/lesson_bot.py <screenshot dir> [sessions] [--choose=z,ky] [--katakana]` plays lessons (Auto, or whole rows picked by row letter; voiced rows are "g", "z"…; `--katakana` switches the Kana tab first) through the real UI (`--perfect` for no deliberate typos, needed to clear typing stages; it can't hear, so disable TTS with `adb shell pm disable-user --user 0 com.google.android.tts` to test Stages end to end) (taps answers, types, draws the correct strokes with touch events) and screenshots each exercise type. It's built on `uiautomator dump` + `adb shell input`. On a cold-booted emulator, dismiss any "System UI isn't responding" dialog first.

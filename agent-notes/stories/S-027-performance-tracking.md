# S-027: Track speed and size across releases

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/performance-tracking` (from `main`) |
| **PR** | - |
| **Related** | `.github/workflows/build.yml` (where CI measures), `GoldenBehaviourTest` (the same "compare with what we had" idea, for behaviour), `tools/handwriting_bench/` (an existing bench, for marking accuracy), the `emulator-test` and `ship-release` skills |

## Goal

The owner, 2026-12-16 (verbatim):

> "want to create a regression test or similar where we time every small stage of the app, the app size and such and check if anything has decreased or increased sinse the last couple of updates. Make this a story dont do."

Done looks like:
- Every build records a set of numbers: APK size, and how long each small step of the app takes (opening the app, building a lesson, marking a drawing, saving progress…).
- Each PR and release shows a short table: this build against the last few releases, with anything that changed by more than a set % flagged.
- A history file lets anyone see the trend (e.g. "the APK jumped 30 MB at v0.1.8").
- A big slowdown or growth is noticed before it reaches the owner's phone.

## Scope

**May change:**
- New tests under `app/src/test/` (JVM timings) and maybe `app/src/androidTest/` or a new `:benchmark` module (on-device timings)
- `.github/workflows/build.yml` (a measure-and-compare step, release notes text)
- A `tools/perf/` script that compares numbers with history, a committed history file (e.g. `agent-notes/perf/history.csv` or attached to each release)
- `Tuning.kt` or a sibling for thresholds (the owner wants knobs as single numbers)
- Docs: `CLAUDE.md`, the `ship-release` and `emulator-test` skills, `decisions.md`

**Must not change:**
- App behaviour: this story only measures. Any speed or size fix is its own story.
- Signing key, `applicationId`, rising `versionCode`; the release and preview steps must keep publishing as today.
- Saved progress format.
- CI time: keep the added time small (target: under 2 extra minutes per run). Emulator-in-CI is the expensive option; see open question 2.

## Context (2026-12-16, after v0.1.25)

- **Nothing is measured today.** No timing code in the app (`grep nanoTime` only finds the nav key), no benchmark module, no size check. CI (`build.yml`) runs unit tests, builds the signed release APK and publishes it.
- **APK size history already exists for free:** every release has its APK attached. Checked with `gh api repos/AngusBlance/learn-japanese-app/releases`:
  - v0.1.1–v0.1.6: **11.9 MB**
  - v0.1.8 onwards: **42.0–42.1 MB** (ML Kit Digital Ink added for drawing marking, S-013/S-015). v0.1.25 is 44,193,409 bytes.
  - Exactly the kind of jump this story should flag.
- **What makes up the APK** (debug build, `unzip -lv`, compressed sizes):
  - Native libs (ML Kit): x86 9.0 MB, x86_64 8.8 MB, arm64-v8a 6.9 MB, armeabi-v7a 4.5 MB. The owner's phone only needs arm64 (and maybe v7a); x86/x86_64 are only for emulators. That's about 18 MB that could be cut (a separate story).
  - Dex: ~13 MB (minify is off: `isMinifyEnabled = false` in `app/build.gradle.kts`).
  - res 4.5 MB, resources.arsc 0.8 MB, assets 0.1 MB (strokes JSON).
- **Things worth timing** ("every small stage"), cheapest first:
  - *JVM (unit tests, run in CI, no device):* building a 50-question lesson (`SessionBuilder.build`), `Lesson.next()`, `autoPool`, `runToken` × 200, `MasteryEngine.update`, loading and saving a full progress file (every kana, all skills), parsing the strokes assets, `StrokeMatcher` marking a drawing, `KanaScript` building the tables.
  - *On device (emulator or phone):* cold start to first frame (`adb shell am start -W` gives `TotalTime`), Kana tab to first question, answer → next question, drawing marked (ML Kit + StrokeMatcher), opening the Customise sheet, scroll jank on the grid (`adb shell dumpsys gfxinfo <pkg>` janky frames), memory (`dumpsys meminfo`), app data size.
  - *Size:* total APK, each part above, number of dex methods, progress file size for a full set of kana.
- **Noise:** timings on shared CI runners and the emulator vary run to run, often ±20–30%. Use the median of many repeats, warm up first, and compare against the median of the last few releases rather than one number. Size is exact.
- **Tools available:** Jetpack Macrobenchmark (startup, frame timing; needs a separate `:benchmark` module and a device or emulator), Microbenchmark (on device), or plain `measureNanoTime` in JVM tests (simplest, works in CI). `apkanalyzer` (in the SDK's cmdline-tools) gives size breakdowns. All tooling goes on `/data` (`CLAUDE.md`).
- The owner (2026-12-16) wants test runs kept reasonably short ("not crazy short but a decent bit shorter if things are taking like 20 mins").

## Design (proposed)

1. **Size, in CI, on every build.** After `assembleRelease`, a step writes `perf.json` with the APK size and its breakdown (`apkanalyzer` or `unzip -l`, grouped like above). It compares against the APK sizes of the last 3 releases (from the GitHub API). It adds a line like "APK 42.1 MB (+0.0% vs last 3)" to the release or preview notes, and flags anything over the threshold.
2. **JVM timings, in CI.** A `PerformanceTest` (tagged so it can be skipped locally) times each step above: warm-up, then the median of N runs. It writes `perf.json` next to the size numbers. It compares with the history file and warns at ±25% (noise), never fails a build at first.
3. **On-device timings, locally, before a release.** `tools/perf/device_perf.py` (same style as `lesson_bot.py`): cold start ×10, open a lesson, answer 10 questions, mark 3 drawings, gfxinfo and meminfo. About 5 minutes on the emulator. Run as part of the `ship-release` skill; results appended to the history.
4. **History and report.** One committed file, `agent-notes/perf/history.csv` (version, date, metric, value), and a script `tools/perf/compare.py` that prints the table: this build vs each of the last 3 releases, with arrows and % change. The PR body and release notes carry the short version.
5. **Thresholds** in one place (e.g. `tools/perf/thresholds.json` or `Tuning`-style constants): size +5%, JVM time +25%, device time +30%. One number each, as the owner likes.
6. **Back-fill:** sizes for every past release from the GitHub API; JVM timings by checking out the last 2–3 release tags and running the test once, so the first report already compares against "the last couple of updates".

## Open questions (each with a recommendation)

1. **Warn or fail?** *Recommendation:* warn only (flag in the PR and release notes) for the first few weeks, then make big size jumps (+10%) fail the PR build once the noise is known. (answer: pending)
2. **Device timings in CI, or locally?** An emulator in GitHub Actions adds ~10 minutes a run and is noisy. *Recommendation:* locally on the dev emulator before each release (in the `ship-release` skill); CI does size + JVM timings only. (answer: pending)
3. **Where does history live?** *Recommendation:* a committed CSV in `agent-notes/perf/`, so any session can read it, plus the numbers in each release's notes. (answer: pending)
4. **Your real phone too?** Emulator numbers aren't your phone's. *Recommendation:* not now; maybe later through `adb` over Wi-Fi if something feels slow on the phone. (answer: pending)
5. **Shrinking the APK** (drop x86/x86_64 libs: about −18 MB; turn on R8 minify: dex likely ~−8 MB) is a separate story. *Recommendation:* write it as S-028 after this one, so the tracker shows the drop. (answer: pending)

## Decisions

- (none yet)

## Checklist

- [ ] Ask the owner the open questions; record the answers here
- [ ] Size step in `build.yml`: `perf.json` with total + breakdown; compared with the last 3 releases via the GitHub API; one line in preview and release notes. Check on a PR preview that the line appears and is right (cross-check with `unzip -l` locally)
- [ ] `PerformanceTest` (JVM): each step listed in Context, warm-up + median of N; output to `perf.json`. Keep it under ~1 minute; check run-to-run noise by running it 5 times locally and noting the spread here
- [ ] `tools/perf/compare.py` + `agent-notes/perf/history.csv`; back-filled with every release's APK size and JVM timings for the last 2–3 release tags
- [ ] Thresholds in one file, one number each
- [ ] Device script (if Q2 says locally): `tools/perf/device_perf.py`, ~5 min on the emulator (`emulator-test` skill); results appended to history. Check at default and large text sizes isn't needed (it measures, doesn't change UI)
- [ ] Docs: `CLAUDE.md` (how to read the perf table), `ship-release` skill (run the device script before a release, read the table), `emulator-test` skill, `decisions.md`
- [ ] Ship with the `ship-release` skill (branch, PR, preview APK): the PR's own notes show the first comparison table
- [ ] Tests and lint pass (no new lint warnings); CI time added noted here

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written at the owner's request ("Make this a story dont do"). Checked: no timing or size checks exist (`grep`, `build.yml`); release APK sizes from the GitHub API (11.9 MB → 42 MB at v0.1.8, ML Kit); APK breakdown from the debug APK with `unzip -lv` (native libs ~29 MB across 4 ABIs, dex ~13 MB, minify off).

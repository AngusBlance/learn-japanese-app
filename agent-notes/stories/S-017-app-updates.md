# S-017: Update the app in place

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (round 2: PR #6, release v0.1.20; round 1: PR #4) |
| **Branch** | round 1: `feat/katakana-custom-lessons`; round 2: `feat/app-updates` (from `main`) |
| **PR** | round 1: #4 (merged 2026-12-16, release v0.1.13); round 2: #6 (merged 2026-12-16, release v0.1.20) |
| **Related** | `ship-release` skill, `.github/workflows/build.yml`, S-011 (gus-server) |

## Goal

As the owner, I want new versions to install over the one on my phone, ideally from inside the app, so I don't have to delete and reinstall every time (and lose my progress).

The owner, 2026-12-16: "make a story for making it so I can just update my app so I don't have to delete and install every time".

Done looks like:
- Installing a new APK over the old one works and keeps progress.
- Better: the app says "Update available (v0.1.N)", and one tap downloads and installs it.

## Scope

**May change:**
- `app/` (an update check, download, install prompt; progress export/import; backup rules in `res/xml/`)
- `AndroidManifest.xml` (`REQUEST_INSTALL_PACKAGES`, a `FileProvider`)
- CI (publishing a small `latest.json` next to the APK)
- docs

**Must not change:**
- The signing key and `applicationId`.
- `versionCode` must keep rising.

## Context

- **In-place updates should already work.** Every APK, PR previews included, is signed with the same key (SHA-256 `9f8d…4fcb`), and `versionCode` is the CI run number, so each build is higher than the last. Android installs an APK with the same key and a higher `versionCode` as an update and keeps app data.
- **So why delete first?** Not known yet. Possible causes:
  1. Android shows "App not installed" or a conflict: then something differs (e.g. a debug build installed from Android Studio/adb, which has another key). Check `apksigner verify --print-certs` on what's installed.
  2. Installing an *older* versionCode than what's installed (e.g. a PR preview after a later main release) is refused. Downgrades need an uninstall.
  3. Nothing's wrong, and it's just the browser + installer steps that feel like reinstalling.
  - **First step:** ask the owner what they see when they install without deleting.
- **The repo is private**, so the app can't download releases without a GitHub token, and putting a token inside the APK leaks it to anyone who has the APK.


## Round 2 handoff (2026-12-16) - start here

The owner, 2026-12-16, after v0.1.17: "I want to move onto the story that involves updating the app so i dont need to uninstall and reinstall everytime and loose al my progress." Round 1 (Obtainium docs + version label) merged, but **the owner still uninstalls before installing a new APK and loses their progress each time**. Round 2 = find out why, fix it, and make progress survive even an uninstall.

### Verified facts (2026-12-16)

- **Every release is signed with the same key.** Checked with `apksigner verify --print-certs` on v0.1.1, v0.1.8, v0.1.16-pr5 and v0.1.17: all SHA-256 `9f8d8ba26f83c1d4bc6ece0e877f252cd056cf3f09b8289b04c211b1fc954fcb`, matching `/data/android-dev/keys/*.jks`. The APKs used for this check are in `/data/android-dev/tmp/release-certs/`; delete them when done.
- **versionCode only goes up:** it's the CI run number (`VERSION_CODE: ${{ github.run_number }}` in `.github/workflows/build.yml`), shared by main and PR builds. Releases so far: v0.1.1 → v0.1.17, PR previews in between (`-prN`). Installing an older code (e.g. a PR preview from before the latest main release) is a downgrade and Android refuses it.
- **The debug key is different:** `~/.android/debug.keystore` SHA-256 `77F5B5A2…379E`. The debug build has the same applicationId (`io.github.angusblance.learnjapanese`, no suffix), so if a debug build ever got onto the phone (adb / Android Studio / `android run`), every release APK would fail to install over it ("App not installed" / "conflicts with an existing package"; adb says `INSTALL_FAILED_UPDATE_INCOMPATIBLE`) until it's uninstalled.
- **Where progress lives:** `File(filesDir, "kana-progress.json")` (`LearnJapaneseApp.kt:18`, `data/ProgressRepository.kt`: `SavedProgress(version = 1, kana = Map<String, KanaProgress>)`, written atomically via a `.tmp` file after every answer). Settings are SharedPreferences `"settings"` (sessionLength, stagesMode, lessonTypes, script). Both are deleted by an uninstall.
- **Backups:** `android:allowBackup="true"`, but `res/xml/backup_rules.xml` and `data_extraction_rules.xml` are the untouched Android Studio samples (everything commented out). Note the manifest does **not** reference them (no `android:fullBackupContent` / `android:dataExtractionRules`), so Android's default Auto Backup applies: all of `filesDir` + shared prefs go to the user's Google Drive about once a day (when idle, charging, on Wi-Fi, with backup on in phone settings), and are restored when the app is reinstalled. Not verified on the owner's phone; for sideloaded apps restore-on-install should still happen but this is untested here.
- **CI quirk:** `paths-ignore` on `pull_request` looks at the whole PR diff, so a docs-only commit on a PR that also changes code still builds a new preview (that's why v0.1.12-pr4 and v0.1.16-pr5 exist). Pushes to `main` that are docs-only are skipped.
- The installed version shows under the Kana grid ("Learn Japanese v0.1.N"), added in round 1.

### Likely causes (most likely first)

1. **Habit / not tried:** the owner may have been told to uninstall early on, or the installer flow just feels like a reinstall. Installing v0.1.17 over v0.1.13 should simply work.
2. **A downgrade:** installing an older preview after a newer release is refused, and the only way out is uninstalling. Easy to hit because pre-releases and releases share one list on the Releases page.
3. **A debug build on the phone** (different key): every release then conflicts.
4. **Play Protect** blocking or warning on an unknown sideloaded app (a scary dialog, but "Install anyway" works and keeps data).

### Plan for round 2

1. **Ask the owner** (question 1 below, still unanswered): install the newest release over the current app *without* uninstalling, and send a screenshot of whatever Android says. The exact message identifies the cause.
2. **Prove the update path on the emulator**: `adb install` an old release APK (e.g. v0.1.13 from the Releases page), play a lesson so `kana-progress.json` has data, then install v0.1.17 the way the phone does (`adb install -r`, or push the APK and open it in Files to see the real installer). Check that progress survives. Also install a debug build first, then a release, to capture the exact conflict message for the docs.
3. **Make progress survive an uninstall anyway** (the owner's real pain is losing progress). Options, with my recommendation:
   - a. **Export / import progress** (recommended): a "Back up progress" button that saves `kana-progress.json` + settings as one JSON file via the Storage Access Framework (`ActivityResultContracts.CreateDocument`) to Downloads/Drive, and "Restore progress" (`OpenDocument`) that loads it. No permissions, works offline, the owner controls it. Bump nothing in the file format: reuse `SavedProgress` (+ a settings map).
   - b. **Proper Auto Backup rules**: wire `android:fullBackupContent` + `android:dataExtractionRules` to include `kana-progress.json` and the `settings` prefs explicitly. Free and automatic, but it only runs daily and depends on the phone's Google backup being on. Test with `adb shell bmgr backupnow io.github.angusblance.learnjapanese` then uninstall + reinstall + `bmgr restore`.
   - c. Server sync (S-011, parked): only if the owner asks.
4. **Make downgrades hard to hit**: the app can't stop Android refusing a downgrade, so make it obvious which APK to pick. Say in the release notes and README "install the newest one; an older one won't install over a newer one", and consider clearer preview names. An in-app "Update available" check could come later (it needs a token or a public `latest.json`; see Options 2 and 3).
5. Keep Obtainium as the hands-off way (setup below); confirm with the owner whether they set it up.

### Testing notes

- Emulator: `android emulator start --headless medium_phone`; dismiss "System UI isn't responding" after a cold boot (tap "Wait" around 320,1331). Install a release APK with `adb install <apk>`; the debug build from `./gradlew assembleDebug` has the *debug* key, so uninstall it first (`adb uninstall io.github.angusblance.learnjapanese`) before installing release APKs, and vice versa.
- Read progress on the emulator: `adb shell run-as` does **not** work on release (non-debuggable) builds; check progress through the UI (bars on the Kana grid, "% known") or use the debug build for file inspection.
- Large text check (owner's phone): `adb shell settings put system font_scale 1.3; adb shell wm density 480`; reset with `font_scale 1.0` and `wm density reset`.
- Big downloads go under `/data/android-dev/tmp/`, never the main drive.

## Options

1. **Obtainium** (free, open-source Android app, *github.com/ImranR98/Obtainium*). It watches GitHub Releases, including private repos with a read-only fine-grained token stored on the phone, notifies about new versions and installs them as updates. No app code at all.
2. **In-app updater using gus-server.** CI uploads the APK + `latest.json` to the owner's always-on server (S-011). The app checks `latest.json` at launch, shows "Update available", downloads, and opens Android's installer. Needs the server reachable from the phone (Tailscale or a public URL).
3. **In-app updater using GitHub Releases** with a token on the phone (entered once in settings, never in the APK). This is the same as option 2, but it stays on GitHub.

*Recommendation:* option 1 now (10 minutes, nothing to build), then option 2 alongside S-011 if an in-app button is still wanted.

## Updating with Obtainium (set up once on the phone)

1. **Install Obtainium**: download the APK from github.com/ImranR98/Obtainium/releases (or get it from F-Droid / IzzyOnDroid), and install it.
2. **Make a read-only GitHub token** (the repo is private). On github.com: Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token.
   - Repository access: *Only select repositories* → `learn-japanese-app`.
   - Permissions: *Contents: Read-only* (Metadata read-only is added automatically).
   - Expiration: up to a year; Obtainium will say when it stops working.
3. **In Obtainium**: Settings → *Source-specific* → GitHub → paste the token as *GitHub personal access token*.
4. **Add the app**: Add App → URL `https://github.com/AngusBlance/learn-japanese-app` → keep *Include prereleases* **off** (PR previews are pre-releases) → Add. If the app is already installed, Obtainium recognises it by its package name.
5. From then on Obtainium checks for new releases in the background and notifies you; tap *Update*. The first time, Android asks to allow installs from Obtainium.

To try a PR preview, install it from the Releases page as before. Because each preview has a higher version than the last release, it installs as an update too. The only thing that can't install over the top is an *older* build (a downgrade); that would need an uninstall, which loses progress.

## Open questions

1. **What happens when you install a new APK without deleting the old one?** (exact message or screenshot) (answer, 2026-12-16: "Haven't tried it". Then: "the process i want to do i just click the new file on gihub install it and it just automgically upgrades my app." That flow already works: verified on the emulator, see the context log)
2. **Obtainium, or a button inside the app?** *Recommendation:* Obtainium first. (answer, 2026-12-16: owner said "Do all except the icon one"; built with this recommendation)
3. **Did you set up Obtainium, and does it update the app?** (answer, 2026-12-16: "No". They want to tap the APK on GitHub and have it upgrade, which works without Obtainium)
4. **Back up progress to a file (export/import), automatic Google backup, or both?** *Recommendation:* both: export/import as the sure thing, backup rules as the free automatic one. (answer, 2026-12-16: **"Auto Backup only"**. Later the same day, after asking whether there was a save button: "Add one to progress push merge and add to the release". So both: Auto Backup **and** Back up / Restore buttons on the Progress tab)

## Checklist

- [ ] Find out why the owner deletes first (question 1); fix the cause if it's a real conflict
- [x] Document the update path in the `ship-release` skill and README (e.g. Obtainium setup with a read-only token)
- [x] The installed version shows under the Kana grid ("Learn Japanese v0.1.N"), so it's clear which build is on the phone
- [ ] ~~If in-app:~~ not now (Obtainium chosen); kept for S-011. If in-app: update check + download + install prompt, tested on the emulator by installing an older build and updating it in place with progress kept

### Round 2 checklist

- [x] Owner answers question 1 (exact message when installing over the old app); record it here
- [x] Emulator: old release → new release installs in place and keeps progress (screenshots of the grid before/after)
- [x] Emulator: capture the message for a debug-over-release conflict and a downgrade, for the docs
- [x] Fix the cause found (docs, CI naming, or code)
- [x] Progress survives an uninstall: Auto Backup rules (per question 4: Auto Backup only), with `BackupRulesTest` (rules name the real file + prefs, manifest wires them) and an emulator test (backup → uninstall → reinstall → same bars and settings)
- [x] README and `ship-release` skill: "how to update without losing progress" in plain steps
- [x] Tests and lint pass

### Sign-off (every story; do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Merge all" (2026-12-16)
- [x] Merged into `origin` only after the line above is ticked

### Sign-off, round 2 (do not remove)

- [x] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [x] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "Add one to progress push merge and add to the release" (2026-12-16; they hadn't tried the preview on the phone first)
- [x] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written at the owner's request. All builds share one key and rising versionCodes, so in-place updates should already work; the first step is finding out what goes wrong.
- 2026-12-16: Owner: "Do all except the icon one". Went with Obtainium (no token in the APK; nothing to build) and wrote the setup above, also in the README. Added the version under the Kana grid so it's obvious which build is installed (the v0.1.6/v0.1.8 mix-up). Question 1 (what Android says when installing over the old app) is still open: if Obtainium or a normal install ever fails, the exact message tells us which cause it is.
- 2026-12-16: Owner said "Merge all". PR #4 merged into `main` (merge commit `1b79e07`); release v0.1.13.
- 2026-12-16: Reopened for round 2. The owner still uninstalls before each install and loses progress. Verified all releases (v0.1.1–v0.1.17) share one signing key and rising versionCodes, so in-place updates should work; wrote the handoff above (causes, plan, testing notes). The owner is starting a fresh session for this.
- 2026-12-16 (round 2): Owner's answers: hasn't tried installing over the top (Q1), no Obtainium (Q3), **Auto Backup only** (Q4). Mid-session: "the process i want to do i just click the new file on gihub install it and it just automgically upgrades my app." Cause = habit (cause 1); that flow already works.
- Emulator (medium_phone, Android 16 image with Play Protect), opening each APK from the Files app like the phone does:
  - v0.1.16-pr5 → played a lesson (あいう bars, 1% known) → tapped v0.1.17: **"Do you want to update this app?" → Update → "App installed."**; progress kept.
  - v0.1.8 over v0.1.17 (downgrade): the installer *still asks "Do you want to update this app?"*, then **"App not installed as package appears to be invalid."** (adb: `INSTALL_FAILED_VERSION_DOWNGRADE`). Misleading, so it's spelled out in the README.
  - Debug build (VERSION_CODE=100, debug key) over the release: Play Protect **"App scan recommended"** (More details → Install without scanning), then **"App not installed as package conflicts with an existing package."** (adb: `INSTALL_FAILED_UPDATE_INCOMPATIBLE`).
  - Branch build (signed release, code 200) installed over v0.1.17 as an update; switched the tab to カタカナ; `bmgr` with LocalTransport → `bmgr backupnow` (note: it says "Backup is not allowed" if the app was force-stopped; open it and go Home first) → uninstall → install → app opened on カタカナ and the hiragana grid had the same あいう bars and 1% known. Restore on install works with the new rules.
- Changes: `backup_rules.xml` (API ≤30) and `data_extraction_rules.xml` (cloud-backup + device-transfer, API 31+) now include only `kana-progress.json` and `settings.xml`; manifest wires both and sets `restoreAnyVersion` (the JSON loader ignores unknown keys, so an older build can read a newer backup). `LearnJapaneseApp.PROGRESS_FILE` / `SETTINGS_PREFS` constants; `BackupRulesTest`. README "Updating" section with the real messages; release notes say "tap Update, don't uninstall"; `ship-release` skill and CLAUDE.md note the rules.
- Not verified: real Google Drive backup on the owner's phone (depends on their Google backup setting and runs ~daily); restore was only tested with the local transport.
- 2026-12-16: Owner: "Did we add a "save progress" button?" → "Add one to progress push merge and add to the release". Added `ui/progress/ProgressScreen.kt` (replaces the Progress placeholder): **Back up progress** (`CreateDocument`, `learn-japanese-progress-<date>.json`) and **Restore from a file** (`OpenDocument`, confirm dialog "Restore this backup?", then `ProgressRepository.replaceAll` + `LearnJapaneseApp.restoreSettings`). Format `data/ProgressBackup.kt`: `{"app": "learn-japanese", "version": 1, "kana": {...}, "settings": {...}}`; a file without the `app` marker is refused (found on the emulator that kotlinx skips defaults, so `encodeDefaults = true`). `ProgressBackupTest`. Emulator: played a lesson (あいう) → Back up → "Saved 3 kana." → uninstall → reinstall (0%) → Restore → "Restored 3 kana.", grid back to あいう bars, 1% known; checked at large text. "Owner signed off" = "push merge and add to the release" (2026-12-16).
- 2026-12-16: PR #6 merged (`1614120`) on the owner's word; release v0.1.20.

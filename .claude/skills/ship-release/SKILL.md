---
name: ship-release
description: How a change reaches the owner's phone - branches, PR preview APKs, the owner's sign-off, merging to main and the GitHub release. Use before pushing, opening a PR, merging, or when asked whether the app "updated in the repo".
---

# Shipping

The owner installs the app from GitHub Releases on their Android phone. They can use Obtainium (watches the releases with a read-only token on the phone; setup in `agent-notes/stories/S-017-app-updates.md`) or install the APK by hand; the version shows under the Kana grid. Every build must stay installable over the last: same key, rising `versionCode`. To update they tap the newer APK → "Do you want to update this app?" → **Update**; never tell them to uninstall first (it deletes progress). "App not installed as package appears to be invalid" = they picked an older APK (downgrade); "…conflicts with an existing package" = a different signing key (e.g. a debug build). Progress and settings are also kept by Auto Backup (`res/xml/backup_rules.xml` + `data_extraction_rules.xml`, guarded by `BackupRulesTest`): any new file or prefs holding the owner's data must be added to both, or it's lost on reinstall. `main` is what they run, so it only gets work the owner has signed off.

## Flow

1. Work on a branch named in the story (`feat/...`, `fix/...`). Commit with Conventional Commits.
   **No `Co-Authored-By: Claude` or `Claude-Session:` lines**: the owner wants commits to look like theirs.
2. Run `./gradlew testDebugUnitTest assembleDebug`, then test on the emulator (`emulator-test` skill).
3. Push the branch and open a PR. CI (`.github/workflows/build.yml`) runs the tests and publishes a **preview pre-release** `v0.1.<run>-pr<N>` with a signed APK. Pre-releases never become "latest". Each new preview deletes the older previews (one preview at a time).
4. Give the owner the preview link: `gh release view v0.1.<run>-pr<N> --json url -q .url`. Tell them what to try, what you verified and what isn't covered. Set the story to `awaiting sign-off`.
5. Merge only after the owner says so in their own words (see the `story` skill), **and only when the PR's checks are green** (`gh pr checks <N>`: the unit tests, including `PerfectKanaTest`, `SoundAlikeTest` and the handwriting tests, run there). GitHub can't enforce this on a private free-plan repo (no branch protection), so it's on us. Record their words in the story.
6. Merging triggers CI on `main`: tests, then a signed APK published as release `v0.1.<run>`, marked Latest; it deletes every older release and preview (and their tags). Check that it went green: `gh run watch <id> --exit-status`.

Docs-only pushes (`agent-notes/`, `*.md`, `.claude/`) don't trigger a build.

## Checking a release really works

```sh
gh release download <tag> --pattern '*.apk' --dir <scratchpad>/rel
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs <apk> | grep SHA-256
# must be 9f8d8ba26f83c1d4bc6ece0e877f252cd056cf3f09b8289b04c211b1fc954fcb
adb install -r <apk>    # then launch it and play a lesson
```

## Never

- Change the signing key or `applicationId` (`io.github.angusblance.learnjapanese`). The owner's installed app could no longer update, and they'd lose their progress.
- Commit `/data/android-dev/keys/*`, `*.jks` or `signing.env`. The secrets are already in GitHub (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- Lower `versionCode`. It's the CI run number, so each build installs as an update.

Local signed build, if ever needed: `set -a; source /data/android-dev/keys/signing.env; set +a; ./gradlew assembleRelease`.

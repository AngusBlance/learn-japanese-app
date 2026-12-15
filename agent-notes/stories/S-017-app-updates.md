# S-017: Update the app in place

| | |
|---|---|
| **Platform** | Android |
| **Status** | backlog |
| **Branch** | `feat/app-updates` (from `main`) |
| **PR** | - |
| **Related** | `ship-release` skill, `.github/workflows/build.yml`, S-011 (gus-server) |

## Goal

As the owner, I want new versions to install over the one on my phone, ideally from inside the app, so I don't have to delete and reinstall every time (and lose my progress).

The owner, 2026-12-16: "make a story for making it so I can just update my app so I don't have to delete and install every time".

Done looks like:
- Installing a new APK over the old one works and keeps progress.
- Better: the app says "Update available (v0.1.N)", and one tap downloads and installs it.

## Scope

**May change:**
- `app/` (an update check, download, install prompt)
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

## Options

1. **Obtainium** (free, open-source Android app, *github.com/ImranR98/Obtainium*). It watches GitHub Releases, including private repos with a read-only fine-grained token stored on the phone, notifies about new versions and installs them as updates. No app code at all.
2. **In-app updater using gus-server.** CI uploads the APK + `latest.json` to the owner's always-on server (S-011). The app checks `latest.json` at launch, shows "Update available", downloads, and opens Android's installer. Needs the server reachable from the phone (Tailscale or a public URL).
3. **In-app updater using GitHub Releases** with a token on the phone (entered once in settings, never in the APK). This is the same as option 2, but it stays on GitHub.

*Recommendation:* option 1 now (10 minutes, nothing to build), then option 2 alongside S-011 if an in-app button is still wanted.

## Open questions

1. **What happens when you install a new APK without deleting the old one?** (exact message or screenshot) (answer: pending)
2. **Obtainium, or a button inside the app?** *Recommendation:* Obtainium first. (answer: pending)

## Checklist

- [ ] Find out why the owner deletes first (question 1); fix the cause if it's a real conflict
- [ ] Document the update path in the `ship-release` skill and README (e.g. Obtainium setup with a read-only token)
- [ ] If in-app: update check + download + install prompt, tested on the emulator by installing an older build and updating it in place with progress kept

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [ ] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [ ] Branch pushed and PR open, **not merged**
- [ ] Shown to the owner working: how to try it, what was verified, what isn't covered
- [ ] **Owner signed off** in their own words: "..." (date)
- [ ] Merged into `origin` only after the line above is ticked

## Context log

- 2026-12-16: Story written at the owner's request. All builds share one key and rising versionCodes, so in-place updates should already work; the first step is finding out what goes wrong.

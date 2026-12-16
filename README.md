# Learn Japanese

An Android app for learning hiragana and katakana, in a calm "Matcha Garden" style: a gojūon grid with how well you know each kana, auto practice that targets your weak spots, and lessons that mix reading, recall, listening, typing, pairs and drawing. Drawings are scored automatically against the correct stroke order.

## Download

**[Download the latest APK](https://github.com/AngusBlance/learn-japanese-app/releases/latest)**: open the newest release and tap the `.apk` file under **Assets**.

On your phone:

1. Open the link above in your phone's browser. The repo is private, so you need to be signed in to GitHub.
2. Download the `learn-japanese-….apk` file.
3. Open it. The first time, Android asks you to allow installs from your browser: **Settings → Allow from this source**, then go back and tap **Install**.
4. The installed version is shown at the bottom of the Kana tab.

### Updating (keeps your progress)

**Don't uninstall first.** Uninstalling deletes your progress. To update:

1. Open the newest release on the Releases page and tap its `.apk`.
2. Open the download. Android asks **"Do you want to update this app?"**: tap **Update**, then **Open**. That's it: your progress and settings stay.

If it says **"App not installed"**, nothing was changed and your progress is still there:

- **"…as package appears to be invalid"**: the file is *older* than the app you have (Android asks "update?" first and only refuses after you tap Update). Releases and previews (`-prN`) share one list, so compare the number with the one at the bottom of the Kana tab and pick a higher one.
- **"…as package conflicts with an existing package"**: the installed app was built somewhere else (e.g. from Android Studio) with a different key. This is the one case that needs an uninstall.
- A **Play Protect** "App scan recommended" box may come up first for an app it hasn't seen. Tap **More details → Install without scanning** (or **Scan app**); it still updates in place.

**Your own backup file:** the Progress tab has **Back up progress** (saves one file to Downloads or Google Drive) and **Restore from a file**. Use it before uninstalling or when changing phones.

**If you do uninstall without a file:** the app backs up your progress and lesson settings to your Google account with Android's Auto Backup, and they come back by themselves when you install it again. Backups run about once a day, when the phone is idle, charging and on Wi-Fi, and need Google backup turned on (*Settings → System → Backup*). Anything practised since the last backup is lost, so updating in place is still the way to go.

**Easier updates:** [Obtainium](https://github.com/ImranR98/Obtainium) can watch this repo's releases and install each new one for you. Setup (with a read-only GitHub token, as the repo is private) is in `agent-notes/stories/S-017-app-updates.md`.

A new release is built automatically on every push to `main`.

## Building it yourself

See [CLAUDE.md](CLAUDE.md) for the toolchain and commands (`./gradlew assembleDebug`, `./gradlew testDebugUnitTest`).

## Credits

- Stroke order data: [KanjiVG](https://kanjivg.tagaini.net) by Ulrich Apel, CC BY-SA 3.0 (`licenses/KanjiVG.txt`)
- Font: Zen Kaku Gothic New, SIL Open Font License (`licenses/ZenKakuGothicNew-OFL.txt`)

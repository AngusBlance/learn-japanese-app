# Learn Japanese

An Android app for learning hiragana and katakana, in a calm "Matcha Garden" style: a gojūon grid with how well you know each kana, auto practice that targets your weak spots, and lessons that mix reading, recall, listening, typing, pairs and drawing. Drawings are scored automatically against the correct stroke order.

## Download

**[Download the latest APK](https://github.com/AngusBlance/learn-japanese-app/releases/latest)**: open the newest release and tap the `.apk` file under **Assets**.

On your phone:

1. Open the link above in your phone's browser. The repo is private, so you need to be signed in to GitHub.
2. Download the `learn-japanese-….apk` file.
3. Open it. The first time, Android asks you to allow installs from your browser: **Settings → Allow from this source**, then go back and tap **Install**.
4. Later releases install over the top as updates, and your progress is kept. The installed version is shown at the bottom of the Kana tab.

**Easier updates:** [Obtainium](https://github.com/ImranR98/Obtainium) can watch this repo's releases and install each new one for you. Setup (with a read-only GitHub token, as the repo is private) is in `agent-notes/stories/S-017-app-updates.md`.

A new release is built automatically on every push to `main`.

## Building it yourself

See [CLAUDE.md](CLAUDE.md) for the toolchain and commands (`./gradlew assembleDebug`, `./gradlew testDebugUnitTest`).

## Credits

- Stroke order data: [KanjiVG](https://kanjivg.tagaini.net) by Ulrich Apel, CC BY-SA 3.0 (`licenses/KanjiVG.txt`)
- Font: Zen Kaku Gothic New, SIL Open Font License (`licenses/ZenKakuGothicNew-OFL.txt`)

---
name: emulator-test
description: Run the Learn Japanese app on the Android emulator and check a change end to end - boot, install, play lessons with the bot, take and read screenshots. Use whenever a change touches the UI, lessons, scoring or drawing, before calling it done.
---

# Testing on the emulator

Unit tests (`./gradlew testDebugUnitTest`) cover logic. Anything a person would see or touch also needs a run on the emulator: build, install, play, then **look at the screenshots**.

## Boot and install

```sh
source ~/.zshrc                                   # JAVA_HOME, ANDROID_HOME, PATH
android emulator start --headless medium_phone     # ~2 min cold; prints emulator-5554 when ready
./gradlew assembleDebug
android run --apks=app/build/outputs/apk/debug/app-debug.apk   # keeps saved progress (delta install)
adb uninstall io.github.angusblance.learnjapanese              # first, if you need a brand-new user
```

Stop it when finished: `android emulator stop medium_phone`. Only stop an emulator you started.

## Look at it

- Screenshot: `android screen capture -o <scratchpad>/x.png`, then Read the PNG. Do not use `adb exec-out screencap`, which can hang.
- UI tree: `adb shell uiautomator dump` (the bot's `dump()` returns `(xy, desc, text)` for every node).
- Several screenshots side by side are cheaper to read: paste them into one image with PIL at 432×960 each.

## Play lessons with the bot

`tools/lesson_bot.py` drives the real UI from the Kana tab (or carries on a lesson already open):

```sh
python3 -I tools/lesson_bot.py <shots dir> [sessions] [--perfect] [--reverse-second-drawing]
```

- It answers choices and pairs, types romaji, and draws the real KanjiVG strokes with touch events. It saves one screenshot per exercise type, plus `draw1-result.png`, `draw2-result.png` and `summary.png`.
- By default it makes one deliberate typo per typing question, to test the wrong path. Use `--perfect` when the run has to succeed, e.g. clearing Stages.
- `--reverse-second-drawing` draws stroke 1 of the second drawing backwards. That one should fail with "Stroke 1 is drawn backwards".
- It prints a JSON log of the exercise titles it saw. Use it to count how often each type comes up.
- It can't hear. For listening it taps the eye (reveal), which counts as wrong. To test Stages end to end, turn the voice off so the listening stage is skipped: `adb shell pm disable-user --user 0 com.google.android.tts` (and `enable` afterwards).
- A full Stages lesson takes ~15 min. Run it in the background.
- **Keep bot runs short.** The owner (2026-12-16): "feel free to make the tests shorter if they take a long time, not crazy short but a decent bit shorter if things are taking like 20 mins". Aim for about 5–10 minutes:
  - Use 1–2 sessions of 10–20 questions (set Questions in Customise first), not 4 × 50.
  - To test behaviour that needs a progress state (e.g. a kana past 60%), don't play lessons until you reach it. Write `files/kana-progress.json` with `adb shell run-as io.github.angusblance.learnjapanese` (force-stop the app first), then play one short lesson.
  - Unit tests are the main check of lesson logic; the bot only confirms the real screens work.
- The bot can't play reading runs. If Style is saved as Reading run, set `readingRun` to false in `shared_prefs/settings.xml` (via `run-as`) first, or it stops at "unknown screen".
- Start it with the app open (`adb shell monkey -p io.github.angusblance.learnjapanese -c android.intent.category.LAUNCHER 1`). From the launcher it stops at "unknown screen".

## Gotchas

- After a cold boot a "System UI isn't responding" dialog may cover the app. Tap **Wait**: `find(dump(), "Wait")`.
- `pgrep -f qemu-system` matches your own shell. Check `adb devices` instead.
- `pkill -f <pattern>` can kill the shell running it. Stop background tasks by id.
- New strings or layouts: check them on the medium phone at default font size **and at the owner's large sizes** (`adb shell settings put system font_scale 1.3; adb shell wm density 480`, then `font_scale 1.0` and `wm density reset`). Text sized in sp grows with the font setting, so anything with a fixed height or aspect ratio can overlap or cut off (S-022). Make sure nothing is clipped above the keyboard (the activity uses `adjustResize`).

# S-021: App icon

| | |
|---|---|
| **Platform** | Android |
| **Status** | merged (PR #7) |
| **Branch** | `feat/reading-runs` (with S-024, S-025, S-026: one preview) |
| **PR** | #7 (S-021, S-024, S-025, S-026 together) |
| **Related** | `agent-notes/vision.md` and `agent-notes/images/01-vibe-matcha-garden.png` (the look), S-019 (animations: maybe an animated splash) |

## Goal

As the owner, I want the app to have its own icon on my home screen that matches the "Matcha Garden" look, instead of Android's default robot, so it feels like a real app and is easy to find.

The owner, 2026-12-15: "Also app icon creation story"

The owner, 2026-12-16: "ye do 025 also just slap on an app icon whilst youre at it"

Done looks like:
- An adaptive icon (foreground + background layers) that looks right in every launcher mask: circle, squircle, rounded square.
- A monochrome layer, so Android 13+ themed icons work.
- The app name under it, and a matching splash screen icon.
- The owner picked it from a few drawn options.

## Context

- **Today:** the Android Studio template icon from the first scaffold commit (`f6edf6e`):
  - `res/drawable/ic_launcher_foreground.xml` (the green robot) and `ic_launcher_background.xml` (grid)
  - `res/mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml`, which use the foreground as the monochrome layer too
  - PNG fallbacks in `mipmap-*dpi` (minSdk 24 < 26, so devices on 24–25 use these)
- **Palette** (`ui/theme/Theme.kt`, `Garden`):
  - Matcha `#6E8B3D`
  - Moss `#2F3B24`
  - Hojicha `#9A6B43`
  - MatchaSoft `#E7EEDC`
  - the app's cream background
- **Adaptive icon rules:**
  - 108×108 dp canvas; only the centre 66 dp circle is always visible, so keep the mark inside ~72 dp.
  - Vector drawables keep the APK small. Make the PNG fallbacks from the same vectors (e.g. with `rsvg-convert`; install any tool under `/data/android-dev`).
- **Ideas for the mark** (to draw as 3–4 options for the owner):
  1. A brush-drawn あ in Moss on a cream/matcha circle, echoing the drawing exercise.
  2. A matcha bowl seen from above with あ as the whisk swirl.
  3. A single leaf/sprout whose stem is the stroke of a kana (the "garden" growing as you learn).
  4. あ inside a rounded tile like the kana grid tiles, with a progress bar under it.
- **Kana as a shape:** a kana from KanjiVG (`assets/strokes/hiragana.json`, CC BY-SA) could give clean stroke paths. Credit is already shown in the app. A brush-style hand-drawn path may look warmer.
- **Changing the icon is safe for updates:** the icon isn't tied to the signing key or applicationId. Installed copies pick it up on update; some launchers cache icons until a restart.

## Open questions

1. **Which mark?** *Recommendation:* render options 1–4 as previews (all mask shapes, light and dark, themed), and the owner picks. (answer 2026-12-16: "just slap on an app icon": option 1 made without an options round; can still be redone)
2. **Rename the app on the home screen?** Today `app_name` is what's under the icon. *Recommendation:* keep it short, e.g. "Kana Garden" or "Learn Japanese". (answer 2026-12-16: not asked; name kept)

## Checklist

- [ ] Draw 3–4 icon options as vectors; preview each in circle/squircle/square masks, light and dark, and themed monochrome; show the owner
- [ ] Owner picks one (and the name, question 2)
- [x] Foreground, background and monochrome layers in `res/drawable`; `mipmap-anydpi-v26` updated; PNG fallbacks for API 24–25 generated from the vectors
- [ ] Splash screen icon (Android 12+ `windowSplashScreenAnimatedIcon`) and background colour to match
- [ ] Check on the emulator: home screen, app drawer, recent apps, themed icons on; screenshot for the owner
- [x] Remove the template robot drawables

### Sign-off (every story; do not remove)

- [ ] Everything above is ticked, and the whole test suite and lint pass
- [x] CI is green on the PR, including every other platform's jobs
- [ ] Nothing outside *Scope* changed (checked with `git diff --stat`)
- [x] Branch pushed and PR open, **not merged**
- [x] Shown to the owner working: how to try it, what was verified, what isn't covered
- [x] **Owner signed off** in their own words: "sure then release push merge and whatever, just merge all branches in" (2026-12-16, after preview v0.1.23-pr7 was built; said before trying it on the phone)
- [x] Merged into `origin` only after the line above is ticked

## Scope

May change: `app/src/main/res/` (drawable, mipmap-*, values: strings, themes), `AndroidManifest.xml` (icon/label/splash only), maybe a small `tools/` script that renders the PNG fallbacks, docs. Must not change: applicationId, signing, app code.

## Context log

- 2026-12-15: Story written at the owner's request. The app still has the template robot icon from the scaffold.
- 2026-12-16: Made option 1 without an options round, as asked: あ from KanjiVG strokes (round caps), Rice `#F6F4EC` on Matcha `#6E8B3D`, 50 of 108 units tall (inside the safe zone). `tools/make_icon.py` writes the foreground/background vectors (foreground doubles as the monochrome layer, as before) and the legacy webp mipmaps (rounded square and circle) with Pillow, so no new tooling. The template robot is gone. Android 12+ splash uses the adaptive icon automatically; no separate splash work. Seen in the emulator's app drawer.
- 2026-12-16: Owner signed off (quoted in the sign-off block) and asked to merge every branch; PR #7 merged to `main` with S-021, S-024, S-025 and S-026, which releases v0.1.<run>.

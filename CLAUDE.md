# InstGet — working notes

Android app `com.instaget.downloader` (Kotlin, views + ViewBinding, single `app` module).
See `README.md` for the overview and layout.

## Product rules

- **No Instagram or Threads login, ever.** Scrapers only use what a logged-out visitor can see.
- Stories work from a link to one story (`/stories/<user>/<id>/`), read from the public embed page
  (`/p/<code>/embed/captioned/`). Links without an ID would need a login, so they stay unsupported.
  Stories with licensed music come back `copyright_blocked` with no video URL: save the still
  picture and tell the user that's all it is (`isPictureOnly`).
- Meta's SDK (`analytics/MetaInstalls.kt`) reports only installs and app opens, for our own Meta
  ads, and only after the terms and consent. Keep its automatic collection off, never call
  `AppEventsLogger.activateApp` (it reads screens), and keep Event Suggestions and Automatic
  Advanced Matching off in Events Manager. Debug builds send nothing unless built with
  `-PmetaEvents`. New data collection means bumping `TERMS_VERSION` and the privacy policy first.
- The app is "InstGet". Don't use Instagram/Threads/Meta branding beyond naming the services, and
  keep the "not affiliated" disclaimer.

## Text and languages

- Four languages: `values` (en), `values-hi`, `values-in` (Indonesian), `values-pt`. Every new
  user-facing string goes in all four; never hardcode text in layouts or Kotlin.
- Hindi writes Instagram and Threads in Devanagari (इंस्टाग्राम, थ्रेड्स). "InstGet", "Meta" and the
  "IG" tab label stay in Latin script.
- Scraper / worker error messages stay English constants in `data/ScrapeErrors.kt` (analytics
  records them); translate them in `ui/UiText.error()`.
- Outside an Activity (workers, toasts from the application context) get strings through
  `LocaleManager.localized(context)`; below Android 13 the application context is not localized.
- Help guides are generated images: edit and run `python3 docs/help-images/build_help.py`.

## Build and test

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

- `./gradlew :app:lintDebug` fails on a pre-existing `MissingSuperCall` in `WelcomeActivity`;
  that is not caused by new work.
- Scraper parsing is covered by JVM tests in `app/src/test/.../data/`.

## Emulator

- AVD `Pixel_8` (API 37). It needs several GB of free disk to start.
- Play-signed or older installs can't be upgraded by a local build (signature mismatch):
  uninstall first, with the user's OK since it wipes that install's data.
- Switch the app language without the UI:
  `adb shell cmd locale set-app-locales com.instaget.downloader --locales hi`

## Releases

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. `./gradlew :app:testDebugUnitTest :app:bundleRelease`
3. Copy the bundle to `releases/instaget-v<name>-versionCode<code>.aab` (git-ignored).
4. Commit as `release: v<name> (versionCode <code>) — <summary>`.

Git: work on `fix/threads-video-detection`, then fast-forward `main` to it and push both.
Commit and push only when asked.

Play Console: production track, managed publishing is on (approved releases wait for a manual
publish). The bundle upload and Google sign-in have to be done by the user.

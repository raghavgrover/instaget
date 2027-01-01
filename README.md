# InstGet

Android app (`com.instaget.downloader`) that saves photos and videos from public Instagram and
Threads posts. Published on Google Play as **InstGet - Video & Photo Saver**.

Current release: **v1.11 (versionCode 12)**, minSdk 28, targetSdk 36.

## What it does

- **Instagram:** paste or share a post, reel or story link; photos, videos and carousels are saved
  to `DCIM/InstGet`. No Instagram login is used, so only public posts and stories work.
- **Threads:** photos, videos, carousels and text posts (text can be copied or saved as `.txt`).
- **Library:** everything downloaded, with a full-screen viewer.
- **Credits and Premium:** free users get 10 credits once per device; at zero a rewarded ad plays
  after the download. Subscriptions (monthly / 6 months / annual) remove ads and limits.
- **Languages:** English, Hindi, Bahasa Indonesia and Portuguese. A language screen is shown on
  first launch and can be reopened from the globe icon on Home and Threads.

## Build

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Debug builds work without any local setup (test ad IDs, analytics off). Release builds need:

- `local.properties`: `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
  `RELEASE_KEY_PASSWORD`, and the AdMob IDs (`ADMOB_APP_ID`, `AD_BANNER_IG`,
  `AD_REWARDED_INTERSTITIAL`, `AD_NATIVE_THREADS`). Missing ad IDs fall back to Google's test IDs.
- `app/google-services.json` from the Firebase console.

```bash
./gradlew :app:bundleRelease
```

Release bundles are copied to `releases/instaget-v<name>-versionCode<code>.aab` (git-ignored).

## Project layout

| Path | What |
| --- | --- |
| `app/src/main/java/.../data/` | `InstagramScraper`, `ThreadsScraper`, Room database, `ScrapeErrors` |
| `app/src/main/java/.../ui/` | Home, Threads, Library, Premium and Help screens; `UiText` |
| `app/src/main/java/.../i18n/LocaleManager.kt` | In-app language selection |
| `app/src/main/java/.../LanguageActivity.kt` | Language picker screen |
| `app/src/main/java/.../worker/DownloadWorker.kt` | Downloads and saves media |
| `app/src/main/java/.../ads/`, `billing/` | Credits, rewarded ads, Play Billing |
| `supabase/` | Edge function behind the one-time free-credit grant |
| `docs/` | Privacy policy, store assets, ad graphics, help image generator |

## Languages

All user-facing text lives in `app/src/main/res/values*/strings.xml` (`values`, `values-hi`,
`values-in`, `values-pt`). Nothing user-facing should be hardcoded in layouts or Kotlin.

- Error messages from the scrapers and the download worker stay English (they go to analytics)
  and are mapped to translated text in `UiText.error()`.
- The Help screen guides are images, one set per language in `drawable[-hi|-in|-pt]-nodpi/`.
  Regenerate them with `python3 docs/help-images/build_help.py`.
- The app bundle does not split by language (`bundle { language { enableSplit = false } }`),
  because users switch language inside the app.

To add a language: add a `values-xx/strings.xml`, the tag in `LocaleManager.SUPPORTED` and
`res/xml/locales_config.xml`, a name string and entry in `LanguageActivity`, and a help image set.

## Docs

- `docs/privacy-policy.md` — source of the hosted privacy policy.
- `docs/store-screenshots/` — Play Store icon, feature graphic, screenshots and listing text.
- `docs/ads/` — Meta ad graphics (English and Hindi) and the script that renders them.
- `docs/help-images/` — generator and source screenshots for the in-app help guides.
- `docs/PLAN-v1.7.md` — the v1.7 release plan (analytics, device-based credit grant).

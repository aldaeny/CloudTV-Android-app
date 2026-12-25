# Native Android Test Report — CLOUDTV 3.1.1 (Live TV redesign)

Status: **verified** on the `native-kotlin` branch through GitHub Actions (the project has no
local shell on the device). Verified code commit: `7f7e333`; this report lives in the following
documentation-only commit.

| Workflow | Result | Run |
| --- | --- | --- |
| Native Android build and tests | **passed** (8m 54s) | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806316 |
| Native Android emulator QA | **passed** (8m 54s) | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806227 |
| Publish CLOUDTV debug APK | **passed** (4m 01s) | release https://github.com/aldaeny/CloudTV-Android-app/releases/tag/v3.1.1-debug |

The unrelated Vercel check deploys the repository's existing web mockup and is not part of the
Android app.

## Environment

- Runner: `ubuntu-latest` (GitHub-hosted), JDK Temurin 17, Gradle 8.9 wrapper
- Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01
- compileSdk / targetSdk 35, minSdk 24
- Media3/ExoPlayer 1.5.1, OkHttp 4.12.0, kotlinx.serialization 1.7.3, Coil 2.7.0
- Emulator: API 34, `google_apis`, `x86_64`, `pixel_6`, KVM, headless software GPU

## 1. Build, lint and JVM tests (`Native Android build and tests`)

Run: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806316

| Check | Result |
| --- | --- |
| `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:compileDebugAndroidTestKotlin` | **passed** |
| `:app:testDebugUnitTest` | **passed — 27 tests, 0 failed (4 test classes)** |
| `:app:lintDebug` | **passed** (0 lint errors) |
| `:app:assembleDebug` | **passed** — `app-debug.apk` (20.6 MB artifact, signed with the stable repository debug keystore) |
| `:app:assembleRelease` + `:app:bundleRelease` | **passed** (R8 minify + resource shrinking; unsigned unless `cloudtv.release.*` signing properties are supplied) |

Artifacts:

- Debug APK: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806316/artifacts/17875678642
- Release APK + AAB (unsigned): https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806316/artifacts/17876325126
- Test + lint reports: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806316/artifacts/17875812904

Published debug APK (debug-signed with the stable repository key, `co.cloudtv.app.debug`,
installs alongside the existing `co.cloudtv.app` Flutter app):
https://github.com/aldaeny/CloudTV-Android-app/releases/download/v3.1.1-debug/CLOUDTV-3.1.1-debug.apk

### JVM test coverage (27 tests, 4 classes, all passed)

| Test class | Tests | What is verified |
| --- | --- | --- |
| `UrlUtilsTest` | 7 | Host normalization (protocol, trailing slash, pasted `player_api.php`, query, path prefix, invalid input), HTTP-then-HTTPS candidate order, live stream URL, encoded credentials, catch-up URL in the provider timezone, live container selection from `allowed_output_formats`. |
| `XtreamApiTest` | 8 | Real HTTP against `MockWebServer`: login parsing, `auth=0` provider message, HTTP/non-JSON errors, category order and de-duplication, live channel provider-order preservation with `num`/archive/null parsing and initials, short-EPG base64 decoding and ordering, missing archive flag default, error payload handling. |
| `EpgTest` | 3 | Base64 decoding with plain-text fallback, short-EPG timestamp/text parsing in the provider timezone and ordering, on-now/ended/progress logic. |
| `CatalogPolicyTest` | 9 | Category hiding and manual order above provider order, move/reorder edge cases, reversible hidden toggle, default/name/favourites-first/recent-first view-only sorting without reassigning numbers, favourite and recent de-duplication with the 100-entry cap, remove/clear, search over channels and visible categories with the 40-result cap, channel initials. |

## 2. Emulator instrumented tests and screenshots (`Native Android emulator QA`)

Run: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51854806227
(`connectedDebugAndroidTest` passed; 4 instrumented tests.)

| Test | Result | What is verified |
| --- | --- | --- |
| `XtreamApiInstrumentedTest.authenticateAndLoadLiveLibraryOnDevice` | passed | Real login, live categories and live channels (including `num` and archive flags) on the Android runtime against a local MockWebServer. |
| `XtreamApiInstrumentedTest.shortEpgBase64DecodesOnDevice` | passed | Short-EPG base64 decoding and archive flags on the Android runtime. |
| `MainActivitySmokeTest.launchesToResumedState` | passed | The main activity launches, composes and resumes without crashing. |
| `AddPlaylistFlowInstrumentedTest.signInWithMockXtreamProviderShowsChannels` | passed | Full UI flow on the Android runtime: onboarding → Add Playlist form → Sign In against a local Xtream MockWebServer (network, JSON parsing, Keystore password encryption, local files) → Home shows channel count and category → opening the category shows the provider channel. |

14 screenshots captured and visually reviewed (published to the `qa-screenshots` branch and
uploaded as the `cloudtv-native-screenshots` artifact): onboarding (English and Arabic), Home
(English and Arabic RTL), Live TV categories, channel list, channel grid, Search, Library
favourites, Library history, Settings, Manage Categories, Accounts and Add Playlist. QA
screenshots use debug-only intent extras (`QA_SEED`, `QA_SCREEN`, `FORCE_LOCALE`) handled in
`MainActivity` when `BuildConfig.DEBUG` is true; normal launches and release builds never show
the QA fixture.

## 3. Not verified end-to-end in CI

- A real third-party Xtream provider account (CI uses `MockWebServer` for the API contract and a
  debug-only seeded fixture for screenshots). Live stream playback, the guide sheet against a
  provider and catch-up replay are not exercised against a real provider in CI; URL building,
  EPG parsing and ordering are covered by unit tests.
- Physical Android TV devices (the app keeps the leanback launcher/banner; screenshots were
  captured on a phone profile).
- Release APK/AAB are unsigned unless the production keystore properties are supplied.

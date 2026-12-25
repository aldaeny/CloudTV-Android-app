# Native Android Test Report — CLOUDTV 3.0.0 (Xtream edition)

Status: **verified** on the `native-kotlin` branch via GitHub Actions (the project has no local
shell on the device). The verified code commit is `d864aec`; this report lives in the following
documentation-only commit.

| Workflow | Result | Run |
| --- | --- | --- |
| Native Android build and tests | **passed** (9m 52s) | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575380 |
| Native Android emulator QA | **passed** (10m 31s) | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575377 |
| Publish CLOUDTV debug APK | **passed** (4m 27s) | release https://github.com/aldaeny/CloudTV-Android-app/releases/tag/v3.0.0-debug |

An unrelated Vercel check deploys the repository's existing web mockup and is not part of the
Android app.

## Environment

- Runner: `ubuntu-latest` (GitHub-hosted), JDK Temurin 17, Gradle 8.9 wrapper
- Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01
- compileSdk / targetSdk 35, minSdk 24
- Media3/ExoPlayer 1.5.1, Play Billing 7.1.1, Cast framework 21.5.0, AppCompat 1.7.0,
  MediaRouter 1.7.0, OkHttp 4.12.0, kotlinx.serialization 1.7.3, Coil 2.7.0
- Emulator: API 34, `google_apis`, `x86_64`, `pixel_6`, KVM, headless software GPU

## 1. Build, lint and JVM tests (`Native Android build and tests`)

Run: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575380

| Check | Result |
| --- | --- |
| `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:compileDebugAndroidTestKotlin` | **passed** |
| `:app:testDebugUnitTest` | **passed — 35 tests, 0 failed (5 test classes)** |
| `:app:lintDebug` | **passed** (0 lint errors) |
| `:app:assembleDebug` | **passed** — `app-debug.apk` (artifact `CloudTV-3.0.0-debug-apk`) |
| `:app:assembleRelease` + `:app:bundleRelease` | **passed** (R8 minify + resource shrinking; unsigned unless `cloudtv.release.*` signing properties are supplied) |

Artifacts:

- Debug APK (23.3 MB): https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575380/artifacts/17867704971
- Release APK + AAB (unsigned): https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575380/artifacts/17868448224
- Test + lint reports: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575380/artifacts/17868308387

Published debug APK (debug-signed, application ID `co.cloudtv.app.debug`, installs alongside the
existing `co.cloudtv.app` Flutter app):
https://github.com/aldaeny/CloudTV-Android-app/releases/download/v3.0.0-debug/CLOUDTV-3.0.0-debug.apk

### JVM test coverage (35 tests, 5 classes, all passed)

| Test class | Tests | What is verified |
| --- | --- | --- |
| `UrlUtilsTest` | 7 | Host normalization (missing protocol, trailing slash, pasted `player_api.php`, query, path prefix, invalid input), HTTP-then-HTTPS order (HTTPS first when explicit), live/movie/episode stream URLs, URL-encoded credentials, catch-up URL formatting in the provider timezone, live container selection from `allowed_output_formats`. |
| `XtreamApiTest` | 10 | Real HTTP against `MockWebServer`: login parsing with numeric/string fields, `auth=0` provider message, HTTP 500 and non-JSON error mapping, category parsing and de-duplication, live-channel archive flags and nulls, movie parsing and container defaults, `get_vod_info` merge, `get_series_info` season/episode ordering, `get_short_epg` base64 decoding and ordering, error-payload handling. |
| `EpgTest` | 5 | Base64 decoding with plain-text fallback, short-EPG timestamp/text parsing and ordering, on-now/ended/progress logic, XMLTV parsing with timezone offsets and unsorted programmes, garbage XML returns empty. |
| `CatalogPolicyTest` | 7 | Resume rule (`>10s` and `< duration − 20s`), watched at 90%, next-episode ordering across seasons, hidden categories and Plus-gated reordering, category move persistence, search across channels/movies/series/categories with filters, hidden-category keys. |
| `BackupCodecTest` | 6 | Backup encode/decode round-trip without passwords or API keys, invalid JSON rejection, account de-duplication, preference merge modes (local / backup / merge with newest history winning), settings merge preserving local secrets, conflict detection. |

Lint fixes made during verification: moved `BackHandler` into Compose content, removed lint
complaints around Media3 opt-in usage and shutter color, and observed repository `StateFlow`s in
multi-view composition via `collectAsState()`.

## 2. Emulator instrumented tests and screenshots (`Native Android emulator QA`)

Run: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51837575377
(`connectedDebugAndroidTest` passed; 3 instrumented tests.)

| Test | Result | What is verified |
| --- | --- | --- |
| `XtreamApiInstrumentedTest.authenticateAndLoadLibraryOnDevice` | passed | Real login, category and live-channel requests on the Android runtime against a local MockWebServer. |
| `XtreamApiInstrumentedTest.shortEpgBase64DecodesOnDevice` | passed | Short-EPG base64 decoding and archive flags on the Android runtime. |
| `MainActivitySmokeTest.launchesToResumedState` | passed | The main activity launches, composes and resumes without crashing. |

Screenshots (15 captures, published to the `qa-screenshots` branch and uploaded as the
`cloudtv-native-screenshots` artifact): onboarding (English and Arabic), Home (English and
Arabic RTL), Live categories, Live list, Movies list, Movie details, Series details, Search,
Library favourites, Library history, Settings, Plus and Downloads. QA screenshots use debug-only
intent extras (`QA_SEED`, `QA_SCREEN`, `FORCE_LOCALE`) handled in `MainActivity` when
`BuildConfig.DEBUG` is true; normal launches and release builds never show the QA fixture and
production content comes only from the user's Xtream provider.

## 3. Not verified end-to-end in CI

- A real third-party Xtream provider account (CI uses `MockWebServer` for the API contract and a
  debug-only seeded fixture for screenshots). Playback, resume, watched-at-90% and auto-next
  logic is covered by pure JVM tests; real stream playback against a provider account is not
  exercised in CI.
- Google Cast playback on a physical Chromecast device (Cast framework, route button and receiver
  loading code compile and are wired to the Default Media Receiver).
- Play Billing purchases require the `cloudtv_plus_annual` product in Play Console; the local
  7-day trial fallback is offered when products cannot be loaded.
- Optional Relay, Provider Code, football API and backup-server endpoints are user-configured and
  unverified against live third-party deployments.
- Release APK/AAB are unsigned unless the production keystore properties are supplied.
- Physical Android TV devices (the app keeps the leanback launcher/banner; screenshots were
  captured on a phone profile).

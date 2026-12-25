# Native Android Test Report

Status: **verified** on the `native-kotlin` branch. The final code commit tested by both CI
workflows is `212c84b` (the commit containing this report modifies documentation only).

| Workflow | Result | Run |
| --- | --- | --- |
| Native Android build and tests | **passed** | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736 |
| Native Android emulator QA | **passed** | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178754 |

## Environment

- Runner: `ubuntu-latest` (GitHub-hosted), JDK Temurin 17, Gradle 8.9 wrapper
- Android Gradle Plugin 8.7.3, Kotlin 2.0.21
- compileSdk / targetSdk 35, minSdk 24
- Emulator for instrumented tests and screenshots: API 34, `google_apis`, `x86_64`,
  `pixel_6`, KVM, headless, software GPU; TV-mode captures use `wm density 320` to simulate the
  540dp logical height of a 1080p xhdpi Android TV, then reset density.

## 1. Build, lint and JVM tests (`Native Android build and tests`)

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:compileDebugAndroidTestKotlin` | passed | run log |
| `:app:testDebugUnitTest` | **34 tests, 34 passed, 0 failed** (6 test classes) | run log + JUnit XML reports |
| `:app:lintDebug` | **passed** (0 lint errors; non-blocking warnings such as plural candidates remain) | run log + lint report artifact |
| `:app:assembleDebug` | passed — `app-debug.apk` 23 MB | artifact `CloudTV-2.0.0-debug-apk` |
| `:app:assembleRelease` | passed — `app-release-unsigned.apk` 3.4 MB (R8 minify + resource shrinking) | artifact `CloudTV-2.0.0-release` |
| `:app:bundleRelease` | passed — `app-release.aab` 6.6 MB | artifact `CloudTV-2.0.0-release` |

Artifacts from the passed run:

- Debug APK: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736/artifacts/17861290935
- Release APK + AAB (unsigned): https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736/artifacts/17860463535
- JVM test + lint reports: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736/artifacts/17861685165

The release APK/AAB are **unsigned** because the existing production keystore is not present in
this repository. The debug APK is signed with the standard debug keystore and uses application
ID `co.cloudtv.app.debug`; no replacement production keystore was created.

### JVM test coverage (all passed)

| Test class | Tests | What was verified |
| --- | --- | --- |
| `CloudTvRepositoryTest` | 11 | Real approved CMS fixtures parse correctly (36 active channels, 20 playable, 16 unavailable); Sports 32 / News 3 / General 1 categories; CMS order preserved; inactive rows dropped; unknown fields ignored; publishable key header and verified paths; catalog cached until forced refresh; hero/settings failure tolerated; HTTP 503 → Server; disconnected socket → Offline; malformed JSON → InvalidResponse; stream URL refresh from `/functions/v1/channels`; push body is exactly `{"token":"…"}`; push failures do not throw. |
| `CatalogFiltersTest` | 10 | Category/favorite/search filters preserve CMS order; disabled channels never returned; unavailable rows visible but not playable; case-insensitive name/category search; multi-token search; Arabic orthographic folding (alef/ya/ta-marbuta/diacritics); categories derived only from the active catalog in preferred order; DTO trimming; settings URL validation. |
| `PlaybackPolicyTest` | 5 | Offline wins over other error classes; HTTP access failures → session refresh; I/O failures → connection interrupted; unknown mapping; retry bound constants. |
| `LocalStoreTest` | 3 | Favorites survive store recreation and can be removed; language/immersive/notification/token preferences persist; defaults are immersive-on with notifications off. |
| `LocaleResourcesTest` | 3 | Arabic locale applies RTL and Arabic strings; English applies LTR; formatted Arabic counts/retry strings render; 25 key user-facing strings differ between Arabic and English. |
| `HomeAndLiveUiTest` | 2 | Robolectric + Compose render of Home (hero, Watch Live, Live Now, favorites, categories, no "Announcement" text, channel click callback) and Live TV (unavailable channel disabled, playable channel click callback). |

## 2. Emulator instrumented tests (`Native Android emulator QA`)

| Test | Result | What was verified |
| --- | --- | --- |
| `CloudTvApiInstrumentedTest.debugBuildLoadsTheLiveCloudTvCatalog` | **passed** | The installed debug app reaches the live CLOUDTV API with its configured base URL/key and loads active, playable Sports channels. |
| `PlayerPlaybackInstrumentedTest.realHlsStreamPlaysSwitchesOnTheSamePlayerAndReleasesCleanly` | **passed** | Real HLS playback of the authorized CLOUDTV channel **Al Jazeera** reaches playing state with tracks present; switching to a second media item (first variant of the same authorized Al Jazeera master playlist, `/AJA/01.m3u8`) keeps the **same ExoPlayer instance** and plays the new URI; `release()` stops playback, clears media items (count 0) and leaves the player idle. |

`connectedDebugAndroidTest` finished 2 tests in 46 s with `BUILD SUCCESSFUL`. Reports:
https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178754/artifacts/17861425909

### Why the playback test uses Al Jazeera and a variant URL

A CI network probe found that the other CMS stream hosts are not reachable from GitHub-hosted
runners (details in `API_INTEGRATION_REPORT.md`, section 6):

- `stream.cloudtv.co` resolves to the private address `192.168.254.2` and times out from CI.
- `vlue.tv` returns HTTP 403 from CI.
- Al Jazeera's `getaj.net` stream returns HTTP 200 for master, variant and MPEG-TS segments.

The app itself always uses the exact `stream_url` supplied by the CMS. The instrumented test
uses the reachable real channel for the live playback proof and a second media item from the
same authorized Al Jazeera stream to exercise single-player channel switching in an environment
where only one CMS stream host is reachable. This is a test/CI network constraint; it should be
reviewed by CLOUDTV as a stream-delivery/CDN issue.

## 3. Emulator UI and screenshot QA

The QA workflow ran after the instrumented tests on the same API 34 emulator, suppressed system
education/ANR dialogs (`immersive_mode_confirmations=confirmed`,
`hide_error_dialogs=1`), installed the debug APK and captured 13 screenshots. All screenshots
were uploaded and also force-published to the `qa-screenshots` branch:

- Screenshot artifact: https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178754/artifacts/17861660782
- Screenshot branch: https://github.com/aldaeny/CloudTV-Android-app/tree/qa-screenshots (commit `b58d56b`)

| Screenshot | What it shows |
| --- | --- |
| `mobile-home-en.png` | Phone Home in English with live CMS hero, Watch Live CTA, dynamic category tiles with counts, real remote channel logos, fullscreen-immersive layout, bottom nav. |
| `mobile-live-en.png` | Phone Live TV: search field, dynamic category/favorites chips, real channel logos, LIVE badges, CMS order. |
| `mobile-sports-en.png` | Phone Sports: official stadium hero, real Sports channel list with unavailable rows marked, honest empty match-schedule card (no invented fixtures). |
| `mobile-settings-en.png` | Phone Settings: language, notifications, immersive toggle, refresh catalog, about links. |
| `mobile-player-en.png` | Phone fullscreen landscape player playing the real Al Jazeera stream (h264 decode visible in QA log); Compose controls overlay, channel name, LIVE badge, quality/live/fit/channels controls. |
| `mobile-home-ar.png` | Phone Home in Arabic: RTL layout, translated labels, Arabic-Indic counts, mirrored composition. |
| `tv-home-en.png` | TV 10-foot Home: left navigation rail, cinematic CMS hero, Live Now row with real logos, 540dp TV viewport. |
| `tv-live-en.png` | TV Live TV two-pane layout: vertical channel list in CMS order, category chips, large preview with real beIN logo, Watch Now. |
| `tv-live-focus-en.png` | D-pad key event on TV Live (focus visual on the nav rail after DPAD_DOWN); additional D-pad focus evidence is visible on the Sports, Settings and Arabic Live screenshots. |
| `tv-sports-en.png` | TV Sports: channel list with white focus border on the first row, schedule panel with honest "No fixtures listed right now" state and real playable/total counts. |
| `tv-settings-en.png` | TV Settings with white focus border on the selected English language control. |
| `tv-player-en.png` | TV fullscreen player playing Al Jazeera with vertical channel rail, white focused active row, logos, Live badge and bottom controls. |
| `tv-live-ar.png` | TV Live TV in Arabic: RTL mirrored rail/preview/list, white focus border on the first channel row, localized chips and labels. |

Visual review confirmed the screenshots are free of system dialogs and show the CLOUDTV black /
charcoal / red identity, real CMS logos and real video frames in both player screenshots.

## 4. Items not exercised (honest gaps)

- **Physical Android TV / Google TV hardware and remote:** not available in this environment.
  TV layouts and D-pad focus are verified on an emulator in TV mode (landscape, forced TV shell,
  540dp logical height) and by code/tests; no physical remote or TV device was tested.
- **Physical phones/tablets:** not available; mobile UI/player/API were verified on the API 34
  emulator and JVM/Robolectric tests.
- **Unreachable CMS stream hosts from CI:** `stream.cloudtv.co` (private DNS) and `vlue.tv`
  (HTTP 403) content could not be played on the CI emulator. The UI correctly shows buffering /
  "Still buffering" + Retry for an unreachable channel; this was observed before switching the
  playback test to Al Jazeera. Real playback succeeds for Al Jazeera.
- **DASH, VOD and DRM:** Media3 includes HLS and DASH modules and supports audio/subtitle/quality
  track menus from actual media, but the current CMS publishes HLS live streams only and no
  DASH/VOD/DRM metadata; those paths were not validated against production content.
- **Match schedule / live scores:** no CMS contract exists; Sports only verifies the empty-state
  schedule card.
- **Release signing with the existing keystore:** keystore not in repository; release APK/AAB
  built and R8-shrunk but unsigned. The published Flutter APK's debug certificate
  (SHA-256 `56d619668bed64aa9479d6ad95b6a33ab5b382d533b7cc04a69be9e3b74368b1`) was not available
  as a private key.
- **FCM end-to-end delivery:** Firebase client identifiers from the published app are wired and
  the app initializes Firebase, requests notification permission only from Settings and posts
  `{"token": …}` to `/functions/v1/push-register`. No FCM sender credentials or registered
  production certificate for this build were available, so token registration, message receipt
  and notification-tap navigation were not verified end-to-end on a device.
- **Runtime airplane-mode/network toggle on emulator:** offline classification, error mapping
  and retry bounds are covered by JVM tests; an automated emulator network-loss/restore UI test
  was not part of the suite.
- **Back/Home/tab changes during playback:** enforced in code (`BackHandler`, lifecycle
  `ON_PAUSE`/`ON_STOP` release, `DisposableEffect` release, `LaunchedEffect(selectedTab)`), and
  release/media clearing is asserted by `PlayerPlaybackInstrumentedTest`; a dedicated scripted
  emulator navigation test across Back/Home/tab was not automated.
- **Lint warnings:** no lint errors; non-blocking warnings (for example plural candidate
  suggestions and deprecated platform bar-color setters) remain and are listed in the lint
  report artifact.

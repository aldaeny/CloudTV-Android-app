# CLOUDTV native Android — test and build report 4.0.0

Branch: `premium-cloudtv` · App version: `4.0.0` (versionCode 40, debug `co.cloudtv.app.debug`)
Verified app commit: `6915dd4` (final code; only docs/workflow text changed afterwards).

All builds and tests ran on GitHub Actions (no local shell available):

| Workflow | Result | Link | What ran |
| --- | --- | --- | --- |
| Native Android build and tests | **Success** (8m 13s) | <https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51870654549> | Live CLOUDTV API contract check, compile app + unit + instrumented test sources, **38/38 JVM unit tests**, `lintDebug`, `assembleDebug`, `assembleRelease`, `bundleRelease` |
| Native Android emulator QA | **Success** (9m 25s) | <https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51870654470> | API 34 Pixel 6 emulator: build debug + test APKs, **24/24 instrumented tests**, 10 QA screenshots captured and published to `qa-screenshots` |

Build artifacts from run 51870654549: `CloudTV-4.0.0-debug-apk`, `CloudTV-4.0.0-release`
(APK/AAB, unsigned unless `cloudtv.release.*` properties are supplied), `native-android-reports`
(test results, lint HTML/TXT, live API check output). Emulator artifacts from run 51870654470:
`cloudtv-native-screenshots`, `cloudtv-emulator-test-reports`.

Debug APK release: <https://github.com/aldaeny/CloudTV-Android-app/releases/download/v4.0.0-debug/CLOUDTV-4.0.0-debug.apk>
(stable debug keystore, package `co.cloudtv.app.debug`; copied to `/scratchpad/CLOUDTV-4.0.0-debug.apk`).

## JVM unit tests — 38 passed

| Suite | Tests | Coverage |
| --- | --- | --- |
| `data/ModelsTest` | 8 | CMS channel DTO mapping/trimming, inactive filtering/unavailable streams, CMS ordering preserved, category grouping/counts/artwork/initials, search by name/category, hero/site-settings mapping, empty catalog |
| `data/QualityTest` | 3 | HD/FHD/4K tokens parsed from channel names, no badge when absent |
| `data/CloudTvApiTest` | 5 | Verified endpoint paths, `apikey` header, channels/hero/site_settings parsing, push-register POST body, HTTP error code mapping, malformed JSON |
| `data/CloudTvRepositoryTest` | 10 | Stable CMS sort order, offline/server/invalid error mapping, cache preserved on failed refresh, refreshChannel URL update/failure, playable category queue order, push registration result, QA fixture mode |
| `player/PlayerLogicTest` | 10 | Resolution labels, frame-rate/bitrate/codec formatting without fabrication, stream kind inference, Fit mode cycle, queue previous/next boundaries, VideoInfo facts, UI queue flags, bounded automatic retry gate |
| `util/LayoutTest` | 2 | Responsive grid column thresholds (2/3/4) and locale count formatting |

## Instrumented tests (API 34 emulator) — 24 passed

| Suite | Tests | Coverage |
| --- | --- | --- |
| `LiveExperienceTest` | 7 | Startup + CLOUDTV branding + real QA counts + category navigation; category detail preview, search filter, monogram logo fallback, quality/Unavailable badges, selected-channel update, favorite toggle; search + favorites tab removal flow; settings sections + in-app language switch to Arabic RTL; Arabic locale RTL Live screen; TV mode landscape layout; refresh catalog outcome |
| `PlayerUiTest` | 16 | Portrait player top badge from measured facts + center/bottom controls; play/pause; Tracks panel real audio/subtitle tracks + Off + empty-track message; Fit panel; Info panel measured facts + *Not reported*; error state Retry/Close; buffering/reconnecting; Lock hides controls and visible unlock; lock button; hidden controls; landscape overlay tag; offline error UI; loading branding; TV Live screen autofocus on first category |
| `PlayerPlaybackTest` | 1 | Real HLS playback on the emulator (public Al Jazeera test stream via the debug QA fixture), channel switch within the category via remote key, one ExoPlayer session reused, player released on leaving (active player count 0, probe state `released`) |

### Requirement coverage highlights

- **Startup / navigation** — `liveScreenShowsBrandRealCountsAndOpensCategoryDetail`.
- **Categories / channels / CMS ordering** — unit `ModelsTest`, `CloudTvRepositoryTest`; instrumented live and category tests.
- **Search / favorites** — unit search tests; instrumented search + favorites flow.
- **Arabic / English and RTL** — both locales in strings; `arabicLocaleRendersLocalizedLiveScreenRtl` and settings language-switch test assert RTL configuration.
- **Player playback / play-pause / prev-next / Fit / Tracks / Info / Lock / switch / back / single session / release** — `PlayerPlaybackTest` (real stream, switch, single session, release) plus `PlayerUiTest` (all panels/controls/lock/error/buffering/landscape).
- **Layouts** — phone portrait 1080×2400 screenshots, landscape player 2400×1080, forced TV landscape screenshot with red D-pad focus ring and autofocus test, Compose fixed-size landscape overlay test; responsive columns tested in `LayoutTest`.
- **Network / error / empty / missing images** — repository error mapping tests, offline error UI test, category search-empty state exercised, monogram fallback asserted when CMS/index has no logo, refresh failure handled in UI.
- **Live API contract** — `.github/scripts/verify-cloudtv-api.sh` runs on every push (GET endpoints + CORS OPTIONS probe) and passed in the build run.

## Visual QA

Ten screenshots were captured and visually reviewed in two passes (details and final
comparison in [`DESIGN_QA_REPORT.md`](DESIGN_QA_REPORT.md)):

`live-en`, `category-en`, `search-en`, `favorites-en`, `settings-en`, `live-ar`,
`category-ar`, `player-en`, `player-landscape-en`, `live-tv-en` —
<https://github.com/aldaeny/CloudTV-Android-app/tree/qa-screenshots/screenshots>
and local copies in `/scratchpad/qa-final/`.

Issues caught visually and fixed: TV/landscape header consuming the screen and stale
configuration width (replaced with measured `BoxWithConstraints` sizing and compact landscape
headers), category card watermark clutter over the LiveTv glyph, preview tile touching the title
text, and missing TV focus ring (fixed by an explicit single focusable card interaction and
item/selection focus retry; final `live-tv-en.png` shows the red focus border on Sports).

## Issues found and fixed during verification

- Compile: Media3 `Format.sampleMimeType`, missing theme-colour imports, notification on/off
  strings, missing Compose test member imports, pane width `Dp` conversion, `focusable` call.
- Lint (`abortOnError = true`): replaced restricted `dispatchKeyEvent` override with `onKeyDown`
  for remote/media keys and opted into Media3 `UnstableApi` at file level for player files.
- Unit tests: `runBlocking` expression return types, category initials expectation, 29.97 fps
  rounding threshold (kept 29.97 exact instead of rounding to 30).
- Instrumented tests: Arabic-Indic numeral expectation, forced-locale extra fighting the in-app
  language switch (test now launches without the debug locale extra for that case), TV layout
  columns from real window constraints, and TV initial focus via an explicit focus target with
  a dedicated Compose autofocus test.

## Build and environment notes

- Gradle 8.9 wrapper, AGP 8.7.3, Kotlin 2.0.21, compileSdk/targetSdk 35, minSdk 24, JDK 17.
- Dependencies pinned in `gradle/libs.versions.toml`; no new frameworks beyond the existing
  Compose/Media3/OkHttp/serialization/Coil stack plus Firebase BoM 33.7.0 (messaging) restored
  from the original CLOUDTV app.
- Stable debug signing: checked-in `native-android/debug.keystore` (`androiddebugkey`) used by
  the debug build type; release builds are unsigned unless `cloudtv.release.*` Gradle properties
  are supplied. Production signing identity was not changed.

## Known limitations not covered by automated tests

- A physical Android TV / Google TV device or TV system image was not available; TV layout was
  verified in forced-TV landscape mode on the API 34 phone emulator plus the Compose autofocus
  test and visible focus-ring screenshot.
- Push notification delivery end-to-end requires Google Play services and the existing Firebase
  project; the opt-in UI, FCM initialisation and `POST /functions/v1/push-register` contract are
  implemented and unit-tested against a mock server, but no live push message was sent.
- Production CMS stream hosts have known network reachability caveats from some networks;
  emulator playback verification uses the public Al Jazeera HLS test stream in the debug QA
  fixture, while normal launches play the CMS `stream_url` values unchanged.
- Release APK/AAB are produced but unsigned (no production signing key was created or changed).

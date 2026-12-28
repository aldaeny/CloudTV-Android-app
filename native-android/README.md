# CLOUDTV — Native Android (Premium TV Experience 4.0.0) — LEGACY

> Legacy v4.1.0 project, superseded by the canonical `Cloudtv/` project (v5.x). The debug
> `.debug` applicationId suffix was removed in the identity audit so both projects share
> `co.cloudtv.app`; its CI workflows now run only on the `native-kotlin` branch.

Native Android player for **CLOUDTV** (Kotlin, Jetpack Compose, Media3/ExoPlayer), rebuilt on
the isolated development branch `premium-cloudtv` as a premium live-TV experience that matches
the supplied reference screens while keeping the existing CLOUDTV identity and CMS backend.

## Identity (non-negotiable)

| Item | Value |
| --- | --- |
| App name | `CLOUDTV` |
| Application ID | `co.cloudtv.app` (all variants — the debug suffix was removed) |
| Official website | <https://cloudtv.co> |
| Official logo | Owner-supplied CLOUDTV mark (`app/src/main/res/drawable-nodpi/ic_cloudtv_mark.png`, taken from the existing app at commit `835b94e`, drawn as-is) |
| Launcher icons | Generated at build time from the owner mark on black, matching the supplied app icon; never redrawn or recoloured |
| Official project | <https://lovable.dev/projects/d63430d9-a897-44f2-86fb-15ad8a414f16> |
| Reference app | <https://apps.apple.com/app/id6812942294> |
| Brand colours | `#E50914` red, `#08090B` black, `#121418` surface, white typography |

The previous native state (native-kotlin branch, Xtream live-TV build 3.1.1) is preserved on
`native-kotlin`; `main` (existing Flutter/Replit/CMS app) is untouched. No production signing
identity, backend, DNS, hosting, website or database was changed.

## What this app is

A Live TV–only CLOUDTV experience rebuilt on the four supplied reference screenshots.
**No Xtream Codes, no M3U import, no playlist management, no subscription system**. The content
source is the fixed 17-channel CLOUDTV dataset (`data/BuiltInCatalog.kt`) supplied by the owner:
8 beIN SPORTS channels, 2 LaLiga, 2 Starzplay Sports, 3 Thamanyah, 1 AD SPORT and Al Jazeera,
each streaming HLS. Every channel count shown is real; no logos or artwork are invented
(see the asset note below).

### Screens and behaviour

- **Category screen (reference 01)** — burgundy wash over black, quick-play button, *Live
  Channels* heading with the real 17-channel count, the ⋯ menu, the category-name search field,
  three pill shortcuts (Favorites, Settings, Refresh) and a two-column grid of dark purple
  category tiles with real counts. The reference's EPG/movie pills are replaced with
  Live-TV actions (the reference geometry is preserved).
- **Channel screen (reference 02)** — rounded 16:9 **embedded live player** for the selected
  channel, favorite heart, channel name, fullscreen button and next-channel chevron, the
  search field, and a two-column grid of purple channel tiles (logo on one side, name and
  its "no info available" metadata line on the other; the supplied dataset carries no logos
  or metadata, so honest placeholders are used). Selecting a tile plays it in the embedded
  player and keeps the grid visible; the fullscreen button opens the premium player.
- **Search** — searches the fixed lineup by name or category, shows result count, and
  favorite toggles.
- **Favorites** — persisted locally, resolved in dataset order.
- **Settings** — Appearance (Dark / Light / System, English / العربية with RTL recreate),
  Playback (quality badges), Notifications (FCM opt-in + Android 13 permission flow), Content
  (reload of the fixed lineup), About (version, cloudtv.co, support URL, disclaimer).
- **Premium player** (`PlayerActivity`, single ExoPlayer session):
  - Landscape (reference 03): black stage with the video letterboxed at its original aspect
    ratio; centered channel name with the *measured* technical badge underneath
    (`LIVE • <resolution> • <fps>` built only from Media3 values, "Not reported" when a stream
    does not expose them); circular close button; Previous / large white Play-Pause / Next;
    a wide rounded floating bottom panel with Tracks / Fit / Info / Lock; a side rotate control.
  - Portrait: top black bar with close, channel name and measured badge; center Previous /
    Play-Pause / Next; bottom Tracks, Fit, Info and Lock controls.
  - **Clean playback (reference 04)** — controls hide after 4.5s of inactivity, black
    background, no decorative frame, one tap recovers the controls.
  - **Tracks**: real audio/subtitle tracks reported by the stream (`TrackSelectionOverride`);
    honest message when the stream reports none.
  - **Fit**: Fit (original aspect, letterbox), Fill (crop), Stretch (fill screen).
  - **Info**: channel, category, position in the category queue, resolution, frame rate,
    bitrate, video/audio codec and stream type (HLS/DASH/Direct), taken from Media3 track
    metadata; missing facts show *Not reported* instead of invented values.
  - **Lock**: hides controls and blocks accidental touches; *Tap to unlock* (or Back) unlocks.
  - **Previous / Next**: switches within the same category's playable dataset order; remote
    channel keys and media play/pause keys work as well.
  - **Lifecycle**: one ExoPlayer instance; previous stream stopped before the next starts; one
    automatic retry on error then manual Retry; released on `onStop`; no PiP, no background
    playback service. Immersive full-screen, D-pad focus rings, RTL-aware layout.
- **Android TV / Google TV** — leanback launcher entry, 320×180 banner generated from the
  official mark, landscape orientation, 10-foot grid columns, automatic first-item focus,
  visible D-pad focus ring, focus restoration after the player, remote channel switching.
- **Push notifications** — Firebase client identifiers preserved from the published
  `co.cloudtv.app` app; opt-in token registration; tapping a notification opens the channel
  in the player (channel ids are the dataset ids, `ch1`…`ch16`, `aljazeera`).
- **Arabic / English** — default English; complete Arabic strings with RTL layout applied to
  activity contexts (`LocaleManager`), verified in tests and screenshots.

The previous CLOUDTV CMS integration (`data/CloudTvApi.kt`) is kept only for the push
registration endpoint; the catalog itself no longer comes from the network.

## Architecture

```
native-android/app/src/main/java/co/cloudtv/app/
  CloudTvApp.kt / AppContainer.kt      Application, OkHttp, Coil image cache, Firebase init
  MainActivity.kt                      Edge-to-edge host, locale, TV detection, QA debug extras
  data/Models.kt                       Verified CMS DTOs + domain Catalog/Channel/Category
  data/CloudTvApi.kt                   OkHttp CMS client (apikey header, no body logging)
  data/CloudTvRepository.kt            Single in-memory catalog source, state machine, refresh
  data/LocalStore.kt                   Favorites, language, theme, quality badges, notifications
  data/Quality.kt                      Truthful HD/FHD/4K badge parsing from CMS names
  data/QaFixture.kt                    Debug-only QA fixture (never used in normal launches)
  player/PlayerInfo.kt                 Pure player logic: FitMode, stream facts, queue, RetryGate
  player/PlayerActivity.kt             Single ExoPlayer session, lifecycle, keys, intent handling
  player/PlayerScreen.kt               Player Compose UI (controls, Tracks/Fit/Info/Lock panels)
  push/PushManager.kt                  Opt-in FCM token registration
  push/CloudTvMessagingService.kt      FCM message -> notification -> open channel
  ui/AppViewModel.kt                   StateFlow UI state over repository + LocalStore
  ui/Root.kt                           Bottom tabs (Live, Search, Favorites, Settings), stack
  ui/LiveScreen.kt / CategoryScreen.kt / SearchScreen.kt / FavoritesScreen.kt / SettingsScreen.kt
  ui/Components.kt / theme/Theme.kt    Brand mark, cards, badges, fields, CLOUDTV theme
  util/LocaleManager.kt                Locale/RTL wrap, grid column policy, count formatting
```

Data flow: `CloudTvApi` → `CloudTvRepository` (in-memory cache + `CatalogState`:
`Loading / Ready(catalog, refreshing, error) / Error`) → `AppViewModel` (`AppUiState`) → Compose
screens. Favorites/preferences persist locally in SharedPreferences (`cloudtv_prefs`) and are
never uploaded. Rotations/locale changes reuse the in-memory catalog. Errors map to honest
offline / server / invalid-response states with retry.

## Build configuration

Gradle 8.9 wrapper, AGP 8.7.3, Kotlin 2.0.21, compileSdk/targetSdk 35, minSdk 24, JDK 17.
Dependencies: Compose BOM 2024.12.01, Media3 1.5.1 (ExoPlayer + HLS + DASH + UI), OkHttp 4.12.0,
kotlinx.serialization 1.7.3, Coil 2.7.0, Firebase BoM 33.7.0 (messaging). No Retrofit/Cast/Billing.

Configurable build values (Gradle property / environment variable / default):

| Gradle property | Env | Default |
| --- | --- | --- |
| `cloudtv.apiBaseUrl` | `CLOUDTV_API_BASE_URL` | existing CLOUDTV gateway `https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/` |
| `cloudtv.publishableKey` | `CLOUDTV_PUBLISHABLE_KEY` | existing public publishable Supabase key |
| `cloudtv.firebase.*` | `CLOUDTV_FIREBASE_*` | existing public Firebase client identifiers |
| `cloudtv.release.storeFile` etc. | — | optional release signing (release stays unsigned if unset) |

Debug builds use the checked-in stable debug keystore (`native-android/debug.keystore`, alias
`androiddebugkey`) so every published debug APK updates over the previous debug build. If an
older CLOUDTV debug build signed with a different ephemeral debug key (2.0.0/3.0.0/3.1.0) is
installed, uninstall it once before installing 4.0.0.

```bash
cd native-android
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:connectedDebugAndroidTest   # requires a device/emulator
./gradlew :app:assembleRelease :app:bundleRelease
```

## Verification, CI and deliverables

- Branch `premium-cloudtv` (commit history isolated from `main` and `native-kotlin`).
- Workflows (updated for this branch): `.github/workflows/build-native-android.yml`
  (live API contract check, compile, unit tests, lint, debug/release builds),
  `.github/workflows/qa-emulator.yml` + `.github/scripts/qa-emulator.sh` (instrumented tests
  and screenshots, published to the `qa-screenshots` branch), and
  `.github/workflows/publish-debug-apk.yml` (stable-signed debug APK + GitHub prerelease).
- Debug APK release: <https://github.com/aldaeny/CloudTV-Android-app/releases/download/v4.0.0-debug/CLOUDTV-4.0.0-debug.apk>
  (also copied to `/scratchpad/CLOUDTV-4.0.0-debug.apk` in the workspace).
- Verified CI runs for commit `6915dd4`: build and tests
  <https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51870654549> (38/38 unit tests,
  lint, debug/release builds, live API check) and emulator QA
  <https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51870654470> (24/24 instrumented
  tests, 10 screenshots).
- Reports: [`docs/API_INTEGRATION_REPORT.md`](docs/API_INTEGRATION_REPORT.md),
  [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md), [`docs/DESIGN_QA_REPORT.md`](docs/DESIGN_QA_REPORT.md).
- Screenshots are published in the `qa-screenshots` branch under `screenshots/`:
  `live-en.png` (main live TV + category grid), `category-en.png` (category detail + channel
  grid), `search-en.png`, `favorites-en.png`, `settings-en.png`, `live-ar.png`,
  `category-ar.png` (Arabic RTL), `player-en.png` (portrait player controls + measured badge),
  `player-landscape-en.png`, `live-tv-en.png` (forced TV layout, landscape).

### Debug QA extras (ignored in release and normal launches)

`co.cloudtv.app.extra.QA_SEED=true` seeds a debug-only fixture catalog (6 channels across
Sports/News/General; the playable fixture uses the public Al Jazeera HLS test stream proven in
the emulator) and favorites `Sports One HD`, `Al Jazeera HD`. `QA_SCREEN` accepts `live`,
`category`, `category-news`, `search`, `favorites`, `settings`, `player`, `player-landscape`.
`FORCE_LOCALE=en|ar` switches locale for screenshots; `FORCE_TV=true` forces the TV layout and
landscape orientation on a phone emulator; `OPEN_CHANNEL_ID=<id>` opens a channel (used by push
notifications).

## Known limitations

- EPG and Replay are not offered: the verified CLOUDTV CMS exposes no EPG/catch-up endpoints,
  and the rule is not to invent content. Favorites is the only extra shortcut shown.
- Category preview is an artwork/logo preview card (not a second live decoder) so there is
  exactly one active playback session at a time, as required by the player lifecycle rules.
- Channel "quality" badges on grids are parsed from CMS channel names (HD/FHD/4K tokens) because
  the CMS channel row has no quality column; the player shows measured decoder facts only.
- Android TV / Google TV layout was verified in forced-TV landscape mode on the API 34 phone
  emulator (landscape orientation, compact TV header, measured 4-column grid, red D-pad focus
  ring on the auto-focused first category) plus a Compose autofocus test; no physical Android TV
  or TV emulator image was available in CI.
- Several CLOUDTV CMS stream hosts are only reachable from some networks (documented in the API
  report); playback in the emulator was verified with the public Al Jazeera HLS stream used as
  the QA fixture, while normal launches always use the CMS-provided stream URLs.
- Release APK/AAB are produced but unsigned unless `cloudtv.release.*` signing properties are
  supplied; the production signing keystore was not created or modified.
- Push token registration depends on Google Play services and the existing Firebase project; if
  unavailable, the Settings toggle reports notifications as unavailable instead of failing.

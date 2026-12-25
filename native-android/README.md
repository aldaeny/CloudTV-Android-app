# CLOUDTV for Android — native Xtream IPTV player & library

This directory is the isolated native Android module on the `native-kotlin` branch. It is a
complete rewrite of the previous CLOUDTV catalog app into a Stream House–style **Xtream IPTV
player and library**: the app ships no channels itself, and every channel, movie, series and
programme comes from the Xtream playlist the user adds.

The existing Flutter app (`co.cloudtv.app`, published APK, version code 2, version name 0.1.0),
its Replit/Capacitor sources, the original GitHub workflow `build-apk.yml` and the production
CLOUDTV backend on `main` are untouched.

- **Stack:** Kotlin 2.0.21, Jetpack Compose Material 3, Media3/ExoPlayer 1.5.1, OkHttp,
  kotlinx.serialization, Coil, Play Billing 7.1.1.
- **SDK:** compileSdk/targetSdk 35, minSdk 24, JDK 17, AGP 8.7.3, Gradle 8.9.
- **Identity:** namespace/applicationId `co.cloudtv.app`, debug suffix `.debug`
  (`co.cloudtv.app.debug`, installs alongside the Flutter app), versionCode 30, versionName
  `3.0.0` (`3.0.0-debug`). Release signing uses the existing optional `cloudtv.release.*` Gradle
  properties; without the production keystore the release APK/AAB stays unsigned.
- **Branding:** dark, cinematic design with warm orange `#F58A2E`, dark house/screen with an
  orange play triangle as the generated launcher icon, and a generated Android TV banner.

## Implemented features

### Onboarding and playlists
- Onboarding with four feature cards, **Add Playlist** and a no-content disclaimer.
- Multi-account playlists: add, switch, refresh, remove. Passwords are encrypted with an
  AES-256-GCM key in the **Android Keystore** (`SecureStore`); passwords are never written to
  JSON files, backups or logs.
- Address normalization accepts hosts without a protocol, strips trailing slashes and a pasted
  `/player_api.php`, and tries `http` then `https` (explicit `https` is tried first). Flexible
  parsing accepts numbers, strings and nulls for the same Xtream field.
- `auth=0` shows the provider's message. Network, timeout, HTTP and non-JSON errors are shown
  with a clear message and **Retry**.
- Library cache is stored per account as JSON. The app shows the cache immediately and refreshes
  in the background when it is older than 6 hours (skipped when Battery saver is on; manual
  pull-to-refresh always works).

### Xtream API
- Login/profile: `GET {server}/player_api.php?username={u}&password={p}` reading `user_info`
  (`auth`, `status`, `exp_date`, `max_connections`, `allowed_output_formats`, `message`) and
  `server_info` (`url`, `port`, `timezone`, `https_port`).
- Actions: `get_live_categories`, `get_vod_categories`, `get_series_categories`,
  `get_live_streams`, `get_vod_streams`, `get_series`, `get_vod_info&vod_id`,
  `get_series_info&series_id`, `get_short_epg&stream_id&limit=12`.
- Stream URLs:
  - Live: `{server}/live/{user}/{pass}/{stream_id}.m3u8` (or `.ts` according to the provider's
    `allowed_output_formats`; `m3u8` preferred when offered).
  - Movie: `{server}/movie/{user}/{pass}/{id}.{container_extension}`.
  - Episode: `{server}/series/{user}/{pass}/{episode_id}.{container_extension}`.
  - Catch-up: `{server}/timeshift/{user}/{pass}/{minutes}/{YYYY-MM-DD:HH-mm}/{stream_id}.ts`
    using the programme's duration, its start time converted to the provider timezone, and the
    channel's archive flag.

### Home
- Account expiry banner when expired or expiring within 7 days.
- Loading, error (with Retry) and empty states; pull-to-refresh.
- **Continue Watching** cards with progress bar and remaining time.
- **Quick access** cards for Live, Movies and Series with real counts.
- **Recently Added Movies** and **Recently Added Series**.
- Provider disclaimer; account menu with switch playlist, refresh, add playlist, Plus and
  manage playlists; optional Football entry only when the football service is configured.

### Browse
- Category grid with real item counts and category management.
- Category management hides categories for browsing; manual category reordering is a Plus
  feature.
- Item lists with local search and three title layouts (**wide rows**, **2-column compact
  cards**, **poster grid**) and two live channel layouts (**list**, **grid**).
- Search across channels, movies, series and category names, instant as you type, with
  All/Live/Movies/Series filters, per-section counts and matching category links.

### Library
- Favourites poster grid (live, movies, series).
- History rows with progress, relative time, per-item delete and clear-all. Episode history is
  kept as one entry per series.

### Details
- **Movies:** poster/backdrop, rating, genre, year, runtime, plot, cast, director, Play/Resume,
  favourite, trailer, download (Plus).
- **Series:** seasons selector, episodes with thumbnails, progress and watched state, play
  next / resume button, mark watched/unwatched, download (Plus).

### Player (Media3/ExoPlayer)
- Fullscreen native player with custom controls, clear close button, buffering and error states
  with Retry.
- Audio and subtitle track selection (or Off for subtitles).
- Resume only when the saved position is **after 10s and before duration − 20s**.
- Progress saved every 5 seconds and on pause/close/end; **watched at 90%**, which removes the
  item from Continue Watching.
- Auto-play next episode for series when enabled in Settings, with a manual Next button too.
- Picture-in-Picture (Android 8+), **Google Cast** (Cast framework with the Default Media
  Receiver, receiver app ID overridable via `cloudtv.cast.receiverAppId`) and background audio
  through a `mediaPlayback` foreground service with notification play/pause/close actions.
- Live TV guide: short EPG with base64 title/description decoding, ordered programmes, progress
  bar, **ON NOW** badge, and **Watch Replay** for ended programmes when the channel supports
  catch-up. Optional XMLTV URL parser with a 30-minute local archive is used as a fallback.

### Multi-view (Plus)
- 2×2 live multi-view; one tile plays audio at a time (tap a tile to move audio).
- Limited by the playlist's `max_connections` (1 connection shows an explanation).
- Uses real live stream URLs and channel picker with favourites first.

### Downloads (Plus)
- Download queue for movies and episodes with progress, pause, resume, retry and delete.
- The queue index (including credential-bearing stream URLs) is stored encrypted; media files
  live in app-private storage.
- Completed downloads remain playable after Plus ends; only new downloads require Plus.

### CLOUDTV Plus
- Free basics; Plus unlocks category ordering, multi-view, TMDB/MDBList metadata, offline
  downloads, PiP/background audio and backup/restore.
- Play Billing annual subscription product `cloudtv_plus_annual` ($8.99/year, overridable via
  `cloudtv.plus.productId` / `CLOUDTV_PLUS_PRODUCT_ID`), purchase acknowledgement and restore.
  When Play products cannot be loaded, the screen offers a local 7-day trial fallback stored on
  the device.

### Settings, security, localization
- Accounts, layout pickers with previews, channel layout, theme (System/Dark/Light), poster
  titles and text shadow toggles, category management, feature toggles (extra metadata,
  EPG/catch-up, battery saver), autoplay next episode, background audio, PiP, PIN lock.
- PIN lock: 4-digit PIN stored encrypted, set/change/remove, and lock when returning from
  background.
- English by default and full Arabic translation (`values-ar`) with RTL layout; language switch
  recreates the activity with the saved locale.
- Privacy: no cloud account; playlists, cache, favourites, history, category preferences and
  settings are stored locally. About/privacy/disclaimer text is in Settings.

### Optional services (hidden until configured)
- **Provider Code:** optional profile lookup by code (only the code is sent — never username or
  password), shows provider name/host/message/Plus hint and can prefill the Add Playlist host.
- **Relay:** direct playback is always tried first. Relay routing is enabled per playlist only
  after explicit consent explaining that the provider URL and stream credentials are shared;
  disabling it for a playlist does not cancel any Relay subscription. Relay URL and manual code
  are configured in Settings.
- **Football:** configurable API-Football–compatible base URL, key, league ID and season. Shows
  today's matches with All/Live/Upcoming/Finished filters, match detail dialog, standings and a
  disclaimer. The section/tab is hidden while unconfigured.
- **Extra metadata:** optional TMDB key (search + details + credits) and MDBList key for an
  extra score; failures fall back silently to the Xtream metadata.

### Backup & restore
- Export/import of accounts **without credentials**, favourites, history, watched episodes,
  hidden/ordered categories and UI settings (no passwords, PINs or API keys).
- Local JSON export to the app's backup directory and import through the system file picker;
  optional backup server URL/key for upload and remote restore.
- Conflict resolution dialog: keep local, use backup, or merge (favourites union, newest history
  wins, watched/hidden union, local category order wins).

## Android adaptations of the iOS-oriented brief

| Brief (iOS) | Android implementation |
| --- | --- |
| Keychain | AES-256-GCM key in Android Keystore |
| StoreKit 2 | Play Billing 7 (annual subscription) with local trial fallback |
| AirPlay / PiP | Android PiP (8+) and Google Cast (Default Media Receiver) |
| iCloud backup | Local JSON export/import + configurable backup server |
| RTL Arabic | `values-ar` + locale-wrapped Activity context |

## Project layout

```
native-android/app/src/main/java/co/cloudtv/app/
  AppContainer.kt, CloudTvApp.kt, MainActivity.kt
  data/      Models, UrlUtils, XtreamApi, Epg, SecureStore, AppStore,
             AppRepository, DownloadManager, CatalogPolicy, Backup,
             OptionalServices, PlaybackItem
  billing/   BillingManager
  player/    PlayerActivity, MultiViewActivity, BackgroundPlaybackService
  ui/        AppViewModel, Root, OnboardingScreen, HomeScreen, CatalogScreens,
             LibraryScreens, DetailsScreens, SettingsScreen, FootballScreen,
             Components, ItemCards, PlaybackLauncher, theme
  util/      Formatters, LocaleManager
```

## Build and test

Builds run in GitHub Actions (`.github/workflows/build-native-android.yml`) because the app is
developed on-device:

- `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:compileDebugAndroidTestKotlin`
- `:app:testDebugUnitTest` (URLs, Xtream parsing, EPG/XMLTV, resume/watched/search policy, backup)
- `:app:lintDebug`
- `:app:assembleDebug`, `:app:assembleRelease`, `:app:bundleRelease`

Emulator QA (`.github/workflows/qa-emulator.yml`) runs the instrumented tests (Xtream HTTP stack
against a local MockWebServer, short-EPG base64 decoding, MainActivity launch smoke test) and
captures onboarding, Home, Live, Movies, Details, Search, Library, Settings, Plus, Downloads and
Arabic RTL screenshots. QA screenshots use debug-only intent extras (`QA_SEED`, `QA_SCREEN`,
`FORCE_LOCALE`) handled by `MainActivity` when `BuildConfig.DEBUG` is true; **normal launches and
release builds never show the QA fixture** and production content comes only from the user's
Xtream provider.

Release signing is optional:

```
./gradlew :app:assembleRelease -Pcloudtv.release.storeFile=... -Pcloudtv.release.storePassword=... \
  -Pcloudtv.release.keyAlias=... -Pcloudtv.release.keyPassword=...
```

Optional service defaults can be set with Gradle properties/environment variables:
`cloudtv.plus.productId`, `cloudtv.backup.url`, `cloudtv.providerCode.url`, `cloudtv.relay.url`,
`cloudtv.football.url`, `cloudtv.cast.receiverAppId` (all empty by default so the corresponding
UI stays hidden; Cast defaults to Google's public Default Media Receiver `CC1AD845`).

See [docs/API_INTEGRATION_REPORT.md](docs/API_INTEGRATION_REPORT.md) and
[docs/TEST_REPORT.md](docs/TEST_REPORT.md) for the API contract and verified test results.

## Download

Debug APK (debug-signed, `co.cloudtv.app.debug`, installs alongside the existing Flutter app):
https://github.com/aldaeny/CloudTV-Android-app/releases/download/v3.0.0-debug/CLOUDTV-3.0.0-debug.apk

The app ships no content. On first launch, add your Xtream playlist (provider address, username
and password) to load live channels, movies and series from your provider.

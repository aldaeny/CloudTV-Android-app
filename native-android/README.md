# CLOUDTV for Android — Live TV (Stream House-style redesign)

This directory is the isolated native Android module on the `native-kotlin` branch. Version 3.1.1
is a **live TV only** app redesigned to match the Stream House internal interface and channel
organisation: no movies, no series, no subscriptions, no downloads and no external casting. The
app ships no channels; every channel, category and programme comes from the Xtream account the
user signs in with.

The existing Flutter app (`co.cloudtv.app`, published APK, version code 2, version name 0.1.0),
its Replit/Capacitor sources, the original `build-apk.yml` workflow and the production CLOUDTV
backend on `main` are untouched.

- **Stack:** Kotlin 2.0.21, Jetpack Compose Material 3, Media3/ExoPlayer 1.5.1, OkHttp,
  kotlinx.serialization, Coil.
- **SDK:** compileSdk/targetSdk 35, minSdk 24, JDK 17, AGP 8.7.3, Gradle 8.9.
- **Identity:** namespace/applicationId `co.cloudtv.app`, debug suffix `.debug`
  (`co.cloudtv.app.debug`, installs alongside the Flutter app), versionCode 32, versionName
  `3.1.1`. Debug builds are signed with the stable debug keystore checked into
  `native-android/debug.keystore` (alias `androiddebugkey`) so every published debug APK has the
  same signature and future builds install as updates. Older debug builds signed with a different
  ephemeral GitHub debug key must be uninstalled once before installing 3.1.1. Release signing
  uses the optional `cloudtv.release.*` Gradle properties; without the production keystore the
  release APK/AAB stays unsigned.
- **Design system:** dark by default with System / Dark / Light option, accent `#F58A2E`,
  grouped surfaces (black / `#1C1C1E` dark, `#F2F2F7` / white light), 20dp screen padding, 10dp
  channel card spacing, 16–18dp card corners, capsule tags, SF-Symbol-style Material icons,
  bottom tabs Home / Search / Library / Settings. All strings are in English and Arabic with RTL.

## Screens and behaviour

### Onboarding and Add Playlist
- Onboarding: `play` badge in an 84×84 accent tinted tile, "Your library. Your rules." headline,
  four feature rows (Bring your own account, A guide that feels like yours, Guide and replays,
  Private by design), bottom bar with **Add Playlist** and "No channels or content are included."
- Add Playlist: full-screen sheet-style form with Cancel and Sign In (progress while connecting),
  grouped Account form (Account name, Server URL, Username, Password), orange error banner,
  helpful footnote. Login is validated against the Xtream API before saving.
- Address normalization accepts hosts without protocol, strips trailing slashes and a pasted
  `/player_api.php`, and tries `http` then `https` (explicit `https` first). `auth=0` shows the
  provider message. Passwords are stored encrypted with AES-256-GCM in the Android Keystore.

### Home
The redesigned Home follows the reference banner: a maroon header with a search shortcut, the
**CLOUDTV** wordmark + red play badge, a menu button (accounts with checkmarks, Refresh Library,
Add Playlist) and the live channel count on the end side. Below it:
1. Account banner when the account expires within 7 days, is expired, or has a non-Active status.
2. Loading state ("Connecting to {name}…") and error state ("Couldn't load your library" + Try Again).
3. **Hero carousel** of the provider's first channels (auto-advancing, swipeable): drawn artwork
   with a coloured centre stripe, large player silhouettes at the edges and two figures on the
   stripe, a `…` button that opens Live TV, a red **Watch Now** pill that plays that channel, and
   page dots.
4. **Most visited sections** — a two-column grid of dark gradient category cards (faint rotated
   watermark of the name, broadcast badge, name and "▶ N channels"). Tapping opens the channel
   list; See All opens Live TV.
5. Provider disclaimer footer.

The previous Home layout (Explore card, Favourites and Recently Watched rails) was removed;
favourites and history stay in the Library tab.

### Categories, channel list and ordering
- **Live TV** category screen: adaptive grid (minimum 156dp) of category cards with TV icon,
  name and channel count, plus a category-management button.
- **Channel list**: inline category title, local search "Search in {category}", sort menu and a
  quick list/grid toggle.
  - List layout rows: channel number when available, 52dp logo with rounded 24% corners and
    initials fallback, channel name, secondary line "Live TV" or the current programme when that
    setting is on, and a 38dp accent calendar guide button. Long-press opens Play, TV Guide and
    Add/Remove Favourites.
  - Grid layout tiles (adaptive minimum 104dp): 64dp centred logo and two-line channel name.
  - Empty and no-search-result states.
- **Manage Categories** sheet: hide switches (on = hidden everywhere except this screen),
  **Reorder** mode with drag handles (free), per-account saved order, explanatory footer.
- **Channel ordering rules:** provider order is always the default and is never re-sorted in
  data; the sort menu is view-only (Default (provider order), Name A–Z, Favourites first,
  Recently watched first). Channel numbers are never reassigned by sorting. Favourites appear in
  Library newest-first and in their natural position unless "Favourites first" is chosen.
  Recently watched keeps one entry per stream id, newest first, capped at 100 with per-item
  remove and clear all. Hidden categories, order, favourites and history are saved locally per
  account.

### Search
Title **Search**, fixed search field ("Channels and categories"), filter capsules All / Live TV /
Categories (selected capsule uses the primary label colour). Results show matching categories as
horizontal chips with a TV icon and a "Live TV · N" channel section using the same channel rows
(up to 40 results), with empty and no-result states.

### Library
Segmented **Favourites** / **History** control. Favourites grid of channel tiles (tap to play,
long-press to remove). History rows with 16:9 logo thumbnail, channel name, "Live TV", relative
time and accent play icon; long-press offers Play and Remove from History; Clear with
confirmation. Dedicated empty states.

### TV Guide
Sheet with Done, channel logo/name and a "Replays are supported by your provider" note for
`tv_archive` channels. "What's on" lists programmes with start/end times, title, ON NOW capsule,
description, progress bar for the current programme, and a Watch Replay button for ended
archivable programmes. Replays use the Xtream timeshift URL with the programme duration and
start time converted to the provider timezone. Empty and error states included.

### Player
Full-screen Media3/ExoPlayer player with black background, top-centre translucent capsule
(32dp close button, channel name, "Live TV"), white loading indicator, error card ("Couldn't
play this stream." + Close + Retry) and bottom controls (play/pause, LIVE/Replay badge,
audio/subtitles track selectors, Picture-in-Picture). Background audio uses a media playback
foreground service with play/pause/close notification actions. The channel is recorded in
Recently Watched at playback start and on close. Android 8+ PiP is supported.

### Settings
- **Account:** active account, status, expiry date, connections, username, Switch or Manage
  Accounts, Add Playlist, Refresh Library with progress.
- **Appearance:** Live channel style picker with List/Grid preview cards, Theme segmented
  control (System / Dark / Light), Language (English / العربية with RTL), Show channel numbers,
  Show current programme in channel list.
- **Library:** Manage Categories, TV guide and replays toggle, Power Saving Mode with footnote
  (pauses automatic background refresh and programme-name requests).
- **Security:** App Lock (PIN) toggle opening the two-step PIN setup sheet, Change PIN, footnote
  about locking on return from the background.
- **About:** version, privacy policy, contact support, provider disclaimer.

### Account manager and PIN lock
Accounts sheet with orange checkmark for the active account, name and status/expiry/host
caption, tap to switch, delete with confirmation, Add Playlist, and a footer explaining removal
deletes only that account's password and local library. PIN lock is a full-screen keypad with
four dots, shake on error and automatic verification on the fourth digit; the setup sheet uses
two steps ("Choose a 4-digit PIN" then "Enter the PIN again to confirm") and reports mismatches.

## Removed from the previous version
Movies/series VOD browsing and details, CLOUDTV Plus and Play Billing, offline downloads,
multi-view, Google Cast, football data, TMDB/MDBList enrichment, Provider Code, Relay and
backup/restore were removed so the app is a focused Live TV player. The corresponding
dependencies (Billing, Cast framework, MediaRouter, AppCompat) were removed as well.

## Project layout

```
native-android/app/src/main/java/co/cloudtv/app/
  AppContainer.kt, CloudTvApp.kt, MainActivity.kt
  data/      Models, UrlUtils, XtreamApi, Epg, SecureStore, AppStore,
             AppRepository, CatalogPolicy, PlaybackRequest
  player/    PlayerActivity, BackgroundPlaybackService
  ui/        AppViewModel, Root, OnboardingScreen, AddPlaylistScreen, HomeScreen,
             LiveScreens (categories, channel list, manage categories, TV guide),
             SearchScreen, LibraryScreen, SettingsScreen (accounts manager),
             Components, PlaybackLauncher, theme
  util/      Formatters, LocaleManager
```

## Build and test

`.github/workflows/build-native-android.yml` runs compilation of app + unit + instrumented tests,
`:app:testDebugUnitTest`, `:app:lintDebug`, debug and release builds. Emulator QA
(`.github/workflows/qa-emulator.yml`) runs the instrumented Xtream tests against a local
MockWebServer, a launch smoke test, an end-to-end Add Playlist test (onboarding form → sign in
against a local Xtream MockWebServer → Keystore password storage → Home channel count/category
→ channel list), and captures onboarding, Home, Live TV categories, channel list/grid, search,
Library favourites/history, Settings, Manage Categories, Accounts, Add Playlist and Arabic RTL
screenshots. QA screenshots use debug-only intent extras (`QA_SEED`, `QA_SCREEN`,
`FORCE_LOCALE`); release builds and normal launches never show the fixture.

Optional release signing:

```
./gradlew :app:assembleRelease -Pcloudtv.release.storeFile=... -Pcloudtv.release.storePassword=... \
  -Pcloudtv.release.keyAlias=... -Pcloudtv.release.keyPassword=...
```

See [docs/API_INTEGRATION_REPORT.md](docs/API_INTEGRATION_REPORT.md) and
[docs/TEST_REPORT.md](docs/TEST_REPORT.md) for the live-only Xtream contract and verified test
results.

## Download

Debug APK (debug-signed, `co.cloudtv.app.debug`, installs alongside the existing Flutter app):
https://github.com/aldaeny/CloudTV-Android-app/releases/download/v3.1.1-debug/CLOUDTV-3.1.1-debug.apk

If an earlier CLOUDTV debug build (2.0.0, 3.0.0 or 3.1.0) is installed, uninstall it once first:
those APKs were signed with different ephemeral CI debug keys, so Android refuses to install this
one over them. After 3.1.1, future debug builds use the same checked-in debug key and update
normally.

The app ships no content. On first launch, sign in with your Xtream server address, username and
password to load your live channels and categories.

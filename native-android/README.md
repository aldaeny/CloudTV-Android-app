# CLOUDTV for Android — native Kotlin app (phones, tablets, Android TV, Google TV)

This directory is an isolated native Android module on the `native-kotlin` branch. The existing
Flutter app (`co.cloudtv.app`, published APK `CLOUDTV_v7.apk`, version code 2, version name
0.1.0), the Replit web app, the Capacitor source and the CLOUDTV backend/deployments are left
untouched on `main`.

The app is 100% native Kotlin/Jetpack Compose — no WebView. It shares one data layer and one
Media3 playback implementation between a phone/tablet Compose UI and a dedicated 10-foot
Compose for TV interface.

## What is implemented

- **Dynamic CLOUDTV catalog** — channels, logos, categories, ordering and stream URLs come from
  the live CLOUDTV CMS. Nothing about the channel catalog is hardcoded in production.
  Inactive channels are never shown; active channels with an empty stream are shown as
  **Unavailable** and cannot be played.
- **Premium dark identity** — black/charcoal surfaces, CLOUDTV red accents, white typography,
  official CLOUDTV mark and stadium artwork, remote CMS hero imagery, restrained transitions.
- **Home** — cinematic CMS hero carousel, Live Now row, favorites, dynamic category grid and
  Sports spotlight. No announcements, popups or announcement cards.
- **Live TV** — inline search, dynamic category chips (only categories present in the active
  catalog), favorites filter, preserve original CMS ordering, loading/empty/unavailable/error
  states with retry, adaptive grid on tablets.
- **Sports** — real Sports channels and an honest empty match-schedule state while the CMS has
  no fixtures contract. No fake scores, leagues, kick-off times or broadcast mappings.
- **Search** — fast local search over the loaded catalog, Arabic-aware normalization
  (alef/ya/ta-marbuta/diacritics), available from the top bar and Live TV on phones and from
  the TV navigation rail.
- **Native Media3/ExoPlayer player** — HLS playback (DASH module included), adaptive bitrate
  by default, manual video quality selection when multiple tracks exist, audio track and
  subtitle menus when available, Fit/Fill aspect controls, live-edge button, buffering and
  offline/error overlays, bounded automatic retries (2) plus manual Retry, session refresh by
  re-reading the verified channels endpoint, vertical scrollable channel rail with logos and
  active highlight, fast channel switching on a single ExoPlayer instance.
- **Strict player lifecycle** — Back, tab changes and leaving `PlayerScreen` stop and release
  the player immediately. On backgrounding, playback is stopped and released; returning
  recreates playback for the same channel. No service, no PiP, no hidden audio.
- **Android TV / Google TV** — dedicated landscape 10-foot layout, left navigation rail,
  two-pane Live TV with vertical channel list + preview, full D-pad navigation with clear
  white focus borders and scale, OK/Enter activation, Back exits playback, media keys
  (play/pause/stop/next/previous), explicit focus restoration to the channel that was playing
  when the player closes. Leanback launcher, TV banner generated at build time, no touchscreen
  required.
- **Immersive fullscreen** — edge-to-edge, hidden system bars using
  `WindowInsetsControllerCompat` with transient-bars-by-swipe, re-applied on focus, display
  cutout safe controls, optional accessibility-friendly toggle in Settings.
- **Arabic RTL + English LTR** — complete `values/` and `values-ar/` resources, in-app
  language switch, RTL layout direction, Arabic search normalization, localized category
  display names. Switching language recreates the Activity while the catalog stays cached.
- **Favorites and preferences** — favorites, language, immersive setting and notification
  opt-in stored locally (non-sensitive `SharedPreferences`). Catalog cached in memory once per
  process; hero/settings failure does not block channels.
- **Native push (FCM)** — Firebase client identifiers preserved from the published
  `co.cloudtv.app` Flutter APK, optional override via Gradle properties, token registration
  against the verified `POST /functions/v1/push-register` contract, notification channel,
  notification tap → channel deep link. Notifications are opt-in from Settings (POST_NOTIFICATIONS
  requested there, not as a homepage popup).
- **Security** — HTTPS only in release (`usesCleartextTraffic=false`; debug permits cleartext
  only for localhost/10.0.2.2), default TLS validation, publishable key only, no logging
  interceptor and no logging of playback URLs/tokens/credentials. Permissions: `INTERNET`,
  `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` only.

## API contract

See [docs/API_INTEGRATION_REPORT.md](docs/API_INTEGRATION_REPORT.md) for the verified endpoints,
real response samples and missing contracts. Summary:

| Purpose | Verified contract |
| --- | --- |
| Channels | `GET /functions/v1/channels` (gateway host, `apikey` header) |
| Hero slides | `GET /functions/v1/hero` |
| Site settings | `GET /rest/v1/site_settings?select=setting_key,setting_value` |
| Push registration | `POST /functions/v1/push-register` with `{"token": "<fcm-token>"}` |

`/functions/v1/settings` and `/functions/v1/status` return 404; there is no matches/fixtures
table or function. These are documented, not invented.

Default gateway base URL:
`https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/`

## Architecture

```
native-android/
  app/src/main/java/co/cloudtv/app/
    AppContainer.kt             manual DI: OkHttp, Retrofit, repository, local store, push
    CloudTvApp.kt               Application, Coil image loader, notification channel, Firebase init
    MainActivity.kt             single Activity, locale, immersive bars, debug/QA extras, deep link
    data/
      Models.kt                 @Serializable CMS DTOs + domain Catalog/Category models
      CloudTvApi.kt             Retrofit interface for the verified routes
      CloudTvRepository.kt      single in-memory catalog cache, refresh, push registration
      LocalStore.kt             favorites, language, immersive, notification opt-in
      CatalogFilters.kt         pure, order-preserving filtering + Arabic search folding
    player/
      PlaybackModels.kt         player UI state, track options, error classification
      PlayerController.kt       one ExoPlayer instance, track selection, retries, lifecycle
    push/
      PushManager.kt            FCM token → push-register, opt-in state
      CloudTvMessagingService.kt FCM token refresh + notification display/deep link
    ui/
      CatalogViewModel.kt       StateFlow catalog/favorites/preferences, refresh channels
      CloudTvRoot.kt            navigation state, search/player overlays, focus restoration
      components/               channel cards/logos, buttons, badges, states, theming helpers
      mobile/                   phone/tablet Material 3 screens + bottom navigation shell
      tv/                       dedicated Compose for TV shell and screens (D-pad focus)
      player/PlayerScreen.kt    fullscreen Media3 PlayerView + Compose controls + channel rail
      theme/Theme.kt            CLOUDTV colors, typography, shapes
      SearchScreen.kt           shared search overlay
    util/                       network monitor, locale manager
  app/src/test/                 JVM unit tests + approved production fixtures + Robolectric tests
  app/src/androidTest/          real emulator playback + live API instrumentation tests
  app/src/main/res/             English + Arabic resources, official branding assets, icons
  docs/                         API integration report + test report
```

Key choices:

- **Single source of truth:** `CloudTvRepository` fetches the CMS once and caches it in memory.
  `CatalogViewModel` exposes a sealed `Loading / Error / Ready` state; `Catalog` computes
  categories and playable channels without ever reordering channels.
- **One player:** `PlayerController` lazily creates one `ExoPlayer`. `switchChannel` calls
  `stop()`, `clearMediaItems()`, resets track overrides, then sets the new media item on the
  same instance. `release()` removes the listener, stops, clears media items and releases.
  `PlayerScreen` creates the controller with `remember` and releases it in `DisposableEffect`.
- **No hidden playback:** the player exists only while `PlayerScreen` is composed. There is no
  playback service and `supportsPictureInPicture` is not enabled. The Activity lifecycle
  observer calls `suspendForBackground()` on `ON_PAUSE`/`ON_STOP` and
  `resumeFromBackground()` on `ON_RESUME`.
- **TV focus:** every TV interactive element uses `clickable` + focus-derived white border /
  scale, with explicit `FocusRequester`s for initial focus, focus return after player/search,
  and the in-player channel rail. The TV shell uses the `androidx.tv:tv-material` dependency
  and TV-specific dimensions/typography rather than a stretched phone layout.
- **Image caching:** Coil shares the app's OkHttp client, uses a 20% memory cache and a 64 MB
  disk cache with crossfade. Channel logo failures fall back to branded initials tiles.

## Build and run

Requirements: JDK 17, Android SDK platform 35, build-tools 35.0.0. No local.properties is
required when `ANDROID_HOME`/`ANDROID_SDK_ROOT` is set.

```bash
cd native-android
chmod +x gradlew
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Outputs:

- Debug APK: `native-android/app/build/outputs/apk/debug/app-debug.apk`
- Release APK (unsigned unless signing properties are supplied):
  `native-android/app/build/outputs/apk/release/app-release-unsigned.apk`
- Release AAB: `native-android/app/build/outputs/bundle/release/app-release.aab`

Debug builds use `applicationIdSuffix ".debug"` (`co.cloudtv.app.debug`) and a version name
suffix so they can be installed alongside the existing Flutter app. Release builds keep the
existing application ID `co.cloudtv.app`, version code 20 > the published version code 2, and
version name `2.0.0`.

### Environment configuration

All are optional; verified production defaults are built in. Use `-P...` Gradle properties or
the matching environment variables (never commit secrets):

| Gradle property | Environment variable | Default |
| --- | --- | --- |
| `cloudtv.apiBaseUrl` | `CLOUDTV_API_BASE_URL` | verified Lovable/Supabase gateway host |
| `cloudtv.publishableKey` | `CLOUDTV_PUBLISHABLE_KEY` | website publishable key |
| `cloudtv.firebase.appId` | `CLOUDTV_FIREBASE_APP_ID` | preserved `co.cloudtv.app` Firebase app id |
| `cloudtv.firebase.apiKey` | `CLOUDTV_FIREBASE_API_KEY` | preserved public Firebase Android API key |
| `cloudtv.firebase.projectId` | `CLOUDTV_FIREBASE_PROJECT_ID` | `cloudtv-co` |
| `cloudtv.firebase.senderId` | `CLOUDTV_FIREBASE_SENDER_ID` | `994968596759` |
| `cloudtv.firebase.storageBucket` | `CLOUDTV_FIREBASE_STORAGE_BUCKET` | `cloudtv-co.firebasestorage.app` |

The API base URL must use HTTPS for production; the debug network security config permits
cleartext only for `localhost`, `127.0.0.1` and `10.0.2.2` for local test servers.

### Release signing

No production keystore exists in this repository and no replacement keystore was created. The
published `co.cloudtv.app` APK is signed with an Android debug certificate
(SHA-256 `56d619668bed64aa9479d6ad95b6a33ab5b382d533b7cc04a69be9e3b74368b1`). To build a
release signed with the existing production identity, supply its four Gradle properties (from
local files/CI secrets, never committed):

```bash
./gradlew :app:assembleRelease :app:bundleRelease \
  -Pcloudtv.release.storeFile=/path/to/cloudtv-release.jks \
  -Pcloudtv.release.storePassword=... \
  -Pcloudtv.release.keyAlias=... \
  -Pcloudtv.release.keyPassword=...
```

Without them, `assembleRelease` and `bundleRelease` produce unsigned artifacts. No release
keystore or production signing identity was invented or replaced.

## Testing

```bash
cd native-android
./gradlew :app:testDebugUnitTest        # JVM + Robolectric tests
./gradlew :app:lintDebug               # Android lint (abortOnError)
./gradlew :app:assembleDebug           # debug APK
./gradlew :app:connectedDebugAndroidTest   # emulator/device: live API + real HLS playback
```

- JVM fixtures under `app/src/test/resources/fixtures/` are approved production response
  samples (`channels.json`, `hero.json`, `site_settings.json`) plus an edge-case fixture.
- `CloudTvRepositoryTest` covers parsing, ordering, inactive filtering, unavailable rows,
  caching, optional-section failures, HTTP/offline/malformed errors, session refresh and push
  registration.
- `CatalogFiltersTest`, `PlaybackPolicyTest`, `LocalStoreTest`, `LocaleResourcesTest` cover
  filtering, Arabic normalization, error classification, persistence, RTL and translations.
- `HomeAndLiveUiTest` (Robolectric + Compose) renders Home and Live TV, checks no announcements
  on Home, checks unavailable channels are disabled, and exercises category/playback callbacks.
- `PlayerPlaybackInstrumentedTest` plays the real authorized **Al Jazeera** CLOUDTV stream
  (`https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8`), checks the same ExoPlayer
  instance is reused on a channel switch to the first variant playlist of the same authorized
  stream (`/AJA/01.m3u8`), checks the media item URI changed, then releases and asserts the
  player is idle with zero media items. Al Jazeera is used because `stream.cloudtv.co` resolves
  to the private address `192.168.254.2` and `vlue.tv` returns HTTP 403 from GitHub-hosted
  runners; the production app still plays the exact `stream_url` supplied by the CMS for every
  channel. See [docs/API_INTEGRATION_REPORT.md](docs/API_INTEGRATION_REPORT.md) section 6.
- `CloudTvApiInstrumentedTest` loads the live catalog from inside a debug build.

GitHub Actions workflows:

- `.github/workflows/build-native-android.yml` — compile, unit tests, lint, debug APK, release
  APK/AAB, report artifacts.
- `.github/workflows/qa-emulator.yml` — API 34 emulator, `connectedDebugAndroidTest`, and
  real screenshots of mobile and TV (force-TV debug mode) in English and Arabic. Screenshots
  are uploaded as the `cloudtv-native-screenshots` artifact and published to the
  [`qa-screenshots` branch](https://github.com/aldaeny/CloudTV-Android-app/tree/qa-screenshots).

## Verified build artifacts and runs

Final verified code commit: `212c84b` on `native-kotlin` (see
[docs/TEST_REPORT.md](docs/TEST_REPORT.md) for full results and untested items).

- Build, 34 JVM tests, lint, APK/AAB:
  [run 51817178736](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736)
  - [Debug APK artifact](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736/artifacts/17861290935)
    (`app-debug.apk`, 23 MB, application ID `co.cloudtv.app.debug`; the ZIP also contains the
    exact path `app/build/outputs/apk/debug/app-debug.apk`)
  - [Release APK + AAB artifact](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736/artifacts/17860463535)
    (`app-release-unsigned.apk` 3.4 MB and `app-release.aab` 6.6 MB)
  - [Test + lint reports](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178736/artifacts/17861685165)
- Emulator QA, 2 instrumented tests, 13 screenshots:
  [run 51817178754](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178754)
  - [Screenshots artifact](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178754/artifacts/17861660782)
  - [Screenshots on the `qa-screenshots` branch](https://github.com/aldaeny/CloudTV-Android-app/tree/qa-screenshots)
  - [Emulator test reports](https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51817178754/artifacts/17861425909)

GitHub artifact downloads may require signing in to GitHub.

## QA-only debug intent extras

Only read in debug builds:

| Extra | Effect |
| --- | --- |
| `co.cloudtv.app.extra.FORCE_TV` (boolean) | Renders the TV shell and forces landscape |
| `co.cloudtv.app.extra.START_TAB` (`home`, `live`, `sports`, `settings`) | Opens a tab |
| `co.cloudtv.app.extra.START_CHANNEL_NAME` (channel name or id) | Opens the player on that channel |
| `co.cloudtv.app.extra.FORCE_LOCALE` (`en`, `ar`) | Switches language for the session |
| `co.cloudtv.app.extra.KEEP_PLAYER_CONTROLS` (boolean) | Stops player controls auto-hiding for screenshots |

## Known limits and honest status

See [docs/TEST_REPORT.md](docs/TEST_REPORT.md) for the final run results and untested items.
The main limits are:

- No physical Android TV/Google TV or phone hardware was available. TV flows were verified on
  an API 34 emulator in TV mode (forced TV shell, landscape, 540dp logical height), through
  D-pad focus screenshots and code/unit/UI tests, not with a physical remote.
- `stream.cloudtv.co` resolves to `192.168.254.2` and is unreachable from public CI;
  `vlue.tv` returns HTTP 403 from CI. Al Jazeera's authorized stream is reachable, so it is
  used for the real playback proof; the app surfaces buffering + Retry for unreachable
  streams. CLOUDTV should review these stream-host/CDN behaviours.
- The CLOUDTV CMS exposes no match schedule, VOD, DASH or DRM metadata; the player includes
  HLS/DASH modules and track menus but only HLS live content exists to test.
- Release artifacts are unsigned unless the existing production keystore is supplied as
  Gradle properties; no replacement keystore was created.
- FCM client identifiers are preserved from the published `co.cloudtv.app` Flutter APK and
  push registration is implemented, but end-to-end delivery/token registration depends on
  Firebase registration of the final package/signing certificate and was not exercised with
  sender credentials.

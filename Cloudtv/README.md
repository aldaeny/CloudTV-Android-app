# Cloudtv — Android native rebuild (Live TV, TV-first)

Clean Kotlin + Jetpack Compose + Media3 ExoPlayer rebuild with the CLOUDTV visual identity
(red/charcoal, embedded player, reference-driven cards). Live TV only: no VOD, no EPG, no
sign-in, no billing in this app.

- Application name: `CLOUDTV`
- Application ID / Package / Namespace: `co.cloudtv.app` — identical for debug and
  release variants (no `.debug` suffix, no `-debug` version suffix), so a debug build
  updates the installed CLOUDTV app as 5.2.0 (52) instead of adding a second icon;
  updating an existing install requires the same signing key
- versionCode 52 / versionName 5.2.0 — must stay above the published build (the
  previous shipped configuration was versionCode 41 / 4.1.0); never lower versionCode
- Channels: fetched at launch from the existing CLOUDTV CMS (`/functions/v1/channels`,
  `/functions/v1/hero`, `/rest/v1/site_settings`; base URL and public publishable key are
  BuildConfig fields overridable by `cloudtv.apiBaseUrl` / `CLOUDTV_API_BASE_URL` and
  `cloudtv.publishableKey` / `CLOUDTV_PUBLISHABLE_KEY`). Nothing is hardcoded in
  production: the verified 17-channel seed (data/source/ChannelsCatalog) exists only as
  the never-empty fallback while the CMS is unreachable, and CMS channels whose stream
  URL matches a seed channel keep the seed id (`ch1`…`ch17`) so persisted favorites,
  push intents and QA hooks keep working.
- English default (LTR) with full Arabic RTL selectable in Settings, both persisted
- Android TV / Google TV: leanback launcher entry with an official banner generated
  from the owner mark, D-pad focus treatment on every control, remote media keys.

## Build

```bash
cd Cloudtv
./gradlew :app:assembleDebug          # debug APK (stable debug.keystore in repo root)
./gradlew :app:assembleRelease        # unsigned unless signing props provided
./gradlew :app:testDebugUnitTest      # JVM unit tests
./gradlew :app:connectedDebugAndroidTest  # Compose UI tests (device/emulator)
```

Release signing (never commit these):

```properties
cloudtv.release.storeFile=/absolute/path/to/keystore
cloudtv.release.storePassword=...
cloudtv.release.keyAlias=...
cloudtv.release.keyPassword=...
```

or the CLOUDTV_RELEASE_* environment variables of the same names.

## CI

- `.github/workflows/build-cloudtv.yml` — compile, unit tests, lint, debug APK +
  release outputs, reports.
- `.github/workflows/qa-cloudtv.yml` — emulator run: instrumented tests + real
  screenshots (Arabic/English lists, embedded player, fullscreen controls, clean
  playback).

## Documents

- docs/visual-reference-analysis.md — measurements and provenance of every token
- docs/design-system.md — token/component map
- docs/assets-manifest.md — what ships, what is missing (logos, artwork, fonts)
- docs/playback-report.md — honest per-channel stream results
- docs/build-report.md / docs/visual-qa.md — filled from the CI runs

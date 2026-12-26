# Cloudtv — Android native rebuild (Live TV only)

Clean Kotlin + Jetpack Compose + Media3 ExoPlayer rebuild with a visual identity taken
exclusively from the four reference screenshots (docs/visual-reference-analysis.md).
The previous website identity is fully discarded; there is no VOD, no EPG, no
sign-in, no billing in this app.

- Package: `co.cloudtv.app` (debug builds: `co.cloudtv.app.debug`)
- versionCode 50 / versionName 5.0.0 — must stay above the published build (the
  previous shipped configuration was versionCode 41 / 4.1.0); never lower versionCode
- Channels: exactly the user-supplied 17 Live TV channels (data/source/ChannelsCatalog)
- Arabic RTL first (forced RTL layout, Arabic + English strings)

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

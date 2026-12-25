# Native Android Test Report

This report is filled from the GitHub Actions runs for the `native-kotlin` branch: the
`Native Android build and tests` workflow (JVM tests, lint, APK/AAB) and the
`Native Android emulator QA` workflow (API 34 emulator, real API, real HLS playback, screenshots).

> Status: pending final CI evidence. Do not treat any item below as verified until its result
> is recorded here.

## Environment

- Runner: `ubuntu-latest` (GitHub-hosted, KVM enabled for emulator QA)
- JDK: Temurin 17
- Gradle: 8.9 (wrapper committed), Android Gradle Plugin 8.7.3, Kotlin 2.0.21
- compileSdk / targetSdk: 35, minSdk: 24
- Emulator: API 34, `google_apis`, `x86_64`, `pixel_6`, headless, software GPU

## Planned coverage matrix

| Area | Test / check | Result |
| --- | --- | --- |
| CMS JSON parsing with approved production fixtures | `CloudTvRepositoryTest` | pending |
| Ordering, unavailable and inactive channels | `CloudTvRepositoryTest`, `CatalogFiltersTest`, UI test | pending |
| Caching, forced refresh, optional hero/settings failure | `CloudTvRepositoryTest` | pending |
| HTTP error / offline / malformed response mapping | `CloudTvRepositoryTest` | pending |
| Session URL refresh via channels endpoint | `CloudTvRepositoryTest` | pending |
| Push registration body and failure handling | `CloudTvRepositoryTest` | pending |
| Arabic search folding and multi-token search | `CatalogFiltersTest` | pending |
| Playback error classification and bounded retry policy | `PlaybackPolicyTest` | pending |
| Favorites/preferences persistence | `LocalStoreTest` | pending |
| English/Arabic resources and RTL layout direction | `LocaleResourcesTest` | pending |
| Home has no announcements and shows dynamic content | `HomeAndLiveUiTest` | pending |
| Unavailable channels are disabled | `HomeAndLiveUiTest` | pending |
| Live API reachable from built debug app | `CloudTvApiInstrumentedTest` | pending |
| Real HLS playback of authorized test stream | `PlayerPlaybackInstrumentedTest` | pending |
| Single ExoPlayer instance across channel switch | `PlayerPlaybackInstrumentedTest` | pending |
| Release/clear removes media and leaves player idle | `PlayerPlaybackInstrumentedTest` | pending |
| Lint (`lintDebug`) | CI | pending |
| assembleDebug APK | CI | pending |
| assembleRelease / bundleRelease | CI | pending |
| Mobile + TV screenshots (EN/AR) | Emulator QA workflow | pending |

## Untested / limitations

- No physical Android TV or Google TV device was available; TV D-pad behavior is covered by
  TV-specific Compose code, focus handling logic, Robolectric/unit checks and emulator
  TV-mode screenshots, not by a real remote on TV hardware.
- No DRM, VOD or DASH asset exists in the current CLOUDTV CMS; those player paths could not
  be validated against production content.
- No match/fixture API exists; Sports schedule UI is tested only as an honest empty state.
- Release signing with the existing keystore could not be exercised because the keystore is
  not present in the repository; release artifacts are unsigned unless properties are supplied.
- FCM token registration and notification delivery require the final package/signing
  certificate to be registered in the existing Firebase project and a sender to deliver a
  test message; no sender credentials are available in this repository.

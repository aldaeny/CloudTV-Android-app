# Build report — Cloudtv rebuild

This file is updated from the real CI run (workflow: "Cloudtv rebuild build and tests").
Nothing here is claimed before the run completes.

## Planned configuration (as written in the repo)

| Item | Value |
|---|---|
| Gradle | 8.9 (wrapper, verified against the previous successful native pipeline) |
| AGP | 8.7.3 |
| Kotlin | 2.0.21 |
| Compose BOM | 2024.12.01 |
| Media3 | 1.5.1 |
| compileSdk / targetSdk | 35 |
| minSdk | 24 |
| Application ID / Namespace | co.cloudtv.app (all variants — the debug `.debug` suffix was removed in the identity audit) |
| versionCode / versionName | 52 / 5.2.0 (must stay above the published 41 / 4.1.0) |

## Run results (verified on CI, commit dde9588, workflow "Cloudtv rebuild build and tests")

| Item | Result |
|---|---|
| Compilation (app, unit tests, androidTest) | PASSED |
| JVM unit tests | PASSED (ChannelsCatalogTest 7, PlayerErrorMapperTest 6, LayoutTest 3 — 16 tests, 0 failures; Compose UI tests run on the emulator QA job) |
| Lint debug | PASSED (0 errors after Media3 UnstableApi opt-ins) |
| assembleDebug (debug APK) | PASSED — artifact `Cloudtv-5.0.0-debug-apk` on the workflow run |
| assembleRelease + bundleRelease | PASSED — unsigned (no signing properties configured); artifact `Cloudtv-5.0.0-release` |
| Emulator QA screenshots | workflow `qa-cloudtv` — run started with the final push; artifacts: `cloudtv-rebuild-screenshots` |

Fix history during bring-up: missing compose ui-test aliases (group corrected to
androidx.compose.ui), missing imports, SETTINGS destination, invalid Media3 error
constants, IntDef annotations not applicable in Kotlin, one out-of-scope test
reference, one wrong fallback expectation, and Media3 UnstableApi lint opt-ins.
All resolved on CI; the final commit builds clean.

Release signing status: no signing material in the repository; release outputs are
unsigned until the owner supplies signing properties/secrets. No AAB is claimed as
signed.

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
| applicationId | co.cloudtv.app (debug suffix .debug) |
| versionCode / versionName | 50 / 5.0.0 (must stay above the published 41 / 4.1.0) |

## Run results

- [ ] Compilation (app, unit tests, androidTest): PENDING
- [ ] Unit tests: PENDING
- [ ] Lint debug: PENDING
- [ ] assembleDebug (debug APK): PENDING
- [ ] assembleRelease + bundleRelease (unsigned unless signing props provided): PENDING
- [ ] Emulator QA screenshots (workflow qa-cloudtv): PENDING

Release signing status: no signing material in the repository; release outputs are
unsigned until the owner supplies signing properties/secrets. No AAB is claimed as
signed.

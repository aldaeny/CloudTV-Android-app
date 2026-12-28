# FINAL_ARTIFACT_INSPECTION — CLOUDTV 5.2.0

Scope: inspection of artifacts built from the **current working tree** (uncommitted changes
in `.github/workflows/build-cloudtv.yml` and `.github/scripts/qa-cloudtv-screens.sh`).

## 0. Execution status of the current-tree build

**BLOCKED** — this environment has no shell, JDK, Gradle or Android SDK; GitHub Actions
only runs for pushed commits or `workflow_dispatch` on a pushed ref, and committing /
pushing was not authorized in this phase. Therefore no artifact below is claimed as a
current-tree build output. The table in section 2 is the **baseline** artifact built from
commit `2573f12e` (historical evidence) and is kept only for comparison, as required.

Command sequence to run after approval (CI or a machine with JDK 17 + Android SDK 35):

```bash
cd Cloudtv
./gradlew --no-daemon clean
./gradlew --no-daemon :app:lintDebug
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:assembleDebug :app:assembleRelease :app:bundleRelease
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
apksigner verify --verbose --print-certs app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
aapt2 dump badging app/build/outputs/apk/release/app-release-unsigned.apk
apsigner verify --verbose --print-certs app/build/outputs/apk/release/app-release-unsigned.apk
bundletool validate --bundle app/build/outputs/bundle/release/app-release.aab
sha256sum app/build/outputs/bundle/release/app-release.aab
```

## 1. Expected distribution artifacts (new workflow, unexecuted)

| Expected filename | Source | Signing state |
| --- | --- | --- |
| `dist/CLOUDTV-5.2.0-debug.apk` | `app-debug.apk` copy | debug keystore |
| `dist/CLOUDTV-5.2.0-release-unsigned.apk` | release APK copy when no `CLOUDTV_RELEASE_*` secrets | unsigned |
| `dist/CLOUDTV-5.2.0-release-unsigned.aab` | release AAB copy when no secrets | unsigned |
| `dist/CLOUDTV-5.2.0-release.apk` / `.aab` | only when the four signing secrets exist | release keystore |

Naming assertion in the workflow ensures the `-unsigned` suffix is used whenever signing
secrets are absent.

## 2. Baseline artifact record (commit `2573f12e`, historical — NOT current-tree evidence)

| Field | Debug APK (baseline) |
| --- | --- |
| Filename | `app-debug.apk` (published asset `v5.2.0-debug/app-debug.apk`) |
| Path | `/scratchpad/CLOUDTV-5.2.0-debug.apk` |
| Build commit | `2573f12e` |
| Size | 25,572,366 bytes |
| SHA-256 | `80d8f1c356eb8367cf20feee536dc7dbfd04378e5b2e089ca68629f47cab7e60` |
| Package / version | `co.cloudtv.app` / `5.2.0` / 52 |
| Label / Arabic label | `CLOUDTV` / `CLOUDTV` |
| Launcher activity | `co.cloudtv.app.MainActivity` |
| Signing | debug V2, cert SHA-256 `7893f92f3fa00d2779017b72a8b8b4f212b4bf431475f5e8c7788f2426832590` |
| Validation | aapt2 + apksigner + emulator install/update (run 52275641910) |
| Distribution eligibility | DEBUG testing only |

| Field | Release APK / AAB (baseline) |
| --- | --- |
| Files | `Cloudtv-5.2.0-release` artifact (unsigned APK + AAB) |
| Signing | unsigned; not individually inspected |
| SHA-256 / size | NOT EXTRACTED (binary artifact zip unreachable without a shell) |
| Distribution eligibility | unsigned pre-release only |

## 3. Current-tree artifact inspection

BLOCKED until the candidate commit is pushed and the new build workflow runs (named
`dist/` artifacts + `identity-verification.txt` artifact are produced by that run).

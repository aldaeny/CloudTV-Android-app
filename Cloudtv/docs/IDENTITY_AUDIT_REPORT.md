# IDENTITY_AUDIT_REPORT — CLOUDTV Android identity audit

Scope: unify and secure the CLOUDTV Android identity (Application Name / Application ID /
Package Name / Namespace) without deleting app functions, changing the player, or changing
versionCode or the signing key.

Official reference (fixed):
- Application Name: `CLOUDTV`
- Application ID: `co.cloudtv.app`
- Package Name: `co.cloudtv.app`
- Namespace: `co.cloudtv.app`

## 1. State before the fix (audited on commit `4e6e5c0`)

| Item | Canonical project `Cloudtv/` (v5.2.0, versionCode 52) | Legacy project `native-android/` (v4.1.0, versionCode 41) | Legacy Capacitor wrapper `artifacts/cloudtv` |
| --- | --- | --- | --- |
| Namespace | `co.cloudtv.app` | `co.cloudtv.app` | n/a |
| Application ID | `co.cloudtv.app` (debug: `co.cloudtv.app.debug`) | `co.cloudtv.app` (debug: `co.cloudtv.app.debug`) | `com.cloudtv.client` |
| App name | `CLOUDTV` | `CLOUDTV` | `CloudTV` |
| Sources package | `co.cloudtv.app.*` (all 40 files, directory `co/cloudtv/app`) | `co.cloudtv.app.*` (29 files) | n/a |
| Icons | Owner's glossy icon (`ic_launcher_square.png`, sha256 `b6c052fb…ae4a`, byte-identical to `docs/assets/cloudtv-icon-original-1254.png`) | Old mark `ic_cloudtv_mark.png` + build-time generated icons | n/a |
| Signing (debug) | `Cloudtv/debug.keystore` (sha256 `62eab930…bc93`) | `native-android/debug.keystore` (same sha256 — identical key) | n/a |

## 2. Root cause of the duplicated app / icon

1. **Debug applicationId suffix** (both Android projects): `debug { applicationIdSuffix = ".debug" }`
   made every debug build install as `co.cloudtv.app.debug` — a separate app with its own
   icon next to any installed `co.cloudtv.app` (the production build). This is the direct
   cause of two CLOUDTV icons on one device.
2. **Two Android projects with the same identity**: `native-android/` (v4.1.0, with Firebase
   push and the old generated icon) and `Cloudtv/` (v5.2.0, current) both declare
   namespace/applicationId `co.cloudtv.app` and both published debug APKs under the package
   `co.cloudtv.app.debug` (releases `v4.0.0-debug` and `v5.2.0-debug`) from separate workflows
   that also both triggered on the `premium-cloudtv` branch. Installing the old and the new
   debug APKs produced two different CLOUDTV builds fighting over the same package name
   (same debug key, different code/icons) or two icons when installed beside production.
3. **Legacy Capacitor wrapper** (`artifacts/cloudtv/capacitor.config.ts`) used a third
   identity: `appId: 'com.cloudtv.client'`, `appName: 'CloudTV'` (built by `build-apk.yml`).
4. Not a cause: the visible name (the label was already `CLOUDTV` in both locales) and the
   launcher icon resources in `Cloudtv/` (only the official icon is present; the empty
   `mipmap-xxxhdpi/` folder holds no files).

## 3. Files changed

| File | Change |
| --- | --- |
| `Cloudtv/app/build.gradle.kts` | Removed `applicationIdSuffix = ".debug"` from the debug build type (debug now also installs as `co.cloudtv.app`). versionCode 52, versionName 5.2.0 and the debug/release signing configuration untouched. |
| `native-android/app/build.gradle.kts` | Removed `applicationIdSuffix = ".debug"` (legacy project keeps the same applicationId for all variants). |
| `.github/scripts/qa-cloudtv-screens.sh` | Package references `co.cloudtv.app.debug` → `co.cloudtv.app`; instrumentation runner → `co.cloudtv.app.test/androidx.test.runner.AndroidJUnitRunner`; added an identity verification block written to `identity-check.txt` (aapt2 badging, apksigner certificate, installed packages, dumpsys version, launcher activity resolve, second `adb install -r` update check). |
| `.github/workflows/build-cloudtv.yml` | Added a mandatory "Verify APK identity with Android SDK tools" step (aapt2 dump badging + apksigner verify, fails the build if package ≠ `co.cloudtv.app`, label ≠ `CLOUDTV` or launcher activity missing); updated release notes package line. |
| `.github/workflows/build-native-android.yml`, `qa-emulator.yml`, `publish-debug-apk.yml` | Legacy workflows now trigger only on the `native-kotlin` branch (legacy/manual), so the `premium-cloudtv` branch builds only the canonical `Cloudtv/` project; package line in the legacy release notes updated. |
| `.github/scripts/qa-emulator.sh` | Legacy emulator script package references `co.cloudtv.app.debug` → `co.cloudtv.app`. |
| `native-android/README.md` | Marked legacy, identity table updated (no debug suffix). |
| `artifacts/cloudtv/capacitor.config.ts` | `appId` `com.cloudtv.client` → `co.cloudtv.app`; `appName` `CloudTV` → `CLOUDTV`. |
| `Cloudtv/app/src/main/java/co/cloudtv/app/ui/settings/SettingsScreen.kt` | About card now shows the official CLOUDTV icon and the app name `CLOUDTV` (matching the launcher); no other UI change. |
| `Cloudtv/README.md`, `Cloudtv/docs/build-report.md`, `Cloudtv/docs/PHYSICAL_DEVICE_TEST_GUIDE.md`, `Cloudtv/docs/APP_ICON.md` | Package/identity references updated (no `.debug` suffix; update requires the same signing key); icon/name consistency documented. |

No Kotlin source moved and no `package`/`import` was renamed: the canonical project already
used `co.cloudtv.app.*` in the matching directory `co/cloudtv/app` (40 main files, 5 unit
tests, 1 instrumented test class), namespace `co.cloudtv.app` and applicationId
`co.cloudtv.app` in `Cloudtv/app/build.gradle.kts`. No Firebase, FileProvider, deep links or
`android:authorities` exist in the canonical project, so there was no identity conflict there.

## 4. Verification (commands and results)

Restore point before edits: git commit `4e6e5c0` plus a full copy of `Cloudtv/` at
`/scratchpad/identity-audit-backup-4e6e5c0/Cloudtv`.

Results of the CI run for this change are recorded below once the build and emulator QA
finish (no result is claimed before it happens).

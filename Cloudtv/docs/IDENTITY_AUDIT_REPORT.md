# IDENTITY_AUDIT_REPORT — CLOUDTV Android identity audit (final)

Branch: `premium-cloudtv` · concise executive summary, root causes, changes and the
evidence collected from the real GitHub Actions runs, the built APK and the Android
emulator. No result below is claimed without the run, file or screenshot it comes from.

## 1. Executive summary

| Item | Official value | Verified |
| --- | --- | --- |
| Application Name | `CLOUDTV` | YES — aapt2 `application-label:'CLOUDTV'`, Arabic label `CLOUDTV` |
| Application ID | `co.cloudtv.app` | YES — debug APK and emulator install (`package:co.cloudtv.app`), no `.debug` package |
| Package Name | `co.cloudtv.app` | YES — all 40 main, 5 unit-test and 1 instrumented-test sources in `co/cloudtv/app` |
| Namespace | `co.cloudtv.app` | YES — `Cloudtv/app/build.gradle.kts` |
| versionName / versionCode | `5.2.0` / `52` | YES — aapt2 and `dumpsys package` |
| Launcher icon | official glossy artwork (unmodified) | YES — icon SHA-256 `b6c052fb…ae4a` at commit `2573f12`; `@mipmap/ic_launcher` |

## 2. Root cause of the duplicated app icon

1. **Debug applicationId suffix** in both Android projects
   (`debug { applicationIdSuffix = ".debug" }`): a debug build installed as
   `co.cloudtv.app.debug`, a second app with its own icon next to `co.cloudtv.app`.
2. **Two Android projects with the same identity**: the legacy `native-android/`
   (v4.1.0, versionCode 41) and the canonical `Cloudtv/` (v5.2.0, 52) both declare
   namespace/applicationId `co.cloudtv.app` and both published debug APKs under the package
   `co.cloudtv.app.debug` from separate workflows triggered on the same branch.
3. **Legacy Capacitor wrapper** (`artifacts/cloudtv/capacitor.config.ts`) used a third
   identity: `appId: com.cloudtv.client`, `appName: CloudTV`.
4. Not causes: the visible label (already `CLOUDTV`), the launcher resources in `Cloudtv/`
   (only the official artwork; `mipmap-xxxhdpi/` is empty) or any Kotlin package (all
   sources already declared `co.cloudtv.app.*` in the matching directory).

## 3. Changes made

- `Cloudtv/app/build.gradle.kts`: removed `applicationIdSuffix = ".debug"` and
  `versionNameSuffix = "-debug"` from the debug build type; debug now installs and reports
  exactly `co.cloudtv.app` / `5.2.0` / `52`. versionCode, versionName base value and the
  debug/release signing configuration are untouched.
- `native-android/app/build.gradle.kts`: removed `applicationIdSuffix = ".debug"` (legacy
  project preserved, not deleted); `native-android/README.md` marked LEGACY.
- `.github/workflows/build-native-android.yml`, `qa-emulator.yml`, `publish-debug-apk.yml`:
  legacy workflows now trigger only on `native-kotlin`, so `premium-cloudtv` builds and
  publishes only the canonical `Cloudtv/` project.
- `.github/scripts/qa-emulator.sh`: package references updated to `co.cloudtv.app`.
- `artifacts/cloudtv/capacitor.config.ts`: `appId: co.cloudtv.app`, `appName: CLOUDTV`.
- `Cloudtv/app/src/main/java/co/cloudtv/app/ui/settings/SettingsScreen.kt`: the About card
  shows the official CLOUDTV icon and the `CLOUDTV` name (matching the launcher).
- `.github/workflows/build-cloudtv.yml`: mandatory **Verify APK identity with Android SDK
  tools** step — aapt2 must report `package: name='co.cloudtv.app' versionCode='52'
  versionName='5.2.0'`, label `CLOUDTV` and launcher activity
  `co.cloudtv.app.MainActivity`; apksigner must verify a certificate; the canonical project
  must contain no `co.cloudtv.app.debug`, `com.cloudtv.client` or `applicationIdSuffix`;
  the report is uploaded as artifact `cloudtv-identity-verification`; CI fails on mismatch.
- `.github/scripts/qa-cloudtv-screens.sh`: probes the installed package, launcher activity,
  MAIN/LAUNCHER activities, monkey launch, update-in-place install, post-update package
  list, crash/ANR logcat scan; publishes `identity-check.txt` with the screenshots.
- `Cloudtv/README.md`, `docs/build-report.md`, `docs/PHYSICAL_DEVICE_TEST_GUIDE.md`,
  `docs/APP_ICON.md`: identity references updated (no `.debug` suffix; update requires the
  same signing key).
- No Kotlin file moved, no `package`/`import` renamed. No Firebase, FileProvider, deep
  links or `android:authorities` exist in the canonical app (no identity conflicts).
- Visual identity untouched: logo, launcher artwork, colours, fonts, intro, player and
  channel order were not changed.

## 4. Commits pushed (branch `premium-cloudtv`)

| Commit | Subject |
| --- | --- |
| `4e6e5c0a377f4f06fa2c665483dd8566bb3e5a37` | restore point before this audit (black-screen overlays + intro fix) |
| `f354a469114276c9ae432371477e22f8ab2caca8` | Unify CLOUDTV Android identity and make dead stream sources visible and skipped |
| `febe41d7efddea6b4455094c5bfb75bb1e341761` | Restore the embedded video surface after returning from the fullscreen player |
| `2573f12ea2df5cff2c2ecd9a902f5d5545971e13` | `fix(cloudtv): unify Android application identity and prevent duplicate installs` (final code/config) |

## 5. GitHub Actions (commit `2573f12e`)

| Workflow / check | Status | Link |
| --- | --- | --- |
| Cloudtv rebuild build and tests — `build` (compile, unit tests, lint, assemble debug/release/bundle, identity gate, artifact upload) | PASS (5m 54s) | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/52275641943 |
| Cloudtv rebuild build and tests — `publish-debug-apk` | PASS | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/52275641943 |
| Cloudtv rebuild emulator QA screenshots — `emulator` (screenshots, identity-check.txt, instrumented tests, crash scan) | PASS (14m 23s) | https://github.com/aldaeny/CloudTV-Android-app/actions/runs/52275641910 |
| Vercel (unrelated web artifact deployment) | FAIL (pre-existing, unrelated) | https://vercel.com/aldaeny60-1073/mockup-sandbox |

Legacy workflows (`build-native-android.yml`, `qa-emulator.yml`, `publish-debug-apk.yml`)
did not run on `premium-cloudtv`.

## 6. Build / tests / lint (from the passing build job on `2573f12e`)

| Check | Result |
| --- | --- |
| Compile app + unit tests + androidTest Kotlin | PASS |
| JVM unit tests (`:app:testDebugUnitTest`) | PASS |
| Lint (`:app:lintDebug`, abortOnError) | PASS |
| `assembleDebug` + `assembleRelease` + `bundleRelease` | PASS (release unsigned — no signing props in repo) |
| Identity gate (aapt2/apksigner assertions) | PASS |
| Instrumented Compose UI tests (6 tests incl. intro timeline, English default, brand wordmark, categories, live search, global search) | PASS (emulator QA) |

## 7. APK data extracted with Android SDK tools (real output)

From `identity-check.txt` (published on the `qa-screenshots` branch, run of `2573f12e`):
https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/identity-check.txt

| Field | Value |
| --- | --- |
| package | `name='co.cloudtv.app' versionCode='52' versionName='5.2.0'` |
| compileSdk / targetSdk / minSdk | 35 / 35 / 24 |
| application-label | `CLOUDTV` (and `CLOUDTV` for `ar`) |
| launchable-activity | `co.cloudtv.app.MainActivity` |
| launcher icon resources | `res/mipmap-anydpi-v26/ic_launcher.xml` (all densities) |
| permissions | `android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE` |
| native-code | none (pure Kotlin/Java APK, no JNI libraries) |
| signature | V2 Signer, DN `CN=Android Debug, O=Android, C=US` |
| certificate SHA-256 | `7893f92f3fa00d2779017b72a8b8b4f212b4bf431475f5e8c7788f2426832590` |
| certificate SHA-1 | `5afd04efeed88eeff214a4c24f289cc2a96259c6` |
| certificate MD5 | `8a167adb2176ed0642384e4edcd1d012` |
| APK size | 25,572,366 bytes |
| APK SHA-256 | `80d8f1c356eb8367cf20feee536dc7dbfd04378e5b2e089ca68629f47cab7e60` |
| download | https://github.com/aldaeny/CloudTV-Android-app/releases/download/v5.2.0-debug/app-debug.apk |
| official icon PNG | 1,140,311 bytes, SHA-256 `b6c052fb53a4555a2969df0f1b80dd32b8ef9b198f55e4649d107ea746f3ae4a` (identical to `docs/assets/cloudtv-icon-original-1254.png`) |
| debug keystore file | 2,666 bytes, SHA-256 `62eab930b5a8d6379b42a7e0945c828623a0596fd058fe8d4efe00c185bcbc93` (identical to the legacy project's key file) |
| artifact (build) | `Cloudtv-5.2.0-debug-apk`, `Cloudtv-5.2.0-release`, `cloudtv-identity-verification` on run 52275641943 |
| artifact (QA) | `cloudtv-rebuild-screenshots` (includes `identity-check.txt`) on run 52275641910 |

## 8. Signing and update compatibility

- **Debug signing**: stable repository debug key (`Cloudtv/debug.keystore`), certificate
  `SHA-256 7893f92f…2590`. Both `adb install` and `adb install -r` succeeded on the
  emulator; the second `-r` over the installed app returned `Success` and the package list
  still showed exactly one package: `package:co.cloudtv.app`.
- **Legacy package** `co.cloudtv.app.debug` (installed from earlier builds) has a different
  applicationId, so it cannot be updated in place — it must be uninstalled once. It will
  not collide with the new app; the user may remove it manually.
- **Production release build**: the published production `co.cloudtv.app` was signed with
  the owner's release key, which is not in this repository, so its certificate could not be
  compared here. Updating it with this debug APK works only if the installed app is signed
  with a matching key; otherwise Android reports a signature mismatch and the app must be
  uninstalled once first (data loss for that install). Release signing stays configured
  outside the repo as before.

## 9. Emulator verification (API 33 emulator, real device state)

| Test | Status | Evidence |
| --- | --- | --- |
| Clean install (`adb install`) | PASS | `INSTALL APP APK` succeeded in run 52275641910 |
| Update in place (`adb install -r` over installed app) | PASS | `Performing Streamed Install / Success` in `identity-check.txt` |
| Single package (no duplicate) | PASS | `pm list packages \| grep -i cloudtv` → only `package:co.cloudtv.app` (before and after update) |
| Package info | PASS | `dumpsys package co.cloudtv.app` → `versionCode=52 minSdk=24 targetSdk=35`, `versionName=5.2.0` |
| Launcher activity resolve | PASS | `co.cloudtv.app/.MainActivity` |
| MAIN/LAUNCHER activities matching cloudtv | PASS | only `co.cloudtv.app/.MainActivity` (single launcher entry) |
| Launch via launcher intent (`monkey -p co.cloudtv.app -c LAUNCHER 1`) | PASS | `Events injected: 1` (no error); `pidof` printed empty because it ran before the process spawned |
| Crash / ANR scan after all launches and tests | PASS | crash buffer empty, no `FATAL EXCEPTION` / `ANR in co.cloudtv.app` lines |
| Black screen on start (splash → intro → Home) | PASS | `intro-logo-en`, `intro-word-en`, `intro-done-en` screenshots: black intro stage with logo/wordmark, then Home (no hang) |
| Live with dead channel selected (ch1 beIN) | PASS | `live-connecting-en` (spinner + `Source: stream.cloudtv.co`) and `live-error-en` (classified timeout + Retry + `No signal` cards) |
| Live tab opening on a reachable channel | PASS | `live-auto-en`: Al Jazeera playing with real video frame; beIN cards marked `No signal` |
| Return from fullscreen keeps video | PASS | `live-after-fullscreen-en`: embedded player shows the Al Jazeera video frame after Back from fullscreen |
| Settings identity | PASS | `settings-ar`: About card shows official icon + `CLOUDTV` + `الإصدار 5.2.0 (52)` |
| Physical device | NOT TESTED | no device attached to CI |

Screenshots: https://github.com/aldaeny/CloudTV-Android-app/tree/qa-screenshots/screenshots

## 10. Known limitations / remaining issues

- **Dead stream sources are content, not identity**: 15 CMS rows point at
  `stream.cloudtv.co` (DNS → private `192.168.254.2`), 16 rows have an empty `stream_url`;
  the owner's website is stuck on the same sources. The app now labels them `No signal`,
  shows a classified timeout with Retry, and opens Live on the first reachable channel.
- **Vercel check** fails on every commit (pre-existing web-artifact deployment, unrelated to
  the Android app).
- **Release signing** is not in the repo, so release APK/AAB are unsigned in CI and an
  update over the production install could not be verified here.
- **Physical device** install/update and the launcher icon on the owner's device are
  NOT TESTED in CI.

## 11. Steps to update on a phone

1. Uninstall the old debug app once: `adb uninstall co.cloudtv.app.debug` (or via Settings).
2. If a production `co.cloudtv.app` is installed and was signed with a different key,
   uninstall it once (it cannot be updated by a debug-signed APK).
3. Install the new APK: `adb install -r app-debug.apk` (or open the release download link).
4. Verify: `adb shell dumpsys package co.cloudtv.app | grep -E "versionName|versionCode"` →
   `versionName=5.2.0`, `versionCode=52`; only one CLOUDTV icon appears.

## 12. Restore point

- Git: `4e6e5c0a377f4f06fa2c665483dd8566bb3e5a37` (previous state before this audit):
  `git checkout 4e6e5c0a377f4f06fa2c665483dd8566bb3e5a37 -- Cloudtv native-android .github artifacts/cloudtv/capacitor.config.ts`
- Full copy of the project folder before edits:
  `/scratchpad/identity-audit-backup-4e6e5c0/Cloudtv`

## 13. Commands used for verification

```bash
aapt2 dump badging app-debug.apk
apksigner verify --print-certs app-debug.apk
sha256sum app-debug.apk
adb install -r app-debug.apk
adb shell pm list packages | grep -i cloudtv
adb shell dumpsys package co.cloudtv.app | grep -E "versionCode=|versionName=|targetSdk=|minSdk="
adb shell cmd package resolve-activity --brief co.cloudtv.app
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER
adb shell monkey -p co.cloudtv.app -c android.intent.category.LAUNCHER 1
adb shell am instrument -w -r co.cloudtv.app.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -b crash
```

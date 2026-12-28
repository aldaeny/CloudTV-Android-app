# ARTIFACT_VERIFICATION_REPORT — CLOUDTV 5.2.0 artifacts

Baseline code commit: `2573f12ea2df5cff2c2ecd9a902f5d5545971e13` (current HEAD `20c9095`
is documentation-only on top of it). Verified data below comes from the GitHub Actions run
of `2573f12e` and from `identity-check.txt` published by the emulator QA run. New build
workflow hardening in this finalization is UNCOMMITTED and NOT EXECUTED yet — stated
explicitly where it matters.

## 1. Debug APK — verified

| Field | Value |
| --- | --- |
| File | `app-debug.apk` (release asset: `v5.2.0-debug/app-debug.apk`) |
| Local copy | `/scratchpad/CLOUDTV-5.2.0-debug.apk` |
| Size | 25,572,366 bytes (24.39 MiB) |
| SHA-256 | `80d8f1c356eb8367cf20feee536dc7dbfd04378e5b2e089ca68629f47cab7e60` |
| Package | `co.cloudtv.app` |
| Version name / code | `5.2.0` / `52` |
| Application label | `CLOUDTV` (and `application-label-ar:'CLOUDTV'`) |
| Launcher activity | `co.cloudtv.app.MainActivity` |
| Launcher icon | `res/mipmap-anydpi-v26/ic_launcher.xml` (adaptive, official artwork) |
| minSdk / targetSdk / compileSdk | 24 / 35 / 35 |
| Permissions | INTERNET, ACCESS_NETWORK_STATE |
| Native code | none |
| Signing | V2 debug certificate, DN `CN=Android Debug, O=Android, C=US`; certificate SHA-256 `7893f92f3fa00d2779017b72a8b8b4f212b4bf431475f5e8c7788f2426832590` |
| Build type | debug (stable repository debug keystore) |
| Build commit | `2573f12e` (same bytes republished from `20c9095` docs-only run) |
| Verification | aapt2 badging, apksigner, adb install, adb install -r, pm list, dumpsys, launcher resolve — all PASS |

## 2. Release APK and AAB — built by CI, UNSIGNED, BLOCKED for production

| Field | Release APK | Release AAB |
| --- | --- | --- |
| CI artifact | `Cloudtv-5.2.0-release` (run 52275641943) | same artifact |
| Signing | **UNSIGNED** | **UNSIGNED** |
| Label | must be labelled `CLOUDTV-5.2.0-release-unsigned.apk` | `CLOUDTV-5.2.0-release-unsigned.aab` |
| Content verification | NOT independently inspected here (binary artifacts are zipped on GitHub Actions and there is no shell here to unzip; CI compiles them from the same committed source) | NOT inspected (bundletool not available in CI session; NOT TESTED) |
| Size / SHA-256 | NOT EXTRACTED yet | NOT EXTRACTED yet |

Why not signed: the release signing configuration reads
`cloudtv.release.storeFile` / `cloudtv.release.storePassword` /
`cloudtv.release.keyAlias` / `cloudtv.release.keyPassword` (Gradle properties or the
`CLOUDTV_RELEASE_*` environment variables). None is present in the repository, and
`build-cloudtv.yml` did not forward any `CLOUDTV_RELEASE_*` secrets — so CI release outputs
are unsigned. No production keystore exists in the repository and none was generated here
(per the rules). **Signing blocker**: the official production keystore (and Play App
Signing status) must be supplied by the owner.

## 3. Signing audit

| Item | Finding |
| --- | --- |
| Debug keystore | `Cloudtv/debug.keystore` (2,666 bytes, SHA-256 `62eab930b5a8d6379b42a7e0945c828623a0596fd058fe8d4efe00c185bcbc93`), identical to the legacy project's key file |
| Release keystore in repo | none (no `*.jks`/`*.keystore` other than debug; no signing props in `gradle.properties`) |
| GitHub Secrets referenced | only `secrets.GITHUB_TOKEN` (publish job, legacy workflows). No `CLOUDTV_RELEASE_*` secret is referenced. Availability of repository secrets cannot be enumerated from this session (GitHub API requires auth here) — NOT VERIFIABLE |
| APK signing | debug V2 verified (`apksigner`) |
| AAB signing | unsigned (no release key) — NOT TESTED |
| Google Play App Signing | required for Play distribution; upload key must be provided by owner — BLOCKED |
| Upgrade compatibility with production `co.cloudtv.app` | requires the same signing certificate as the installed production app; that certificate is not in the repository — BLOCKED |
| Legacy `co.cloudtv.app.debug` | different applicationId → cannot be updated in place; uninstall once |

## 4. Local (uncommitted) workflow changes prepared for approval

- Build triggers narrowed to binary-affecting paths (documentation-only commits no longer
  rebuild or republish the APK).
- Optional release signing step: when `CLOUDTV_RELEASE_KEYSTORE_BASE64`,
  `CLOUDTV_RELEASE_STORE_PASSWORD`, `CLOUDTV_RELEASE_KEY_ALIAS`,
  `CLOUDTV_RELEASE_KEY_PASSWORD` secrets exist, the keystore is decoded to `$RUNNER_TEMP`
  (never printed) and passed to Gradle; otherwise CI prints the explicit
  `RELEASE SIGNING BLOCKED` message and builds unsigned artifacts.
- Named distribution files in `dist/`: `CLOUDTV-5.2.0-debug.apk`,
  `CLOUDTV-5.2.0-release.apk` + `.aab` (signed) or `CLOUDTV-5.2.0-release-unsigned.apk` +
  `.aab`; uploaded as artifacts `CLOUDTV-5.2.0-debug` and `Cloudtv-5.2.0-release`.
- Identity gate extended: namespace/applicationId/versionCode/versionName source checks,
  debug + release APK badging checks, Arabic label, icon resource assertion, unexpected
  launcher-resource rejection, single-debug-APK assertion, distribution-file name checks,
  signed/unsigned release detection.
- Status: NOT EXECUTED (requires approval to commit and push).

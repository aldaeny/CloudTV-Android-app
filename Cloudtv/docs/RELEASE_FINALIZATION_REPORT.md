# RELEASE_FINALIZATION_REPORT — CLOUDTV 5.2.0 (audit, local changes, evidence)

Status of this report: **local, uncommitted**. Nothing was committed, pushed, signed,
deployed or published in this phase (explicit approval pending). Baseline code commit:
`2573f12ea2df5cff2c2ecd9a902f5d5545971e13`; current HEAD: `20c9095` (documentation only).

## 1. Baseline and recovery checkpoint

| Item | Value |
| --- | --- |
| Branch / upstream | `premium-cloudtv` — up to date with `origin/premium-cloudtv` |
| HEAD | `20c9095` (docs) on top of baseline `2573f12e` |
| Working tree before edits | only pre-existing unrelated web-preview changes (`.gitignore`, deleted `CloudTV-1.5-fixed.zip`, `artifacts/cloudtv/vite.config.ts`, `package.json`, `pnpm-workspace.yaml`, untracked `index.html`) |
| Recovery checkpoint | copy of `Cloudtv/` at `/scratchpad/release-finalization-backup-20c9095/Cloudtv` (plus earlier `/scratchpad/identity-audit-backup-4e6e5c0/Cloudtv`, git restore point `4e6e5c0a377f4f06fa2c665483dd8566bb3e5a37`) |
| Preserved artifact | `/scratchpad/CLOUDTV-5.2.0-debug.apk` (25,572,366 bytes, SHA-256 `80d8f1c3…7e60`) |
| Preserved evidence | `qa-screenshots` branch (`identity-check.txt` + screenshots), audit report `IDENTITY_AUDIT_REPORT.md` |

## 2. Identity audit (verified from files and compiled artifact)

- `Cloudtv/app/build.gradle.kts`: `namespace = "co.cloudtv.app"`, `applicationId = "co.cloudtv.app"`, `versionCode = 52`, `versionName = "5.2.0"`, no `applicationIdSuffix`, no `versionNameSuffix`.
- `AndroidManifest.xml`: `android:label="@string/app_name"` (`CLOUDTV` in `values` and `values-ar`), `icon`/`roundIcon` = `@mipmap/ic_launcher`, `banner` = `@drawable/tv_banner`, `MainActivity` exported with MAIN/LAUNCHER + LEANBACK_LAUNCHER, `FullscreenPlayerActivity` not exported; permissions INTERNET + ACCESS_NETWORK_STATE; no providers, no deep links, no authorities.
- Launcher resources: `mipmap-anydpi/ic_launcher.xml`, `mipmap-anydpi-v26/ic_launcher.xml`, `drawable/ic_launcher_foreground.xml`, `drawable-nodpi/ic_launcher_square.png` (official artwork, 1,140,311 bytes, SHA-256 `b6c052fb53a4555a2969df0f1b80dd32b8ef9b198f55e4649d107ea746f3ae4a`), `drawable/tv_banner.xml`; no legacy launcher bitmaps.
- Legacy project `native-android/` preserved (not deleted); its `applicationIdSuffix` removed; its workflows (`build-native-android.yml`, `qa-emulator.yml`, `publish-debug-apk.yml`) trigger only on `native-kotlin`; `versionNameSuffix = "-debug"` remains there (legacy scope only).
- Capacitor config: `appId: co.cloudtv.app`, `appName: CLOUDTV`; its build workflow `build-apk.yml` runs on `main`/dispatch only.

## 3. Signing audit

- Debug keystore: `Cloudtv/debug.keystore` (tracked, 2,666 bytes, SHA-256 `62eab930…bc93`, same file as legacy project). Debug APK signed and verified: cert DN `CN=Android Debug, O=Android, C=US`, cert SHA-256 `7893f92f3fa00d2779017b72a8b8b4f212b4bf431475f5e8c7788f2426832590`.
- Release signing: configured via optional `cloudtv.release.*` / `CLOUDTV_RELEASE_*`; nothing in `Cloudtv/gradle.properties`, no keystore in repo, and `build-cloudtv.yml` forwarded no release secrets → CI release APK/AAB are **UNSIGNED**. GitHub Secrets cannot be enumerated from this session (API auth); only `secrets.GITHUB_TOKEN` is referenced in workflows.
- No production keystore was created (per rules). Play App Signing and upgrade-over-production compatibility are BLOCKED pending the owner's upload key.

## 4. Local uncommitted changes in this phase

| File | Change | Executed? |
| --- | --- | --- |
| `.github/workflows/build-cloudtv.yml` | Trigger paths narrowed to binary inputs (docs commits no longer rebuild); optional release-signing step from `CLOUDTV_RELEASE_*` secrets (base64 keystore in `$RUNNER_TEMP`, never printed; clear "RELEASE SIGNING BLOCKED" message when absent); named `dist/` artifacts (`CLOUDTV-5.2.0-debug.apk`, `CLOUDTV-5.2.0-release[-unsigned].apk/.aab`); identity gate extended (namespace/applicationId/versionCode/versionName source checks, debug + release badging, Arabic label, icon resource assertion, unexpected launcher-resource rejection, single debug APK, distribution names, signed/unsigned detection) | NOT EXECUTED (needs approved push) |
| `.github/scripts/qa-cloudtv-screens.sh` | Update-preserves-data marker check (`run-as` write before `install -r`, read after); stress suite added: 20 channel switches, 10 fullscreen cycles, 5 background/foreground transitions, network off/on recovery with screenshots | NOT EXECUTED (needs approved push) |
| `Cloudtv/docs/RELEASE_FINALIZATION_REPORT.md` | this report | — |
| `Cloudtv/docs/ARTIFACT_VERIFICATION_REPORT.md` | artifact + signing audit | — |
| `Cloudtv/docs/PLAYER_REGRESSION_REPORT.md` | player lifecycle evidence + pending stress tests | — |
| `Cloudtv/docs/STREAM_HEALTH_REPORT.md` | 36-channel source classification | — |
| `Cloudtv/docs/DEVICE_COMPATIBILITY_REPORT.md` | platform matrix + TV static audit | — |

No app source, resource, manifest, Gradle or visual asset was modified in this phase.

## 5. Root causes confirmed

1. Duplicate app: `.debug` applicationId suffix + two Android projects with the same
   identity + a third Capacitor identity (all fixed in `f354a46`/`2573f12e`, verified).
2. Silent black player: no overlay for READY-without-frame, `STATE_ENDED` mapped to silent
   `IDLE`, no first-frame watchdog (fixed in `4e6e5c0`).
3. Audio-only after fullscreen exit: fullscreen `PlayerView` detach clears the shared
   player's video surface and the embedded view never re-attached (fixed in `febe41d`).
4. Dead sports sources: authoritative DNS of `stream.cloudtv.co` returns private
   `192.168.254.2` (15 channels); 16 CMS rows have empty `stream_url`; 4 vlue.tv URLs return
   HTTP 403 to non-browser clients (see STREAM_HEALTH_REPORT.md).

## 6. Tests and evidence (actual)

| Check | Result | Evidence |
| --- | --- | --- |
| Build + unit tests + lint + assembleDebug/Release/bundle | PASS | build job on `2573f12e`, run 52275641943 |
| Identity gate (current committed version) | PASS | same run |
| Debug APK identity (aapt2/apksigner/dumpsys/pm/launcher resolve/install -r) | PASS | `identity-check.txt`, run 52275641910 |
| Emulator screenshots + 6 instrumented tests + crash scan | PASS | run 52275641910 |
| Release APK/AAB content inspection | NOT TESTED | binary artifacts zipped; no shell here; unsigned |
| New local workflow hardening & stress script | NOT EXECUTED | needs approved push |
| Physical phone / Android TV / LG webOS / bundletool AAB | NOT TESTED | no devices/tools in this session |

## 7. Gate table

| Gate | Status | Notes |
| --- | --- | --- |
| Identity | PASS | aapt2 + emulator |
| Duplicate installation prevention | PASS | single package, single MAIN/LAUNCHER activity |
| Debug APK | PASS | 25,572,366 bytes, SHA-256 `80d8f1c3…7e60` |
| Release APK | BLOCKED | built unsigned; production signing keystore missing |
| Release AAB | BLOCKED | unsigned; bundletool not run |
| Signing verification | PASS (debug) / BLOCKED (release) | debug cert SHA-256 recorded |
| Emulator installation | PASS | clean + `-r` update |
| Same-package upgrade | PASS | `Success`, single package; data-preservation marker NOT YET RUN |
| Player regression | PASS (existing scenarios) | 20 switches / 10 fullscreen cycles / bg-fg / network tests NOT TESTED (pending push) |
| Fullscreen recovery | PASS | `live-after-fullscreen-en` |
| Black-screen handling | PASS | intro + live connecting/error/auto captures, crash scan clean |
| Stream health audit | COMPLETE | STREAM_HEALTH_REPORT.md (36 rows classified) |
| Legacy workflow isolation | PASS | legacy workflows only on `native-kotlin` |
| CI identity gate | PASS (committed) / strengthened local version NOT EXECUTED | |
| Unit tests | PASS | run 52275641943 |
| Lint | PASS | run 52275641943 |
| Security checks | PASS (audit) | no secrets in repo; release keystore not present; `usesCleartextTraffic=true` remains a documented P2 (SECURITY_AUDIT.md SEC-01) |
| Physical device | NOT TESTED | |
| Android TV | NOT TESTED | static audit only |
| LG webOS | NOT TESTED | no webOS build |

## 8. Readiness verdict

- **Adequate for testing**: YES — debug APK is verified end-to-end on the emulator with the
  official identity, no duplicate install, working black-screen handling and fullscreen
  recovery.
- **Adequate for production distribution / Google Play**: NO — release APK/AAB are unsigned
  (no production keystore / Play App Signing upload key), release artifacts were not
  independently inspected, physical device and TV runs are not done, and most sports
  channels depend on the owner fixing `stream.cloudtv.co` DNS or CMS URLs.

## 9. Rollback

- Local changes only: `git checkout -- .github/workflows/build-cloudtv.yml .github/scripts/qa-cloudtv-screens.sh`
  and delete the five new `Cloudtv/docs/*_REPORT.md` files, or restore from
  `/scratchpad/release-finalization-backup-20c9095/Cloudtv`.
- Committed baseline rollback: `git checkout 4e6e5c0a377f4f06fa2c665483dd8566bb3e5a37 -- Cloudtv native-android .github artifacts/cloudtv/capacitor.config.ts`.

## 10. Approval checklist (what happens after "approved")

1. `git commit` the workflow + QA script + 5 docs (paths explicit; no `git add .`).
2. `git push origin premium-cloudtv` → GitHub Actions runs build (new identity gate, named
   artifacts, unsigned-release label) and emulator QA (identity-check with data marker,
   stress scenarios).
3. Read the run's `identity-verification.txt` / `identity-check.txt` / new screenshots and
   fill measured numbers (release artifact sizes/hashes, stress results).
4. Production signing: owner to supply the existing production keystore + passwords (or
   confirm none exists before any new key is created) and Play App Signing upload key.

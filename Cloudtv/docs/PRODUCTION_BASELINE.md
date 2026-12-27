# PRODUCTION_BASELINE — Cloudtv 5.0.0

Date of audit: 2026-12-26 (session). Auditor: independent re-verification pass.
Branch: `premium-cloudtv` · HEAD at audit start: `09514c8` ("Finalize visual QA report").

## 1. Verified facts (evidence-based)

| Fact | Evidence |
|---|---|
| Branch premium-cloudtv, clean app tree (no uncommitted Cloudtv/ files) | git status at audit time |
| Build pipeline green on final commit | GitHub Actions run for `09514c8`, job 160529485849, "Cloudtv rebuild build and tests" — compile + unit tests + lint + assembleDebug + assembleRelease + bundleRelease all PASSED |
| 16 JVM unit tests pass (ChannelsCatalogTest 7, PlayerErrorMapperTest 6, LayoutTest 3) | CI run artifact `cloudtv-rebuild-reports`, test XMLs green |
| 4 instrumented Compose UI tests pass | qa-cloudtv emulator runs, jobs 160521298037 and 160525795665, "Tests on emulator-5554" all passed |
| Lint 0 errors | CI build log "Lint passed" (after Media3 UnstableApi opt-ins) |
| Debug APK built | artifact `Cloudtv-5.0.0-debug-apk` |
| Release APK + AAB compile | artifact `Cloudtv-5.0.0-release` (unsigned) |
| Real video playback of ch17 (Al Jazeera) in embedded + fullscreen player | 10 real emulator screenshots on branch `qa-screenshots`; h264 decode activity in emulator logs |
| Clean playback mode (video only on black) | screenshot `player-clean-en.png` |
| versionCode 50 / versionName 5.0.0 / applicationId co.cloudtv.app | Cloudtv/app/build.gradle.kts (statically verified) |
| `stream.cloudtv.co` A record = **192.168.254.2 (private RFC1918)** | DoH query via dns.google/resolve (Status 0, Answer 192.168.254.2, TTL 300, authoritative via roman.ns.cloudflare.com) |
| `live-hls-apps-aja-fa.getaj.net` A = 34.126.227.175 (public, Google Cloud) | DoH query via dns.google/resolve |
| `stream.cloudtv.co` HTTPS unreachable from public networks | web_fetch probes: connection timeout (twice, on separate passes) |
| AJA playlist served: HTTP 200, application/vnd.apple.mpegurl | web_fetch of the m3u8 URL |

## 2. Previously claimed → independently verified status

| Claim | Verdict |
|---|---|
| compileDebugKotlin PASS | VERIFIED |
| Unit tests 16 PASS | VERIFIED |
| Lint 0 errors | VERIFIED |
| Debug APK PASS | VERIFIED |
| Release compile PASS (unsigned) | VERIFIED |
| Emulator QA PASS | VERIFIED |
| Al Jazeera video playback PASS | VERIFIED (video only) |
| Full/embedded player, favorites, search, settings, grouped categories | VERIFIED (code + screenshots + instrumented tests) |

## 3. Unverified claims / open limitations (unchanged by this phase unless noted)

| Item | Status |
|---|---|
| Audio playback (audible output, decoder init) | NOT TESTED — CI emulator starts with `-noaudio` |
| Android TV D-pad on emulator/device | NOT TESTED — no TV system image run performed |
| Physical device playback | NOT TESTED — no hardware available |
| ch1–ch16 playback | BLOCKED — host DNS misconfiguration (see forensic report) |
| Signed release / upgrade compatibility | BLOCKED — no signing credentials |
| Channel logos / artwork / EPG | MISSING — owner assets not supplied |

## 4. Confirmed defects at baseline

| ID | Severity | Description |
|---|---|---|
| D-01 | P3 | `MainActivity.attachBaseContext` is an empty override (dead code) |
| D-02 | P1 | All playback error kinds show one identical message; spec calls for classified Arabic messages |
| D-03 | P1 | No bounded automatic recovery for transient network failures (manual retry only) |
| D-04 | P1 (infra) | `stream.cloudtv.co` DNS publishes a private IP → 16 of 17 channels unreachable |
| D-05 | P2 (security) | `android:usesCleartextTraffic="true"` globally; all configured URLs are HTTPS |
| D-06 | P2 | No TV banner resource (LEANBACK_LAUNCHER present; banner attribute absent) |

## 5. Environment limits

- No shell, no local Gradle/SDK execution on this device; builds/tests run only via GitHub Actions.
- No Android TV system image exercised; no physical device; no signing credentials.
- No new CI runs this phase: pushing (even workflow/doc changes) requires explicit authorization per the engagement rules.

## 6. Dependency baseline (unchanged)

Gradle 8.9 · AGP 8.7.3 · Kotlin 2.0.21 · Compose BOM 2024.12.01 (ui 1.7.6) · Media3 1.5.1 · DataStore 1.1.1 · coroutines 1.9.0 · minSdk 24 · target/compile 35.

## 7. Initial release-readiness status

- Engineering: build/test/lint/visual gates green on CI evidence.
- Production release: NOT READY — blocked on real-device audio verification, Android TV remote verification, 16 unreachable channels (infrastructure), and signing credentials/authorization.

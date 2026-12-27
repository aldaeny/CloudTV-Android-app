# RELEASE_READINESS_CHECKLIST — Cloudtv 5.0.0

One checklist per release gate. States: ✔ done (with evidence), ✖ blocked,
☐ not started. Gates 1–2 rest on CI evidence at commit `09514c8`; the hardening
edits of this phase are uncommitted-until-authorized and are flagged where they
matter.

## Gate 1 — Build

| Item | State | Evidence |
|---|---|---|
| Kotlin compilation succeeds | ✔ | CI job 160529485849 (commit 09514c8) |
| Unit tests pass (16) | ✔ | same run; XML reports green |
| Lint 0 errors | ✔ | same run, "Lint passed" |
| Debug APK builds | ✔ | artifact `Cloudtv-5.0.0-debug-apk` |
| Release configuration compiles | ✔ | `assembleRelease` PASSED |
| AAB generation succeeds | ✔ | `bundleRelease` PASSED |
| Hardening edits re-verified on CI | ✖ | edits exist in working tree; push requires authorization |

## Gate 2 — Playback

| Item | State | Evidence |
|---|---|---|
| Authorized reachable streams validated | ✖ 1/17 | ch17 only; 16 blocked by DNS (STREAM_FORENSIC_REPORT) |
| Actual video playback verified | ✔ ch17 (PARTIAL overall) | qa-screenshots branch |
| Actual audio playback verified or explicitly blocked | ✖ explicitly NOT TESTED (emulator -noaudio) | PLAYER_HARDENING_REPORT C6 |
| Error handling works | ✔ (classified messages, bounded retry unit-tested) | RetryPolicyTest + live behavior on the blocked host |
| Retry behavior bounded | ✔ | RetryPolicyTest |
| Lifecycle transitions work | ✔ | instrumented + manual QA captures |

## Gate 3 — Android TV

| Item | State |
|---|---|
| TV launcher compatibility verified in manifest | ✔ (static) |
| D-pad navigation verified at runtime | ✖ NOT TESTED (DPAD_TEST_MATRIX empty) |
| All controls focusable | ✔ static audit |
| No focus traps | ☐ requires runtime pass |
| TV player verified | ✖ |
| Physical-device status | ✖ NOT TESTED (guide provided) |

## Gate 4 — Security

| Item | State |
|---|---|
| No committed secrets | ✔ |
| TLS validation preserved | ✔ (SEC-02) |
| Release debugging disabled | ✔ (debug-only QA extras) |
| Signing configuration validated | ✔ unsigned path verified; signed path requires credentials |
| Exported components reviewed | ✔ |
| Cleartext allowance reviewed | ⚠ P2 finding SEC-01 pending owner decision |
| Dependency vulnerability scan | ✖ no tooling in this environment |

## Gate 5 — Visual regression

| Item | State |
|---|---|
| Existing identity preserved | ✔ (VISUAL_REGRESSION_REPORT) |
| RTL preserved | ✔ |
| Existing screens retained | ✔ |
| No unapproved redesign | ✔ |
| Focus indicators consistent | ✔ static; runtime pass pending with Gate 3 |
| Screenshots captured | ✔ 10 emulator captures |

## Gate 6 — Release authorization

| Item | State |
|---|---|
| Production signing authorized | ✖ not authorized / no credentials |
| Certificate compatibility with published app | ☐ needs `apksigner verify` output |
| Signed artifact verified | ✖ |
| versionCode 50 / versionName 5.0.0 / co.cloudtv.app | ✔ verified in build config |
| Deployment authorization | ✖ not given |

## Verdict

ENGINEERING COMPLETE — RELEASE BLOCKED. Blockers: 16 unreachable channels
(infrastructure), audio verification (hardware), TV D-pad runtime pass (hardware),
signing credentials + authorization, and one authorized CI push to re-verify the
hardening edits.

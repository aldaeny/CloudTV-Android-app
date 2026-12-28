# PRECOMMIT_VALIDATION_REPORT — CLOUDTV 5.2.0 pre-commit validation

Phase: pre-commit validation of the **current working tree** (uncommitted). HEAD at start:
`20c9095303c15e013fe546fe66ee8345889807cf`; identity baseline:
`2573f12ea2df5cff2c2ecd9a902f5d5545971e13`; recovery checkpoint:
`4e6e5c0a377f4f06fa2c665483dd8566bb3e5a37`; backup:
`/scratchpad/release-finalization-backup-20c9095/Cloudtv`. No commit, push, deploy or
publish was performed.

## 1. Environment constraint (fundamental)

This device has no shell, JDK, Gradle, Android SDK, adb or emulator. GitHub Actions runs
only on pushed commits / dispatch of a pushed ref, and committing/pushing was withheld
pending approval. Consequently:
- **Executed here:** git tree audit, full-file review of the modified workflow and QA
  script, whitespace scan, live network probes (DoH, HTTP, browser fetch), CMS review.
- **BLOCKED (cannot execute without push):** current-tree Gradle build, APK/AAB inspection,
  bundletool, identity-gate negative tests, emulator installation/data preservation, QA
  stress execution. Historical CI evidence (runs 52275641943 / 52275641910, commit
  `2573f12e`) is referenced only as baseline and is not presented as current-tree results.

## 2. Defects found during this validation and corrected locally

| # | Defect (proven by inspection) | Correction |
| --- | --- | --- |
| D1 | QA identity checks were informational only (`|| true`), never failed the job | Assertion block added; mismatches set `TEST_STATUS=1` |
| D2 | Missing androidTest APK left `TEST_STATUS=0` (silent PASS) | Missing test APK now fails the run |
| D3 | App/test APK install failures only printed a warning | Install failures now fail the run |
| D4 | Network interruption had no cleanup; aborted run could leave emulator offline | `trap cleanup EXIT` always re-enables wifi/data |
| D5 | A failed screencap could leave a stale screenshot file | `shot()` deletes the target before capturing |
| D6 | State transitions relied on fixed sleeps only | `wait_for_focus` polls `ResumedActivity` with explicit timeout; used in captures, fullscreen round trip, 10-cycle loop, bg/fg loop, recovery |
| D7 | `pidof` after monkey ran before the process existed (empty in baseline report) | Poll loop before reading; resumed activity recorded and asserted |
| D8 | `Cloudtv/app/proguard-rules.pro` changes did not trigger the build workflow | Added to trigger paths |
| D9 | Build workflow could not sign releases even if secrets were added; and if signing secrets exist but the release APK is unsigned, it would have been named `-release.apk` | Signing step added; gate now fails when secrets are present but the release APK verifies unsigned, and fails when an `-unsigned` APK verifies as signed |
| D10 | Release APK/AAB count not asserted (wildcards could pick the wrong file) | Gate asserts exactly 1 debug APK, 1 release APK, 1 release AAB |

## 3. GitHub Actions YAML validation

No actionlint / yamllint / YAML parser could be run (no shell) — machine lint **BLOCKED**;
the complete 337-line workflow was read and reviewed manually (indentation consistent, no
tabs, no trailing whitespace, block scalars valid, all `${{ … }}` expressions paired).
GitHub's default shell for `run:` is `bash -eo pipefail`, which strengthens the checks below.

| # | Required check | Result | Reasoning |
| --- | --- | --- | --- |
| 1 | Missing `CLOUDTV_RELEASE_*` cannot fake a signed release | PASS (review) | Step sets `RELEASE_SIGNING_AVAILABLE=false` only if any of the four secrets is empty; names forced to `-unsigned`; gate asserts unsigned name exists AND does not verify as signed; fails if secrets present but APK unsigned |
| 2 | Debug cannot be mislabeled as release | PASS (review) | Debug and release come from separate Gradle outputs, copied to distinct `dist/` names; gate asserts file names by signing state |
| 3 | Unsigned artifacts always carry `-unsigned` | PASS (review) | Naming and assertions above |
| 4 | AAB and APK uploaded from actual locations | PASS (review) | Uploaded from `dist/…` created in the assemble step; gate `test -f` each expected file before upload; upload `if-no-files-found: error` |
| 5 | Wildcards cannot select the wrong APK | PASS (review) | Debug/release/AAB output counts asserted to be exactly 1; release `ls … | head -1` runs only after the count assertion |
| 6 | Docs-only commits do not trigger Android builds | PASS (review) | Trigger paths list only source/build/gradle/keystore/workflow files; `Cloudtv/docs/**` and `README.md` are not matched |
| 7 | Required tests cannot be silently skipped | PASS (review) | Compile, unit tests, lint steps exit with Gradle status; QA script now fails on missing test APK, install failures, identity assertion failures and crash hits |
| 8 | No secret printed or stored in logs | PASS (review) | Only env names/status echoed; passwords written to `$GITHUB_ENV` (not echoed); keystore decoded to `$RUNNER_TEMP` |
| 9 | Keystore files stay outside the repository | PASS (review) | Release keystore decoded to `$RUNNER_TEMP/cloudtv-release.keystore`; repo contains only the intended debug keystore |
| 10 | No path traversal / unsafe filenames | PASS (review) | All `dist/` filenames are literals; no secret or user input enters a path |

## 4. QA shell script validation

`bash -n` and ShellCheck could not be executed (no shell) — **BLOCKED (machine)**; manual
review performed on the full script (352 lines).

- `set +e` top-level is intentional so all evidence is collected; failures accumulate in
  `TEST_STATUS` and the script exits non-zero; explicit assertion failures set it.
- Network state restored by EXIT trap (D4).
- Stale screenshots removed before capture (D5).
- State transitions polled (`wait_for_focus`) (D6); `pidof` polled (D7).
- Quoting: all variables quoted; no unquoted globbing in paths.
- `|| true` remains only on informational report lines (tee/echo/logcat), not on gating
  assertions (D1–D3).
- Resume-worthy gaps documented: no ShellCheck result, no `bash -n` result (BLOCKED).

## 5. Identity gate — negative tests (static mapping; execution BLOCKED)

Each required negative case maps to a failing assertion in the gate; none could be executed
without a shell, so all are **NOT EXECUTED**:

| Negative case | Expected failure | Gate assertion |
| --- | --- | --- |
| Application ID changes | gate fails | source grep `applicationId` + badging `package:` |
| Namespace changes | gate fails | source grep `namespace` |
| Version Code changes | gate fails | source grep `versionCode` + badging |
| Version Name changes | gate fails | source grep `versionName` + badging |
| App label changes | gate fails | badging `application-label:'CLOUDTV'` |
| Arabic label changes | gate fails | badging `application-label-ar:'CLOUDTV'` |
| Launcher activity changes | gate fails | badging `launchable-activity` |
| `applicationIdSuffix` appears | gate fails | forbidden-identity grep |
| Legacy package identity appears | gate fails | forbidden-identity grep (`co.cloudtv.app.debug`, `com.cloudtv.client`) |
| Unexpected launcher icon appears | gate fails | `find` unexpected resources + `application-icon-480` assertion |
| Incorrect artifact name appears | gate fails | `test -f` on exact `dist/` names |
| Debug presented as release | gate fails | separate outputs + per-signing-state filename assertions |
| Unsigned presented as signed | gate fails | apksigner check against the signing flag (D9) |

## 6. Stream failure classification (executed live)

See STREAM_FAILURE_CLASSIFICATION.md. Fresh results: Al Jazeera WORKING (200, `#EXTM3U`,
813 ms); `stream.cloudtv.co` A = 192.168.254.2 (authoritative DoH) and no public response in
5 s (PUBLIC ACCESS UNAVAILABLE); 15 channels on that host; 16 MISSING URL; 4 `vlue.tv` URLs
HTTP 403 ACCESS DENIED (not equated with dead; cause unknown — UA/geo/bot possible).
Confirmed vs unknown explicitly separated in that report.

## 7. Final gates

| Gate | Status | Evidence |
| --- | --- | --- |
| YAML syntax | BLOCKED (manual review PASS; no parser) | full-file review |
| GitHub Actions lint | BLOCKED | no actionlint/shell |
| Shell syntax (`bash -n`) | BLOCKED (manual review PASS) | no shell |
| ShellCheck | BLOCKED | no shell |
| Current-tree build | BLOCKED | requires push/approval |
| Unit tests | BLOCKED (baseline PASS historical) | run 52275641943 |
| Android lint | BLOCKED (baseline PASS historical) | run 52275641943 |
| Debug APK inspection (current tree) | BLOCKED | not built yet |
| Release APK inspection (current tree) | BLOCKED | not built yet; signing BLOCKED (no keystore) |
| Release AAB inspection (current tree) | BLOCKED | not built yet |
| Bundletool validation | BLOCKED | tool absent |
| Identity positive test | BLOCKED (baseline PASS historical) | run 52275641910 |
| Identity negative tests | BLOCKED (static mapping complete) | section 5 |
| Duplicate prevention | BLOCKED (baseline PASS historical) | identity-check.txt |
| Data preservation | BLOCKED (automation prepared) | UPGRADE_DATA_PRESERVATION_REPORT.md |
| 20 channel switches | BLOCKED | script prepared |
| 10 fullscreen cycles | BLOCKED | script prepared |
| 5 background cycles | BLOCKED | script prepared |
| Network recovery | BLOCKED | script prepared |
| Black-screen handling | BLOCKED (baseline PASS historical) | run 52275641910 |
| Crash scan | BLOCKED (baseline PASS historical) | identity-check.txt |
| ANR scan | BLOCKED (baseline PASS historical) | identity-check.txt |
| Stream audit | PASS (live probes executed) | STREAM_FAILURE_CLASSIFICATION.md |
| Unrelated changes isolated | PASS | PRECOMMIT_DIFF_AUDIT.md |
| Release signing | BLOCKED | no production keystore/secrets |
| Physical device | NOT TESTED | — |
| Android TV | NOT TESTED | — |
| LG webOS | NOT TESTED | — |

## 8. Staging plan (not executed — no commit)

Proposed staging command with explicit paths:

```bash
git add .github/workflows/build-cloudtv.yml \
        .github/scripts/qa-cloudtv-screens.sh \
        Cloudtv/docs/RELEASE_FINALIZATION_REPORT.md \
        Cloudtv/docs/ARTIFACT_VERIFICATION_REPORT.md \
        Cloudtv/docs/PLAYER_REGRESSION_REPORT.md \
        Cloudtv/docs/STREAM_HEALTH_REPORT.md \
        Cloudtv/docs/DEVICE_COMPATIBILITY_REPORT.md \
        Cloudtv/docs/PRECOMMIT_DIFF_AUDIT.md \
        Cloudtv/docs/FINAL_ARTIFACT_INSPECTION.md \
        Cloudtv/docs/UPGRADE_DATA_PRESERVATION_REPORT.md \
        Cloudtv/docs/PLAYER_STRESS_EXECUTION_REPORT.md \
        Cloudtv/docs/STREAM_FAILURE_CLASSIFICATION.md \
        Cloudtv/docs/PRECOMMIT_VALIDATION_REPORT.md
git diff --cached --stat
```

Excluded from staging: `.gitignore`, `CloudTV-1.5-fixed.zip`, `artifacts/cloudtv/vite.config.ts`,
`package.json`, `pnpm-workspace.yaml`, `index.html`.

Proposed commit message: `fix(cloudtv): validate release artifacts and harden identity QA`

## 9. Final classifications

- Working tree changes: **SAFE TO COMMIT** (local review of workflow/script; no app source
  changed; execution gates still pending CI).
- Push: **SAFE TO PUSH AFTER APPROVAL**.
- Publication/release: **BLOCKED FOR PRODUCTION** and **BLOCKED FOR GOOGLE PLAY** (unsigned
  release, no production keystore, untested on device/TV/Play).
- Debug build: **SAFE FOR DEBUG TESTING** (baseline APK verified; current-tree rebuild
  pending CI).

## 10. Assumptions and unavailability

- GitHub Actions default shell `bash -eo pipefail` assumed for reviewing workflow steps.
- No shell/JDK/Gradle/Android SDK/adb/emulator/actionlint/yamllint/bundletool/ShellCheck
  available in this session and no authorization to push, so every execution-dependent gate
  is BLOCKED until approved commit + push.
- APK/AAB from the current tree do not exist yet; no hash or size of a current-tree artifact
  is claimed.

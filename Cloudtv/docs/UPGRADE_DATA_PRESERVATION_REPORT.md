# UPGRADE_DATA_PRESERVATION_REPORT — CLOUDTV 5.2.0

## Status

**BLOCKED / NOT EXECUTED for the current tree.** No Android emulator or `adb` exists in
this environment, and building/installing the current-tree debug APK requires GitHub
Actions on a pushed commit (commit/push withheld pending approval). No result is claimed.

## Baseline evidence (historical, commit `2573f12e`, run 52275641910)

| Check | Result |
| --- | --- |
| Clean install (`adb install`) | PASS |
| Update install (`adb install -r` over installed app) | PASS (`Success`) |
| Single package after update | PASS (`package:co.cloudtv.app` only) |
| Data preservation across update | **NOT TESTED in baseline** — the baseline script had no marker check |

## Prepared automation (local, uncommitted, first execution after approval)

`.github/scripts/qa-cloudtv-screens.sh` now:

1. writes an app-private marker before the update:
   `adb shell run-as co.cloudtv.app sh -c 'mkdir -p files && echo cloudtv-upgrade-marker > files/upgrade-check.txt'`
2. runs `adb install -r "$APP_APK"` (same signed APK);
3. reads the marker back after the update and re-checks it in the assertion block;
4. fails the QA job (exit 1) if the marker is missing or changed, if any package other than
   `co.cloudtv.app` matches `cloudtv`, or if `co.cloudtv.app.debug` appears.

## Required observations on execution

Device model / API level, install output, `pm list packages`, marker checksum before and
after, launcher resolve, resumed activity, crash/ANR scan. Must be recorded from the real
CI run — not fabricated here.

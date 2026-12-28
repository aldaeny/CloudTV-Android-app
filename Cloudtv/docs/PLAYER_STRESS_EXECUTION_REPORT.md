# PLAYER_STRESS_EXECUTION_REPORT — CLOUDTV 5.2.0

## Execution status

**NOT EXECUTED for the current working tree.** The emulator QA workflow runs only from a
pushed commit and local shell/emulator is unavailable here. Baseline emulator evidence
(commit `2573f12e`, run 52275641910) is listed separately as historical and is not evidence
for the new local script changes.

## Baseline verified scenarios (commit `2573f12e`, run 52275641910)

- Splash → intro → Home (`intro-logo-en`, `intro-word-en`, `intro-done-en`).
- Live on reachable channel plays video (`live-auto-en`).
- Dead channel: connecting overlay + classified timeout + Retry (`live-connecting-en`,
  `live-error-en`).
- Fullscreen entry/exit restores embedded video (`live-after-fullscreen-en`).
- 6 instrumented Compose tests PASS; crash/ANR scan clean.

## New stress scenarios prepared in `.github/scripts/qa-cloudtv-screens.sh` (local, unexecuted)

| Scenario | Automation added | Verification method | Status |
| --- | --- | --- | --- |
| 20 consecutive channel switches | 20 card taps (alternating cards) | screenshot `live-after-20-switches-en`, `pidof` process check, crash scan | NOT TESTED |
| 10 fullscreen enter/exit cycles | tap fullscreen button → poll fullscreen activity → Back → poll MainActivity (×10) | per-cycle failure counter fails QA; screenshot `live-after-10-fullscreen-cycles-en` | NOT TESTED |
| 5 background/foreground cycles | HOME → relaunch → poll MainActivity (×5) | failure fails QA; screenshot `live-after-5-bg-fg-en` | NOT TESTED |
| Network disconnect/reconnect | disable wifi+data → screenshot → re-enable → screenshot; EXIT trap always restores connectivity | focus check after reconnect; screenshots `live-offline-en`, `live-recovered-en` | NOT TESTED |
| Loading / timeout / retry states | existing `live-connecting-en` / `live-error-en` captures | screenshots | historical PASS; re-run pending |
| Process / foreground verification | `wait_for_focus` polling `dumpsys activity activities` (explicit timeout, no bare sleeps for state) | assertions fail the job | NOT TESTED |
| Crash / ANR scan | `adb logcat -d -b crash`, `FATAL EXCEPTION`/`ANR in co.cloudtv.app` scan; crash hits now fail QA | appended to `identity-check.txt` | NOT TESTED |

Synchronization: focus transitions are polled with explicit timeouts (`wait_for_focus`);
fixed sleeps remain only for UI/content settling (intro duration, video start, capture
waits) and are documented as such.

## Limitation

Only one authorized working source exists (Al Jazeera; see STREAM_FAILURE_CLASSIFICATION.md),
so multi-source playback and switching between two playing channels cannot be tested; the
20-switch test switches between the two beIN cards (dead sources) which exercises the
selection/play/error path, not multi-video playback.

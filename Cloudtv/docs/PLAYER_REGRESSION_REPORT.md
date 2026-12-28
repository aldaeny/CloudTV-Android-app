# PLAYER_REGRESSION_REPORT — CLOUDTV playback lifecycle

Baseline code: `2573f12e` (player fixes landed in `4e6e5c0`, `febe41d`). Evidence below is
from the real emulator QA run of `2573f12e`
(https://github.com/aldaeny/CloudTV-Android-app/actions/runs/52275641910) and the
published `identity-check.txt` / screenshots on the `qa-screenshots` branch. Anything not
yet executed is marked NOT TESTED — nothing is claimed without a run.

## 1. Verified on the emulator (API 33, Pixel 6 profile, run 52275641910)

| Scenario | Result | Evidence |
| --- | --- | --- |
| Cold start: Android splash → intro → Home | PASS | `intro-logo-en`, `intro-word-en`, `intro-done-en` screenshots; no hang, crash buffer empty |
| Intro timeline (5 s) and completion callback | PASS | instrumented test `introScreenPlaysForItsTimelineThenFinishes` |
| Home → Live, working channel plays | PASS | `live-auto-en` (Al Jazeera real video frame), `live-after-fullscreen-en` |
| Dead channel: connecting state (no silent black) | PASS | `live-connecting-en` (spinner + `Source: stream.cloudtv.co`) |
| Dead channel: classified timeout + Retry button | PASS | `live-error-en` (`The connection to the stream timed out`, Retry, source host) |
| Fullscreen entry → Back → embedded video still visible | PASS | `live-after-fullscreen-en` (video frame present after return) |
| Fullscreen controls overlay and clean playback | PASS | `player-controls-en`, `player-clean-en` |
| Live channel grid, search and channel switching | PASS | instrumented test `liveScreenChannelSearchFiltersGrid`, `live-auto-en` |
| Crash / ANR scan after all launches, captures and tests | PASS | `identity-check.txt` → crash buffer empty, no `FATAL EXCEPTION` / `ANR in co.cloudtv.app` |
| Single ExoPlayer instance / stop on leaving Live | PASS (static + prior QA) | `PlayerManager` single shared instance; `DisposableEffect` stop on Live dispose; release on finishing |

## 2. Code-level lifecycle audit (read, not a runtime test)

- One shared `ExoPlayer` in `PlayerManager`; `play()` rejects the same channel while already
  loading/buffering/ready; bounded auto-retry (`RetryPolicy`, max 2, transient kinds only).
- 10 s first-frame watchdog (surfaces `TIMEOUT`; stays armed through `STATE_READY` until
  `onRenderedFirstFrame`; skipped only for true audio-only streams); `STATE_ENDED` maps to
  `UNAVAILABLE` error instead of silent `IDLE`.
- `CloudPlayerSurface` re-binds its `PlayerView` on `ON_RESUME` (restores the video surface
  after the fullscreen `PlayerView` clears it on detach) and releases only its own surface
  via `AndroidView.onRelease`.
- Leaving Live (tab change or Back) stops playback and clears the media item; backgrounding
  pauses unless the fullscreen activity is active; release on `MainActivity.onDestroy`
  when finishing.

## 3. Stress scenarios added in this finalization (UNCOMMITTED — NOT EXECUTED YET)

Added to `.github/scripts/qa-cloudtv-screens.sh` (runs only after an approved push):

| Scenario | Added automation | Status |
| --- | --- | --- |
| 20 consecutive channel switches | 20 card taps alternating beIN 1 / beIN 2 + screenshot `live-after-20-switches-en` + process check | NOT TESTED (pending push) |
| 10 fullscreen enter/exit cycles | 10 × (tap fullscreen button → Back) + screenshot `live-after-10-fullscreen-cycles-en` | NOT TESTED (pending push) |
| 5 background/foreground transitions | HOME + relaunch ×5 + screenshot `live-after-5-bg-fg-en` | NOT TESTED (pending push) |
| Network interruption and recovery | disable wifi/data → screenshot `live-offline-en` → re-enable → screenshot `live-recovered-en` | NOT TESTED (pending push) |
| Long playback stability | not automated (emulator runtime limits) | NOT TESTED |

## 4. Remaining limitations

- Emulator audio output is not exercised (`-noaudio` in CI); audible checks are NOT TESTED.
- Only Al Jazeera can be played reliably (see STREAM_HEALTH_REPORT); rapid switching
  between two playing channels cannot be tested until a second working source exists.
- Physical device playback behaviour is NOT TESTED.

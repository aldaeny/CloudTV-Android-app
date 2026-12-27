# PERFORMANCE_STABILITY_REPORT — Cloudtv 5.0.0

Rule: measure rather than assume. This environment can execute builds only
through GitHub Actions (no shell, no local Gradle); an emulator run for
performance scenarios requires an authorized push. Everything not measured is
explicitly NOT TESTED — nothing below is estimated.

## E1. Startup performance

| Metric | Result | Evidence |
|---|---|---|
| Cold start → first screen | NOT TESTED | requires `adb shell am start -W` timing or Macrobenchmark; no device run |
| Time to first video frame | NOT TESTED | requires logcat timing (`ExoPlayerImpl` init → first frame) on a device |
| Player init latency | NOT TESTED | same |
| Channel switching latency | NOT TESTED | same |

Static observations (no claims of measured values):
- Startup path is light: one Activity, one lazy `AppContainer`, DataStore read
  happens in a background scope; the catalog is a static in-memory list.
- No blocking I/O on the main thread was found in the startup path.

## E2. Resource consumption

| Item | State |
|---|---|
| Memory profiling | NOT TESTED (no device/CI profiling run) |
| Leak inspection | Static review only: a single ExoPlayer is held by `PlayerManager`, released on `onDestroy(isFinishing)`; `release()` also clears the `playerFlow` and state. Compose surfaces bind/unbind through `playerFlow`, so no view holds a released player. |
| Recomposition audit | Static: player state is a single collected StateFlow per screen; `Crossfade` only on the channel name; no obvious whole-screen recomposition on every playback tick (state object is immutable and coarse). Precise verification requires the Layout Inspector — NOT TESTED. |
| Background consumption | Player pauses on `onStop` (except the fullscreen-transition case); no foreground service, no wake locks. |
| Image loading | No image library; the logo placeholder is a vector — no network image loads on the list screens. |

## E3. Stability scenarios

| Scenario | Result |
|---|---|
| 10 / 30 consecutive channel switches | NOT TESTED on device. Logic verified by unit tests (cyclic next/previous, unique ids, same-channel guard prevents duplicate playback). |
| Repeated fullscreen transitions | PARTIAL — exercised manually in the emulator QA run (embedded→fullscreen→back several times during screenshot captures) without crash; not a scripted N-cycle run. |
| Network interruption | PARTIAL — the 16-channel DNS-blocked host exercised the full error path repeatedly on real CI runs; recovery policy now bounded and unit-tested (RetryPolicyTest). |
| App recreation | PARTIAL — QA script `force-stop` + relaunch 10× per screenshot run without incident (screenshots produced each time). |
| Low memory | NOT TESTED beyond `onLowMemory` pause handling. |
| Extended playback | NOT TESTED (longest continuous observed ≈ the length of one screenshot capture; no soak run). |

## E4. Regression protection (verified on CI, pre-phase commit 09514c8)

Categories, live channels, embedded player, full player, favorites, search,
settings, RTL and grouped categories are covered by 16 JVM tests + 4
instrumented Compose tests, all passing (CI evidence in CI_VALIDATION_REPORT).
The hardening changes in this phase (error messages, bounded retry, dead-code
removal) are additive and unit-tested, but the full pipeline has not re-run
against them yet — pending an authorized push (explicitly noted in the report).

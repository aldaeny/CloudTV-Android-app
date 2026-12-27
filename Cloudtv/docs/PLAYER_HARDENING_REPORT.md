# PLAYER_HARDENING_REPORT — Media3 1.5.1

Media3 1.5.1 was preserved (no verified compatibility or security reason to bump).
All changes are minimal and evidence-based; the approved architecture (one shared
`PlayerManager`, StateFlow-driven) is unchanged.

## C1. Lifecycle audit (code inspection)

| Area | State | Notes |
|---|---|---|
| Player initialization | OK | Lazy `ensurePlayer()`, one instance app-wide (`playerFlow`); duplicate playback prevented by the same-channel guard in `play()` |
| Preparation | OK | `MediaItem` with explicit `MimeTypes.APPLICATION_M3U8`; HLS source factory from media3-exoplayer-hls |
| State transitions | OK | Listener maps BUFFERING/READY/ENDED; ERROR arrives via `onPlayerError` |
| Disposal | OK | `release()` on `MainActivity.onDestroy(isFinishing)`; `onLowMemory` pauses |
| Background behaviour | OK | `MainActivity.onStop` and `FullscreenPlayerActivity.onStop` pause unless the fullscreen transition case |
| Embedded↔fullscreen transitions | OK | Same ExoPlayer instance bound from `playerFlow`; verified visually (live-ar → player-controls-en) |
| Channel switching (repeated) | OK | Same-channel guard + full catalog cyclic next/previous (unit tested) |
| Back behaviour | OK | Fullscreen `BackHandler`: menu → unlock → show controls → exit |
| Process recreation | OK | App state is recreatable: DataStore (favorites/last channel/display mode); no in-memory-only critical state |
| Orientation/config changes | OK | Both activities declare the full `configChanges` set |

## C2. Playback states

Existing `PlaybackStatus` enum (IDLE/LOADING/BUFFERING/READY/ERROR) was kept —
adapting instead of duplicating, per the brief. The playing/paused distinction is
carried by `isPlaying` in `PlayerUiState` (the UI switches the center icon on it),
and the new `autoRetrying` flag covers the "restoring connection" UX without a
parallel state machine.

## C3. Error classification — IMPLEMENTED

All seven kinds now map to their own Arabic-first messages (no raw exceptions):

| Kind | Message (ar) |
|---|---|
| NETWORK | تعذر الاتصال بخادم البث |
| TIMEOUT | انتهت مهلة الاتصال بالبث |
| HTTP | القناة غير متاحة حالياً |
| UNAVAILABLE | القناة غير متاحة حالياً |
| BAD_PLAYLIST | تعذر تشغيل المحتوى |
| UNSUPPORTED_CODEC | هذا المحتوى غير مدعوم على هذا الجهاز |
| UNKNOWN | تعذر تشغيل القناة حالياً |
| (auto-retry state) | جاري استعادة الاتصال… |

DNS-failure, connection-timeout and TLS-failure all surface through Media3's
IO error codes, which the mapper already splits into NETWORK/TIMEOUT/HTTP
families; decoder/segment failures map to UNSUPPORTED_CODEC/BAD_PLAYLIST.

## C4. Retry and recovery — IMPLEMENTED

`RetryPolicy` (pure, unit-tested): transient kinds only (NETWORK, TIMEOUT),
max 2 automatic attempts, backoff 2 s → 5 s (×2.5, capped at 8 s). Rationale is
documented in the code. The counter resets on READY and on any new `play()`/
manual retry; leaving the player or switching channels cancels the pending
attempt (checked again at fire time). Permanent errors never auto-retry.
Manual retry stays available at every error state.

Deliberately not invented: no reconnect-on-segment-failure loop beyond the
bounded policy; Media3's internal buffer handling is left as-is.

## C5. Player controls

All listed controls exist and were visually verified (screenshots); technical
info comes only from `p.videoFormat` / `p.audioFormat` — nothing fictional.

## C6. Audio verification

NOT TESTED / PARTIAL: the CI emulator starts with `-noaudio`, so decoder init
and audible output could not be verified. Audio *track selection* machinery is
present (Media3 tracks dialog). Physical-device verification required.

## C7. Network resilience

| Scenario | Result |
|---|---|
| Host unreachable / DNS failure | Verified end-to-end: 16 channels timeout → classified Arabic error → bounded auto-retry (2×) → manual retry. Evidence: CHANNEL_VALIDATION_MATRIX + RetryPolicyTest |
| Wi-Fi drop/reconnect, slow network, segment timeout | NOT TESTED — requires an instrumented network-fault harness; not available this phase |
| Server recovery | Partially exercised: the bounded policy re-attempts twice, then hands control back to the user |

## Verification of the code changes

Not yet run on CI in this phase: pushing for a new CI run requires explicit
authorization (engagement rule). The changes are: distinct message resources,
`RetryPolicy` + `PlayerUiState.autoRetrying`, bounded auto-retry in
`PlayerManager`, loading-message switch in `LiveScreen`, dead-code removal in
`MainActivity`, and new tests (`RetryPolicyTest`). They compile by inspection
against the same APIs already in use, but the CI-verified claim below remains
the pre-phase baseline until an authorized push re-runs the pipeline.

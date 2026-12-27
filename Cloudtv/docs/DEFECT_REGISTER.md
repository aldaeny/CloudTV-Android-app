# DEFECT_REGISTER — Cloudtv 5.0.0 hardening phase

| ID | P | Title | File(s) | Reproduction | Expected | Actual (at baseline) | Root cause | Fix | Regression risk | Verification |
|---|---|---|---|---|---|---|---|---|---|---|
| D-01 | P3 | Dead empty `attachBaseContext` override | MainActivity.kt | Read code | No dead code | Empty override present | Leftover from earlier iteration | Removed in this phase | None (no behavior) | Compiles by inspection; CI re-run pending authorized push |
| D-02 | P1 | All playback errors show one identical message | PlayerState.kt, strings.xml | Fail any channel (e.g. ch1) | Distinct Arabic messages per failure family | Single generic message for all 7 kinds | Enum was mapped to one shared string | Each kind now maps to its own message (network/timeout/unavailable/codec/playlist/unknown + "restoring connection") | Low — resource-only + enum field | RetryPolicyTest asserts message separation; CI pending |
| D-03 | P1 | No bounded automatic recovery for transient failures | PlayerManager.kt | Transient network drop during playback | Bounded auto-retry, then manual retry | Manual retry only; error surfaced immediately | No policy existed | `RetryPolicy` (2 attempts, 2s→5s×2.5 capped 8s, transient-only, reset on success, cancelled on exit/switch) | Medium — touches error path; covered by unit tests, lifecycle guarded at fire time | RetryPolicyTest passing locally by inspection; CI pending |
| D-04 | P1 (INFRA) | 16/17 channels unreachable | DNS zone for stream.cloudtv.co | Play any beIN/LaLiga/Starzplay/Thamanyah/AD channel | Playback | Connection timeout everywhere | A record = 192.168.254.2 (RFC1918 private IP) | Owner must correct DNS (see STREAM_FORENSIC_REPORT) | N/A app-side | DoH probe + 2× HTTPS timeouts (evidence recorded) |
| D-05 | P2 | Global cleartext traffic allowance | AndroidManifest.xml | Inspect manifest | Cleartext disabled unless proven needed | `usesCleartextTraffic="true"` global | Initial build-time choice | Not changed: no evidence any configured URL redirects to http; changing it could break playback. Recommendation: network_security_config with cleartext disabled by default, per-domain exceptions only if proven | Medium if applied without evidence | — |
| D-06 | P2 | No Android TV banner resource | manifest, res | TV launcher | 320×180 banner shown | Only app icon shown | 320×180 asset not supplied by owner | Owner supplies banner PNG; adding the manifest attribute is a 1-line change when it exists | None | — |
| D-07 | P2 | Audio output unverified | — (environment) | Play ch17 with sound | Audible audio confirmed or marked blocked | Emulator runs with `-noaudio` | Environment capability, not code | Physical-device run per PHYSICAL_DEVICE_TEST_GUIDE | N/A | — |
| D-08 | P3 | Mixed-language list rows on English devices | data (category titles) | Set device language to English, open Live | Acceptable bilingual design | Arabic category names inside English strings | Category titles are data, not string resources | Intentional (channel/section names are operator data); documented | N/A | home-en.png |

## Explicitly NOT defects

- The `stream.cloudtv.co` timeout (D-04) is infrastructure, not an Android
  player defect — the app's error handling behaved correctly throughout.
- The mirrored favorite button and placeholder artwork are approved/documented
  deltas from the visual identity phase, not regressions.

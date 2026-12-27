# CHANNEL_VALIDATION_MATRIX — 17 configured channels

States: PASS / FAIL / BLOCKED / NOT TESTED / PARTIAL.
Evidence sources: DNS DoH probe (dns.google), HTTPS probes, CI emulator run with
real playback (qa-screenshots branch), CI logs.

`stream.cloudtv.co` resolves to the private address 192.168.254.2 (see
STREAM_FORENSIC_REPORT.md), so every channel on that host shares one DNS verdict;
the host was not repeatedly probed (engagement rule: do not stress an
unavailable server). All URLs are the user-configured originals, unmodified.

| # | Channel ID | Name | DNS | HTTPS | Manifest | Video | Audio | Embedded | Full | Error category | Evidence |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ch1 | beIN SPORTS 1 | FAIL (private A record) | BLOCKED (host unreachable) | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout (network) | DoH answer + 2× HTTPS timeouts |
| 2 | ch2 | beIN SPORTS 2 | FAIL (same record) | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 3 | ch3 | beIN SPORTS 3 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 4 | ch4 | beIN SPORTS 4 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 5 | ch5 | beIN SPORTS 5 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 6 | ch6 | beIN SPORTS 6 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 7 | ch7 | beIN SPORTS 7 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 8 | ch8 | beIN SPORTS 8 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 9 | ch9 | LaLiga 1 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 10 | ch10 | LaLiga 2 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 11 | ch11 | Starzplay Sports 1 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 12 | ch12 | Starzplay Sports 2 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 13 | ch13 | Thamanyah 1 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 14 | ch14 | Thamanyah 2 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 15 | ch15 | Thamanyah 3 | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 16 | ch16 | AD SPORT 1 HD | FAIL | BLOCKED | BLOCKED | BLOCKED | BLOCKED | Not reachable | Not reachable | Connection timeout | Shared host/DNS |
| 17 | ch17 | Al Jazeera | PASS (34.126.227.175 public) | PASS (HTTP 200) | PASS (valid m3u8, consumed by Media3) | PASS (real h264 frames decoded + rendered in emulator) | NOT TESTED (emulator `-noaudio`) | PASS (embedded player, live-ar.png) | PASS (player-controls-en.png, player-clean-en.png) | — (no error) | qa-screenshots branch + CI logs |

## Summary

- Reachable and validated end-to-end (video): 1 / 17.
- Blocked by one DNS misconfiguration: 16 / 17.
- Audio: NOT TESTED anywhere (no audible-output environment available).

## What would change the verdicts

1. Owner corrects the `stream.cloudtv.co` A record → HTTPS/M manifest/Video columns
   can be re-tested for ch1–ch16 (URLs stay untouched; no app change needed).
2. A run with audible output (physical device or emulator without `-noaudio`)
   closes the audio column.
3. An Android TV emulator/device run closes D-pad and TV columns.

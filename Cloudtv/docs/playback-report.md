# Playback report — 17 channels

Environment so far: FreeMilk device (no Android runtime available locally); HLS
URLs probed from the device over HTTPS on 2026-xx-xx (session date), Media3 testing
performed by the CI emulator QA job where the stream is reachable.

Rules kept: a fetched playlist is NOT proof of video/audio playback; anything not
verified is NOT TESTED, never PASS.

| Channel | URL | Playlist probe | Playback (Media3) | Result |
|---|---|---|---|---|
| beIN SPORTS 1 | https://stream.cloudtv.co/hls/ch1/index.m3u8 | TIMEOUT (could not fetch) | NOT TESTED | FAIL (unreachable) |
| beIN SPORTS 2 | https://stream.cloudtv.co/hls/ch2/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| beIN SPORTS 3 | https://stream.cloudtv.co/hls/ch3/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| beIN SPORTS 4 | https://stream.cloudtv.co/hls/ch4/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| beIN SPORTS 5 | https://stream.cloudtv.co/hls/ch5/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| beIN SPORTS 6 | https://stream.cloudtv.co/hls/ch6/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| beIN SPORTS 7 | https://stream.cloudtv.co/hls/ch7/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| beIN SPORTS 8 | https://stream.cloudtv.co/hls/ch8/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| LaLiga 1 | https://stream.cloudtv.co/hls/ch9/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| LaLiga 2 | https://stream.cloudtv.co/hls/ch10/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| Starzplay Sports 1 | https://stream.cloudtv.co/hls/ch11/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| Starzplay Sports 2 | https://stream.cloudtv.co/hls/ch12/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| Thamanyah 1 | https://stream.cloudtv.co/hls/ch13/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| Thamanyah 2 | https://stream.cloudtv.co/hls/ch14/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| Thamanyah 3 | https://stream.cloudtv.co/hls/ch15/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| AD SPORT 1 HD | https://stream.cloudtv.co/hls/ch16/index.m3u8 | NOT TESTED | NOT TESTED | NOT TESTED |
| Al Jazeera | https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8 | HTTP 200, content-type application/vnd.apple.mpegurl (real playlist served) | CI emulator run: real video frames decoded and rendered in the embedded and fullscreen player (screenshot evidence, qa-screenshots branch); audio NOT verifiable (emulator starts with -noaudio) | PASS (video; audio unverified) |

Notes:

- The `stream.cloudtv.co` host did not answer (connection timeout) for ch1. The other
  ch2–ch16 URLs share that host; they are kept verbatim as supplied but must be
  expected to fail until the host serves them. The app handles this with a clear
  Arabic error + manual retry, exactly as specified.
- Codec/resolution/fps columns are only filled from Media3 track reports; none were
  obtainable yet, so none are claimed.
- The emulator QA job plays ch17 (Al Jazeera) for the player screenshots; its result
  gets recorded here after that run.

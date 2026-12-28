# Black screen on Live — forensics, fix and evidence

Scope of this change: playback failure reporting only. No stream URL, channel id, CMS
contract, signing config or version number was changed.

## 1. What the user reported

A channel opened on the Live tab showed a black player surface with no clear outcome.
The screenshot showed the Live screen with the embedded player black.

## 2. Forensic findings (already on record in this repo)

| # | Finding | Evidence source |
| --- | --- | --- |
| F1 | 16 of the 17 seed channels use `https://stream.cloudtv.co/hls/chN/index.m3u8`. The authoritative DNS zone of `stream.cloudtv.co` publishes the **private RFC 1918 address `192.168.254.2`**, so from any public/mobile network those 16 streams are unreachable. | `docs/STREAM_FORENSIC_REPORT.md`, `docs/PRODUCTION_BASELINE.md` (DoH query via dns.google + 2× HTTPS connection-timeout probes) |
| F2 | The only verified reachable stream is **Al Jazeera** (`https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8`, seed id `ch17`): public IP `34.126.227.175`. The CI emulator QA run renders its video frame (`live-ar`, `live-en`, `player-clean-en` screenshots). | `docs/CHANNEL_VALIDATION_MATRIX.md`, `docs/PRODUCTION_BASELINE.md`, `qa-screenshots` branch |
| F3 | Some CMS rows are active with an **empty `stream_url`**. `PlayerManager` previously prepared `MediaItem` with the empty string, so the player had no manifest to fetch and no error was guaranteed quickly. | `CmsApi.kt` maps `stream_url` to `""` when null; `ChannelsCatalog` kept those rows |
| F4 | Before this fix the player had **no first-frame watchdog**: a stream that stayed in `LOADING`/`BUFFERING`, or reported `STATE_READY` without rendering a frame (silent decoder/surface failure), left the surface black with no message and no timeout. | `PlayerManager.kt` (pre-fix) |
| F5 | The fullscreen player drew **no loading overlay** in `LOADING` state, so an unreachable channel was pure black until the HTTP stack timed out and the error screen appeared. | `FullscreenPlayer.kt` (pre-fix) |
| F6 | The embedded and fullscreen error overlays always showed the generic "could not be played" text and ignored the classified `errorKind` (network / timeout / unavailable / codec). | `LiveScreen.kt`, `FullscreenPlayer.kt` (pre-fix) |

Root cause of the reported black screen: **F1 (infrastructure)** for the beIN Sports
channels that now lead the list, amplified by **F3–F6 (app-side)** which let the player
sit on a black surface with no clear, timely outcome.

## 3. What changed (app-side only)

- `PlayerManager`: blank-URL guard (immediate `UNAVAILABLE` error instead of preparing an
  empty URI), 15 s first-frame watchdog (`TIMEOUT` error + bounded auto-retry, stays
  armed through `STATE_READY` until `onRenderedFirstFrame`, skipped for audio-only
  streams), debug-only logs under tag `CLOUDTV/Player` for play/prepare URL, player
  state, first frame and classified error codes. Watchdog cancelled on stop/release/error.
- `LiveScreen` and `FullscreenPlayer`: error overlay now shows the classified message
  (connection / timeout / unavailable / codec); fullscreen shows the buffering spinner in
  `LOADING` as well and exits to the error screen with Retry.
- Default display mode is proportional **ZOOM**, persisted (changing it in the player now
  saves it too, alongside Settings).

## 4. Verification status (honest)

| Check | Status |
| --- | --- |
| Compilation, unit tests, lint, release APK | Run by GitHub Actions `build-cloudtv.yml` on every push (see run for this commit) |
| Emulator QA (Al Jazeera renders a video frame on Live and fullscreen) | Run by `qa-cloudtv.yml`; screenshots published to the `qa-screenshots` branch |
| Unreachable host (ch1–ch16) now ends in a classified timeout/unavailable message instead of an indefinite black surface | Guaranteed by code path: watchdog 15 s → `TIMEOUT` error → 2 bounded auto-retries → error overlay with Retry. Not observable live in emulator QA while `stream.cloudtv.co` DNS points at `192.168.254.2`. |
| Physical device with the owner's network | Not reproducible from CI; the owner should install the new debug APK and open Al Jazeera (works) vs a beIN channel (will show "connection timed out / unavailable" until DNS is fixed) |

## 5. Owner action that unlocks 16 channels

Fix the DNS A record of `stream.cloudtv.co` (currently `192.168.254.2`) to the public IP
of the streaming origin, then confirm `dig stream.cloudtv.co A` from an external network.
No app change is needed for that.

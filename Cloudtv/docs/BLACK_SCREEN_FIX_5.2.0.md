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

## 6. Update — owner-reported black screen on a real device (beIN SPORTS 3)

Live CMS fetch (owner's gateway, `functions/v1/channels`, 36 active rows) confirms the
cause for the sports channels: **beIN SPORTS 1–9, LaLiga 1–2, AD SPORT 1, Starzplay 2 and
Thamanyah 1–3 all point at `https://stream.cloudtv.co/hls/chN/index.m3u8`**, and that host
still resolves (DoH, live check) to the private `192.168.254.2`. **17 of the 36 active CMS
rows have an empty `stream_url`.** Only Al Jazeera and the `vlue.tv` entries have reachable
public sources.

Two app-side paths could still leave a silent black player without any message:

1. `STATE_ENDED` was mapped to `IDLE`, and the UI draws nothing for `IDLE` — a live stream
   that ends (or a stub playlist that finishes) stayed black forever with no Retry.
2. A stream that reached `READY` without ever rendering a frame (decoder/surface stall) was
   skipped by the watchdog when `videoFormat` was null, and `READY` had no overlay.

Fixed in `PlayerManager` / `LiveScreen` / `FullscreenPlayer`:

- `PlayerUiState.hasVideoFrame`: true only after `onRenderedFirstFrame`. Until then the
  embedded and fullscreen players always show the connecting state (spinner + text + the
  source host), so the surface is never silently black.
- First-frame watchdog shortened to **10 s** and it no longer skips `READY` without video
  unless the stream is genuinely audio-only (audio track present, no video track). It
  surfaces a classified `TIMEOUT` error and the bounded auto-retry.
- `STATE_ENDED` now maps to `ERROR / UNAVAILABLE` with Retry instead of silent `IDLE`.
- Every error overlay shows the classified message plus the **source host** (`Source:
  stream.cloudtv.co`) so the reason is visible in a screenshot; the fullscreen Info dialog
  gained a Source row.
- Channels whose CMS row has no `stream_url` are labelled "No stream source" in the grid
  and fail immediately with `UNAVAILABLE`.

QA now captures `live-connecting-en` (ch1 while connecting) and `live-error-en` (ch1 after
the retries finish) in addition to the working Al Jazeera captures.

## 7. Update — intro wordmark jump

The intro's sweep-line overlay used `fillMaxHeight()` directly inside the wordmark
container, so while it was visible (2.0–3.4 s) the container stretched to the incoming max
height and the wordmark was laid out at the top of the screen (the owner's screenshot).
All wordmark overlays (shine, sweep line, flare) now live in a `matchParentSize()` layer
that cannot affect the container's measured size, so the lockup stays centred throughout.

## 8. Live source health — dead channels are labelled and skipped

Live checks from the owner's own network (browser fetch, same phone):

| URL | Result |
| --- | --- |
| `https://stream.cloudtv.co/hls/ch1/index.m3u8` | no response within 6 s (DNS → 192.168.254.2) |
| the four `vlue.tv` CMS streams (Starzplay Sports 1, Al Rabiaa Sports 2, Alkass One, Al Sharqiya News) | reachable |
| `https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8` | reachable |

The owner's own website `cloudtv.co/live` loads the same `channels` table and is likewise
stuck on "Connecting to stream…", confirming the dead sources are a CMS/DNS problem:
15 of 36 active rows point at `stream.cloudtv.co`, 16 rows have an empty `stream_url`, and
only 5 rows have a reachable public source.

App-side, so opening the app never means staring at a black player:

- `ChannelHealthState` (AppContainer) probes every channel URL in parallel (4 s timeout,
  must answer 2xx with `#EXTM3U`) whenever the Live screen opens; nothing is persisted.
- `LiveScreen` labels probed-dead channels "No signal / لا إشارة" (dimmed card), keeps the
  existing "No stream source" for empty rows, and when Live is opened from the bottom bar
  without an explicit channel it auto-selects the first reachable channel instead of the
  first dead one. Explicit picks (Home, search, tapping a card) are never overridden.
- QA adds `live-auto-en`: opening Live with no channel extra must land on a playing
  reachable channel.

## 9. Video gone after returning from fullscreen (sound keeps playing)

Reported: the channel plays normally, but after opening fullscreen and returning to the
normal (embedded) view, audio continues and the picture disappears.

Cause: both screens share one ExoPlayer. When the fullscreen `PlayerView` detaches (the
fullscreen activity finishes), Media3 clears the shared player's video surface
(`clearVideoSurfaceView`); the embedded `PlayerView` was still bound from before and
nothing re-attached its surface, so audio kept playing while the video output was null.

Fix in `CloudPlayerSurface` (used by both players):

- A `LifecycleEventObserver` re-binds the `PlayerView` to the shared player on
  `ON_RESUME` (`player = null; player = current`), which re-registers its `SurfaceHolder`
  and restores the picture without restarting playback (ExoPlayer's
  `clearVideoSurfaceHolder` only clears the matching holder, so the fullscreen view
  releasing afterwards cannot clear the restored embedded surface).
- `AndroidView.onRelease` detaches only its own view (`view.player = null`) when a screen
  or activity is destroyed, so the shared player never keeps a dead surface.

QA adds `live-after-fullscreen-en`: Al Jazeera plays on Live, the fullscreen button is
tapped, Back returns to Live, and the screenshot must show the embedded video again.


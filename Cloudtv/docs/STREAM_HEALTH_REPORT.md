# STREAM_HEALTH_REPORT — CLOUDTV channel source audit

Audit date: session of commit `20c9095` (baseline code commit `2573f12e`). Sources: the
official CMS (`rest/v1/channels`, 36 active rows), the public `api.cloudtv.co/channels`
alias (same data), DNS over HTTPS (`dns.google`), HTTP probes, the owner's browser network,
and the Android emulator QA run (52275641910). No URL was changed, invented or replaced.

## 1. Summary of the 36 active CMS channels

| Class | Count | Channels |
| --- | --- | --- |
| WORKING | 1 | Al Jazeera |
| HTTP FAILURE (403) | 4 | Starzplay Sports 1, Al Rabiaa Sports 2, Alkass One, Al Sharqiya News (all `vlue.tv`) |
| DNS FAILURE | 15 | beIN SPORTS 1–8, beIN SPORTS 7, LaLiga 1, LaLiga 2, AD SPORT 1 HD, Starzplay Sports 2, Thamanyah 1–3 |
| MISSING URL | 16 | Al Rabiaa Sports 1+, Al Rabiaa Sports 2+, beIN SPORTS 9 HD, ON Sport MAX, STARZPLAY Sports 3, Al Rabiaa Sports 1 HD, Alkass Two, Alkass Three, Alkass Four, Kuwait Sports, Al-Iraqiya Sports, SSC 1, SSC 2, eClutch LIVE, Al Ahd TV, Dijlah TV |

The 15 DNS-failure channels all use `https://stream.cloudtv.co/hls/chN/index.m3u8`.

## 2. Root cause of the 192.168.254.2 address (evidence, not guessed)

| Evidence | Result |
| --- | --- |
| DoH A query `stream.cloudtv.co` (re-run this session) | `Status 0, Answer: 192.168.254.2, TTL 300` (authoritative Cloudflare `roman.ns.cloudflare.com`) |
| DoH CNAME / TXT queries | no CNAME / TXT records |
| RFC1918 check | `192.168.254.2` is a private address (192.168.0.0/16) → unreachable from public mobile networks |
| Other subdomains probed (16 names) | only `api.cloudtv.co` (188.114.96.6 / 188.114.97.6, Cloudflare) and `www.api`/`tv.cloudtv.co` (185.158.133.1) exist; no alternate stream host |
| Browser fetch from the owner's phone network | `https://stream.cloudtv.co/hls/ch1/index.m3u8` → no response within 5 s (AbortError) |
| Owner's website `cloudtv.co/live` | loads the same channels table and is stuck on "Connecting to stream…" |

Classification: **DNS defect (authoritative A record of `stream.cloudtv.co` points at a
private address) combined with CMS configuration** (the channels table stores those URLs).
It is not an application defect: the app reads the CMS URLs unchanged. Owner action: fix
the A record (or put public URLs in the CMS); no app change is needed for the fix to work.

## 3. Per-source verification

| Channel | URL host | DNS | HTTP probe | Manifest (`#EXTM3U`) | App playback | Class |
| --- | --- | --- | --- | --- | --- | --- |
| Al Jazeera | `live-hls-apps-aja-fa.getaj.net` | public (34.126.227.175) | 200, 584 ms (CORS fetch) | yes — `#EXTM3U \| #EXT-X-VERSION:6` | real video frames on emulator (`live-after-fullscreen-en`, `live-auto-en`) | WORKING |
| Starzplay Sports 1 | `vlue.tv` | public | 403 Forbidden (nginx) to non-browser client (`web_fetch`); browser CORS fetch TypeError; emulator health probe rejected | not readable | NOT TESTED (app probe marks it "No signal") | HTTP FAILURE |
| Al Rabiaa Sports 2 | `vlue.tv` | public | 403 Forbidden (nginx) | not readable | NOT TESTED | HTTP FAILURE |
| Alkass One | `vlue.tv` | public | 403 Forbidden (nginx, same host behaviour) | not readable | NOT TESTED | HTTP FAILURE |
| Al Sharqiya News | `vlue.tv` | public | 403 Forbidden (nginx, same host behaviour) | not readable | NOT TESTED | HTTP FAILURE |
| beIN SPORTS 1–8, LaLiga 1–2, AD SPORT 1 HD, Starzplay Sports 2, Thamanyah 1–3 | `stream.cloudtv.co` | A = 192.168.254.2 (private) | connection timeout | not reachable | error state verified on ch1 (`live-connecting-en`, `live-error-en`) | DNS FAILURE |
| 16 rows with empty `stream_url` | — | — | — | — | immediate `UNAVAILABLE` error + "No stream source" card label | MISSING URL |

## 4. App behaviour for unavailable channels (verified)

- Live opens on the first **reachable** channel (Al Jazeera in the emulator run) instead of
  a dead one; dead channels are dimmed and labelled `No signal`; empty rows `No stream
  source` (`live-auto-en`).
- A manually selected dead channel shows `Starting stream…` + `Source: stream.cloudtv.co`,
  then a classified timeout message with the source host and a Retry button
  (`live-connecting-en`, `live-error-en`). No silent black screen.
- Nothing in this audit changed a streaming URL or added an unauthorized source.

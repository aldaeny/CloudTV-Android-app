# STREAM_FAILURE_CLASSIFICATION — CLOUDTV channel sources

Revalidated in this phase without changing any URL. Evidence collected now: authoritative
DoH query (`dns.google`), HTTP probes via `web_fetch`, browser fetches on the owner's
phone network, and the CMS `channels` table (36 active rows).

## Classification rules used

WORKING · MISSING URL · DNS RESOLVES TO PRIVATE ADDRESS · PUBLIC ACCESS UNAVAILABLE ·
HTTP 403 ACCESS DENIED · HTTP TIMEOUT · HTTP FAILURE · INVALID MANIFEST · SEGMENT FAILURE ·
NOT TESTED.

## Results (36 active CMS channels)

| Class | Count | Channels / evidence |
| --- | --- | --- |
| WORKING | 1 | Al Jazeera (`getaj.net`): HTTP 200, body starts `#EXTM3U`, 813 ms in browser fetch; real video frames on the emulator (baseline QA) |
| MISSING URL | 16 | CMS rows with empty `stream_url` |
| DNS RESOLVES TO PRIVATE ADDRESS | 15 | All `https://stream.cloudtv.co/hls/chN/index.m3u8` rows: DoH A = `192.168.254.2` (TTL 300, authoritative Cloudflare `roman.ns.cloudflare.com`); no CNAME/TXT/AAAA |
| PUBLIC ACCESS UNAVAILABLE | 15 | Browser fetch from the owner's network: no response within 5 s for `ch1`; owner's site `cloudtv.co/live` stuck on "Connecting to stream…" |
| HTTP 403 ACCESS DENIED | 4 | `vlue.tv` URLs (Starzplay Sports 1, Al Rabiaa Sports 2, Alkass One, Al Sharqiya News): `web_fetch` gets `HTTP 403 Forbidden` from nginx; browser CORS fetch TypeError (headers/CORS); emulator health probe also could not validate a manifest |

## Confirmed versus unknown

Confirmed:
- `stream.cloudtv.co` publicly resolves to the RFC1918 address `192.168.254.2`.
- From public networks the host does not answer within 5 s.
- The 15 channels store URLs on that host in the CMS (owner's website uses the same rows).
- The 4 `vlue.tv` URLs answer 403 to a plain HTTP client (not proven dead; 403 can be
  UA/Referer/geo/bot protection and must not be equated with a dead channel).
- Al Jazeera works end to end on the emulator.

Unknown (not asserted):
- Whether `192.168.254.2` is intentional (an origin on the owner's LAN) or a mistake in the
  authoritative A record; no access to the owner's DNS panel, origin config, proxy config or
  VPN dependency was available.
- Whether `vlue.tv` streams are playable in the app with a browser-like User-Agent/Referer —
  not tested; no header changes were made.
- Segment availability for every source (only manifests probed where authorized).

## Application behaviour for each class (committed code `2573f12e`)

- Dead/missing sources are labelled `No signal` / `No stream source`; Live opens on the first
  reachable channel; a selected dead channel shows connecting overlay → classified timeout →
  Retry (verified in baseline QA).
- Nothing in this audit bypassed authorization or replaced any URL.

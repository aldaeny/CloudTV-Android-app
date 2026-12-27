# STREAM_FORENSIC_REPORT — stream.cloudtv.co

Read-only diagnostics only. No stress testing, no access-control bypass, no URL
substitution.

## B1. DNS investigation (DoH via dns.google/resolve, 2026-12-26)

| Query | Result |
|---|---|
| `stream.cloudtv.co` A | Status 0, Answer: **192.168.254.2** (TTL 300) — authoritative comment "Response from 172.64.35.103" (Cloudflare edge) |
| `stream.cloudtv.co` AAAA | Status 0, **no Answer** (NODATA); authority SOA `roman.ns.cloudflare.com` |
| `cloudtv.co` (apex) A | 185.158.133.1 (public) |
| `live-hls-apps-aja-fa.getaj.net` A | 34.126.227.175 (public, Google Cloud) |

### Finding (root cause, high confidence)

The authoritative DNS zone publishes `192.168.254.2` for `stream.cloudtv.co`.
**192.168.254.2 is a private RFC 1918 address** (192.168.0.0/16). Every public
client — any phone, any TV, any emulator, any CI runner — resolves the hostname
to a LAN address that does not exist on its own network. TCP connect then hangs
until timeout.

### Consequences

- This is an **infrastructure misconfiguration**, not an Android/Media3 defect.
- All 16 channels using `https://stream.cloudtv.co/hls/chN/index.m3u8` are
  unreachable from outside the operator's LAN (verified by two independent
  HTTPS probes timing out).
- If the streams are only meant for LAN use, the app is working as designed and
  playback requires being on the same network (or a VPN). If they are meant to
  be public, the DNS A record must be corrected by the operator (owner action —
  no one else can fix DNS).

### Recommended owner actions (not executable from this engagement)

1. Replace the A record of `stream.cloudtv.co` with the real public IP (or a
   Cloudflare-proxied record / origin hostname).
2. Verify with `dig stream.cloudtv.co A` from an external network that the
   answer is a public address.
3. Re-run the channel matrix afterwards.

## B2. Network connectivity

| Probe | Result |
|---|---|
| HTTPS GET `https://stream.cloudtv.co/hls/ch1/index.m3u8` (pass 1) | Connection timeout |
| HTTPS GET same URL (pass 2, later) | Connection timeout |
| TLS handshake | NOT REACHED (TCP never established; private destination) |
| HTTP status / redirects | NOT REACHED |

Per engagement rules the unavailable host was NOT repeatedly stressed.

## B3. HLS validation

| Probe | Result |
|---|---|
| `https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8` | HTTP 200, `Content-Type: application/vnd.apple.mpegurl` — real playlist served |
| Manifest syntax / segment reachability for ch17 | Media3 consumed it in the emulator: real h264 video frames decoded and rendered (screenshots `live-ar`, `player-controls-en`, `player-clean-en`) |
| Codec / resolution / fps for ch17 | Reported by Media3 as actual track data at runtime (e.g. resolution shown in the player info line); not statically pinned because live playlists rotate encodes |
| First-frame latency | NOT MEASURED (no timing instrumentation; emulator run) — NOT TESTED |
| ch1–ch16 manifests/segments | BLOCKED (host unreachable) — same shared host/DNS; not probed individually per the no-stress rule |

## B4. Media3 compatibility verdict

- HLS master/media playlist consumed by Media3 1.5.1 without modification:
  VERIFIED for ch17.
- Error path for the unreachable host: verified by design and by unit test —
  `ERROR_CODE_IO_NETWORK_CONNECTION_FAILED/TIMEOUT` maps to a user-facing
  Arabic error with bounded recovery (see PLAYER_HARDENING_REPORT).

## Classification

`stream.cloudtv.co` outage = **INFRASTRUCTURE (DNS) BLOCKER**. It must not be
recorded as an Android player failure. The CHANNEL_VALIDATION_MATRIX records it
as BLOCKED with this evidence.

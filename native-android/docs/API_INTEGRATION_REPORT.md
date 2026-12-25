# CLOUDTV API integration report — native Android 4.0.0 (premium-cloudtv)

## Source of truth

The native Android app reads **only** from the existing CLOUDTV CMS backend. No mock catalog is
shipped, no channel is hardcoded, and no backend, database row, DNS, hosting or website was
modified. Requests are built by `co.cloudtv.app.data.CloudTvApi` with:

- Base URL: `https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/`
  (configurable via Gradle property `cloudtv.apiBaseUrl` / env `CLOUDTV_API_BASE_URL`)
- Header `apikey: <publishable Supabase key>` (existing public client key, configurable via
  `cloudtv.publishableKey` / `CLOUDTV_PUBLISHABLE_KEY`)
- Header `Accept: application/json`; JSON (`Content-Type: application/json`) only for
  `push-register`.

No request or response body is logged, so stream URLs and push tokens stay out of logcat. No
service-role key or secret exists in the repository. TLS validation is unchanged; cleartext
permission exists only because some CMS stream hosts still serve HLS over HTTP.

## Endpoint verification (live, read-only)

Verified against the production gateway during this build (commit `7e3b6e5`) with the same
public `apikey` header used by the app. The verification used only GET requests plus a CORS
OPTIONS probe, so no production data was written. The same read-only check runs on every push
via `.github/scripts/verify-cloudtv-api.sh`.

| Endpoint | Method | Live status | Contract / observed data | App usage |
| --- | --- | --- | --- | --- |
| `/functions/v1/channels` | GET | **200** | `{"count": 36, "channels": [{id, name, logo_url, stream_url, category, sort_order, is_active}]}` — 36 active channels; 20 with a stream URL; categories: Sports 32, News 3, General 1; 17 channels have a logo URL | Catalog source: active channels mapped to `Channel`, sorted stably by CMS `sort_order`, grouped into categories by first appearance; home/category/search/favorites/player |
| `/functions/v1/hero` | GET | **200** | `{"count": 1, "slides": [{id, title, subtitle, description, image_url, button_text, button_url, sort_order, is_active}]}` — 1 active slide | Featured rail on the Live Channels screen when active slides exist |
| `/rest/v1/site_settings?select=setting_key,setting_value` | GET | **200** | Keys returned: `site_name`, `site_description`, `site_logo_url`, `site_favicon_url`, `support_url`, `contact_url` | `SiteSettings` (support link in Settings); site name/description available for About |
| `/functions/v1/push-register` | POST | **200** (CORS OPTIONS live; POST body contract verified in `CloudTvApiTest`) | Request `{"token": "<fcm-token>"}`; token is the only required field | Opt-in push registration from `PushManager`; production table not touched by verification |
| `/functions/v1/settings` | GET | **404** | Legacy route; absent in current deployment | Not called |
| `/functions/v1/status` | GET | **404** | Legacy route; absent in current deployment | Not called |
| EPG / replay / matches | — | not exposed | No EPG or catch-up route exists in the verified contract | No EPG/Replay shortcut is shown and no programme data is invented |

## Data integrity rules implemented

- **CMS as single source of truth** — the in-memory `Catalog` is fetched from the endpoints
  above; rotations and language switches reuse it; manual "Refresh catalog" re-fetches
  channels, hero and settings.
- **Ordering** — channels keep the CMS order (`sort_order`, stable for equal values); categories
  are ordered by first appearance in that same list and are not alphabetised or re-shuffled
  locally; previous/next playback walks the playable channels of the same category in CMS order.
- **No invented content** — channel names, logos, categories, hero slides, counts, site name,
  description and support URL are shown exactly as provided (trimmed). Inactive rows are
  filtered out. Channels with an empty `stream_url` stay visible and are labelled
  *Unavailable* instead of pretending to play.
- **Quality badges** — the CMS channel row has no quality column, so grid badges only appear when
  the CMS **name** itself contains an HD / FHD / 1080p / 4K / UHD / 720p token. The player
  shows measured decoder facts (resolution, fps, bitrate, codecs) and *Not reported* otherwise.
- **Deduplication** — no records are merged, dropped or duplicated beyond filtering inactive
  rows and preserving the CMS order.
- **Dynamic updates** — the catalog is fetched at launch and on explicit refresh; no content is
  bundled in the APK. The player's error recovery calls the `channels` endpoint once to pick up
  a refreshed stream URL.
- **Images** — absolute CMS logo/hero URLs are loaded through Coil with memory + disk cache and
  a monogram fallback when a logo is missing or fails to load.

## Error handling

| Condition | Mapped error | UI behaviour |
| --- | --- | --- |
| `IOException` (no network, timeout, DNS) | `CatalogError.Offline` | Offline title/message with Try again |
| HTTP non-2xx | `CatalogError.Server(code)` | Server error message with Try again; if a cached catalog exists, it stays visible with an inline refresh-error banner |
| Malformed JSON | `CatalogError.InvalidResponse` | Invalid-response message with Try again |
| Other failure | `CatalogError.Unknown(message)` | Generic content-service message with Try again |

The `channels` request must succeed for a catalog load. `hero` and `site_settings` failures
degrade gracefully (empty slides / default settings) so a settings-table hiccup never hides
live channels.

## Stream reachability notes (unchanged backend)

From the earlier verification of the same backend, some production stream hosts are not
reachable from every network (for example `stream.cloudtv.co` resolved to a private address and
timed out from CI, and `vlue.tv` returned HTTP 403). The app still uses the CMS `stream_url`
values exactly as provided and reports a clear retryable player error if a stream cannot be
reached. Emulator playback in QA uses the public Al Jazeera HLS stream
(`https://live-hls-apps-aja-fa.getaj.net/AJA/index.m3u8`) only inside the debug QA fixture
(`QaFixture`), which is never used by normal launches.

## Live verification output

```
channels     GET  /functions/v1/channels                     -> HTTP 200  active=36 playable=20 categories={Sports:32, News:3, General:1} logos=17
hero         GET  /functions/v1/hero                         -> HTTP 200  active_slides=1
site_settings GET /rest/v1/site_settings?select=...          -> HTTP 200  keys=[site_name, site_description, site_logo_url, site_favicon_url, support_url, contact_url]
settings     GET  /functions/v1/settings                     -> HTTP 404
status       GET  /functions/v1/status                       -> HTTP 404
push-register OPTIONS /functions/v1/push-register            -> HTTP 200
```

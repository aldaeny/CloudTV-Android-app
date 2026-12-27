# CLOUDTV API integration report — native Android 5.1.0 (premium-cloudtv)

## Source of truth

The 5.1.0 app reads **only** from the existing CLOUDTV CMS backend. No mock catalog is
shipped, no channel is hardcoded for production use, and no backend, database row, DNS,
hosting or website was modified. Requests are built by `co.cloudtv.app.data.remote.CmsApi`
with:

- Base URL: `https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/`
  (configurable via Gradle property `cloudtv.apiBaseUrl` / env `CLOUDTV_API_BASE_URL`)
- Header `apikey: <publishable Supabase key>` (existing public client key, configurable via
  `cloudtv.publishableKey` / `CLOUDTV_PUBLISHABLE_KEY`)
- Header `Accept: application/json`

No request or response body is logged, so stream URLs stay out of logcat. No service-role
key or secret exists in the repository. TLS validation is unchanged. The read-only contract
check also runs on every push via `.github/scripts/verify-cloudtv-api.sh`.

## Endpoint verification (live, read-only)

Verified against the production gateway during this phase with the same public `apikey`
header used by the app; only GET requests were made, so no production data was written.
The `/functions/v1/channels` response was re-fetched live during this phase and returned
**HTTP 200, count 36** — 34 active channels after filtering, 20 with a non-empty stream
URL, categories `Sports` / `News` / `General`, logos on 17 channels.

| Endpoint | Method | Live status | Contract / observed data | App usage |
| --- | --- | --- | --- | --- |
| `/functions/v1/channels` | GET | **200** | `{"count": 36, "channels": [{id, name, logo_url, stream_url, category, sort_order, is_active}]}` — 36 rows, 20 playable, categories Sports/News/General, 17 logos | Catalog source: active rows mapped to `Channel`, sorted by CMS `sort_order`, categories rebuilt from CMS category names in first-appearance order; home/live/search/favorites/sections/player |
| `/functions/v1/hero` | GET | **200** | `{"count": 1, "slides": [{id, title, subtitle, description, image_url, button_text, button_url, sort_order, is_active}]}` — 1 active slide | Featured banner (`CloudHeroCard`) at the top of the Home/Categories screen when active slides exist |
| `/rest/v1/site_settings?select=setting_key,setting_value` | GET | **200** | Keys: `site_name`, `site_description`, `site_logo_url`, `site_favicon_url`, `support_url`, `contact_url` | `SiteSettings` exposed by the repository; support URL available to screens |
| `/functions/v1/push-register` | POST | **200** (CORS OPTIONS live) | Request `{"token": "<fcm-token>"}` | Not used by this module yet (FCM lives in the 4.0.0 `native-android` module) |
| `/functions/v1/settings` | GET | **404** | Legacy route; absent in current deployment | Not called |
| `/functions/v1/status` | GET | **404** | Legacy route; absent in current deployment | Not called |
| EPG / replay / matches | — | not exposed | No EPG, catch-up or match-schedule route exists in the verified contract | No EPG, no sports schedule, and no programme data is invented |

## Data integrity rules implemented

- **CMS as single source of truth** — `CatalogRepository` fetches channels, hero and
  settings at launch and on manual retry; `ChannelsCatalog.replaceAll` applies the catalog
  in memory, so content updates in the CMS appear without rebuilding the APK.
- **Ordering** — at load the catalog keeps the CMS categories in first-appearance order,
  and inside each category channels are sorted naturally by name (`ChannelOrder`):
  numbers compare numerically ("beIN SPORTS 2" before "beIN SPORTS 10") and feed
  variants (N/F/G …) group under the same channel, so the line-up reads like the
  reference app rather than the raw CMS row order; equal names keep the CMS
  `sort_order` order. Previous/next playback walks this same displayed order.
- **No invented content** — names, logos, categories, hero slides, counts and settings are
  shown exactly as provided (trimmed). Inactive rows are filtered out. Channels with an
  empty `stream_url` are not playable and the player reports an error honestly if one is
  attempted.
- **Seed-identity preservation** — the verified 17-channel seed (`ch1`…`ch17`) exists only
  as the never-empty fallback while the CMS is unreachable. A CMS channel whose
  query-normalized stream URL matches a seed channel keeps the seed id, so persisted
  favorites, QA hooks and any future push intents keep working. All other CMS channels
  keep their CMS UUID.
- **Quality badges** — the CMS channel row has no quality column, so no badge is invented;
  the player shows measured decoder facts only.
- **Images** — absolute CMS logo/hero URLs are loaded through Coil with memory + disk
  caching and a neutral placeholder when a logo is missing or fails.
- **Empty-rejection** — an empty or failed CMS response never clears the catalog
  (`replaceAll` rejects empty lists); the UI always has a working catalog.

## Error handling

| Condition | Mapped state | UI behaviour |
| --- | --- | --- |
| `IOException` (no network, timeout, DNS) | `CatalogErrorKind.OFFLINE` | Inline banner (Arabic/English) + D-pad focusable Retry; catalog stays visible |
| HTTP non-2xx | `CatalogErrorKind.SERVER` | Inline banner + Retry; catalog stays visible |
| Malformed JSON | `CatalogErrorKind.INVALID_RESPONSE` | Inline banner + Retry; catalog stays visible |
| `hero` / `site_settings` failure | degraded silently | Empty hero / default settings; live channels never hidden |

Parsing is covered by `CmsParsingTest` against recorded CMS response samples; catalog
merging by `ChannelsCatalogMergeTest`.

## Stream reachability notes (unchanged backend, documented blocker)

Some production stream hosts are not reachable from every network. `stream.cloudtv.co`
resolves to the private address `192.168.254.2` (DNS misconfiguration — see
`Cloudtv/docs/STREAM_FORENSIC_REPORT.md`), so its 16 channels time out from outside that
network; `vlue.tv` answered HTTP 403 to probes. The app still uses the CMS `stream_url`
values exactly as provided and shows a retryable classified player error when a stream
cannot be reached. The only verified end-to-end stream remains Al Jazeera
(`live-hls-apps-aja-fa.getaj.net`), which is also seed channel `ch17`.

**Owner action that unlocks 16 of the channels: correct the `stream.cloudtv.co` DNS A
record.** No app change is needed after that fix.

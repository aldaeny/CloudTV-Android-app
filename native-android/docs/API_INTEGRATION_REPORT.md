# CLOUDTV API Integration Report

Verification date: 2026-12-25 (live production services, read-only probes).

This report covers the contracts the native Kotlin app uses, how they were verified, and the
contracts that are referenced in the brief but are not currently available from CLOUDTV.

## 1. Backend identity

| Item | Verified value |
| --- | --- |
| Public website | `https://cloudtv.co` |
| API gateway used by the website | `https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/` |
| Supabase project host (used by the existing Flutter app) | `https://cnibdnyckyhxukgxyojz.supabase.co` |
| Client key | `sb_publishable_nwuH7oRgN__lqTNehBeiZQ_3ZuF2atT` (publishable client key embedded in the public website; sent as the `apikey` header) |
| Existing app ID | `co.cloudtv.app` |
| Existing Firebase project | `cloudtv-co` (client options recovered from the published Flutter APK) |

No service-role key, upstream provider credential or server secret is present in the app.
The base URL and client key are Gradle properties / environment variables, with the verified
defaults used for release builds.

## 2. Verified endpoints

All requests use HTTPS and send `apikey: <publishable key>`. No `Authorization` header is
needed for the public catalog endpoints.

### 2.1 `GET /functions/v1/channels`

Verified response envelope:

```json
{
  "count": 36,
  "channels": [
    {
      "id": "515c33e3-fee5-4158-b676-4964ef61d4b3",
      "name": "beIN SPORTS 1",
      "logo_url": "https://cnibdnyckyhxukgxyojz.supabase.co/functions/v1/media/channels/bein-sports-1.png",
      "stream_url": "https://stream.cloudtv.co/hls/ch1/index.m3u8",
      "category": "Sports",
      "sort_order": 1,
      "is_active": true
    }
  ]
}
```

Observed catalog at verification:

- 36 active channels: Sports 32, News 3, General 1.
- 20 channels have a non-empty `stream_url` and are playable.
- 16 active channels have an empty `stream_url` (for example `Al Rabiaa Sports 1+`,
  `beIN SPORTS 9 HD`, `Al Ahd TV`, `Dijlah TV`). They are shown as **Unavailable** and are not
  clickable/playable.
- Channel order is the CMS `sort_order` order returned by the function; the app never sorts
  or renumbers channels. `filterChannels` preserves this order for category, favorite and
  search views.
- The function returned only active rows. The repository also filters `is_active == true`
  defensively, so a disabled row is never shown as playable.
- `logo_url` may be `null`; the UI draws a branded monogram fallback. Remote logos are loaded
  dynamically with Coil and cached on disk (64 MB) and in memory.
- Channel stream URLs are whatever the CMS publishes (HTTPS, including `stream.cloudtv.co`
  and `vlue.tv`). The app does not alter, proxy or bypass them.

The checks that keep the app current without an APK rebuild: catalog data is loaded from this
endpoint at launch; `Settings -> Refresh catalog` forces a reload; playback errors re-read the
same endpoint to obtain a refreshed `stream_url` for the same channel ID.

### 2.2 `GET /functions/v1/hero`

Verified response:

```json
{
  "count": 1,
  "slides": [
    {
      "id": "05eacb51-48b7-4203-9ab5-a6410a2c9327",
      "title": "CloudTV",
      "subtitle": "Live Sports Streaming",
      "description": "Watch your favorite sports channels live.",
      "image_url": "https://cnibdnyckyhxukgxyojz.supabase.co/functions/v1/media/hero/05ab6529-7852-451e-9a58-30ba4b7357f7.jpg",
      "button_text": "Watch Live",
      "button_url": "/live",
      "sort_order": 1
    }
  ]
}
```

Used for the cinematic home hero(s), CTA text and button action (`/live` opens Live TV).
Slides are sorted by `sort_order`, inactive slides are ignored, and the app falls back to a
locally branded hero (official CLOUDTV stadium artwork + `site_name` / `site_description`)
if the endpoint is temporarily unavailable. A failure here does not block channels.

### 2.3 `GET /rest/v1/site_settings?select=setting_key,setting_value`

This is the real settings contract (the `/functions/v1/settings` route is 404). Verified rows:

| setting_key | setting_value |
| --- | --- |
| `site_name` | `CLOUDTV` |
| `site_description` | `Live Sports Streaming` |
| `site_logo_url` | `null` |
| `site_favicon_url` | `null` |
| `support_url` | `null` |
| `contact_url` | `null` |

The app uses `site_name` and `site_description` only; null or non-http(s) links are ignored.
Settings failure falls back to defaults and does not block channels.

### 2.4 `POST /functions/v1/push-register`

- `GET` returns `405 {"error":"Method not allowed"}`; the route exists for `POST`.
- Empty body and `{}` return `400` with a Zod validation error: `fieldErrors.token = ["Required"]`.
- A wrong token type returns `400 {"error":"Invalid request","details":{"fieldErrors":{"token":["Expected string, received ..."]}}}`.
- Native request body used by the app: `{"token":"<FCM token>"}`. `token` is the only field
  the server requires. No extra device fields are sent because the exact optional schema is
  not documented; the deployed Flutter app's AOT strings confirm the same `push-register`
  function name and an FCM token length check but do not expose a published schema.
- The app registers only after the user opts in from Settings and grants notification
  permission. It never posts a test token during development.
- There is no verified delete/unregister endpoint. Turning notifications off stops future
  registration and display locally; it does not delete an existing server record.

### 2.5 Push configuration preserved from the published app

The published `co.cloudtv.app` APK (Flutter, version code 2, version 0.1.0,
`CLOUDTV_v7.apk`) embeds these public Firebase Android client identifiers:

| Resource | Value |
| --- | --- |
| `google_app_id` | `1:994968596759:android:ed9cd5c8f6b87579ebc752` |
| `gcm_defaultSenderId` | `994968596759` |
| `project_id` | `cloudtv-co` |
| `google_api_key` | `AIzaSyAbwB9_RrqXgDSOyazx10D56LF35WNje0Q` |
| `google_storage_bucket` | `cloudtv-co.firebasestorage.app` |

The native app initialises Firebase manually from these values (overridable via Gradle
properties/environment variables). This preserves the existing FCM project without adding a
new backend. FCM delivery still depends on the app being registered in that Firebase project
with the signing certificate; debug builds use the `.debug` application ID suffix and a local
debug keystore, so they may need their own Firebase Android app entry for token retrieval.
Push delivery itself was not exercised end-to-end because no FCM sender credentials are
available in the repository.

Native notification handling:

- `CloudTvMessagingService.onNewToken` re-registers a rotated token when notifications are on.
- `onMessageReceived` displays a notification when notifications are enabled and permitted.
- Tapping a notification carries `channel_id` (also accepts `channelId` / `channel`) to
  `MainActivity`; the app opens that channel from the live catalog, or falls back to Live TV
  if the channel no longer exists. No scores or content are invented.

## 3. Routes from the brief: present availability

| Route | Status at verification | What the app does |
| --- | --- | --- |
| `/channels` | Not a function route. Channels are served by `GET /functions/v1/channels` and `rest/v1/channels`. | Uses `/functions/v1/channels`. |
| `/hero` | Present as `GET /functions/v1/hero`. | Uses it. |
| `/settings` | `GET /functions/v1/settings` returns 404. Settings live in `rest/v1/site_settings`. | Uses the verified REST table endpoint. |
| `/status` | `GET /functions/v1/status` returns 404; no `status` table. | Not called; offline/error states are derived from network and HTTP errors. |
| `/push-register` | Present as `POST /functions/v1/push-register` (GET → 405). | Used with `{"token": ...}`. |

Other probes that returned 404 and are not used: `/functions/v1/home`, `/functions/v1/config`,
`/functions/v1/app-config`, `/functions/v1/matches`, `/functions/v1/sports`, and REST tables
`matches`, `sports_matches`, `match_schedule`, `leagues`, `teams`, `fixtures`,
`upcoming_matches`, `settings`, `hero`, `status`, `app_settings`, `banners`.

`GET https://cloudtv.co/api/channels` and `/channels` return the website's SPA 404 page, not
JSON; they are not treated as API routes.

## 4. Data that exists in CLOUDTV but is intentionally not shown on Home

- `rest/v1/announcements` exists and has active rows (Arabic match announcements), but the
  product requirement is **no announcements, forced popups or announcement cards on the
  homepage**. The app does not call this table at all, so no announcement can leak into Home.
- `rest/v1/push_notifications` exists (empty at verification) and `push_devices` exists
  (empty at verification); these are backend/admin tables and are only touched by
  `push-register`, not read by the app.
- `push_web_subscriptions` and `functions/v1/web-push-register` belong to browser Web Push
  and are not used by the native app.

## 5. Missing contracts (documented, not fabricated)

1. **Live/upcoming match schedule, scores, leagues, broadcasters.** No match/fixture
   function or table was found. The Sports screen lists the real Sports channels and shows an
   explicit, localized "No fixtures listed right now" schedule card. It never shows invented
   scores, kickoff times, leagues or channel mappings. If CLOUDTV later publishes a match API,
   only `MatchRepository` + the Sports screens need extending.
2. **Dedicated playback session / refresh-token endpoint.** Stream URLs come directly in the
   channel row. On `401/403/404/410` or network errors the app re-calls
   `/functions/v1/channels`, looks up the same channel ID, and retries with the newest
   `stream_url` (bounded automatic retries, then manual Retry). No separate session endpoint
   is assumed.
3. **Playback metadata for VOD, DASH or DRM.** The current catalog publishes HLS live URLs
   only, with no DRM license, content type or VOD metadata. The Media3 player is built with
   HLS and DASH modules and supports audio/subtitle/quality track selection from the actual
   media, but DRM is not configured because there is no authorized DRM contract to verify.
4. **Server-driven enabled/disabled feature flags or text beyond `site_settings`.** The
   available site settings only contain name, description and three optional URLs. All other
   text is localized in the app resources (English and Arabic) or comes from the CMS payloads.
5. **Push unregister endpoint.** Not present; see section 2.4.
6. **Public API schema / OpenAPI.** `rest/v1/` requires a secret key; contracts were verified
   from actual published client requests and live responses, not from a published spec.

## 6. Playback stream reachability observed during QA

The channel API is healthy, but on 2026-12-25 the stream hosts showed these external
behaviours from GitHub-hosted runners (public Internet, US region):

| CMS stream host | Channels using it | Observation from CI |
| --- | --- | --- |
| `stream.cloudtv.co` | beIN SPORTS 1–8, LaLiga 1/2, AD SPORT 1 HD, Starzplay Sports 2, Thamanyah 1–3 | DNS resolves to `192.168.254.2` (an RFC 1918 private address). Connections time out from the public CI network. |
| `vlue.tv` | Starzplay Sports 1, Al Rabiaa Sports 2, Alkass One, Al Sharqiya News | HTTP 403 Forbidden with plain, browser-like and `Referer: https://cloudtv.co/` requests from CI. |
| `live-hls-apps-aja-fa.getaj.net` | Al Jazeera | HTTP 200 master playlist, variant playlist and MPEG-TS segments; segment fetch completes in < 0.2 s. |

Consequences and how the app handles them honestly:

- The app never alters or proxies CMS stream URLs. Every playable channel is exposed with the
  URL supplied by CLOUDTV; unavailable or unreachable streams surface the player's buffering
  state, the "Still buffering… Check your connection or try again" hint with Retry after 9 s,
  and bounded automatic retries for errors. If a stream fails with 401/403/404/410 or network
  errors, the app re-reads `/functions/v1/channels` and retries with the fresh URL.
- The emulator playback proof uses **Al Jazeera**, a real CLOUDTV catalog channel whose
  authorized stream is reachable from CI. The same-player channel switch is exercised on the
  first variant playlist of that same authorized Al Jazeera master (`/AJA/01.m3u8`) because
  no second CMS stream host is reachable from the CI network. This is a test-environment
  constraint, not a hardcoded production mapping; the production app always plays the exact
  `stream_url` values returned by the CMS.
- The stream host findings should be treated as an infrastructure/CDN item for CLOUDTV to
  review (private-IP DNS record for `stream.cloudtv.co`, and `vlue.tv` 403 for non-browser
  clients); the native app respects whatever authorized URL the CMS publishes.

## 7. Security and data-handling notes

- Production network security config disables cleartext traffic; debug builds allow cleartext
  only for `localhost`, `127.0.0.1` and `10.0.2.2` so local mock servers work.
- TLS certificate validation uses the platform default and is never disabled.
- The app does not log access tokens, playback URLs, push tokens or headers. There is no
  logging interceptor.
- Only the publishable client key and public Firebase client identifiers are embedded. No
  server secrets, provider credentials or service-role keys are present.
- The app requests only `INTERNET`, `ACCESS_NETWORK_STATE` and `POST_NOTIFICATIONS`.
- No live infrastructure, database record or published Lovable/Vercel deployment was modified
  during development. All API probes were GETs except validation-only `POST` requests with
  intentionally invalid bodies (no rows inserted).

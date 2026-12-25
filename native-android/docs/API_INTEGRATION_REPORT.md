# API Integration Report — Live TV (Xtream)

CLOUDTV 3.1.0 is a live-TV-only player for Xtream Codes–compatible providers. No channels are
bundled and no CLOUDTV cloud account is used; all requests go directly to the provider address
entered by the user.

## 1. Provider API used

### Authentication / profile
`GET {server}/player_api.php?username={u}&password={p}`

The address is normalized (protocol optional, trailing slash and pasted `/player_api.php`
stripped) and tried over `http` then `https` (explicit `https` first). Each field is parsed
defensively because panels return numbers, numeric strings, arrays, booleans or `null`.

| Block | Fields | Use |
| --- | --- | --- |
| `user_info` | `auth`, `status`, `exp_date`, `max_connections`, `allowed_output_formats`, `message`, `username` | sign-in, expiry/status banner, Settings account details, live container choice (`m3u8` preferred, `ts` fallback) |
| `server_info` | `url`, `port`, `timezone`, `https_port` | provider timezone for EPG text times and catch-up URLs |

`auth=0` surfaces the provider message (top-level or `user_info.message`).

### Live actions

| Action | Parsed into |
| --- | --- |
| `get_live_categories` | `Category(id, name)` preserving provider order |
| `get_live_streams` | `LiveChannel(id, name, icon, number (num), categoryId, epgChannelId, tvArchive, tvArchiveDuration, added)` preserving provider order |
| `get_short_epg` (`stream_id`, `limit=12`) | `EpgProgramme(title, description, startMs, stopMs, hasArchive)` |

Only live endpoints are called. `get_vod_*` and `get_series_*` are not used in this version.

### Stream URLs
- Live: `{server}/live/{user}/{pass}/{stream_id}.m3u8` or `.ts` according to
  `allowed_output_formats` (`m3u8` preferred when offered).
- Replay: `{server}/timeshift/{user}/{pass}/{minutes}/{YYYY-MM-DD:HH-mm}/{stream_id}.ts`
  where `minutes` is the programme duration and the start time is converted to the provider
  timezone.

### EPG
- Short-EPG titles and descriptions are base64-decoded when valid; plain titles (with spaces or
  invalid UTF-8 payloads) are passed through unchanged.
- Programme times come from `start_timestamp`/`stop_timestamp` (epoch seconds) or `start`/`stop`
  text in the provider timezone.
- Programmes are ordered by start time. A missing `has_archive` flag defaults to available;
  Watch Replay also requires the channel's `tv_archive` flag.
- The guide is cached per channel for 5 minutes. programme names for channel rows are loaded on
  demand with limited concurrency when "Show current programme in channel list" is enabled and
  Power Saving Mode is off.

## 2. Data stored locally

| Data | Location | Protection |
| --- | --- | --- |
| Accounts (name, host, username) | `filesDir/live_accounts.json` | app-private |
| Account passwords | SharedPreferences `cloudtv_secure` | AES-256-GCM via Android Keystore |
| PIN | SharedPreferences `cloudtv_secure` | AES-256-GCM via Android Keystore |
| Library cache per account (categories + channels + fetch time) | `filesDir/live_cache_{id}.json` | app-private |
| Per-account preferences (favourites, recent channels, hidden categories, category order) | `filesDir/live_prefs_{id}.json` | app-private |
| Profile snapshot (expiry, status, formats, timezone) | `filesDir/live_profile_{id}.json` | app-private |
| Settings (layout, theme, toggles, language, sort choice) | `filesDir/live_settings.json` | app-private |

No analytics, tracking or CLOUDTV cloud calls are made. Plain HTTP provider servers and streams
are permitted through the network security config.

## 3. Behaviour notes

- The library cache is reused immediately on launch; when older than 6 hours it refreshes in the
  background unless Power Saving Mode is enabled. Pull-to-refresh and Refresh Library always work.
- Hidden categories, category order, favourites and recent channels are stored per account.
- Channel sorting is view-only and never modifies provider data; channel numbers keep their
  provider values.
- Search matches channels and visible category names and caps channel results at 40.

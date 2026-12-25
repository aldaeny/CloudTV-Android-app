# API Integration Report — Xtream IPTV player

CLOUDTV 3.0.0 is a player and library for Xtream Codes–compatible IPTV providers. No content is
bundled and no CLOUDTV cloud account is required. All playlist requests are made directly to
the provider address entered by the user.

## 1. Provider API used (source of truth)

### Authentication / profile
`GET {server}/player_api.php?username={u}&password={p}`

The client accepts an address with or without protocol, strips trailing slashes and a pasted
`/player_api.php` suffix, and tries `http` then `https` (explicit `https` first). The first
successful scheme becomes the base URL for that playlist.

Response fields consumed:

| Block | Fields | Use |
| --- | --- | --- |
| `user_info` | `auth`, `status`, `exp_date`, `max_connections`, `allowed_output_formats`, `message`, `username` | login validation, expiry banner, live container choice (`.m3u8` preferred, `.ts` fallback), multi-view connection cap |
| `server_info` | `url`, `port`, `timezone`, `https_port` | provider timezone for catch-up and EPG text timestamps |

`auth=0` (or missing) surfaces the provider's `message` (top-level or `user_info.message`) or a
clear fallback error. Fields are parsed tolerantly: the same field may arrive as a number, a
numeric string, a boolean, a JSON array or `null` depending on the panel software.

### Actions

| Action | Extra parameters | Parsed into |
| --- | --- | --- |
| `get_live_categories` | — | `Category(id, name, parentId)` |
| `get_vod_categories` | — | `Category` |
| `get_series_categories` | — | `Category` |
| `get_live_streams` | — | `LiveChannel(id, name, icon, categoryId, epgChannelId, tvArchive, tvArchiveDuration, added)` |
| `get_vod_streams` | — | `Movie(id, name, icon, categoryId, containerExtension, rating, year, genre, added, …)` |
| `get_series` | — | `Series(id, name, cover, backdrop, categoryId, plot, cast, director, genre, releaseDate, rating, last_modified)` |
| `get_short_epg` | `stream_id`, `limit=12` | `EpgProgramme(title, description, startMs, stopMs, hasArchive)` |
| `get_vod_info` | `vod_id` | merges `info` + `movie_data` into the movie detail |
| `get_series_info` | `series_id` | seasons, episodes and full series info |

The six library actions are requested in parallel after login. Error payloads such as
`{"message": "..."}` become failures; HTTP errors, timeouts, connection failures, unknown hosts
and non-JSON bodies map to distinct user-facing messages with a Retry action.

### Stream URLs

| Content | URL |
| --- | --- |
| Live | `{server}/live/{user}/{pass}/{stream_id}.{m3u8|ts}` |
| Movie | `{server}/movie/{user}/{pass}/{id}.{container_extension}` |
| Episode | `{server}/series/{user}/{pass}/{episode_id}.{container_extension}` |
| Catch-up | `{server}/timeshift/{user}/{pass}/{minutes}/{YYYY-MM-DD:HH-mm}/{stream_id}.ts` |

Catch-up `minutes` is the programme duration; the date/time is the programme start converted to
the provider `server_info.timezone`.

### EPG
- Short EPG via `get_short_epg`; `title` and `description` are base64-decoded when valid and
  passed through as plain text otherwise.
- Programme times come from `start_timestamp`/`stop_timestamp` (epoch seconds) or `start`/`stop`
  text in the provider timezone.
- Programmes are ordered by start time; the UI shows progress, **ON NOW**, and **Watch Replay**
  for ended programmes on `tv_archive` channels when the listing is archivable.
- Optional XMLTV URL (Settings) is parsed with a hardened DOM parser (no DTD/external entities),
  cached locally for 30 minutes and used when the short EPG is empty.

## 2. Optional services (all hidden until configured)

| Service | Default | Request | Notes |
| --- | --- | --- | --- |
| Provider Code | hidden | `GET {url}?code={code}` (or `{url}` with `{code}` placeholder) | Only the code is sent; parses `provider_name`/`name`, `host`/`provider_url`/`url`, `message`, `plus`/`plus_included`; can prefill the Add Playlist address |
| Relay | hidden | Playback URL becomes `{relayUrl}/play?code={relayCode}&url={encodedDirectStream}` | Direct playback is default; sharing requires explicit consent and is enabled per playlist; disabling does not cancel subscriptions |
| Football | hidden | API-Football compatible `GET {base}/fixtures?date=YYYY-MM-DD` and `GET {base}/standings?league=&season=` with optional `x-apisports-key` header | Today's matches with All/Live/Upcoming/Finished filters, detail dialog, standings, disclaimer |
| TMDB metadata | hidden | `api.themoviedb.org/3/search/{movie,tv}` and `/3/{movie,tv}/{id}?append_to_response=credits,videos` | Fills missing Xtream details (plot, cast, director, runtime, genres, rating, poster, backdrop, trailer); failures fall back to Xtream |
| MDBList | hidden | `api.mdblist.com/mdblist/tmdb/{tmdbId}?apikey=` | Optional extra score shown with rating; failures ignored |
| Backup host | hidden | `POST {url}` with JSON body / `GET {url}` with optional `x-api-key` | Optional remote storage for the credential-free backup JSON; local export/import always works |

## 3. Data stored locally

| Data | Location | Protection |
| --- | --- | --- |
| Playlist accounts (name, host, username) | `filesDir/accounts.json` | app-private |
| Playlist passwords | SharedPreferences `cloudtv_secure` | AES-256-GCM via Android Keystore |
| PIN | SharedPreferences `cloudtv_secure` | AES-256-GCM via Android Keystore |
| Download queue index (contains stream URLs with credentials) | `filesDir/downloads.dat` | AES-256-GCM via Android Keystore |
| Library cache per account | `filesDir/cache_{accountId}.json` | app-private |
| Favourites, history, watched episodes, hidden/ordered categories | `filesDir/prefs_{accountId}.json` | app-private |
| Profile snapshot (expiry, timezone, formats) | `filesDir/profile_{accountId}.json` | app-private |
| XMLTV archive | `filesDir/xmltv.json` | app-private |
| Settings | `filesDir/settings.json` | app-private (optional API keys included; backups exclude them) |
| Backups | `filesDir/backup/` | app-private; no credentials |

No analytics, tracking or CLOUDTV cloud calls are made.

## 4. Known limitations and contract caveats

- Xtream panels vary widely in field names and formats. Parsing is defensive; additional
  provider-specific quirks should be added with unit tests in `XtreamApiTest`.
- The Relay service and backup host are optional user-configured endpoints; their exact server
  protocol for a particular deployment is not standardized by Xtream, so the app uses the
  simple, documented query/POST shapes above.
- Football data requires an API-Football–compatible endpoint and a valid key; standings require
  a league ID and season.
- Play Billing requires the `cloudtv_plus_annual` subscription product (or the override) to
  exist in Play Console; otherwise the app offers its local 7-day trial fallback.
- Playlists served over plain HTTP and HTTP HLS segments are supported (`usesCleartextTraffic`
  is enabled).

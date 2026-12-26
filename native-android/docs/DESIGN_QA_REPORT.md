# CLOUDTV design & visual QA report — premium TV experience 4.0.0

This report compares the native Android 4.0.0 UI (branch `premium-cloudtv`) with the supplied
Stream House–style reference screenshots and records the visual QA passes performed in the
emulator.

## Reference inputs

- Portrait player reference: top black bar with close, channel name and `LIVE • 1080P • 50FPS`;
  centered video; center Previous / large Play-Pause / Next; bottom Tracks / Fit / Info / Lock.
- Landscape player reference: minimal overlays over the video with the same controls.
- Category detail reference: preview block at top, category title and channel count, favorite
  control, search field, 2-column channel grid with logos and quality/active selection.
- Main Live Channels reference: CLOUDTV identity, Live Channels heading, real channel count,
  category search, Favorites shortcut, 2-column artwork category cards with real counts.
- Official CLOUDTV mark (red ribbon play symbol on black) supplied by the owner; taken from the
  existing app asset (`res/drawable-nodpi/ic_cloudtv_mark.png`) and drawn unchanged (no redraw,
  no recolour). Launcher icons and the TV banner are generated from that PNG on black.

## Design system applied

| Token | Value |
| --- | --- |
| Primary red | `#E50914` (original CLOUDTV red) |
| Background | `#08090B` black / `#000000` player |
| Surface | `#121418`, raised surface `#1B1E24`, outline `#2B2F37` |
| Secondary text | `#9A9EA8` |
| Typography | System sans; 32sp bold screen titles, 20sp bold section titles, 15sp semibold rows, 13sp footnotes, 11sp bold badges |
| Shapes | 16–20dp rounded cards, circle controls and pills |
| Icons | Native Material icons only; no emoji |

## Screen-by-screen match

| Screen | Implemented | Reference match / intentional difference |
| --- | --- | --- |
| Live Channels (main) | Official mark + CLOUDTV wordmark, refresh action, **Live Channels** heading, real CMS channel count with red dot, category search field, Favorites shortcut pill with count, optional Featured rail, responsive 2-column category grid (2/3/4/5 columns by window width and orientation) with red LiveTv glyph or real CMS artwork, category name and real count, bottom tabs Live/Search/Favorites/Settings | Layout, hierarchy, dark/red palette and card rhythm follow the reference. Category artwork uses the first channel logo supplied by the CMS, or the branded LiveTv glyph when the CMS has no logo/artwork column — no invented images. EPG/Replay tabs are omitted because the CMS exposes no EPG/replay endpoints; Favorites is the only shortcut shown. |
| Category detail | Top bar with back button, category name and real count; preview card with LIVE/Unavailable badge, channel logo tile, favorite heart, selected channel name, category, real quality badge, Watch Live action; in-category search; responsive channel grid with real logo or monogram fallback, channel name, quality/Unavailable badge, red selected border + check, heart button | Matches the reference structure and interactions. The preview is an artwork/logo preview card rather than a second live video decoder so only one playback session exists. Quality badges (HD/FHD/4K) are shown only when the CMS channel name contains that token; unavailable streams are labelled instead of showing invented quality. In landscape/TV the preview and search move to a left pane beside the channel grid. |
| Portrait player | Black top bar: close, actual channel name, `LIVE • <measured resolution> • <measured fps>`; centered video at original aspect ratio (letterboxed); center Previous / red Play-Pause / Next; bottom black bar with Tracks / Fit / Info / Lock | Matches the reference control layout and typography. Badge values are measured from ExoPlayer (in the emulator QA stream the reported resolution was 240P, not a hardcoded value). Previous/Next are dimmed when no neighbour exists in the category queue. |
| Landscape player | Minimal gradient top overlay (close, name, badge) and bottom action bar; centered controls; letterboxed video | Matches the reference minimal-overlay approach; no bars or chrome cover the video center. |
| Tracks panel | Audio track list and subtitle list (Off + real tracks) with check marks and selected state; honest empty-state text | Reference bottom bar action reproduced as a dark rounded panel. Track names come from ExoPlayer track metadata. |
| Fit panel | Fit (letterbox), Fill (crop), Stretch, each with description and selected check | Reproduces the Fit action from the reference with the three standard resize modes. |
| Info panel | Channel, category, queue position, resolution, frame rate, bitrate, video codec, audio codec, stream kind; missing values show *Not reported* | Reference Info action; nothing fabricated. |
| Lock | Hides all overlays and blocks taps; shows a visible *Tap to unlock* pill; hardware Back unlocks | Reference Lock action. |
| Arabic | Full Arabic strings, RTL mirroring (logo right, back arrow mirrored, grid order right-to-left, tabs mirrored) | Verified in `live-ar.png` and `category-ar.png`; Arabic-Indic numerals from the locale formatter are visible (٦ قناة). |
| Android TV / Google TV layout | Forced landscape, compact header with brand, title, count, search and Favorites in rows, measured 4-column grid on TV width, visible red focus ring on the auto-focused first category, shorter landscape cards | Verified in forced-TV mode on the phone emulator (`live-tv-en.png`) and by `tvLiveScreenAutofocusesFirstCategory`; a dedicated Android TV device/emulator was not available in CI (documented limitation). |

## Visual QA passes

### Pass 1 (emulator API 34, 1080×2400, Android 14)

Captured: `live-en`, `category-en`, `search-en`, `favorites-en`, `settings-en`, `live-ar`,
`category-ar`, `player-en`, `player-landscape-en`, `live-tv-en`.

Findings:

1. **Live Channels** looked balanced and close to the reference; category card watermark initials
   overlapped the red LiveTv glyph and read like visual noise.
2. **Category detail** matched the reference flow, but the logo tile slightly touched the selected
   channel text block.
3. **Player** (portrait and landscape) rendered real HLS video letterboxed at its original aspect
   ratio, with measured `LIVE • 240P`, center controls, and the bottom action bar; confirmed no
   distortion and no duplicated chrome.
4. **Arabic** screens were fully right-to-left with correct mirrored controls and counts.
5. **Settings** rendered every section (Appearance, Language, Playback, Notifications, Content,
   About) without clipped text or missing translations.
6. **TV forced layout** problem: in landscape the large portrait header (brand row, big title,
   count, full-width search, favorites pill) consumed most of the height, leaving category cards
   cut off behind the bottom bar; the category screen's full-width preview would similarly crowd
   the grid.

### Fixes applied after pass 1

- Removed the overlapping category-initials watermark; enlarged the branded LiveTv glyph circle
  with a subtle red border.
- Reduced the preview logo tile (88dp portrait / 64dp compact) and lifted it above the text block.
- Added a compact landscape/TV header on Live Channels: brand + title + count + refresh in one
  row, search + Favorites side by side in the second row (no duplicate Favorites item).
- Added a landscape/TV category layout: left pane (preview + search) beside the channel grid so
  channels are visible above the fold on TV and phone landscape.
- Added retry-based D-pad focus targeting so the first category/selected channel receives focus
  reliably on TV after layout and after returning from the player.

### Pass 2 (after layout/focus fixes)

- Replaced stale configuration width with measured `BoxWithConstraints` sizing on Live Channels
  and category detail: TV/landscape now uses 4 columns (5 on very wide screens) and shorter
  landscape category cards, so all categories fit fully above the bottom bar.
- Replaced `clickable` on category/channel cards with one explicit focusable interaction (tap,
  remote center/enter, accessibility onClick) so `FocusRequester` attaches to the card focus
  node; the final `live-tv-en.png` shows the red focus ring on **Sports**, and the Compose test
  `tvLiveScreenAutofocusesFirstCategory` passes.
- Final portrait/landscape player screenshots show real HLS video frames letterboxed at the
  original aspect ratio with the measured `LIVE • 420P` badge, centered controls and the
  Tracks/Fit/Info/Lock bar.
- Final category detail screenshot shows the reduced logo tile clear of the selected-channel
  text, search field, selected red card border and quality/Unavailable badges.
- Verified final CI: build run
  <https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51870654549> and emulator QA run
  <https://github.com/aldaeny/CloudTV-Android-app/actions/runs/51870654470> (24/24 instrumented
  tests, 10 screenshots published).

### Final screenshots

Published on the `qa-screenshots` branch and uploaded as the `cloudtv-native-screenshots` CI
artifact:

- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/live-en.png> — main Live TV / category grid
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/category-en.png> — category detail / channel grid
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/search-en.png> — search
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/favorites-en.png> — favorites
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/settings-en.png> — settings
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/live-ar.png> — Arabic Live TV (RTL)
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/category-ar.png> — Arabic category detail (RTL)
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/player-en.png> — portrait player with controls + measured badge
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/player-landscape-en.png> — landscape player
- <https://raw.githubusercontent.com/aldaeny/CloudTV-Android-app/qa-screenshots/screenshots/live-tv-en.png> — forced TV layout (landscape + focus)

Local copies: `/scratchpad/qa-final/` (final pass).

## Before / after comparison

| | Before (3.1.1 — `native-kotlin`) | After (4.0.0 — `premium-cloudtv`) |
| --- | --- | --- |
| Data source | Xtream Codes playlists (user host/user/password), no CLOUDTV CMS calls | Existing CLOUDTV CMS only (`channels`, `hero`, `site_settings`, `push-register`) |
| Entry flow | Onboarding + Add Playlist + account manager | Direct CLOUDTV Live Channels (no playlist/account UI) |
| Palette & identity | Orange `#F58A2E` Stream House style, generated house/play icon | Original CLOUDTV red `#E50914` + black/charcoal, owner-supplied CLOUDTV mark for launcher/header/TV banner |
| Content | Live categories/channels from Xtream, demo QA fixture | CMS categories/channels/hero/settings, real counts and CMS ordering, debug-only QA fixture |
| Player | Top capsule + bottom play/PiP, track dialogs; PiP and background service | Reference-style portrait/landscape player: top black bar with measured LIVE/resolution/fps, center prev/play/next, Tracks/Fit/Info/Lock panels, single session released on leaving, no PiP/background playback |
| TV | Leanback entry + legacy TV screens | 10-foot landscape layout, compact Live/Category layouts, focus ring + focus restoration, remote channel keys |
| Notifications | Removed in 3.1.1 | Restored FCM opt-in and CLOUDTV `push-register` integration |
| Tests | 27 unit + 4 instrumented (Xtream) | 38 unit + 23 instrumented covering CMS catalog, player UI, real HLS playback/switch/release, Arabic RTL and TV focus |

## Known visual limitations

- Category cards show real CMS channel logos only when the first channel of a category has a
  `logo_url`; otherwise the branded LiveTv glyph is shown (no fabricated artwork). The debug QA
  fixture intentionally has no logo URLs, so QA screenshots show monogram fallbacks.
- Category preview is an artwork card, not a second video decoder.
- EPG/Replay tabs from the reference are not shown because the CLOUDTV CMS has no EPG/catch-up
  endpoints.
- TV layout was verified in forced-TV landscape mode on the phone emulator; no Android TV
  emulator or physical TV was available in CI.

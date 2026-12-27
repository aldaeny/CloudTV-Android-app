# Visual QA — Cloudtv rebuild vs the four reference screenshots

Evidence: real emulator screenshots from the qa-cloudtv workflow (10 captures,
published to the `qa-screenshots` branch, also uploaded as artifact
`cloudtv-rebuild-screenshots`). Live stream content differences (what the video
shows) are excluded from layout comparison by design. No mockups and no
AI-generated images are used.

## Home reference pass (owner mockup, current branch)

The owner supplied a home mockup and asked for it to be applied literally. What the
current Home implements against it (all data still from the CMS — no invented sections):

- Header (search — centred CLOUDTV mark — menu), real channel count line, full-bleed
  hero carousel with the red Watch Now pill, the options button and the page dots.
- "الأقسام الأكثر زيارة" header (red bar + title) above a two-column grid.
- Section cards now carry real artwork: the CMS channel media of the first channel in
  the section that has one (`Category.artworkUrl`), cropped to the card, under a dark
  bottom scrim — sections with no CMS artwork keep the dark gradient tile. The broadcast
  marker sits in the top corner (top-right in the RTL identity), the play glyph leads the
  section name, and counts use Latin digits with the singular "قناة واحدة" / "1 channel".
- Grid rows have the 12 dp vertical gap shown in the mockup; section card radius is
  16 dp (revised from the first reference pass).

## Results table

| Element | Reference | Implemented (screenshot) | Difference | Action |
|---|---|---|---|---|
| Background gradient | image 4: burgundy wash top-center fading to black by ~45% | home-ar: same wash and fade height | Fade tail slightly wider | Kept; matches visually |
| Red circular play button + count + title | top-start, red circle, count line above title, options button opposite | home-ar: identical composition, red circle ~56 dp | Count shows real 17 (by design) | None |
| Search pill | full-width pill, thin border, icon start, RTL placeholder | home-ar: same shape, height, border | None visible | None |
| Shortcut pills | 3 pills | home-ar: المفضلة / آخر المشاهدة / الإعدادات | Third pill is Settings (no EPG data; documented) | None |
| Category cards | 2 columns, 16:10, rounded, dark purple + diagonal sweep, title+count | home-ar: same grid, radius, sweep, title+count | Real artwork missing → gradient sweep only (assets-manifest) | Pending owner assets |
| Bottom bar | floating capsule, 5 items, circular active backdrop, red active label | home-ar / live-ar / sections-ar: same geometry, red active label | Icon set differs (Live-TV functions by design) | None |
| Embedded player | image 3: rounded player top, thin border | live-ar: rounded player with REAL playing video (Al Jazeera) | None visible | None |
| Channel row | heart, name center, fullscreen, chevron | live-ar: heart at start (right), name center, fullscreen+next at end | Favorite button side mirrored vs reference | Documented; RTL-start placement kept |
| Channel cards | 2 columns, purple gradient, logo slot, heavy English name, gray secondary | live-ar: same cards, neutral logo placeholder | Real logos missing → placeholder (assets-manifest) | Pending owner assets |
| Fullscreen controls | image 1: title top-end, tech line, close, big white center circle, prev/next, rotate, glass tool panel with 4 items | player-controls-en: real stream, same composition | Real Media3 resolution shown (nothing invented) | None |
| Clean playback | image 2: video only on black | player-clean-en (re-run): fullscreen landscape, video only, no UI at all | None visible | Verified |
| Sections tab | not in reference (function addition) | sections-ar: grouped real sections | Extra screen, same identity | None |
| Settings | not in reference | settings-ar captured | Same identity | None |

## Known intended deltas (by design or missing assets)

- Real channel count (17) replaces the reference's placeholder count.
- Category artwork and channel logos are placeholders (missing owner assets).
- Third shortcut pill is Settings, not a program guide (no EPG data exists).
- Reference typeface unavailable; system sans-serif tuned to match weights.
- Favorite button sits on the RTL start side; the reference shows it mirrored.

## Remaining limitations

- TV-layout screenshots are NOT part of this run (phone-profile emulator). D-pad
  behaviour is implemented and compiled; TV visuals must be verified on a TV
  emulator/device before any claim.
- Audio could not be verified: the CI emulator starts with -noaudio.


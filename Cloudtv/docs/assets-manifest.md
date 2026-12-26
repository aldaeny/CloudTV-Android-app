# Assets manifest — Cloudtv rebuild

## Shipped

- `res/drawable-nodpi/ic_cloudtv_mark.png` — the owner-supplied official Cloudtv mark
  copied from the authorized project assets; used for the launcher icon (adaptive +
  raster fallback). Never recolored or redrawn.
- All UI iconography: Material vector glyphs (see design-system.md).

## NOT shipped — required from the owner

| Asset | Used for | Current placeholder |
|---|---|---|
| Channel logos (beIN SPORTS 1–8, LaLiga 1–2, Starzplay Sports 1–2, Thamanyah 1–3, AD SPORT 1 HD, Al Jazeera) | Channel card logo slot (start side, ~52 dp tile) | Neutral dark-purple tile with a generic TV glyph, correct position and size. `Channel.logoAsset` exists in the model; drop PNGs into `app/src/main/assets/channels/` and set the file names in ChannelsCatalog |
| Category artwork (beIN purple sweep, LaLiga, Starzplay, Thamanyah, AD Sports, news) | Category card background art | Diagonal light-sweep gradient at the same position/contrast |
| Cloudtv full logo / wordmark | Branding beyond the existing mark | Text label "Cloudtv" is not drawn in the UI (the reference screens show no logo); the launcher uses the authorized mark |
| Original reference typeface | Titles and condensed card text | System sans-serif with tuned weights/sizes |

Directories `app/src/main/assets/channels/` and `app/src/main/assets/categories/`
exist as the drop-in locations. Nothing in the app claims placeholder art is original.

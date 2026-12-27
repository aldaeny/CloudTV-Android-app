# Visual Reference Analysis — Cloudtv rebuild

Source of truth: the four reference screenshots attached to the rebuild request.
No website was visited and no CSS, colors, fonts or assets were taken from any
Cloudtv website. Everything below is derived from the images only.

## Honesty note

This analysis was produced without a pixel-sampling tool available in the build
environment. Values marked **measured** are directly readable from the images (pure
black, pure white, obviously-flat fills). Values marked **estimated** are calibrated
by eye to the reference and must be treated as design tokens, not as extracted
original colors.

## A. Reference inventory

| # | Screen | Orientation | Notes |
|---|--------|-------------|-------|
| 1 | Fullscreen player with custom controls | Landscape | Big channel title top (start side in RTL), secondary technical line under it, circular close button top-end, three center controls (prev, big white play/pause, next), screen-rotate icon on the side, wide glass tool panel at the bottom with 4 icon+label items |
| 2 | Clean playback (controls hidden) | Landscape | Video only on black; nothing drawn over it |
| 3 | Channel grid + embedded player | Portrait | Embedded player top (rounded, thin border), current-channel row (heart, name, badges, fullscreen, chevron), search pill, two-column channel cards with logo slot |
| 4 | Live TV categories (home) | Portrait | Burgundy-to-black background, red circular play button beside the count+title, small options button opposite, search pill, three shortcut pills, two-column large rounded category cards, floating capsule bottom bar with 5 items and red active label |

Exact source pixel dimensions of the attachments are not extractable in this
environment, so all geometry below uses **normalized proportions** (fractions of screen
width/height read off the images). Implementation maps them to density-independent
units and stays responsive.

## B. Normalized geometry (portrait screens)

Categories screen (image 4), fractions of screen width (W) unless noted:

- Header block: top ≈ 0.05·H to 0.13·H; red play button diameter ≈ 0.15·W (≈56 dp).
- Title font size ≈ 0.075·W (≈24 sp), count line ≈ 0.04·W (≈13 sp).
- Search pill: height ≈ 0.055·H (≈48 dp), full width minus 2·(0.045·W) margins, corner
  radius = pill (radius = height/2), border ≈ 1 dp at ~18% white.
- Shortcut pills: height ≈ 0.045·H (≈40 dp), gap ≈ 0.02·W (≈8 dp).
- Category grid: 2 columns, gap ≈ 0.03·W (≈12 dp), card aspect ≈ 16:10, corner radius
  ≈ 0.055·W (≈24 dp), internal padding ≈ 0.04·W (≈16 dp).
- Bottom bar: height ≈ 0.09·H (≈72 dp), width ≈ 0.72·W, corner radius ≈ 0.14·W
  (≈32 dp), floats ≈ 0.03·W above the screen bottom edge, 5 items evenly spaced,
  selected item has a circular backdrop (≈38 dp) and its label is red.

Channels screen (image 3):

- Embedded player: full width minus 2·(0.045·W), aspect 16:9, corner radius ≈ 0.05·W
  (≈20 dp), 1 dp faint border.
- Current-channel row: heart circle ≈ 0.11·W (≈44 dp), title ≈ 0.07·W bold, secondary
  line ≈ 0.035·W (≈13 sp), fullscreen and chevron circles on the far end side.
- Channel cards: 2 columns, height ≈ 0.055·H (≈92 dp), corner radius ≈ 0.05·W
  (≈22 dp), logo slot ≈ 0.14·W (≈52 dp) rounded square, title ≈ 0.035·W heavy
  (≈13–15 sp), secondary text ≈ 0.03·W (≈12 sp) gray.

Fullscreen player (image 1), fractions of the landscape frame:

- Title block: top-left area ≈ 0.03·W margins; title ≈ 0.06·W (≈26 sp bold),
  technical line ≈ 0.03·W (≈14 sp gray).
- Close button: circular ≈ 0.10·W (≈44 dp) translucent dark with white X.
- Center controls: big white circle diameter ≈ 0.28·W (≈112 dp), black glyph;
  prev/next circles ≈ 0.16·W (≈64 dp) translucent with white glyphs; equal gaps
  between the three (≈0.05·W ≈ 24 dp).
- Tool panel: width ≈ 0.94·W, height ≈ 0.11·H (≈64 dp), corner radius ≈ 0.09·W
  (≈32 dp), 4 items evenly distributed, icon ≈ 0.07·W, Arabic label under it.

## C. Colors

| Token | Value | Source |
|---|---|---|
| ScreenBackground | #000000 | measured |
| BurgundyTop | #330C12 | estimated |
| BurgundyMid | #21070B | estimated |
| CardPurpleBase | #221733 | estimated |
| CardPurpleHighlight | #40305F | estimated |
| CardPurpleDeep | #150E1F | estimated |
| SearchFieldFill | 0x1FFFFFFF | estimated |
| BorderSoft | 0x2EFFFFFF | estimated |
| BorderFocus | 0xA6FFFFFF | estimated |
| TextPrimary | #FFFFFF | measured |
| TextSecondary | 0xB3FFFFFF | estimated |
| TextTertiary | 0x80FFFFFF | estimated |
| ActiveRed | #E8192C | estimated |
| GlassDark (bottom bar / tool panel) | 0xCC101014 | estimated |
| PlayerOverlayTop / Bottom | 0x99000000 / 0xB3000000 | estimated |
| WhiteCircle | #FFFFFF | measured |
| IconOnWhite | #141416 | estimated |

The burgundy wash concentrates at the top-center of the categories screen and fades
into pure black by roughly 45–50% of the screen height (radial + vertical gradient).

## D. Typography

- The original reference typeface cannot be identified from a screenshot, so the
  system sans-serif is used with weight/size matched to the reference. **The original
  font files are required to complete the identity** (see assets-manifest.md).
- Arabic titles: bold, right-aligned (RTL start).
- English channel names: heavy/bold, slight negative letter spacing to approach the
  condensed look; they always render LTR inside RTL rows (Unicode handles this; no
  forced reversal).
- Player technical line (resolution/fps/live): regular, gray, LTR-safe.
- Numbers (channel counts) render without direction flips because they sit inside
  RTL text runs with matching digit spans.

## E. Icons

All icons are Material vector glyphs rendered white on translucent circular
backgrounds (stroke-like filled style, visually matching the reference):

- heart (favorite, filled red when active), search magnifier, play arrow (red circle,
  white glyph), house/home, lock (قفل), info (معلومات), fit/aspect (احتواء),
  subtitles (المسارات), close X, skip-previous, skip-next, play/pause, screen
  rotation, grid/apps, three-dots options.
- Sizes: small 18 dp, medium 22 dp, player 28 dp; circular translucent backdrops at
  36–64 dp; the center play/pause circle is 112 dp solid white with a black glyph.
- Selected bottom-bar item: circular backdrop + white icon + red label.

## F. Cards

- Category card: 16:10, radius 24 dp, dark purple gradient with a soft diagonal light
  sweep, faint ~1 dp border at ~18% white, content anchored bottom-start, white
  condensed title with a small play glyph, gray count line under it. (Home reference
  pass on the owner's newer mockup: radius revised to 16 dp and the card is backed by
  the section's real CMS channel artwork — see docs/visual-qa.md.)
- Channel card: ~92 dp tall row, radius 22 dp, purple gradient, logo slot on the
  start side (RTL right) as a rounded tile, heavy channel title, gray secondary line
  ("لا توجد معلومات" when nothing real is known).
- Grid gap 12 dp both axes; press feedback is a subtle scale; TV focus adds a light
  border outside the content.

## G. Known deltas from the reference

- The beIN/card artwork behind category cards is not available as assets; a gradient
  sweep stands in at the same position and contrast (documented in assets-manifest.md).
- The reference shows "11,445 قناة" — the app shows the real count (17) as required.
- The reference fonts are unavailable; system sans-serif is used (weights/sizes tuned).
- The reference's third shortcut pill is a program guide; the app has no EPG data, so
  the pill keeps its exact geometry and opens Settings instead. No fake EPG was added.

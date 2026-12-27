# VISUAL_REGRESSION_REPORT — Cloudtv 5.0.0

Baseline evidence: 10 emulator screenshots on branch `qa-screenshots`
(artifacts `cloudtv-rebuild-screenshots`), captured after the approved identity
was implemented. In this hardening phase the screenshots were re-examined
against the four reference images; the code changes made here (error-message
strings, bounded-retry loading text) do not alter any layout, color, shape or
motion token — the identity is untouched.

## Screen-by-screen comparison (all viewed images, not assumed)

| Screen | Capture | Verdict vs reference | Notes |
|---|---|---|---|
| Categories (ar) | home-ar.png | MATCH | burgundy→black wash, red play button + "17 قناة", options dot opposite, RTL search pill, 3 pills, 2-col cards with sweep + count, floating capsule bar with red active label |
| Categories (en) | home-en.png | MATCH | same geometry; string swap only |
| Live + embedded (ar) | live-ar.png | MATCH (mirrored favorite button — documented delta) | real playing video inside the rounded player; heart/start, fullscreen+next/end, RTL search, 2-col channel cards with placeholder logo slot |
| Live + embedded (en) | live-en.png | MATCH | same |
| Sections | sections-ar.png | NEW SCREEN (function addition, same identity) | grouped real sections, horizontal rows |
| Search | search-ar.png | SAME IDENTITY | full list + count, RTL pill |
| Favorites | favorites-ar.png | SAME IDENTITY | empty state (no favorites seeded) |
| Settings | settings-ar.png | SAME IDENTITY | display-mode pills, about, reset |
| Fullscreen controls (en) | player-controls-en.png | MATCH image 1 | title + real resolution line top-end, close circle, big white center circle, prev/next, rotate side button, 4-item glass panel |
| Clean playback (en) | player-clean-en.png | MATCH image 2 | video only on black, nothing else drawn |

## Intentional, documented differences

- Real count 17 instead of the reference's placeholder 11,445.
- Gradient sweep instead of missing channel/category artwork; neutral logo
  placeholder tiles (owner assets pending).
- Third shortcut pill opens Settings (no EPG data).
- System sans-serif instead of the unavailable reference typeface.
- Favorite button on the RTL start side; reference shows it mirrored.
- Third/fourth/fifth bottom-bar tabs are Live-TV functions (reference shows
  football/series/movies which are out of scope).

## Honest limitation

This is a structured visual comparison of real screenshots against the
reference images by inspection — not a pixel-difference computation. No
"pixel-perfect" claim is made. A measurable overlay/difference-map comparison
requires the reference PNGs and image tooling on a computer; the identity tokens
themselves were derived from the reference and remain unchanged this phase.

## Android TV captures

NOT CAPTURED — no TV emulator/device run (see ANDROID_TV_VALIDATION). Listed in
DEVICE_VALIDATION_MATRIX as NOT TESTED.

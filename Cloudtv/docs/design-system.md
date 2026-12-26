# Cloudtv Design System (rebuild)

Tokens live in `app/src/main/java/co/cloudtv/app/ui/theme/` and come only from the
four reference screenshots (see visual-reference-analysis.md). The old website
identity was never used.

| File | Contents |
|---|---|
| CloudColors.kt | All colors with measured/estimated provenance |
| CloudTypography.kt | Display/title/card/pill/tab/search/player/dialog text styles |
| CloudDimensions.kt | Radii, spacing scale, component sizes, icon sizes, overscan padding |
| CloudShapes.kt | Pill, card, player, bottom-bar, dialog corner shapes |
| CloudMotion.kt | Fade specs, press/focus scale, 4 s controls auto-hide |

Reusable components live in `app/src/main/java/co/cloudtv/app/ui/components/`:

- CloudBackground — black + burgundy top gradient
- CloudSearchField — pill search field, RTL placeholder
- CloudActionPill — shortcut pill
- CloudCategoryCard / CloudChannelCard — the two card types
- CloudFloatingBottomBar + CloudDestination — floating capsule navigation
- CloudIconButton / CloudFavoriteButton — circular controls
- CloudPlayerSurface — shared Media3 PlayerView binding (FIT/FILL/ZOOM)
- CloudLoadingState / CloudErrorState / CloudEmptyState
- CloudFocus (ui/focus) — TV D-pad focus border + subtle scale

Layout direction is forced RTL in CloudTheme to match the reference regardless of
device language; strings localize (values/ = English, values-ar/ = Arabic), and
English channel names stay LTR inside RTL rows.

Responsive columns: <600 dp = 2, 600–839 = 3, ≥840 = 4 (Layout.gridColumns).
TV overscan margin: 16 dp.

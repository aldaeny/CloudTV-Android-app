# Home motion pass, languages and themes (5.2.0)

Reference used for the visual/motion direction: <https://motionsites.ai> (the gallery of
motion-led web designs). The motifs chosen from it for CLOUDTV's own identity are:

- **Flowing field / aurora** (Vesper-style dot wave): the Home backdrop now draws a soft
  dot matrix over the burgundy wash and two crimson/rose glow orbs that breathe slowly
  apart and together.
- **Broken glass panels catching the light** (Facet-style dark glass): the glass capsule
  bottom bar, pill buttons and cards keep translucent borders and a light sweep, and the
  primary hero action carries a soft red glow.
- **Cinematic hero reveals** (hero-section templates): the hero artwork gets a slow Ken
  Burns push per page, the page dots morph into a pill for the active page, and the text
  crossfades under the dark scrim.
- **Calm entrance choreography**: the Home assembles with staggered fade/lift entrances
  (hero, section header, then each section row), and the channel count counts up.
- **Tactile springs**: press feedback is a spring squash (no ripple) and D-pad focus
  scales with the same spring family; tab switching crossfades/slides via AnimatedContent,
  and the bottom bar's selected item springs in with a colour crossfade.

Nothing is copied from the reference sites: only the motion vocabulary (glow drift, dot
field, glass, Ken Burns, staggered reveal, spring press) is applied to CLOUDTV's own
black/charcoal/red identity and its existing CMS-driven content.

## Languages (Arabic + English)

- `AppLanguage` (`data/local/Appearance.kt`): `ARABIC` (`ar`, RTL) and `ENGLISH` (`en`,
  LTR). Arabic remains the default identity.
- `CloudTheme(language = …)` scopes the string resources to the chosen language through a
  configuration context and provides the matching `LocalLayoutDirection` (RTL/LTR), so
  switching language re-renders the app live without recreating the activity.
- The choice lives in `AppearanceState` (DataStore-backed `app_language`) and is switched
  in Settings → اللغة / Language.
- Every UI string exists in both `values/strings.xml` and `values-ar/strings.xml`;
  channel/category names come from the CMS as provided.

## Themes (dark + light)

- `CloudColors` is now a token object backed by a `CloudPalette` provided through a
  `CompositionLocal`; `CloudPaletteDark` is the original identity and `CloudPaletteLight`
  is a complete light counterpart (light surfaces, dark text, same `#E8192C` red).
- `CloudTheme(dark = …)` picks the palette and the matching Material color scheme;
  `AppearanceState` persists `theme_mode` and Settings → المظهر / Appearance switches it.
- `OnCloudDark { … }` keeps chrome drawn over artwork/video on the dark palette: the
  hero overlay, section cards, the embedded player's loading/error overlays and the
  fullscreen player (always dark chrome).

## Motion tokens

`CloudMotion` now holds the spring/entrance constants: `pressSpring`, `revealSpring`,
`settleSpring`, stagger timings, hero push duration/scale, ambient breath timings and
count-up duration. Ambient motion is built from finite animations separated by pauses so
the UI always settles (also keeps Compose UI tests deterministic).

## What is verified vs not

- Verified on CI: Kotlin compile, JVM unit tests, Android lint, debug APK + release
  outputs, and the published debug APK.
- Not automatically verified: the emulator QA screenshot job has been unstable on the
  hosted runner (the emulator process dies mid-run); the motion and theme changes are
  implemented in code and compile cleanly, but a fresh emulator screenshot pass of the
  light theme and English LTR layout should be re-run when the emulator job is healthy.

# ANDROID_TV_VALIDATION — status and audit

## Verdict up front

Android TV readiness is **implemented and statically audited, but NOT physically
or emulator-verified**. Nothing below claims a TV run happened.

## D1. Manifest compatibility audit (static, verified from source)

| Requirement | State | Evidence |
|---|---|---|
| `LEANBACK_LAUNCHER` category on the launcher activity | PRESENT | AndroidManifest.xml intent-filter |
| `android.software.leanback` not required | PRESENT (`required=false`) | same |
| Touchscreen not required | PRESENT (`required=false`) | same |
| Internet permission | PRESENT | same |
| Landscape support | PRESENT | fullscreen activity `screenOrientation="sensorLandscape"`; both activities handle `orientation|screenSize|...` |
| Application icon | PRESENT (adaptive + raster fallback) | mipmap-anydpi-v26 + mipmap-xxxhdpi |
| **TV banner** | **MISSING** | no `android:banner`; 320×180 asset not provided by owner — P2 defect D-06 in DEFECT_REGISTER |
| minSdk/targetSdk | 24 / 35 | build.gradle.kts |
| `resizeableActivity` on player | PRESENT | manifest |
| Network security | `usesCleartextTraffic="true"` globally — see SECURITY_AUDIT (P2) | manifest |

## D2/D3. D-pad + focus audit (static code inspection — NOT runtime-verified)

- Every interactive element is built on `clickable` + `cloudFocus` (border +
  subtle scale drawn on the element edge), which makes them D-pad focusable and
  gives a visible focus state that never covers card text.
- Player: any D-pad key while controls are hidden shows the controls;
  DPAD/arrows then traverse the Compose focus order (top bar → center controls →
  tools → close). Media PLAY/PAUSE/NEXT/PREVIOUS handled at the Activity level.
- Back: menus → unlock → show-controls → exit (BackHandler chain).
- RTL: layout direction is forced RTL; AutoMirrored arrow icons flip correctly.
- Known risks requiring runtime confirmation (NOT TESTED):
  - Focus order across the two-column grids in RTL is Compose-default; needs a
    D-pad pass to confirm no focus traps.
  - Search text fields on TV rely on the system IME; voice/IME availability must
    be checked on a real remote.
  - Initial focus placement per screen is first-focusable; a TV UX pass may want
    the header play button pre-focused on the categories screen.

## D4. TV usability

Static analysis only: adaptive columns (2/3/4 by width), 16 dp overscan margin
(`CloudDimensions.overscanPadding`), pill touch targets ≥ 48 dp. 1080p/720p
rendering NOT TESTED.

## D5. Emulator testing

NOT PERFORMED — no Android TV system image was run (phone-profile emulator only,
in the earlier milestone phase). No AVD created in this environment.

## D6. Physical testing

NOT PERFORMED — no hardware. See PHYSICAL_DEVICE_TEST_GUIDE.md and
DPAD_TEST_MATRIX.md for the reproducible procedure and the empty evidence cells.

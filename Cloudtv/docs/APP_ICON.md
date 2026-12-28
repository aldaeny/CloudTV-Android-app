# CLOUDTV app icon (owner artwork)

Source: the official app icon uploaded by the owner
(`docs/assets/CLOUDTV_Official_Icon_1024.png`, 1024x1024). It is used unmodified as
`res/drawable-nodpi/ic_launcher_square.png` — the previous glossy 1254x1254 original is
kept at `docs/assets/cloudtv-icon-original-1254.png`.

## Where the icon is wired

| Slot | Resource | Notes |
| --- | --- | --- |
| Launcher, Android 8+ | `mipmap-anydpi-v26/ic_launcher.xml` (adaptive) | background `@color/cloud_launcher_bg` = `#000000`; foreground `drawable/ic_launcher_foreground.xml` = the official artwork as a 66dp square centred in the 108dp canvas — inside the 66dp safe zone; rounded-square/squircle masks show the whole icon, a circular mask rounds its outer corners like any square icon. No monochrome layer (full-colour artwork). |
| Launcher, Android 7.x | `mipmap-anydpi/ic_launcher.xml` | `<bitmap>` of the artwork, fill, antialias/dither/filter on. |
| Round icon | manifest `android:roundIcon="@mipmap/ic_launcher"` | same adaptive icon; no separate round asset is needed. |
| Android TV banner | `drawable/tv_banner.xml` | artwork centred at 180dp on black inside the 320x180 banner. |
| In-app header mark | `CloudBrandHeader` (Compose) | the official app icon (`ic_launcher_square.png`, clipped to its rounded tile) at 40dp inside the 68dp Home header bar; tapping the logo animates the silver metallic CLOUDTV wordmark (gradient text with drop shadow) so it springs out to the right of the icon, and tapping again folds it back. `ContentScale.Fit` (never stretched). |
| App name | `values/strings.xml`, `values-ar/strings.xml` | `app_name` = `CLOUDTV` — shown under the launcher icon, in the system app info/Settings, and in the in-app Settings About card next to the official logo. |
| Splash | black, no logo | on Android 12+ the system splash screen is pure black with an invisible icon (`values-v31/themes.xml` + `drawable/transparent_splash_icon.xml`), so the in-app intro is the only launch animation. Pre-12 devices show the black window background only. |

Old icon files removed: `drawable-nodpi/ic_launcher_maskable.png`,
`mipmap-xxxhdpi/ic_launcher.png`, `drawable-nodpi/cloudtv_mark.png`.

No other behaviour was touched (player, streams, catalog, networking, permissions,
signing, version).

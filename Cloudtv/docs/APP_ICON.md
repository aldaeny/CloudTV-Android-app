# CLOUDTV app icon (owner artwork)

Source: the glossy PNG the owner added to the project (`ic_launcher_square.png`,
1254x1254). It is used unmodified — the original is also kept at
`docs/assets/cloudtv-icon-original-1254.png`.

## Where the icon is wired

| Slot | Resource | Notes |
| --- | --- | --- |
| Launcher, Android 8+ | `mipmap-anydpi-v26/ic_launcher.xml` (adaptive) | background `@color/cloud_launcher_bg` = `#000000`; foreground `drawable/ic_launcher_foreground.xml` = the artwork as a 66dp square centred in the 108dp canvas — inside the 66dp safe zone, so every mask shape shows the whole tile, glow and ribbon with no cropping. No monochrome layer (full-colour artwork). |
| Launcher, Android 7.x | `mipmap-anydpi/ic_launcher.xml` | `<bitmap>` of the artwork, fill, antialias/dither/filter on. |
| Round icon | manifest `android:roundIcon="@mipmap/ic_launcher"` | same adaptive icon; no separate round asset is needed. |
| Android TV banner | `drawable/tv_banner.xml` | artwork centred at 180dp on black inside the 320x180 banner. |
| In-app header mark | `CloudBrandHeader` (Compose) | the official glossy rounded-square icon (`ic_launcher_square.png`, clipped to its rounded tile) at 40dp inside the 68dp Home header bar; tapping the logo animates the silver metallic CLOUDTV wordmark (gradient text with drop shadow) so it springs out to the right of the icon, and tapping again folds it back. `ContentScale.Fit` (never stretched). |
| App name | `values/strings.xml`, `values-ar/strings.xml` | `app_name` = `CLOUDTV` — shown under the launcher icon, in the system app info/Settings, and in the in-app Settings About card next to the official logo. |
| Splash | none | the app has no splash screen with a logo; the window background is black (Android 12+ uses the launcher icon on that black window automatically), then the in-app intro plays. |

Old icon files removed: `drawable-nodpi/ic_launcher_maskable.png`,
`mipmap-xxxhdpi/ic_launcher.png`, `drawable-nodpi/cloudtv_mark.png`.

No other behaviour was touched (player, streams, catalog, networking, permissions,
signing, version).

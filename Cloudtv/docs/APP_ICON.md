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
| In-app header mark | `CloudBrandHeader` (Compose) | the owner's attached red CLOUDTV logo (`drawable-nodpi/cloudtv_brand_logo.jpg`, original kept at `docs/assets/cloudtv-logo-original-512.jpg`) at 40dp inside the 68dp Home header bar, beside the silver metallic CLOUDTV wordmark (gradient text); `ContentScale.Fit` (never stretched). It replaces the previous header mark. |
| App name | `values/strings.xml`, `values-ar/strings.xml` | `app_name` = `CLOUDTV`. |
| Splash | none | the app has no splash screen with a logo; the window background is black, unchanged. |

Old icon files removed: `drawable-nodpi/ic_launcher_maskable.png`,
`mipmap-xxxhdpi/ic_launcher.png`, `drawable-nodpi/cloudtv_mark.png`.

No other behaviour was touched (player, streams, catalog, networking, permissions,
signing, version).

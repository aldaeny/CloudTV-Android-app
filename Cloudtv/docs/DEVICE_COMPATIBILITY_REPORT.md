# DEVICE_COMPATIBILITY_REPORT — CLOUDTV 5.2.0

Baseline: commit `2573f12e`. Results come from the real CI emulator run 52275641910 and the
repository audit; anything without a run is marked NOT TESTED.

| Platform | Status | Evidence / notes |
| --- | --- | --- |
| Android Emulator (API 33, Pixel 6 profile, `-gpu guest`, x86_64) | PASS | install, `install -r` update, single package/launcher, screenshots (`home-*`, `live-*`, `player-*`, `intro-*`, `settings-*`), 6 instrumented tests, crash/ANR scan clean |
| Physical Android phone | NOT TESTED | no device attached to CI; owner to install the debug APK and verify (guide in PHYSICAL_DEVICE_TEST_GUIDE.md) |
| Android TV / Google TV | NOT TESTED | no TV system image or remote was run. Static audit below |
| LG webOS | NOT TESTED | not an Android platform; no webOS build exists in this repository (the legacy web/Capacitor wrapper is a different artifact). No LG webOS support is claimed |
| Google Play AAB validation (bundletool) | NOT TESTED / BLOCKED | AAB is unsigned and bundletool is not run in CI; requires production keystore first |

## Android TV static audit (code present, not runtime-verified)

| Item | Finding |
| --- | --- |
| Leanback launcher | `android.intent.category.LEANBACK_LAUNCHER` declared on `MainActivity` |
| TV banner | `android:banner="@drawable/tv_banner"` (official artwork on black, 320×180 canvas item 180dp) |
| Touchscreen requirement | `android.hardware.touchscreen` `required="false"`; `android.software.leanback` `required="false"` |
| D-pad focus | `cloudFocus` treatment on all interactive components; D-pad key handling in player (OK/D-pad shows controls, Back closes menus/exits) |
| Remote media keys | `KEYCODE_MEDIA_PLAY/PAUSE/NEXT/PREVIOUS` handled in `FullscreenPlayerActivity` |
| Adaptive layout | `Layout.gridColumns(screenWidthDp)` for phone/tablet/TV |
| Overscan / landscape on TV | NOT TESTED on a TV display |

## Other platform notes

- minSdk 24, targetSdk 35; arm64/x86 devices are supported (no native libraries shipped).
- Emulator has `-noaudio`, so audible audio output is NOT TESTED on any platform.

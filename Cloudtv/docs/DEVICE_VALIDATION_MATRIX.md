# DEVICE_VALIDATION_MATRIX — Cloudtv 5.0.0

Every row states the real environment. No invented values; unavailable fields
are explicitly NOT TESTED.

| Device | Profile | Status | Model | Android/API | Resolution | Type | APK | Date | Scenarios run | Result | Evidence | Limitations |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| CI emulator (phone) | Portrait lists | PASS | Pixel 6 profile (AVD) | 14 / API 34 | 1080×2400 | Emulator | 5.0.0 (50) debug | 2026-12-26 | Categories/Live/Sections/Search/Favorites/Settings screenshots + 4 instrumented tests | All passed | qa-screenshots branch, artifact cloudtv-rebuild-screenshots, jobs 160521298037 & 160525795665 | Not a physical device; audio off |
| CI emulator (phone) | Landscape player | PASS | same | 14 / 34 | 2400×1080 | Emulator | 5.0.0 (50) debug | 2026-12-26 | Fullscreen with controls (frozen) + clean playback | Both correct | player-controls-en.png, player-clean-en.png | Audio off; single stream only |
| Android phone (physical) | Portrait | NOT TESTED | — | — | — | Physical | — | — | — | — | — | No device |
| Android phone (physical) | Audio/video playback | NOT TESTED | — | — | — | Physical | — | — | — | — | — | No device (audio blocker) |
| Android tablet | Responsive layout | NOT TESTED | — | — | — | Emulator/physical | — | — | — | — | — | No run |
| Android TV emulator | 1080p | NOT TESTED | — | — | — | Emulator | — | — | — | — | — | No ATV system image run |
| Android TV emulator | 720p | NOT TESTED | — | — | — | Emulator | — | — | — | — | — | No ATV system image run |
| Android TV (physical) | D-pad | NOT TESTED | — | — | — | Physical | — | — | — | — | — | No device; guide provided |

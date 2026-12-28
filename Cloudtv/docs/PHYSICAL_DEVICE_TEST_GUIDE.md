# PHYSICAL_DEVICE_TEST_GUIDE — Cloudtv 5.0.0

Reproducible procedure for validating on real hardware. Nothing here has been
executed yet; every result recorded from these steps becomes an evidence link in
DEVICE_VALIDATION_MATRIX.md.

## 0. What you need

- The debug APK from the CI run: artifact `Cloudtv-5.0.0-debug-apk`
  (workflow "Cloudtv rebuild build and tests", branch premium-cloudtv), or a
  release build signed per RELEASE_SIGNING_GUIDE.md.
- A computer with `adb` (platform-tools), USB cable, or ADB-over-network on the TV.
- Optional: a stream host that is actually reachable (see STREAM_FORENSIC_REPORT —
  `stream.cloudtv.co` currently resolves to a private IP, so only ch17 will play
  from a public network until the DNS record is fixed).

## 1. Install

```bash
adb devices                                  # confirm the device is listed
adb install -r app-debug.apk                 # applicationId: co.cloudtv.app (same as release)
adb logcat -c && adb logcat | grep -iE "cloudtv|ExoPlayer|AudioTrack|ADSP"
```

Note: debug builds now keep the release applicationId `co.cloudtv.app`, so the APK
updates an installed CLOUDTV build instead of adding a second icon. The update succeeds
only when the installed app is signed with the same key (the repository debug key); if
the installed production build uses a different release key, uninstall it once first.

## 2. Android TV setup (if a TV device)

```bash
adb install -r app-debug.apk
adb shell am start -n co.cloudtv.app/co.cloudtv.app.MainActivity
# Launch from the TV launcher row instead, once, to verify LEANBACK_LAUNCHER:
adb shell input keyevent KEYCODE_HOME
```

Then execute every row of DPAD_TEST_MATRIX.md with the physical remote:

```bash
adb shell input keyevent KEYCODE_DPAD_UP|DOWN|LEFT|RIGHT|CENTER
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_MEDIA_PLAY_PAUSE
adb shell input keyevent KEYCODE_MEDIA_NEXT
adb shell input keyevent KEYCODE_MEDIA_PREVIOUS
```

Capture evidence after each scenario:

```bash
adb exec-out screencap -p > qa/physical/<scenario>.png
adb logcat -d > qa/physical/<scenario>.logcat
```

## 3. Audio verification (the blocker)

1. Play ch17 (Al Jazeera) fullscreen. Confirm the track dialog (المسارات) lists a
   real audio track — screenshot it.
2. With the phone ringer ON and media volume raised:
   confirm audible speech/music; note the exact moment (e.g. "audio at 0:41").
3. Pause → resume: confirm audio continues with video.
4. Switch ch17 → ch1 (expected error) → back to ch17: confirm audio returns.
5. Record `adb shell dumpsys audio | grep -A8 "players:"` while playing.

If audio is silent while video plays: pull logcat around `AudioTrack` /
`ExoPlayerImpl` init and attach it to the defect register before any code change.

## 4. Stability scenarios (PERFORMANCE_STABILITY_REPORT evidence)

```bash
# 30 consecutive channel switches from the Live grid (watch for crashes/leaks):
for i in $(seq 1 30); do adb shell input tap <card_xy>; sleep 2; done
# Background/foreground:
adb shell input keyevent KEYCODE_HOME; sleep 3
adb shell am start -n co.cloudtv.app/co.cloudtv.app.MainActivity
# Memory:
adb shell dumpsys meminfo co.cloudtv.app
```

## 5. What to record per run (DEVICE_VALIDATION_MATRIX row)

Device model · Android version · API level · resolution · physical/emulator ·
APK versionName/versionCode (`adb shell dumpsys package co.cloudtv.app |
grep version`) · date · scenario · result · evidence path · limitations.

## 6. Honesty rules

- An emulator run is never recorded as physical verification.
- No audible-output check → audio stays NOT TESTED.
- A stream that fails because the host is unreachable (DNS) is an infrastructure
  failure, not a device failure.

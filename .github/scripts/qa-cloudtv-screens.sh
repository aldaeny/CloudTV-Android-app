#!/usr/bin/env bash
# Runs inside the emulator started by reactivecircus/android-emulator-runner.
# Captures the Cloudtv rebuild screenshots (home in dark and light themes, channels +
# embedded player, fullscreen player with controls, clean playback) in Arabic and English.
#
# The APKs are built in the previous workflow step and installed with adb; the Compose
# instrumentation suite runs through `am instrument` directly, so no Gradle JVM competes
# with the emulator for the runner's memory (the emulator had been dying mid-run).
set +e

ROOT="$(pwd)"
mkdir -p "$ROOT/qa/cloudtv-screenshots"

adb shell svc power stayon true >/dev/null 2>&1 || true
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

APP_APK="$ROOT/Cloudtv/app/build/outputs/apk/debug/app-debug.apk"
TEST_APK="$(ls "$ROOT"/Cloudtv/app/build/outputs/apk/androidTest/debug/*.apk 2>/dev/null | head -1)"

echo "===== INSTALL APKS ====="
adb install -r "$APP_APK" || echo "WARN: app APK install failed"
if [ -n "$TEST_APK" ]; then
  adb install -r "$TEST_APK" || echo "WARN: test APK install failed"
else
  echo "WARN: no androidTest APK found"
fi

echo "===== INSTRUMENTED TESTS (am instrument) ====="
INSTR_LOG=/tmp/cloudtv-instrumented.log
adb shell am instrument -w -r \
  co.cloudtv.app.debug.test/androidx.test.runner.AndroidJUnitRunner > "$INSTR_LOG" 2>&1
tail -40 "$INSTR_LOG"
if grep -q "^OK (" "$INSTR_LOG"; then
  TEST_STATUS=0
  echo "Instrumented tests: OK"
else
  TEST_STATUS=1
  echo "Instrumented tests: FAILED (see log above)"
fi

P="co.cloudtv.app.qa"

capture() {
  local name="$1"
  local wait_seconds="$2"
  shift 2
  local target="$ROOT/qa/cloudtv-screenshots/${name}.png"
  adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
  adb shell settings put system user_rotation 0 >/dev/null 2>&1
  adb shell am force-stop co.cloudtv.app.debug >/dev/null 2>&1
  adb shell am start -W -n co.cloudtv.app.debug/co.cloudtv.app.MainActivity "$@" >/dev/null 2>&1
  sleep "$wait_seconds"
  adb exec-out screencap -p > "$target"
  if [ ! -s "$target" ]; then
    echo "Empty capture for ${name}; waking the device and retrying"
    adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
    sleep 3
    adb exec-out screencap -p > "$target"
  fi
  if [ ! -s "$target" ]; then
    echo "WARN: ${name} is still empty"
  else
    echo "CAPTURED ${name} $(stat -c%s "$target") bytes"
  fi
}

# Home in Arabic, dark and light themes (the reference identity + the new light palette).
capture home-ar 12 --es "$P.screen" home --es "$P.locale" ar
capture home-ar-light 12 --es "$P.screen" home --es "$P.locale" ar --es "$P.theme" light
capture live-ar 20 --es "$P.screen" live --es "$P.locale" ar --es "$P.channel" ch17
capture favorites-ar 8 --es "$P.screen" favorites --es "$P.locale" ar
capture search-ar 8 --es "$P.screen" search --es "$P.locale" ar
capture settings-ar 8 --es "$P.screen" settings --es "$P.locale" ar
# English (LTR) in the dark theme.
capture home-en 12 --es "$P.screen" home --es "$P.locale" en
capture live-en 20 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17

# Fullscreen player with controls frozen (QA freeze is debug-only).
capture player-controls-en 24 --es "$P.screen" player --es "$P.locale" en --es "$P.channel" ch17
# Clean playback: controls auto-hide after 4s, then only the video remains.
capture player-clean-en 14 --es "$P.screen" player-clean --es "$P.locale" en --es "$P.channel" ch17

echo "===== SCREENSHOT FILES ====="
ls -lh "$ROOT/qa/cloudtv-screenshots/"

echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/cloudtv-test-status.txt"
exit "$TEST_STATUS"

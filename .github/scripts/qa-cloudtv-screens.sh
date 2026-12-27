#!/usr/bin/env bash
# Captures the Cloudtv rebuild screenshots (home in dark and light themes, channels +
# embedded player, fullscreen player with controls, clean playback) in Arabic and English.
set +e

ROOT="$(pwd)"
mkdir -p "$ROOT/qa/cloudtv-screenshots"

adb shell svc power stayon true >/dev/null 2>&1 || true
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

cd "$ROOT/Cloudtv" || exit 1
chmod +x gradlew
bash ./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest > /tmp/cloudtv-instrumented.log 2>&1
TEST_STATUS=$?
echo "===== INSTRUMENTED TEST LOG (tail) ====="
tail -80 /tmp/cloudtv-instrumented.log
cd "$ROOT" || exit 1

echo "===== INSTRUMENTED TEST SUMMARY ====="
grep -E "Tests? on .* (passed|failed)|FAILED|BUILD (SUCCESSFUL|FAILED)" /tmp/cloudtv-instrumented.log | tail -20

if [ "$TEST_STATUS" -ne 0 ]; then
  echo "===== INSTRUMENTED FAILURE DETAILS ====="
  grep -R -h -A 16 "<failure" "$ROOT/Cloudtv/app/build/outputs/androidTest-results" 2>/dev/null | head -120
fi

if ! adb shell pm list packages | grep -q co.cloudtv.app.debug; then
  echo "App not installed by connected tests; installing debug APK."
  adb install -r "$ROOT/Cloudtv/app/build/outputs/apk/debug/app-debug.apk"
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
    # adb occasionally returns an empty capture (device busy right after a test run);
    # wake the screen and retry once so a published screenshot is never a 0-byte file.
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

# Lists in Arabic (the reference identity) and English.
capture home-ar 12 --es "$P.screen" home --es "$P.locale" ar
capture home-ar-light 12 --es "$P.screen" home --es "$P.locale" ar --es "$P.theme" light
capture live-ar 20 --es "$P.screen" live --es "$P.locale" ar --es "$P.channel" ch17
capture favorites-ar 8 --es "$P.screen" favorites --es "$P.locale" ar
capture search-ar 8 --es "$P.screen" search --es "$P.locale" ar
capture settings-ar 8 --es "$P.screen" settings --es "$P.locale" ar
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

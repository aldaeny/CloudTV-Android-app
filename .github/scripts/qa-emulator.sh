#!/usr/bin/env bash
# Runs inside the API 34 emulator started by reactivecircus/android-emulator-runner.
# The action executes the "script" input with /bin/sh by default, so this file is invoked
# explicitly with bash and keeps all state (working directory, PIPESTATUS, functions) in one shell.
set +e

ROOT="$(pwd)"
mkdir -p "$ROOT/qa/screenshots"

# Suppress system education/ANR overlays so tests and screenshots show only CLOUDTV UI.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1

cd "$ROOT/native-android" || exit 1
chmod +x gradlew
bash ./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest > /tmp/instrumented-tests.log 2>&1
TEST_STATUS=$?
echo "===== INSTRUMENTED TEST LOG (tail) ====="
tail -80 /tmp/instrumented-tests.log
cd "$ROOT" || exit 1

echo "===== INSTRUMENTED TEST SUMMARY ====="
grep -E "Tests? on .* (passed|failed)|FAILED|Starting [0-9]+ tests|Finished [0-9]+ tests|BUILD (SUCCESSFUL|FAILED)|There were failing tests" /tmp/instrumented-tests.log | tail -40

if [ "$TEST_STATUS" -ne 0 ]; then
  echo "===== INSTRUMENTED FAILURE DETAILS ====="
  grep -R -h -A 14 "<failure" "$ROOT/native-android/app/build/outputs/androidTest-results" 2>/dev/null | head -100
  echo "===== INSTRUMENTED LOG (failure context) ====="
  grep -n -E "FAILED|AssertionError|ComparisonFailure|expected|but was|Timed out|Playback of|Exception" /tmp/instrumented-tests.log | head -60
fi

if ! adb shell pm list packages | grep -q co.cloudtv.app.debug; then
  echo "App not installed by connected tests; installing debug APK for screenshots."
  adb install -r "$ROOT/native-android/app/build/outputs/apk/debug/app-debug.apk"
fi

capture() {
  local name="$1"
  local wait_seconds="$2"
  shift 2
  adb shell am force-stop co.cloudtv.app.debug >/dev/null 2>&1
  adb shell am start -W -n co.cloudtv.app.debug/co.cloudtv.app.MainActivity "$@" >/dev/null 2>&1
  sleep "$wait_seconds"
  adb exec-out screencap -p > "$ROOT/qa/screenshots/${name}.png"
  echo "CAPTURED ${name} $(stat -c%s "$ROOT/qa/screenshots/${name}.png") bytes"
}

P="co.cloudtv.app.extra"
capture mobile-home-en 10 --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" home
capture mobile-live-en 10 --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" live
capture mobile-sports-en 10 --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" sports
capture mobile-settings-en 10 --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" settings
capture mobile-home-ar 12 --es "$P.FORCE_LOCALE" ar --es "$P.START_TAB" home
capture mobile-player-en 11 --es "$P.FORCE_LOCALE" en --es "$P.START_CHANNEL_NAME" "d37e7152-687d-4684-856e-3bd50bec05a5" --ez "$P.KEEP_PLAYER_CONTROLS" true

# Match the 540dp logical height of a 1080p Android TV (xhdpi) for TV-mode captures.
adb shell wm density 320
sleep 2

capture tv-home-en 10 --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" home
capture tv-live-en 10 --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" live

# D-pad evidence: open TV Live, press DOWN once, capture the moved focus + updated preview.
adb shell am force-stop co.cloudtv.app.debug >/dev/null 2>&1
adb shell am start -W -n co.cloudtv.app.debug/co.cloudtv.app.MainActivity --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" live >/dev/null 2>&1
sleep 10
adb shell input keyevent KEYCODE_DPAD_DOWN
sleep 1
adb exec-out screencap -p > "$ROOT/qa/screenshots/tv-live-focus-en.png"
echo "CAPTURED tv-live-focus-en $(stat -c%s "$ROOT/qa/screenshots/tv-live-focus-en.png") bytes"

capture tv-sports-en 10 --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" sports
capture tv-settings-en 10 --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" en --es "$P.START_TAB" settings
capture tv-player-en 11 --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" en --es "$P.START_CHANNEL_NAME" "d37e7152-687d-4684-856e-3bd50bec05a5" --ez "$P.KEEP_PLAYER_CONTROLS" true
capture tv-live-ar 12 --ez "$P.FORCE_TV" true --es "$P.FORCE_LOCALE" ar --es "$P.START_TAB" live

adb shell wm density reset

echo "===== SCREENSHOT FILES ====="
ls -lh "$ROOT/qa/screenshots/"

# Make screenshots / test results available as a step output regardless of test status.
echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/test-status.txt"
exit "$TEST_STATUS"

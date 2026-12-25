#!/usr/bin/env bash
# Runs inside the API 34 emulator started by reactivecircus/android-emulator-runner.
# Captures the CLOUDTV premium TV experience screenshots (portrait, landscape, Arabic, TV layout).
set +e

ROOT="$(pwd)"
mkdir -p "$ROOT/qa/screenshots"

# Keep the emulator awake and suppress system education/ANR overlays so screenshots show only app UI.
adb shell svc power stayon true >/dev/null 2>&1 || true
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1

cd "$ROOT/native-android" || exit 1
chmod +x gradlew
bash ./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest > /tmp/instrumented-tests.log 2>&1
TEST_STATUS=$?
echo "===== INSTRUMENTED TEST LOG (tail) ====="
tail -100 /tmp/instrumented-tests.log
cd "$ROOT" || exit 1

echo "===== INSTRUMENTED TEST SUMMARY ====="
grep -E "Tests? on .* (passed|failed)|FAILED|Starting [0-9]+ tests|Finished [0-9]+ tests|BUILD (SUCCESSFUL|FAILED)|There were failing tests" /tmp/instrumented-tests.log | tail -40

if [ "$TEST_STATUS" -ne 0 ]; then
  echo "===== INSTRUMENTED FAILURE DETAILS ====="
  grep -R -h -A 16 "<failure" "$ROOT/native-android/app/build/outputs/androidTest-results" 2>/dev/null | head -140
  echo "===== INSTRUMENTED LOG (failure context) ====="
  grep -n -E "FAILED|AssertionError|ComparisonFailure|expected|but was|Timed out|Exception" /tmp/instrumented-tests.log | head -80
fi

if ! adb shell pm list packages | grep -q co.cloudtv.app.debug; then
  echo "App not installed by connected tests; installing debug APK for screenshots."
  adb install -r "$ROOT/native-android/app/build/outputs/apk/debug/app-debug.apk"
fi

P="co.cloudtv.app.extra"

capture() {
  local name="$1"
  local wait_seconds="$2"
  shift 2
  adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
  adb shell settings put system user_rotation 0 >/dev/null 2>&1
  adb shell am force-stop co.cloudtv.app.debug >/dev/null 2>&1
  adb shell am start -W -n co.cloudtv.app.debug/co.cloudtv.app.MainActivity "$@" >/dev/null 2>&1
  sleep "$wait_seconds"
  adb exec-out screencap -p > "$ROOT/qa/screenshots/${name}.png"
  echo "CAPTURED ${name} $(stat -c%s "$ROOT/qa/screenshots/${name}.png") bytes"
}

seed_capture() {
  local name="$1"
  local wait_seconds="$2"
  local screen="$3"
  local locale="${4:-en}"
  local force_tv="${5:-false}"
  if [ "$force_tv" = "true" ]; then
    capture "$name" "$wait_seconds" --ez "$P.QA_SEED" true --es "$P.QA_SCREEN" "$screen" --es "$P.FORCE_LOCALE" "$locale" --ez "$P.FORCE_TV" true
  else
    capture "$name" "$wait_seconds" --ez "$P.QA_SEED" true --es "$P.QA_SCREEN" "$screen" --es "$P.FORCE_LOCALE" "$locale"
  fi
}

# Debug-only seeded screenshots (QA_SEED is ignored by release builds and normal launches).
seed_capture live-en 12 live en
seed_capture category-en 12 category en
seed_capture search-en 8 search en
seed_capture favorites-en 8 favorites en
seed_capture settings-en 8 settings en
seed_capture live-ar 14 live ar
seed_capture category-ar 12 category ar

# Portrait live player with controls visible (real HLS playback in the emulator).
seed_capture player-en 26 player en
# Landscape player (PlayerActivity rotates via the debug QA extra).
seed_capture player-landscape-en 26 player-landscape en
# Forced TV layout on the phone emulator (10-foot UI + D-pad focus + landscape).
seed_capture live-tv-en 12 live en true

echo "===== SCREENSHOT FILES ====="
ls -lh "$ROOT/qa/screenshots/"

echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/test-status.txt"
exit "$TEST_STATUS"

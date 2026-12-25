#!/usr/bin/env bash
# Runs inside the API 34 emulator started by reactivecircus/android-emulator-runner.
# The action executes the "script" input with /bin/sh by default, so this file is invoked
# explicitly with bash and keeps all state (working directory, PIPESTATUS, functions) in one shell.
set +e

ROOT="$(pwd)"
mkdir -p "$ROOT/qa/screenshots"

# Suppress system education/ANR overlays so tests and screenshots show only app UI.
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
  grep -n -E "FAILED|AssertionError|ComparisonFailure|expected|but was|Timed out|Exception" /tmp/instrumented-tests.log | head -60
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
  adb shell am force-stop co.cloudtv.app.debug >/dev/null 2>&1
  adb shell am start -W -n co.cloudtv.app.debug/co.cloudtv.app.MainActivity "$@" >/dev/null 2>&1
  sleep "$wait_seconds"
  adb exec-out screencap -p > "$ROOT/qa/screenshots/${name}.png"
  echo "CAPTURED ${name} $(stat -c%s "$ROOT/qa/screenshots/${name}.png") bytes"
}

# Debug-only seeded screenshots (QA_SEED is ignored by release builds and normal launches).
seed_capture() {
  local name="$1"
  local wait_seconds="$2"
  local screen="$3"
  local locale="${4:-en}"
  capture "$name" "$wait_seconds" --ez "$P.QA_SEED" true --es "$P.QA_SCREEN" "$screen" --es "$P.FORCE_LOCALE" "$locale"
}

# Fresh install: onboarding shows because no playlist exists yet.
capture onboarding-en 8 --es "$P.FORCE_LOCALE" en
capture onboarding-ar 10 --es "$P.FORCE_LOCALE" ar

seed_capture home-en 12 home en
seed_capture categories-live-en 10 categories-live en
seed_capture live-en 10 items-live en
seed_capture movies-en 10 items-movies en
seed_capture movie-details-en 10 movie en
seed_capture series-details-en 10 series en
seed_capture search-en 10 search en
seed_capture library-favourites-en 10 library en
seed_capture library-history-en 10 library-history en
seed_capture settings-en 10 settings en
seed_capture plus-en 10 plus en
seed_capture downloads-en 10 downloads en
seed_capture home-ar 14 home ar

echo "===== SCREENSHOT FILES ====="
ls -lh "$ROOT/qa/screenshots/"

# Make screenshots / test results available as a step output regardless of test status.
echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/test-status.txt"
exit "$TEST_STATUS"

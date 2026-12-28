#!/usr/bin/env bash
# Runs inside the emulator started by reactivecircus/android-emulator-runner.
# Captures the Cloudtv rebuild screenshots (home in dark and light themes, channels +
# embedded player, fullscreen player with controls, clean playback) in Arabic and English,
# then runs the Compose instrumentation suite through `am instrument`.
#
# Screenshots are taken first, on a fresh emulator: the hosted emulator has been dying
# shortly after the instrumentation run, so the captures must not depend on it staying
# alive afterwards. The APKs are built in the previous workflow step.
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

echo "===== INSTALL APP APK ====="
adb install -r "$APP_APK" || echo "WARN: app APK install failed"

# Identity verification with the Android SDK tools and the device itself. The report is
# written into the screenshot folder so it is published alongside the captures.
IDENTITY="$ROOT/qa/cloudtv-screenshots/identity-check.txt"
{
  echo "== aapt2 dump badging (debug APK) =="
  BUILD_TOOLS="$(ls -d "${ANDROID_HOME:-/usr/local/lib/android/sdk}"/build-tools/* 2>/dev/null | sort -V | tail -1)"
  AAPT2="$(command -v aapt2 || true)"
  [ -z "$AAPT2" ] && AAPT2="$BUILD_TOOLS/aapt2"
  APKSIGNER="$(command -v apksigner || true)"
  [ -z "$APKSIGNER" ] && APKSIGNER="$BUILD_TOOLS/apksigner"
  "$AAPT2" dump badging "$APP_APK" 2>&1 | grep -E "^package:|^sdkVersion:|^targetSdkVersion:|^application-label|^application-icon|^launchable-activity|^uses-feature" || true
  echo "== apksigner verify --print-certs =="
  "$APKSIGNER" verify --print-certs "$APP_APK" 2>&1 | head -12 || true
  echo "== installed packages matching 'cloudtv' (must be a single co.cloudtv.app) =="
  adb shell pm list packages | grep -i cloudtv || true
  echo "== dumpsys package co.cloudtv.app (identity fields) =="
  adb shell dumpsys package co.cloudtv.app | grep -E "versionCode=|versionName=|targetSdk=|minSdk=" | head -8 || true
  echo "== launcher activity resolve =="
  adb shell cmd package resolve-activity --brief co.cloudtv.app || true
  echo "== MAIN/LAUNCHER activities matching cloudtv =="
  adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER 2>/dev/null | grep -i cloudtv || true
  echo "== update-in-place check: second 'adb install -r' over the installed app =="
  adb install -r "$APP_APK" 2>&1 || true
  echo "== installed packages after the update install =="
  adb shell pm list packages | grep -i cloudtv || true
  echo "== launch through the launcher intent (monkey) =="
  adb shell monkey -p co.cloudtv.app -c android.intent.category.LAUNCHER 1 2>&1 | tail -3 || true
  echo "== app process after launch =="
  adb shell pidof co.cloudtv.app || true
  echo "== end of identity check =="
} 2>&1 | tee "$IDENTITY"

P="co.cloudtv.app.qa"

capture() {
  local name="$1"
  local wait_seconds="$2"
  shift 2
  local target="$ROOT/qa/cloudtv-screenshots/${name}.png"
  adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
  adb shell settings put system user_rotation 0 >/dev/null 2>&1
  adb shell am force-stop co.cloudtv.app >/dev/null 2>&1
  adb shell am start -W -n co.cloudtv.app/co.cloudtv.app.MainActivity "$@" >/dev/null 2>&1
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

echo "===== CAPTURE SCREENSHOTS ====="
# Launch intro frames, deterministically pinned by the debug-only qa.intro progress hook
# (no qa.screen extra, so the intro is shown): the logo flash and the full CLOUDTV wordmark.
capture intro-logo-en 5 --es "$P.locale" en --es "$P.intro" 0.27
capture intro-word-en 5 --es "$P.locale" en --es "$P.intro" 0.71
# A real launch with no QA extras: the intro plays, then Home appears by itself.
capture intro-done-en 12 --es "$P.locale" en
# Home in Arabic, dark and light themes (the reference identity + the new light palette).
# Captured before the 10 s carousel rotation so the first poster (players) is on screen.
capture home-ar 8 --es "$P.screen" home --es "$P.locale" ar
capture home-ar-light 8 --es "$P.screen" home --es "$P.locale" ar --es "$P.theme" light
capture live-ar 30 --es "$P.screen" live --es "$P.locale" ar --es "$P.channel" ch17
capture favorites-ar 14 --es "$P.screen" favorites --es "$P.locale" ar
capture search-ar 14 --es "$P.screen" search --es "$P.locale" ar
capture settings-ar 14 --es "$P.screen" settings --es "$P.locale" ar
# English (LTR) in the dark theme.
capture home-en 8 --es "$P.screen" home --es "$P.locale" en
capture live-en 30 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17
# Unreachable source (stream.cloudtv.co DNS points at a private IP): the player shows its
# connecting state with the source host, then ends on a classified error with Retry —
# never a silent black player.
capture live-connecting-en 3 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch1
capture live-error-en 44 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch1
# Entering Live with no explicit channel: dead sources are probed and skipped, so the tab
# lands on a reachable channel instead of a black player.
capture live-auto-en 18 --es "$P.screen" live --es "$P.locale" en
# Fullscreen round trip: with a channel playing on Live (Al Jazeera), open the fullscreen
# player from its real button, close it with Back and capture the embedded player again —
# the video must still be visible, not audio-only.
echo "===== FULLSCREEN RETURN CHECK ====="
adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
adb shell settings put system user_rotation 0 >/dev/null 2>&1
adb shell am force-stop co.cloudtv.app >/dev/null 2>&1
adb shell am start -W -n co.cloudtv.app/co.cloudtv.app.MainActivity --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17 >/dev/null 2>&1
sleep 14
adb shell input tap 835 756
sleep 2
adb shell input keyevent KEYCODE_BACK
sleep 6
adb exec-out screencap -p > "$ROOT/qa/cloudtv-screenshots/live-after-fullscreen-en.png"
if [ ! -s "$ROOT/qa/cloudtv-screenshots/live-after-fullscreen-en.png" ]; then
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
  sleep 2
  adb exec-out screencap -p > "$ROOT/qa/cloudtv-screenshots/live-after-fullscreen-en.png"
fi
echo "CAPTURED live-after-fullscreen-en $(stat -c%s "$ROOT/qa/cloudtv-screenshots/live-after-fullscreen-en.png") bytes"
# Fullscreen player with controls frozen (QA freeze is debug-only).
capture player-controls-en 30 --es "$P.screen" player --es "$P.locale" en --es "$P.channel" ch17
# Clean playback: controls auto-hide after 4s, then only the video remains.
capture player-clean-en 22 --es "$P.screen" player-clean --es "$P.locale" en --es "$P.channel" ch17

echo "===== SCREENSHOT FILES ====="
ls -lh "$ROOT/qa/cloudtv-screenshots/"

echo "===== INSTRUMENTED TESTS (am instrument) ====="
TEST_STATUS=0
if [ -n "$TEST_APK" ]; then
  adb install -r "$TEST_APK" || echo "WARN: test APK install failed"
  INSTR_LOG=/tmp/cloudtv-instrumented.log
  adb shell am instrument -w -r \
    co.cloudtv.app.test/androidx.test.runner.AndroidJUnitRunner > "$INSTR_LOG" 2>&1
  tail -40 "$INSTR_LOG"
  if grep -q "^OK (" "$INSTR_LOG"; then
    echo "Instrumented tests: OK"
  else
    echo "Instrumented tests: FAILED (see log above)"
    TEST_STATUS=1
  fi
else
  echo "WARN: no androidTest APK found; skipping instrumentation"
fi

echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/cloudtv-test-status.txt"

# Crash / ANR scan after every launch, capture and test: this is the automated evidence
# that no scenario left a black screen or crash behind.
{
  echo "== crash buffer (logcat -b crash) =="
  adb logcat -d -b crash 2>/dev/null | tail -30 || true
  echo "== FATAL / ANR lines for the app =="
  adb logcat -d 2>/dev/null | grep -E "FATAL EXCEPTION|ANR in co.cloudtv.app" | tail -20 || true
  echo "== crash scan done =="
} 2>&1 | tee -a "$IDENTITY"
exit "$TEST_STATUS"

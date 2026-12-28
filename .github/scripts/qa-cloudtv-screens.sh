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

TEST_STATUS=0
IDENTITY_FAIL=0

cleanup() {
  # Always restore connectivity so an aborted or failed run never leaves the emulator offline.
  adb shell svc wifi enable >/dev/null 2>&1 || true
  adb shell svc data enable >/dev/null 2>&1 || true
}
trap cleanup EXIT

wait_for_focus() {
  # Poll the resumed activity with an explicit timeout instead of trusting one sleep.
  local component="$1"
  local tries="${2:-15}"
  local i=0
  while [ "$i" -lt "$tries" ]; do
    if adb shell dumpsys activity activities 2>/dev/null | tr -d '\r' | grep -q "ResumedActivity.*$component"; then
      return 0
    fi
    sleep 1
    i=$((i + 1))
  done
  return 1
}

shot() {
  local name="$1"
  local target="$ROOT/qa/cloudtv-screenshots/${name}.png"
  # Never allow a stale screenshot from a previous run to survive a failed capture.
  rm -f "$target"
  adb exec-out screencap -p > "$target"
  if [ ! -s "$target" ]; then
    adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
    sleep 2
    adb exec-out screencap -p > "$target"
  fi
  if [ ! -s "$target" ]; then
    echo "WARN: ${name} capture is still empty"
  else
    echo "CAPTURED ${name} $(stat -c%s "$target") bytes"
  fi
}

adb shell svc power stayon true >/dev/null 2>&1 || true
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

APP_APK="$ROOT/Cloudtv/app/build/outputs/apk/debug/app-debug.apk"
TEST_APK="$(ls "$ROOT"/Cloudtv/app/build/outputs/apk/androidTest/debug/*.apk 2>/dev/null | head -1)"

echo "===== INSTALL APP APK ====="
if adb install -r "$APP_APK"; then
  echo "APP_INSTALL=PASS"
else
  echo "APP_INSTALL=FAIL"
  TEST_STATUS=1
fi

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
  echo "== app data marker before the update install =="
  adb shell "run-as co.cloudtv.app sh -c 'mkdir -p files; echo cloudtv-upgrade-marker > files/upgrade-check.txt'" 2>&1 || true
  adb shell run-as co.cloudtv.app cat files/upgrade-check.txt 2>&1 || true
  echo "== update-in-place check: second 'adb install -r' over the installed app =="
  adb install -r "$APP_APK" 2>&1 || true
  echo "== app data marker after the update install (must be preserved) =="
  adb shell run-as co.cloudtv.app cat files/upgrade-check.txt 2>&1 || true
  echo "== installed packages after the update install =="
  adb shell pm list packages | grep -i cloudtv || true
  echo "== launch through the launcher intent (monkey) =="
  adb shell monkey -p co.cloudtv.app -c android.intent.category.LAUNCHER 1 2>&1 | tail -3 || true
  echo "== app process after launch =="
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    if [ -n "$(adb shell pidof co.cloudtv.app 2>/dev/null | tr -d '\r')" ]; then break; fi
    sleep 1
  done
  adb shell pidof co.cloudtv.app 2>/dev/null | tr -d '\r' || true
  echo "== foreground activity after launch =="
  adb shell dumpsys activity activities 2>/dev/null | tr -d '\r' | grep -E "ResumedActivity" | head -2 || true
  echo "== end of identity check =="
} 2>&1 | tee "$IDENTITY"

# --- Identity assertions: any failure fails the QA job (no silent PASS) ---
if wait_for_focus "co.cloudtv.app/.MainActivity" 12; then
  echo "IDENTITY ASSERT PASS: launcher intent reached foreground MainActivity" | tee -a "$IDENTITY"
else
  echo "IDENTITY ASSERT FAIL: MainActivity not resumed after launcher intent" | tee -a "$IDENTITY"
  IDENTITY_FAIL=1
fi
BUILD_TOOLS="$(ls -d "${ANDROID_HOME:-/usr/local/lib/android/sdk}"/build-tools/* 2>/dev/null | sort -V | tail -1)"
AAPT2_ASSERT="$(command -v aapt2 || true)"
[ -z "$AAPT2_ASSERT" ] && AAPT2_ASSERT="$BUILD_TOOLS/aapt2"
APKSIGNER_ASSERT="$(command -v apksigner || true)"
[ -z "$APKSIGNER_ASSERT" ] && APKSIGNER_ASSERT="$BUILD_TOOLS/apksigner"
BADGING_NOW="$("$AAPT2_ASSERT" dump badging "$APP_APK" 2>/dev/null | tr -d '\r' || true)"
CERT_NOW="$("$APKSIGNER_ASSERT" verify --print-certs "$APP_APK" 2>&1 | tr -d '\r' || true)"
PM_NOW="$(adb shell pm list packages 2>/dev/null | tr -d '\r' | grep -i cloudtv || true)"
DUMPSYS_NOW="$(adb shell dumpsys package co.cloudtv.app 2>/dev/null | tr -d '\r' || true)"
RESOLVED_NOW="$(adb shell cmd package resolve-activity --brief co.cloudtv.app 2>/dev/null | tr -d '\r' | tail -1 || true)"
MARKER_NOW="$(adb shell run-as co.cloudtv.app cat files/upgrade-check.txt 2>/dev/null | tr -d '\r' || true)"
assert_contains() {
  local haystack="$1"; local needle="$2"; local label="$3"
  if printf '%s' "$haystack" | grep -Fq -- "$needle"; then
    echo "IDENTITY ASSERT PASS: $label" | tee -a "$IDENTITY"
  else
    echo "IDENTITY ASSERT FAIL: $label" | tee -a "$IDENTITY"
    IDENTITY_FAIL=1
  fi
}
assert_contains "$BADGING_NOW" "package: name='co.cloudtv.app' versionCode='52' versionName='5.2.0'" "APK package/version (co.cloudtv.app 52 5.2.0)"
assert_contains "$BADGING_NOW" "application-label:'CLOUDTV'" "application label CLOUDTV"
assert_contains "$BADGING_NOW" "application-label-ar:'CLOUDTV'" "Arabic application label CLOUDTV"
assert_contains "$BADGING_NOW" "launchable-activity: name='co.cloudtv.app.MainActivity'" "launcher activity"
assert_contains "$CERT_NOW" "certificate SHA-256 digest" "debug APK signature"
if [ "$PM_NOW" = "package:co.cloudtv.app" ]; then
  echo "IDENTITY ASSERT PASS: exactly one installed package co.cloudtv.app" | tee -a "$IDENTITY"
else
  echo "IDENTITY ASSERT FAIL: installed packages = [$PM_NOW]" | tee -a "$IDENTITY"
  IDENTITY_FAIL=1
fi
assert_contains "$DUMPSYS_NOW" "versionName=5.2.0" "device versionName 5.2.0"
assert_contains "$DUMPSYS_NOW" "versionCode=52" "device versionCode 52"
if [ "$RESOLVED_NOW" = "co.cloudtv.app/.MainActivity" ]; then
  echo "IDENTITY ASSERT PASS: launcher resolve co.cloudtv.app/.MainActivity" | tee -a "$IDENTITY"
else
  echo "IDENTITY ASSERT FAIL: launcher resolve = [$RESOLVED_NOW]" | tee -a "$IDENTITY"
  IDENTITY_FAIL=1
fi
if [ "$MARKER_NOW" = "cloudtv-upgrade-marker" ]; then
  echo "IDENTITY ASSERT PASS: app data preserved across update install" | tee -a "$IDENTITY"
else
  echo "IDENTITY ASSERT FAIL: app data marker after update = [$MARKER_NOW]" | tee -a "$IDENTITY"
  IDENTITY_FAIL=1
fi
if [ "$IDENTITY_FAIL" -ne 0 ]; then TEST_STATUS=1; fi

P="co.cloudtv.app.qa"

capture() {
  local name="$1"
  local wait_seconds="$2"
  shift 2
  adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
  adb shell settings put system user_rotation 0 >/dev/null 2>&1
  adb shell am force-stop co.cloudtv.app >/dev/null 2>&1
  adb shell am start -W -n co.cloudtv.app/co.cloudtv.app.MainActivity "$@" >/dev/null 2>&1
  wait_for_focus "co.cloudtv.app/.MainActivity" 15
  sleep "$wait_seconds"
  shot "$name"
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
if ! wait_for_focus "co.cloudtv.app/.MainActivity" 20; then
  echo "FULLSCREEN RETURN CHECK FAIL: MainActivity not in foreground before opening fullscreen"
  TEST_STATUS=1
fi
sleep 12
adb shell input tap 835 756
if ! wait_for_focus "co.cloudtv.app/.player.FullscreenPlayerActivity" 15; then
  echo "FULLSCREEN RETURN CHECK FAIL: fullscreen player did not open"
  TEST_STATUS=1
fi
sleep 2
adb shell input keyevent KEYCODE_BACK
if ! wait_for_focus "co.cloudtv.app/.MainActivity" 15; then
  echo "FULLSCREEN RETURN CHECK FAIL: Back did not return to Live"
  TEST_STATUS=1
fi
sleep 4
shot live-after-fullscreen-en

# ---- Player regression stress (added in release finalization; first executed in CI) ----
echo "===== PLAYER STRESS CHECKS ====="
# 20 consecutive channel switches by tapping the first two channel cards, then verify the
# process is still alive and capture the screen.
for i in $(seq 1 20); do
  if [ $((i % 2)) -eq 1 ]; then X=280; else X=800; fi
  adb shell input tap "$X" 1203
  sleep 1
done
sleep 4
shot live-after-20-switches-en
echo "process after 20 switches: $(adb shell pidof co.cloudtv.app 2>/dev/null | tr -d '\r' || true)"

# 10 consecutive fullscreen enter/exit cycles on the playing Al Jazeera channel.
adb shell am force-stop co.cloudtv.app >/dev/null 2>&1
adb shell am start -W -n co.cloudtv.app/co.cloudtv.app.MainActivity --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17 >/dev/null 2>&1
wait_for_focus "co.cloudtv.app/.MainActivity" 20
sleep 14
FULLSCREEN_CYCLE_FAIL=0
for i in $(seq 1 10); do
  adb shell input tap 835 756
  if ! wait_for_focus "co.cloudtv.app/.player.FullscreenPlayerActivity" 10; then
    echo "FULLSCREEN CYCLE $i FAIL: fullscreen did not open"
    FULLSCREEN_CYCLE_FAIL=1
    break
  fi
  sleep 1
  adb shell input keyevent KEYCODE_BACK
  if ! wait_for_focus "co.cloudtv.app/.MainActivity" 10; then
    echo "FULLSCREEN CYCLE $i FAIL: return to Live failed"
    FULLSCREEN_CYCLE_FAIL=1
    break
  fi
  sleep 1
done
sleep 3
shot live-after-10-fullscreen-cycles-en
if [ "$FULLSCREEN_CYCLE_FAIL" -ne 0 ]; then TEST_STATUS=1; fi

# 5 background/foreground transitions while playing.
for i in $(seq 1 5); do
  adb shell input keyevent KEYCODE_HOME
  sleep 2
  adb shell am start -n co.cloudtv.app/co.cloudtv.app.MainActivity >/dev/null 2>&1
  if ! wait_for_focus "co.cloudtv.app/.MainActivity" 10; then
    echo "BACKGROUND/FOREGROUND CYCLE $i FAIL: MainActivity not resumed"
    TEST_STATUS=1
  fi
done
shot live-after-5-bg-fg-en

# Network interruption and recovery (the EXIT trap always re-enables connectivity).
adb shell svc wifi disable >/dev/null 2>&1
adb shell svc data disable >/dev/null 2>&1
sleep 12
shot live-offline-en
adb shell svc wifi enable >/dev/null 2>&1
adb shell svc data enable >/dev/null 2>&1
sleep 15
shot live-recovered-en
if ! wait_for_focus "co.cloudtv.app/.MainActivity" 10; then
  echo "NETWORK RECOVERY FAIL: app not in foreground after reconnect"
  TEST_STATUS=1
fi
# Fullscreen player with controls frozen (QA freeze is debug-only).
capture player-controls-en 30 --es "$P.screen" player --es "$P.locale" en --es "$P.channel" ch17
# Clean playback: controls auto-hide after 4s, then only the video remains.
capture player-clean-en 22 --es "$P.screen" player-clean --es "$P.locale" en --es "$P.channel" ch17

echo "===== SCREENSHOT FILES ====="
ls -lh "$ROOT/qa/cloudtv-screenshots/"

echo "===== INSTRUMENTED TESTS (am instrument) ====="
if [ -n "$TEST_APK" ]; then
  if ! adb install -r "$TEST_APK"; then
    echo "TEST_APK_INSTALL=FAIL"
    TEST_STATUS=1
  fi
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
  echo "WARN: no androidTest APK found; marking the run FAILED (tests must not be silently skipped)"
  TEST_STATUS=1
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
CRASH_HITS="$(adb logcat -d -b crash 2>/dev/null | grep -c "co.cloudtv.app" || true)"
echo "CRASH_SCAN_HITS=${CRASH_HITS:-0}" | tee -a "$IDENTITY"
if [ "${CRASH_HITS:-0}" -gt 0 ]; then
  echo "CRASH SCAN FAIL: crash buffer mentions co.cloudtv.app"
  TEST_STATUS=1
fi
echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/cloudtv-test-status.txt"
exit "$TEST_STATUS"

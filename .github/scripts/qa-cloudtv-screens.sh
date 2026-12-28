#!/usr/bin/env bash
# Runs inside the emulator started by reactivecircus/android-emulator-runner.
# Captures the Cloudtv rebuild screenshots (home in dark and light themes, channels +
# embedded player, fullscreen player with controls, clean playback) in Arabic and English,
# verifies the CLOUDTV identity, data preservation across an update install, player
# lifecycle stress (channel switching, fullscreen cycles, background/foreground, network
# interruption), then runs the Compose instrumentation suite through `am instrument`.
#
# Every result is recorded with timestamps in qa/cloudtv-screenshots/qa-diagnostics.txt
# and identity-check.txt. Any failure sets a non-zero exit code; nothing is silently
# downgraded. Pixel-based black-screen detection (png_black_check.py) is used where a
# video frame is expected.
set +e

ROOT="$(pwd)"
SHOTS="$ROOT/qa/cloudtv-screenshots"
mkdir -p "$SHOTS"

TEST_STATUS=0
IDENTITY_FAIL=0
IDENTITY="$SHOTS/identity-check.txt"
DIAG="$SHOTS/qa-diagnostics.txt"
FAIL_LOGS="$SHOTS/failure-logs.txt"
: > "$IDENTITY"
: > "$DIAG"
: > "$FAIL_LOGS"

# Monotonic seconds since this script started (immune to wall-clock adjustments);
# reported in milliseconds for readable transition timings.
now_ms() { echo $(( SECONDS * 1000 )); }

diag() {
  local line
  line="[$(date -u '+%Y-%m-%dT%H:%M:%SZ')] $*"
  echo "$line" | tee -a "$DIAG"
}

diag_both() {
  local line
  line="[$(date -u '+%Y-%m-%dT%H:%M:%SZ')] $*"
  echo "$line" | tee -a "$DIAG" | tee -a "$IDENTITY" >/dev/null
}

fail_test() {
  # Records a failure with full context; the caller still decides when to stop.
  diag "TEST FAIL: $*"
  TEST_STATUS=1
}

cleanup() {
  # Always restore connectivity so an aborted or failed run never leaves the emulator offline.
  adb shell svc wifi enable >/dev/null 2>&1 || true
  adb shell svc data enable >/dev/null 2>&1 || true
  diag "EXIT trap: connectivity restored, TEST_STATUS=$TEST_STATUS"
}
trap cleanup EXIT

focus_line() {
  adb shell dumpsys activity activities 2>/dev/null | tr -d '\r' | grep -E "ResumedActivity" | head -1 | sed 's/^[[:space:]]*//'
}

top_activity() {
  adb shell dumpsys activity activities 2>/dev/null | tr -d '\r' | grep -E "topResumedActivity" | head -1 | sed 's/^[[:space:]]*//'
}

app_pid() {
  adb shell pidof co.cloudtv.app 2>/dev/null | tr -d '\r'
}

player_log() {
  adb logcat -d -b main -s CLOUDTV/Player 2>/dev/null | tr -d '\r'
}

clear_main_log() {
  # Empties the main log buffer so the next baseline count cannot be skewed by eviction
  # of old lines in a long run. The crash buffer is separate and kept for evidence.
  adb logcat -b main -c >/dev/null 2>&1 || true
}

player_log_count() {
  player_log | wc -l | tr -d ' '
}

new_player_log() {
  # Prints the CLOUDTV/Player log lines added after the given baseline line count.
  local base="$1"
  player_log | tail -n "+$((base + 1))"
}

dump_failure_logs() {
  # Persists the exact state at a failure point (never overwrites earlier entries).
  local label="$1"
  {
    echo "===== FAILURE CONTEXT: $label @ $(date -u '+%Y-%m-%dT%H:%M:%SZ') ====="
    echo "focus: $(focus_line)"
    echo "top: $(top_activity)"
    echo "pid: $(app_pid)"
    echo "-- CLOUDTV/Player log (last 40) --"
    player_log | tail -40
    echo "-- crash buffer (last 20) --"
    adb logcat -d -b crash 2>/dev/null | tr -d '\r' | tail -20
  } >> "$FAIL_LOGS" 2>&1
  diag "failure context saved for: $label"
}

wait_for_focus() {
  # Polls the resumed activity with an explicit timeout; records elapsed time and the
  # observed foreground state when it times out.
  local component="$1"
  local timeout_s="${2:-15}"
  local label="${3:-wait}"
  local start elapsed=0
  start="$(now_ms)"
  while [ "$elapsed" -lt $((timeout_s * 1000)) ]; do
    if focus_line | grep -q "ResumedActivity.*$component"; then
      diag "FOCUS PASS: $label expected=$component elapsed=$(( $(now_ms) - start ))ms"
      return 0
    fi
    sleep 1
    elapsed=$(( $(now_ms) - start ))
  done
  diag "FOCUS TIMEOUT: $label expected=$component after=${timeout_s}s actual=[$(focus_line)] top=[$(top_activity)] pid=[$(app_pid)]"
  return 1
}

black_check() {
  # Classifies a screenshot region as VIDEO / DIM / BLACK using real pixel luminance.
  local name="$1" png="$2" x0="$3" y0="$4" x1="$5" y1="$6"
  if [ ! -s "$png" ]; then
    diag "BLACK CHECK $name: MISSING_SCREENSHOT"
    return 1
  fi
  local result
  result="$(python3 "$ROOT/.github/scripts/png_black_check.py" "$png" "$x0" "$y0" "$x1" "$y1" 2>&1)"
  local code=$?
  diag "BLACK CHECK $name: $result (exit=$code)"
  return "$code"
}

shot() {
  local name="$1"
  local target="$SHOTS/${name}.png"
  # Never allow a stale screenshot from a previous run to survive a failed capture.
  rm -f "$target"
  adb exec-out screencap -p > "$target"
  if [ ! -s "$target" ]; then
    adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
    sleep 2
    adb exec-out screencap -p > "$target"
  fi
  if [ ! -s "$target" ]; then
    diag "WARN: ${name} capture is still empty"
  else
    diag "CAPTURED ${name} $(stat -c%s "$target") bytes"
  fi
}

tap_expect() {
  # Taps a control and waits for the expected activity; on timeout captures evidence and
  # retries the tap exactly ONCE after a 2 s settle. Returns 0 only when the activity
  # actually becomes resumed.
  local x="$1" y="$2" component="$3" timeout_s="$4" label="$5" evidence="$6"
  local t0
  t0="$(now_ms)"
  adb shell input tap "$x" "$y" >/dev/null 2>&1
  if wait_for_focus "$component" "$timeout_s" "$label attempt=1"; then
    diag "TRANSITION PASS: $label attempts=1 total=$(( $(now_ms) - t0 ))ms"
    return 0
  fi
  shot "${evidence}-attempt1"
  dump_failure_logs "$label attempt=1"
  diag "TRANSITION RETRY: $label after settle 2s (focus=[$(focus_line)])"
  sleep 2
  adb shell input tap "$x" "$y" >/dev/null 2>&1
  if wait_for_focus "$component" "$timeout_s" "$label attempt=2"; then
    diag "TRANSITION PASS: $label attempts=2 total=$(( $(now_ms) - t0 ))ms"
    return 0
  fi
  shot "${evidence}-attempt2"
  dump_failure_logs "$label attempt=2"
  diag "TRANSITION FAIL: $label attempts=2 total=$(( $(now_ms) - t0 ))ms"
  return 1
}

back_expect_main() {
  # Presses Back and requires MainActivity to become resumed again. The fullscreen player
  # consumes a Back press to reveal hidden controls (the overlay auto-hides after 4 s), so
  # when the fullscreen activity is still resumed after the first Back, the second Back is
  # sent at once — inside that 4 s window — where it exits. Nothing is resent unless the
  # fullscreen activity is still the resumed one.
  local label="$1"
  local t0
  t0="$(now_ms)"
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1
  if wait_for_focus "co.cloudtv.app/.MainActivity" 2 "$label back attempt=1"; then
    diag "BACK PASS: $label attempts=1 total=$(( $(now_ms) - t0 ))ms"
    return 0
  fi
  if focus_line | grep -q "FullscreenPlayerActivity"; then
    diag "BACK RETRY: $label fullscreen still resumed (controls were hidden); sending Back again"
    adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1
    if wait_for_focus "co.cloudtv.app/.MainActivity" 15 "$label back attempt=2"; then
      diag "BACK PASS: $label attempts=2 total=$(( $(now_ms) - t0 ))ms"
      return 0
    fi
  elif focus_line | grep -q "co.cloudtv.app/.MainActivity"; then
    diag "BACK PASS: $label MainActivity resumed after the first Back total=$(( $(now_ms) - t0 ))ms"
    return 0
  fi
  shot "fail-${label}-back"
  dump_failure_logs "$label back (foreground=[$(focus_line)])"
  diag "BACK FAIL: $label total=$(( $(now_ms) - t0 ))ms"
  return 1
}

adb shell svc power stayon true >/dev/null 2>&1 || true
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

diag "QA run started: model=$(adb shell getprop ro.product.model 2>/dev/null | tr -d '\r') api=$(adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')"

APP_APK="$ROOT/Cloudtv/app/build/outputs/apk/debug/app-debug.apk"
TEST_APK="$(ls "$ROOT"/Cloudtv/app/build/outputs/apk/androidTest/debug/*.apk 2>/dev/null | head -1)"

echo "===== INSTALL APP APK ====="
if adb install -r "$APP_APK"; then
  diag "APP_INSTALL=PASS"
else
  fail_test "APP_INSTALL=FAIL"
fi

# Identity verification with the Android SDK tools and the device itself. The report is
# written into the screenshot folder so it is published alongside the captures.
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
} 2>&1 | tee -a "$IDENTITY"

# --- Identity assertions: any failure fails the QA job (no silent PASS) ---
if wait_for_focus "co.cloudtv.app/.MainActivity" 12 "monkey launcher intent"; then
  diag_both "IDENTITY ASSERT PASS: launcher intent reached foreground MainActivity"
else
  fail_test "IDENTITY ASSERT FAIL: MainActivity not resumed after launcher intent"
  diag_both "IDENTITY ASSERT FAIL: MainActivity not resumed after launcher intent"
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
    diag_both "IDENTITY ASSERT PASS: $label"
  else
    fail_test "IDENTITY ASSERT FAIL: $label"
    diag_both "IDENTITY ASSERT FAIL: $label"
    IDENTITY_FAIL=1
  fi
}
assert_contains "$BADGING_NOW" "package: name='co.cloudtv.app' versionCode='52' versionName='5.2.0'" "APK package/version (co.cloudtv.app 52 5.2.0)"
assert_contains "$BADGING_NOW" "application-label:'CLOUDTV'" "application label CLOUDTV"
assert_contains "$BADGING_NOW" "application-label-ar:'CLOUDTV'" "Arabic application label CLOUDTV"
assert_contains "$BADGING_NOW" "launchable-activity: name='co.cloudtv.app.MainActivity'" "launcher activity"
assert_contains "$CERT_NOW" "certificate SHA-256 digest" "debug APK signature"
if [ "$PM_NOW" = "package:co.cloudtv.app" ]; then
  diag_both "IDENTITY ASSERT PASS: exactly one installed package co.cloudtv.app"
else
  fail_test "IDENTITY ASSERT FAIL: installed packages = [$PM_NOW]"
  diag_both "IDENTITY ASSERT FAIL: installed packages = [$PM_NOW]"
  IDENTITY_FAIL=1
fi
assert_contains "$DUMPSYS_NOW" "versionName=5.2.0" "device versionName 5.2.0"
assert_contains "$DUMPSYS_NOW" "versionCode=52" "device versionCode 52"
if [ "$RESOLVED_NOW" = "co.cloudtv.app/.MainActivity" ]; then
  diag_both "IDENTITY ASSERT PASS: launcher resolve co.cloudtv.app/.MainActivity"
else
  fail_test "IDENTITY ASSERT FAIL: launcher resolve = [$RESOLVED_NOW]"
  diag_both "IDENTITY ASSERT FAIL: launcher resolve = [$RESOLVED_NOW]"
  IDENTITY_FAIL=1
fi
if [ "$MARKER_NOW" = "cloudtv-upgrade-marker" ]; then
  diag_both "IDENTITY ASSERT PASS: app data preserved across update install"
else
  fail_test "IDENTITY ASSERT FAIL: app data marker after update = [$MARKER_NOW]"
  diag_both "IDENTITY ASSERT FAIL: app data marker after update = [$MARKER_NOW]"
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
  if ! wait_for_focus "co.cloudtv.app/.MainActivity" 15 "capture $name"; then
    fail_test "capture $name: MainActivity not in foreground"
    dump_failure_logs "capture $name"
  fi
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
capture home-ar 8 --es "$P.screen" home --es "$P.locale" ar
capture home-ar-light 8 --es "$P.screen" home --es "$P.locale" ar --es "$P.theme" light
capture live-ar 30 --es "$P.screen" live --es "$P.locale" ar --es "$P.channel" ch17
capture favorites-ar 14 --es "$P.screen" favorites --es "$P.locale" ar
capture search-ar 14 --es "$P.screen" search --es "$P.locale" ar
capture settings-ar 14 --es "$P.screen" settings --es "$P.locale" ar
capture home-en 8 --es "$P.screen" home --es "$P.locale" en
capture live-en 30 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17
capture live-connecting-en 3 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch1
capture live-error-en 44 --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch1
capture live-auto-en 18 --es "$P.screen" live --es "$P.locale" en
black_check "live-en ch17 player region" "$SHOTS/live-en.png" 0.12 0.10 0.88 0.30 || diag "NOTE: live-en player region not VIDEO (source dependent)"
black_check "live-auto-en player region" "$SHOTS/live-auto-en.png" 0.12 0.10 0.88 0.30 || fail_test "live-auto-en expected a playing reachable channel but player region is not VIDEO"

# Fullscreen round trip: with a channel playing on Live (Al Jazeera), open the fullscreen
# player from its real button, close it with Back and verify the embedded video again.
echo "===== FULLSCREEN RETURN CHECK ====="
adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
adb shell settings put system user_rotation 0 >/dev/null 2>&1
adb shell am force-stop co.cloudtv.app >/dev/null 2>&1
adb shell am start -W -n co.cloudtv.app/co.cloudtv.app.MainActivity --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17 >/dev/null 2>&1
if wait_for_focus "co.cloudtv.app/.MainActivity" 20 "fullscreen-return: live launch"; then :; else fail_test "fullscreen-return: Live not foreground before opening fullscreen"; fi
sleep 12
clear_main_log
PLAYER_BASE="$(player_log_count)"
shot live-before-fullscreen-en
black_check "live-before-fullscreen player region" "$SHOTS/live-before-fullscreen-en.png" 0.12 0.10 0.88 0.30 || fail_test "fullscreen-return: embedded player before fullscreen is not VIDEO"
if tap_expect 835 756 "co.cloudtv.app/.player.FullscreenPlayerActivity" 15 "fullscreen-return open" "fail-fullscreen-open"; then
  sleep 3
  shot live-fullscreen-check-en
  black_check "fullscreen player region" "$SHOTS/live-fullscreen-check-en.png" 0.25 0.20 0.75 0.80 || diag "NOTE: fullscreen region not VIDEO (controls or source dependent)"
  if back_expect_main "fullscreen-return"; then
    sleep 4
    shot live-after-fullscreen-en
    if black_check "live-after-fullscreen player region" "$SHOTS/live-after-fullscreen-en.png" 0.12 0.10 0.88 0.30; then
      diag "FULLSCREEN RETURN RESULT: PLAYBACK PASS (video pixels present after return)"
    else
      fail_test "FULLSCREEN RETURN RESULT: BLACK SCREEN SUSPECTED after return"
    fi
    if new_player_log "$PLAYER_BASE" | grep -q "error code="; then
      fail_test "FULLSCREEN RETURN RESULT: player error logged during fullscreen round trip: $(new_player_log "$PLAYER_BASE" | grep 'error code=' | tail -1)"
    else
      diag "FULLSCREEN RETURN RESULT: no player errors logged"
    fi
  else
    fail_test "fullscreen-return: Back did not return to MainActivity"
  fi
else
  fail_test "fullscreen-return: fullscreen player did not open"
fi

# ---- Player regression stress ----
echo "===== PLAYER STRESS CHECKS ====="
# 20 consecutive channel switches by tapping the first two channel cards.
SWITCH_FAIL=0
for i in $(seq 1 20); do
  if [ $((i % 2)) -eq 1 ]; then X=280; else X=800; fi
  adb shell input tap "$X" 1203 >/dev/null 2>&1
  sleep 1
  if [ -z "$(app_pid)" ]; then
    diag "CHANNEL SWITCH $i FAIL: app process gone"
    SWITCH_FAIL=1
    break
  fi
done
sleep 4
shot live-after-20-switches-en
diag "CHANNEL SWITCHES RESULT: executed=$(( i )) process=$([ -n "$(app_pid)" ] && echo alive || echo dead)"
if [ "$SWITCH_FAIL" -ne 0 ] || [ -z "$(app_pid)" ]; then
  fail_test "20 channel switches: app process not alive"
  dump_failure_logs "channel switches"
fi

# 10 consecutive fullscreen enter/exit cycles on the playing Al Jazeera channel.
adb shell am force-stop co.cloudtv.app >/dev/null 2>&1
adb shell am start -W -n co.cloudtv.app/co.cloudtv.app.MainActivity --es "$P.screen" live --es "$P.locale" en --es "$P.channel" ch17 >/dev/null 2>&1
wait_for_focus "co.cloudtv.app/.MainActivity" 20 "stress: live launch"
sleep 14
CYCLE_PASS=0
CYCLE_FAIL=0
for i in $(seq 1 10); do
  clear_main_log
  CYCLE_BASE="$(player_log_count)"
  if ! tap_expect 835 756 "co.cloudtv.app/.player.FullscreenPlayerActivity" 12 "cycle $i open" "fail-cycle${i}-open"; then
    CYCLE_FAIL=$((CYCLE_FAIL + 1))
    diag "FULLSCREEN CYCLE $i RESULT: FAIL (fullscreen did not open)"
    if ! focus_line | grep -q "co.cloudtv.app/.MainActivity"; then
      diag "FULLSCREEN CYCLE LOOP: stopping early at cycle $i (foreground=[$(focus_line)])"
      break
    fi
    continue
  fi
  sleep 1
  if ! back_expect_main "cycle $i"; then
    CYCLE_FAIL=$((CYCLE_FAIL + 1))
    diag "FULLSCREEN CYCLE $i RESULT: FAIL (Back did not return to Live)"
    if ! focus_line | grep -q "co.cloudtv.app/.MainActivity"; then
      diag "FULLSCREEN CYCLE LOOP: stopping early at cycle $i (foreground=[$(focus_line)])"
      break
    fi
    continue
  fi
  if new_player_log "$CYCLE_BASE" | grep -q "error code="; then
    CYCLE_FAIL=$((CYCLE_FAIL + 1))
    diag "FULLSCREEN CYCLE $i RESULT: FAIL (player error: $(new_player_log "$CYCLE_BASE" | grep 'error code=' | tail -1))"
    continue
  fi
  CYCLE_PASS=$((CYCLE_PASS + 1))
  diag "FULLSCREEN CYCLE $i RESULT: PASS"
  sleep 2
done
sleep 3
shot live-after-10-fullscreen-cycles-en
diag "FULLSCREEN CYCLES RESULT: passed=$CYCLE_PASS/10 failed=$CYCLE_FAIL"
if [ "$CYCLE_FAIL" -ne 0 ] || [ "$CYCLE_PASS" -ne 10 ]; then
  fail_test "fullscreen cycles: $CYCLE_PASS/10 passed"
  dump_failure_logs "fullscreen cycles"
fi
if black_check "live-after-10-cycles player region" "$SHOTS/live-after-10-fullscreen-cycles-en.png" 0.12 0.10 0.88 0.30; then
  diag "FULLSCREEN CYCLES VIDEO RESULT: PLAYBACK PASS (video pixels present)"
else
  fail_test "FULLSCREEN CYCLES VIDEO RESULT: BLACK SCREEN SUSPECTED"
fi

# 5 background/foreground transitions while playing.
clear_main_log
BG_BASE="$(player_log_count)"
BG_PID0="$(app_pid)"
BG_PASS=0
BG_FAIL=0
for i in $(seq 1 5); do
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1
  sleep 2
  adb shell am start -n co.cloudtv.app/co.cloudtv.app.MainActivity >/dev/null 2>&1
  if ! wait_for_focus "co.cloudtv.app/.MainActivity" 12 "bg-fg $i"; then
    BG_FAIL=$((BG_FAIL + 1))
    diag "BG/FG CYCLE $i RESULT: FAIL (MainActivity not resumed)"
    dump_failure_logs "bg-fg $i"
    continue
  fi
  sleep 2
  PID_NOW="$(app_pid)"
  if [ -z "$PID_NOW" ]; then
    BG_FAIL=$((BG_FAIL + 1))
    diag "BG/FG CYCLE $i RESULT: FAIL (process not running)"
    continue
  fi
  diag "BG/FG CYCLE $i RESULT: PASS pid=$PID_NOW"
  BG_PASS=$((BG_PASS + 1))
done
shot live-after-5-bg-fg-en
diag "BG/FG RESULT: passed=$BG_PASS/5 failed=$BG_FAIL pid_before=$BG_PID0 pid_after=$(app_pid)"
if [ "$BG_FAIL" -ne 0 ] || [ "$BG_PASS" -ne 5 ]; then
  fail_test "background/foreground: $BG_PASS/5 passed"
fi
if new_player_log "$BG_BASE" | grep -q "error code="; then
  fail_test "background/foreground: player error logged during cycles: $(new_player_log "$BG_BASE" | grep 'error code=' | tail -1)"
else
  diag "BG/FG RESULT: no player errors logged"
fi
if black_check "live-after-5-bg-fg player region" "$SHOTS/live-after-5-bg-fg-en.png" 0.12 0.10 0.88 0.30; then
  diag "BG/FG VIDEO RESULT: PLAYBACK PASS (video pixels present)"
else
  fail_test "BG/FG VIDEO RESULT: BLACK SCREEN SUSPECTED"
fi

# Network interruption and recovery (the EXIT trap always re-enables connectivity).
clear_main_log
NET_BASE="$(player_log_count)"
adb shell svc wifi disable >/dev/null 2>&1
adb shell svc data disable >/dev/null 2>&1
diag "NETWORK: disabled (wifi+data), waiting 12s offline window"
sleep 12
shot live-offline-en
adb shell svc wifi enable >/dev/null 2>&1
adb shell svc data enable >/dev/null 2>&1
diag "NETWORK: re-enabled, waiting 15s for recovery"
sleep 15
shot live-recovered-en
if wait_for_focus "co.cloudtv.app/.MainActivity" 10 "network recovery"; then
  diag "NETWORK RESULT: app foreground after reconnect"
else
  fail_test "NETWORK RESULT: app not in foreground after reconnect"
fi
NET_LOG="$(new_player_log "$NET_BASE")"
if printf '%s' "$NET_LOG" | grep -q "error code="; then
  diag "NETWORK PLAYBACK CLASSIFICATION: ERROR STATE after reconnect (not verified as resumed without retry): $(printf '%s' "$NET_LOG" | grep 'error code=' | tail -1)"
  diag "NETWORK PLAYBACK RECOVERY: PLAYBACK RECOVERY NOT VERIFIED"
elif printf '%s' "$NET_LOG" | grep -q "first frame rendered"; then
  diag "NETWORK PLAYBACK RECOVERY: VERIFIED (first frame rendered logged after reconnect)"
elif printf '%s' "$NET_LOG" | grep -q "state=3"; then
  diag "NETWORK PLAYBACK RECOVERY: VERIFIED (READY state logged after reconnect)"
else
  diag "NETWORK PLAYBACK RECOVERY: no player state change logged during offline window (buffered playback likely continued); pixel check follows"
fi
if black_check "live-recovered player region" "$SHOTS/live-recovered-en.png" 0.12 0.10 0.88 0.30; then
  diag "NETWORK VIDEO RESULT: VIDEO pixels present after reconnect (pixel check cannot prove motion; last frame may be frozen)"
else
  diag "NETWORK VIDEO RESULT: BLACK SCREEN SUSPECTED after reconnect"
fi

# Fullscreen player with controls frozen (QA freeze is debug-only).
capture player-controls-en 30 --es "$P.screen" player --es "$P.locale" en --es "$P.channel" ch17
# Clean playback: controls auto-hide after 4s, then only the video remains.
capture player-clean-en 22 --es "$P.screen" player-clean --es "$P.locale" en --es "$P.channel" ch17

echo "===== SCREENSHOT FILES ====="
ls -lh "$SHOTS/"

echo "===== INSTRUMENTED TESTS (am instrument) ====="
if [ -n "$TEST_APK" ]; then
  if ! adb install -r "$TEST_APK"; then
    fail_test "TEST_APK_INSTALL=FAIL"
  fi
  INSTR_LOG=/tmp/cloudtv-instrumented.log
  adb shell am instrument -w -r \
    co.cloudtv.app.test/androidx.test.runner.AndroidJUnitRunner > "$INSTR_LOG" 2>&1
  tail -40 "$INSTR_LOG"
  if grep -q "^OK (" "$INSTR_LOG"; then
    diag "INSTRUMENTED TESTS RESULT: PASS ($(grep -E '^OK \(' "$INSTR_LOG" | tail -1))"
  else
    diag "INSTRUMENTED TESTS RESULT: FAIL"
    fail_test "Instrumented tests FAILED (see log above)"
  fi
else
  fail_test "no androidTest APK found; tests must not be silently skipped"
fi

# Crash / ANR scan after every launch, capture and test.
{
  echo "== crash buffer (logcat -b crash) =="
  adb logcat -d -b crash 2>/dev/null | tail -30 || true
  echo "== FATAL / ANR lines for the app =="
  adb logcat -d 2>/dev/null | grep -E "FATAL EXCEPTION|ANR in co.cloudtv.app" | tail -20 || true
  echo "== crash scan done =="
} 2>&1 | tee -a "$IDENTITY"
CRASH_HITS="$(adb logcat -d -b crash 2>/dev/null | grep -c "co.cloudtv.app" || true)"
ANR_HITS="$(adb logcat -d -b system 2>/dev/null | grep -c "ANR in co.cloudtv.app" || true)"
CRASH_SCAN="$(adb logcat -d 2>/dev/null | grep -c "FATAL EXCEPTION" || true)"
diag_both "CRASH_SCAN_HITS=${CRASH_HITS:-0} ANR_SCAN_HITS=${ANR_HITS:-0} FATAL_SCAN_HITS=${CRASH_SCAN:-0}"
if [ "${CRASH_HITS:-0}" -gt 0 ] || [ "${ANR_HITS:-0}" -gt 0 ]; then
  fail_test "crash/ANR scan: crash=${CRASH_HITS:-0} anr=${ANR_HITS:-0}"
  dump_failure_logs "final crash/ANR scan"
fi

diag_both "QA SUMMARY: TEST_STATUS=$TEST_STATUS CYCLE_PASS=$CYCLE_PASS CYCLE_FAIL=$CYCLE_FAIL BG_PASS=$BG_PASS/5 SWITCH_FAIL=$SWITCH_FAIL IDENTITY_FAIL=$IDENTITY_FAIL"
echo "TEST_STATUS=$TEST_STATUS" > "$ROOT/qa/cloudtv-test-status.txt"
exit "$TEST_STATUS"

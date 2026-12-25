#!/usr/bin/env bash
# Verifies the live CLOUDTV CMS contract without writing to the production database.
# Only read-only endpoints are exercised; push-register is probed with a CORS OPTIONS request
# (the POST body contract is covered by the CloudTvApiTest unit test).
set -uo pipefail

BASE="${CLOUDTV_API_BASE_URL:-https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/}"
KEY="${CLOUDTV_PUBLISHABLE_KEY:-sb_publishable_nwuH7oRgN__lqTNehBeiZQ_3ZuF2atT}"
BASE="${BASE%/}"
OUT="${1:-cloudtv-api-verification.txt}"
mkdir -p "$(dirname "$OUT")"
: > "$OUT"
FAIL=0

log() {
  echo "$*" | tee -a "$OUT"
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    echo "$*" >> "$GITHUB_STEP_SUMMARY"
  fi
}

fetch() {
  local method="$1" path="$2"
  local tmp code
  tmp="$(mktemp)"
  if [ "$method" = "GET" ]; then
    code="$(curl -sS -m 25 -o "$tmp" -w '%{http_code}' \
      -H "apikey: $KEY" -H 'Accept: application/json' "$BASE$path" 2>/dev/null || echo 000)"
  elif [ "$method" = "OPTIONS" ]; then
    code="$(curl -sS -m 25 -o "$tmp" -w '%{http_code}' -X OPTIONS \
      -H "apikey: $KEY" -H 'Accept: application/json' \
      -H 'Access-Control-Request-Method: POST' \
      -H 'Access-Control-Request-Headers: apikey,content-type' \
      -H 'Origin: https://co.cloudtv.app' "$BASE$path" 2>/dev/null || echo 000)"
  else
    code="$(curl -sS -m 25 -o "$tmp" -w '%{http_code}' -X "$method" \
      -H "apikey: $KEY" -H 'Accept: application/json' "$BASE$path" 2>/dev/null || echo 000)"
  fi
  echo "$code|$tmp"
}

CHANNELS_RESULT="$(fetch GET "/functions/v1/channels")"
CHANNELS_CODE="${CHANNELS_RESULT%%|*}"
CHANNELS_FILE="${CHANNELS_RESULT#*|}"
log "channels GET /functions/v1/channels -> HTTP $CHANNELS_CODE"
if [ "$CHANNELS_CODE" = "200" ]; then
  SUMMARY="$(python3 - "$CHANNELS_FILE" <<'PY'
import json, sys
try:
    data = json.load(open(sys.argv[1]))
    channels = [c for c in data.get("channels", []) if c.get("is_active", True)]
    categories = {}
    playable = 0
    for c in channels:
        name = (c.get("category") or "General").strip() or "General"
        categories[name] = categories.get(name, 0) + 1
        if (c.get("stream_url") or "").strip():
            playable += 1
    print(f"channels_ok active_channels={len(channels)} playable={playable} categories={categories}")
except Exception as exc:
    print(f"channels_invalid {exc}")
    sys.exit(3)
PY
)"
  if [ $? -ne 0 ]; then
    log "FAIL: channels JSON did not match the CLOUDTV contract: $SUMMARY"
    FAIL=1
  else
    log "$SUMMARY"
  fi
else
  log "FAIL: channels endpoint expected HTTP 200 but got $CHANNELS_CODE"
  FAIL=1
fi

HERO_RESULT="$(fetch GET "/functions/v1/hero")"
HERO_CODE="${HERO_RESULT%%|*}"
HERO_FILE="${HERO_RESULT#*|}"
log "hero GET /functions/v1/hero -> HTTP $HERO_CODE"
if [ "$HERO_CODE" = "200" ]; then
  HERO_SUMMARY="$(python3 - "$HERO_FILE" <<'PY'
import json, sys
try:
    data = json.load(open(sys.argv[1]))
    slides = [s for s in data.get("slides", []) if s.get("is_active", True)]
    print(f"hero_ok active_slides={len(slides)}")
except Exception as exc:
    print(f"hero_invalid {exc}")
    sys.exit(3)
PY
)"
  if [ $? -ne 0 ]; then
    log "FAIL: hero JSON did not match the CLOUDTV contract: $HERO_SUMMARY"
    FAIL=1
  else
    log "$HERO_SUMMARY"
  fi
else
  log "FAIL: hero endpoint expected HTTP 200 but got $HERO_CODE"
  FAIL=1
fi

SETTINGS_RESULT="$(fetch GET "/rest/v1/site_settings?select=setting_key,setting_value")"
SETTINGS_CODE="${SETTINGS_RESULT%%|*}"
SETTINGS_FILE="${SETTINGS_RESULT#*|}"
log "site_settings GET /rest/v1/site_settings -> HTTP $SETTINGS_CODE"
if [ "$SETTINGS_CODE" = "200" ]; then
  SETTINGS_SUMMARY="$(python3 - "$SETTINGS_FILE" <<'PY'
import json, sys
try:
    data = json.load(open(sys.argv[1]))
    keys = [row.get("setting_key") for row in data if isinstance(row, dict)]
    print(f"site_settings_ok rows={len(keys)} keys={keys}")
except Exception as exc:
    print(f"site_settings_invalid {exc}")
    sys.exit(3)
PY
)"
  if [ $? -ne 0 ]; then
    log "FAIL: site_settings JSON did not match the CLOUDTV contract: $SETTINGS_SUMMARY"
    FAIL=1
  else
    log "$SETTINGS_SUMMARY"
  fi
else
  log "FAIL: site_settings endpoint expected HTTP 200 but got $SETTINGS_CODE"
  FAIL=1
fi

# Legacy routes: recorded for the report; the app does not call them.
SETTINGS_PROBE="$(fetch GET "/functions/v1/settings")"
log "settings_probe GET /functions/v1/settings -> HTTP ${SETTINGS_PROBE%%|*}"
STATUS_PROBE="$(fetch GET "/functions/v1/status")"
log "status_probe GET /functions/v1/status -> HTTP ${STATUS_PROBE%%|*}"
PUSH_PROBE="$(fetch OPTIONS "/functions/v1/push-register")"
log "push_register_probe OPTIONS /functions/v1/push-register -> HTTP ${PUSH_PROBE%%|*}"

if [ "$FAIL" -ne 0 ]; then
  log "CLOUDTV API verification FAILED"
  exit 1
fi
log "CLOUDTV API verification PASSED"

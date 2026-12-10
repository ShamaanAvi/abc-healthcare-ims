#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : revocation-check.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Full-stack check that disabling an account also stops the
#               tokens it already holds. Creates a disposable patient and a
#               disposable radiologist, logs both in, deletes them as admin,
#               then replays the old tokens through the gateway and (when
#               published) directly against the services. Active users must
#               keep working. Needs only bash, curl, grep and sed.
#  Design ref : Remediation R02, ADR-P2, ADR-P6
#  Traces to  : FR2, FR3, FR4, NFR1
# ============================================================================
#
# Usage (repository root, stack running):
#   ./scripts/revocation-check.sh
#   API=http://host:8080 DIRECT=0 ./scripts/revocation-check.sh   # gateway only
#
# DIRECT=1 (default) also calls patient-service (8082) and imaging-service
# (8084) directly, bypassing the gateway; a port that is not published is
# reported as "skipped", not as a failure.
set -uo pipefail

API="${API:-http://localhost:8080}"
DIRECT="${DIRECT:-1}"
PATIENT_DIRECT="${PATIENT_DIRECT:-http://localhost:8082}"
IMAGING_DIRECT="${IMAGING_DIRECT:-http://localhost:8084}"
# Revocation bound we test against (ADR-P6: normally immediate). The check
# polls for up to this many seconds before calling a replay a failure.
BOUND_SECONDS="${BOUND_SECONDS:-2}"

failures=0
pass() { printf '  PASS  %s\n' "$1"; }
fail() { printf '  FAIL  %s\n' "$1"; failures=$((failures + 1)); }
skip() { printf '  SKIP  %s\n' "$1"; }
die()  { printf 'REVOCATION CHECK ABORTED: %s\n' "$1" >&2; exit 2; }

json_field() {
  printf '%s' "$1" | grep -o "\"$2\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/\"$2\":\"\{0,1\}//" || true
}

# status METHOD URL [TOKEN] [JSON]  -> prints the HTTP status, 000 if unreachable
status() {
  local args=(-s -o /dev/null -w '%{http_code}' -X "$1" "$2")
  [ -n "${3:-}" ] && args+=(-H "Authorization: Bearer $3")
  [ -n "${4:-}" ] && args+=(-H "Content-Type: application/json" --data "$4")
  curl "${args[@]}" 2>/dev/null || true
}

# body METHOD URL [TOKEN] [JSON] -> prints the response body
body() {
  local args=(-s -X "$1" "$2")
  [ -n "${3:-}" ] && args+=(-H "Authorization: Bearer $3")
  [ -n "${4:-}" ] && args+=(-H "Content-Type: application/json" --data "$4")
  curl "${args[@]}" 2>/dev/null || true
}

login() {
  json_field "$(body POST "$API/api/auth/login" "" "{\"username\":\"$1\",\"password\":\"$2\"}")" token
}

# expect LABEL EXPECTED METHOD URL TOKEN: retries until EXPECTED or the bound passes
expect() {
  local label="$1" expected="$2" method="$3" url="$4" token="$5" got deadline
  deadline=$(( $(date +%s) + BOUND_SECONDS ))
  while :; do
    got=$(status "$method" "$url" "$token")
    [ "$got" = "$expected" ] && { pass "$label -> $got"; return; }
    [ "$(date +%s)" -ge "$deadline" ] && break
    sleep 0.5
  done
  fail "$label -> expected $expected, got $got"
}

# expect_direct: like expect, but skips when the port is not reachable
expect_direct() {
  [ "$DIRECT" = "1" ] || { skip "$1 (DIRECT=0)"; return; }
  if [ "$(status GET "$4" "")" = "000" ]; then skip "$1 (port not published)"; return; fi
  expect "$@"
}

echo "==> Set-up: disposable patient and radiologist (synthetic data)"
ADMIN=$(login admin 'Admin@123'); [ -n "$ADMIN" ] || die "admin login failed (is the stack up?)"
RUN_ID=$(date +%s)
PATIENT_BODY=$(body POST "$API/api/patients" "$ADMIN" "{\"fullName\":\"Revocation Test $RUN_ID\",
  \"address\":{\"line1\":\"1 Test Street\",\"city\":\"Kingston\",\"postcode\":\"KT1 1AA\",\"country\":\"UK\"},
  \"dateOfBirth\":\"1990-01-01\",\"email\":\"revoke.$RUN_ID@example.test\",
  \"username\":\"revoke.p.$RUN_ID\",\"password\":\"Revoke@12345\"}")
PATIENT_ID=$(json_field "$PATIENT_BODY" id); [ -n "$PATIENT_ID" ] || die "create patient failed: $PATIENT_BODY"
STAFF_BODY=$(body POST "$API/api/staff" "$ADMIN" "{\"staffType\":\"RADIOLOGIST\",\"fullName\":\"Revocation Radiologist $RUN_ID\",
  \"email\":\"revoke.r.$RUN_ID@example.test\",\"registrationNumber\":\"RVK$RUN_ID\",\"department\":\"Radiology\",
  \"specialisation\":\"General\",\"username\":\"revoke.r.$RUN_ID\",\"password\":\"Revoke@12345\"}")
STAFF_ID=$(json_field "$STAFF_BODY" id); [ -n "$STAFF_ID" ] || die "create staff failed: $STAFF_BODY"
PATIENT_TOKEN=$(login "revoke.p.$RUN_ID" 'Revoke@12345'); [ -n "$PATIENT_TOKEN" ] || die "patient login failed"
STAFF_TOKEN=$(login "revoke.r.$RUN_ID" 'Revoke@12345'); [ -n "$STAFF_TOKEN" ] || die "staff login failed"
echo "  patientId=$PATIENT_ID staffId=$STAFF_ID"

echo "==> Before deletion the tokens work"
expect "patient reads own record (gateway)" 200 GET "$API/api/patients/$PATIENT_ID" "$PATIENT_TOKEN"
expect "radiologist lists images (gateway)" 200 GET "$API/api/images?patientId=100000" "$STAFF_TOKEN"

echo "==> Admin deletes both (accounts disabled)"
[ "$(status DELETE "$API/api/patients/$PATIENT_ID" "$ADMIN")" = "204" ] || die "delete patient failed"
[ "$(status DELETE "$API/api/staff/$STAFF_ID" "$ADMIN")" = "204" ] || die "delete staff failed"

echo "==> New logins are refused"
code=$(status POST "$API/api/auth/login" "" "{\"username\":\"revoke.p.$RUN_ID\",\"password\":\"Revoke@12345\"}")
[ "$code" = "401" ] && pass "deleted patient login -> 401" || fail "deleted patient login -> expected 401, got $code"
code=$(status POST "$API/api/auth/login" "" "{\"username\":\"revoke.r.$RUN_ID\",\"password\":\"Revoke@12345\"}")
[ "$code" = "401" ] && pass "deleted radiologist login -> 401" || fail "deleted radiologist login -> expected 401, got $code"

echo "==> Tokens issued before deletion are refused (bound ${BOUND_SECONDS}s)"
expect "old patient token: own record (gateway)" 401 GET "$API/api/patients/$PATIENT_ID" "$PATIENT_TOKEN"
expect "old patient token: own history (gateway)" 401 GET "$API/api/patients/$PATIENT_ID/history" "$PATIENT_TOKEN"
expect "old patient token: own bill (gateway)" 401 GET "$API/api/billing/patients/$PATIENT_ID" "$PATIENT_TOKEN"
expect "old patient token: /api/auth/me (gateway)" 401 GET "$API/api/auth/me" "$PATIENT_TOKEN"
expect "old radiologist token: list images (gateway)" 401 GET "$API/api/images?patientId=100000" "$STAFF_TOKEN"
expect "old radiologist token: patient 100000 (gateway)" 401 GET "$API/api/patients/100000" "$STAFF_TOKEN"
expect_direct "old patient token: own record (patient-service direct)" 401 GET "$PATIENT_DIRECT/api/patients/$PATIENT_ID" "$PATIENT_TOKEN"
expect_direct "old radiologist token: images (imaging-service direct)" 401 GET "$IMAGING_DIRECT/api/images?patientId=100000" "$STAFF_TOKEN"

echo "==> Active users are unaffected"
expect "admin counts patients" 200 GET "$API/api/patients/count" "$ADMIN"
PAUL=$(login paul.patient 'Patient@123')
expect "seed patient 100000 reads own history" 200 GET "$API/api/patients/100000/history" "$PAUL"

if [ "$failures" -gt 0 ]; then
  printf '\nREVOCATION CHECK FAILED: %d check(s)\n' "$failures"
  exit 1
fi
printf '\nREVOCATION CHECK PASSED\n'

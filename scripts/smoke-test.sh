#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : smoke-test.sh
#  Author     : Shaamil
#  Created    : 2026-12-09
#  Purpose    : End-to-end check of the event-driven core through the API
#               gateway: admin creates a patient, the radiologist uploads a CT
#               image and drafts a report, the doctor confirms it, and the
#               patient's bill must reach 252.00 (CT: (20 + 80 + 40) x 1.8).
#               A second confirmation must be refused with 409. Needs only
#               bash, curl, grep and sed (no jq).
#  Design ref : CWK1 Fig. 4 and 5, TRD 7.7 to 7.9, TRD 9
#  Traces to  : FR1, FR5, FR7, FR9, FR10
# ============================================================================
#
# Usage (from the repository root, with `docker compose up` running):
#   ./scripts/smoke-test.sh                 # gateway at http://localhost:8080
#   API=http://host:8080 ./scripts/smoke-test.sh
set -euo pipefail

API="${API:-http://localhost:8080}"
IMAGE="${IMAGE:-seed/images/ct-lung-sample.png}"
EXPECTED_TOTAL="252.00"
EXPECTED_TASKS=3
WAIT_SECONDS=20

RESPONSE_BODY=""
RESPONSE_STATUS=""

step() { printf '\n==> %s\n' "$1"; }
fail() { printf 'SMOKE TEST FAILED: %s\n' "$1" >&2; exit 1; }

# First value of a JSON field ("name":value or "name":"value") in $1.
json_field() {
  printf '%s' "$1" | grep -o "\"$2\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/\"$2\":\"\{0,1\}//" || true
}

# call METHOD PATH TOKEN [JSON_BODY] -> sets RESPONSE_BODY and RESPONSE_STATUS
call() {
  local method="$1" path="$2" token="$3" body="${4:-}" output
  local args=(-s -X "$method" "$API$path" -w $'\n%{http_code}')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$body" ] && args+=(-H "Content-Type: application/json" --data "$body")
  output=$(curl "${args[@]}") || fail "cannot reach $API ($method $path)"
  RESPONSE_STATUS="${output##*$'\n'}"
  RESPONSE_BODY="${output%$'\n'*}"
}

expect_status() {
  [ "$RESPONSE_STATUS" = "$1" ] || fail "$2: expected HTTP $1, got $RESPONSE_STATUS: $RESPONSE_BODY"
}

login() {
  call POST /api/auth/login "" "{\"username\":\"$1\",\"password\":\"$2\"}"
  expect_status 200 "login $1"
  json_field "$RESPONSE_BODY" token
}

[ -f "$IMAGE" ] || fail "sample image $IMAGE not found (run from the repository root)"

step "Log in as admin, radiologist and doctor (demo seed accounts)"
ADMIN_TOKEN=$(login admin 'Admin@123')
RAJ_TOKEN=$(login raj.radiologist 'Radio@123')
DANA_TOKEN=$(login dana.doctor 'Doctor@123')
echo "ok"

step "Admin creates a synthetic patient"
RUN_ID=$(date +%s)
call POST /api/patients "$ADMIN_TOKEN" "{\"fullName\":\"Smoke Test $RUN_ID\",
  \"address\":{\"line1\":\"1 Test Street\",\"city\":\"Kingston\",\"postcode\":\"KT1 1AA\",\"country\":\"UK\"},
  \"dateOfBirth\":\"1990-01-01\",\"email\":\"smoke.$RUN_ID@example.test\",
  \"username\":\"smoke.$RUN_ID\",\"password\":\"Smoke@12345\"}"
expect_status 201 "create patient"
PATIENT_ID=$(json_field "$RESPONSE_BODY" id)
echo "patientId=$PATIENT_ID"

step "Radiologist uploads a CT image (publishes image.uploaded)"
UPLOAD=$(curl -s -X POST "$API/api/images" -H "Authorization: Bearer $RAJ_TOKEN" \
  -F "file=@$IMAGE;type=image/png" -F "patientId=$PATIENT_ID" -F "modality=CT" \
  -F "diseaseCategory=LUNG_CANCER" -F "bodyPart=Chest" -w $'\n%{http_code}') || fail "upload request failed"
RESPONSE_STATUS="${UPLOAD##*$'\n'}"
RESPONSE_BODY="${UPLOAD%$'\n'*}"
expect_status 201 "upload image"
IMAGE_ID=$(json_field "$RESPONSE_BODY" id)
echo "imageId=$IMAGE_ID"

step "Radiologist drafts the report (publishes report.drafted)"
call POST /api/reports "$RAJ_TOKEN" \
  "{\"imageId\":\"$IMAGE_ID\",\"findings\":\"Synthetic smoke-test findings\",\"diagnosis\":\"Synthetic smoke-test diagnosis\"}"
expect_status 201 "draft report"
REPORT_ID=$(json_field "$RESPONSE_BODY" id)
echo "reportId=$REPORT_ID"

step "Doctor confirms the report (publishes report.confirmed)"
call PUT "/api/reports/$REPORT_ID/confirm" "$DANA_TOKEN"
expect_status 200 "confirm report"
echo "status=$(json_field "$RESPONSE_BODY" status)"

step "Confirming again is refused (FR9)"
call PUT "/api/reports/$REPORT_ID/confirm" "$DANA_TOKEN"
expect_status 409 "second confirmation"
echo "409 Conflict as expected"

step "Wait for workflow and billing to process the events (up to ${WAIT_SECONDS}s)"
TOTAL=""
TASKS=0
for _ in $(seq 1 "$WAIT_SECONDS"); do
  call GET "/api/billing/patients/$PATIENT_ID" "$DANA_TOKEN"
  if [ "$RESPONSE_STATUS" = "200" ]; then
    TOTAL=$(json_field "$RESPONSE_BODY" totalCost)
    [ "$TOTAL" = "$EXPECTED_TOTAL" ] && break
  fi
  sleep 1
done
call GET "/api/workflow/tasks?patientId=$PATIENT_ID&order=asc" "$DANA_TOKEN"
expect_status 200 "list workflow tasks"
TASKS=$(printf '%s' "$RESPONSE_BODY" | grep -o '"taskType"' | wc -l | tr -d ' ')
echo "workflow tasks=$TASKS, billing total=$TOTAL"

[ "$TASKS" = "$EXPECTED_TASKS" ] || fail "expected $EXPECTED_TASKS workflow tasks, found $TASKS"
[ "$TOTAL" = "$EXPECTED_TOTAL" ] || fail "expected total $EXPECTED_TOTAL, got '${TOTAL:-none}'"

printf '\nSMOKE TEST PASSED: patient %s total %s (3 tasks, CT pricing)\n' "$PATIENT_ID" "$TOTAL"

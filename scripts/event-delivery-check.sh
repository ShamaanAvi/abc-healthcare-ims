#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : event-delivery-check.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Full-stack checks of event delivery under failure. Runs the
#               CT flow (upload, draft, confirm) while RabbitMQ is stopped,
#               optionally restarting the producing services during the
#               outage, then checks that the three workflow tasks, the
#               £252.00 bill and the audit records still appear once the
#               broker is back. Also stops billing-service during the flow
#               (catch-up), replays a task.recorded event (no double
#               charge) and sends an unpriceable task (visible in the DLQ).
#  Design ref : Remediation R03, ADR-P4, TRD Section 9
#  Traces to  : FR7, FR10, FR15, NFR3
# ============================================================================
#
# Usage (repository root, stack running, .env present). The duplicate scenario
# needs the RabbitMQ management API, which only docker-compose.dev.yml
# publishes: set COMPOSE_FILE=docker-compose.yml;docker-compose.dev.yml in .env
# so the compose commands below keep the same files (R04).
#   ./scripts/event-delivery-check.sh
#   SCENARIOS="consumer duplicate" ./scripts/event-delivery-check.sh
#   RESTART_PRODUCERS=0 ./scripts/event-delivery-check.sh   # broker outage only
#
# Scenarios: producer (broker down while publishing), consumer (billing down),
# duplicate (replay and poison message). Each prints PASS/FAIL lines; the exit
# code is the number of failed checks. Uses docker compose stop/start, so it
# changes the running stack; every service is started again at the end.
set -uo pipefail

API="${API:-http://localhost:8080}"
RABBIT_API="${RABBIT_API:-http://localhost:15672/api}"
IMAGE="${IMAGE:-seed/images/ct-lung-sample.png}"
SCENARIOS="${SCENARIOS:-producer consumer duplicate}"
RESTART_PRODUCERS="${RESTART_PRODUCERS:-1}"
WAIT_SECONDS="${WAIT_SECONDS:-180}"
EXPECTED_TOTAL="252.00"
EXPECTED_TASKS=3
TASK_EVENT_TYPE="uk.ac.kingston.ims.common.events.TaskRecordedEvent"

# Broker credentials for the management API (same values as docker compose).
if [ -f .env ]; then
  RABBIT_USER="${RABBIT_USER:-$(grep -E '^RABBITMQ_DEFAULT_USER=' .env | cut -d= -f2-)}"
  RABBIT_PASS="${RABBIT_PASS:-$(grep -E '^RABBITMQ_DEFAULT_PASS=' .env | cut -d= -f2-)}"
fi
RABBIT_USER="${RABBIT_USER:-ims}"
RABBIT_PASS="${RABBIT_PASS:-}"

FAILURES=0
RESPONSE_BODY=""
RESPONSE_STATUS=""

step() { printf '\n==> %s\n' "$1"; }
pass() { printf '  PASS  %s\n' "$1"; }
fail() { printf '  FAIL  %s\n' "$1"; FAILURES=$((FAILURES + 1)); }
abort() { printf 'EVENT DELIVERY CHECK ABORTED: %s\n' "$1" >&2; docker compose start rabbitmq >/dev/null 2>&1; docker compose start >/dev/null 2>&1; exit 100; }

json_field() {
  printf '%s' "$1" | grep -o "\"$2\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/\"$2\":\"\{0,1\}//" || true
}

call() {
  local method="$1" path="$2" token="$3" body="${4:-}" output
  local args=(-s -X "$method" "$API$path" -w $'\n%{http_code}')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$body" ] && args+=(-H "Content-Type: application/json" --data "$body")
  output=$(curl "${args[@]}") || { RESPONSE_STATUS="000"; RESPONSE_BODY=""; return; }
  RESPONSE_STATUS="${output##*$'\n'}"
  RESPONSE_BODY="${output%$'\n'*}"
}

login() {
  call POST /api/auth/login "" "{\"username\":\"$1\",\"password\":\"$2\"}"
  [ "$RESPONSE_STATUS" = "200" ] || abort "login $1 returned $RESPONSE_STATUS"
  json_field "$RESPONSE_BODY" token
}

wait_healthy() {
  local service="$1" status
  for _ in $(seq 1 120); do
    status=$(docker inspect -f '{{.State.Health.Status}}' "ims-$service" 2>/dev/null || true)
    [ "$status" = "healthy" ] && return 0
    sleep 2
  done
  abort "$service did not become healthy"
}

# Waits until the gateway accepts tokens again (revocation snapshot received, ADR-P6).
wait_gateway() {
  for _ in $(seq 1 90); do
    call GET /api/billing/summary "$ADMIN_TOKEN"
    [ "$RESPONSE_STATUS" = "200" ] && return 0
    sleep 2
  done
  abort "gateway did not accept the admin token again"
}

create_patient() {
  local run_id="$1"
  call POST /api/patients "$ADMIN_TOKEN" "{\"fullName\":\"Event Check $run_id\",
    \"address\":{\"line1\":\"1 Test Street\",\"city\":\"Kingston\",\"postcode\":\"KT1 1AA\",\"country\":\"UK\"},
    \"dateOfBirth\":\"1990-01-01\",\"email\":\"event.$run_id@example.test\",
    \"username\":\"event.$run_id\",\"password\":\"Event@12345\"}"
  [ "$RESPONSE_STATUS" = "201" ] || abort "create patient returned $RESPONSE_STATUS: $RESPONSE_BODY"
  json_field "$RESPONSE_BODY" id
}

# Audit records for patient $1 with action $2 (CREATE/UPDATE: the writes; reads by this script are excluded).
audit_count() {
  call GET "/api/audit?patientId=$1&action=$2&size=1" "$ADMIN_TOKEN"
  [ "$RESPONSE_STATUS" = "200" ] || { echo "-1"; return; }
  json_field "$RESPONSE_BODY" totalElements
}

# Upload, draft and confirm for patient $1; sets IMAGE_ID and REPORT_ID. Prints the statuses.
run_ct_flow() {
  local patient_id="$1" upload
  upload=$(curl -s -X POST "$API/api/images" -H "Authorization: Bearer $RAJ_TOKEN" \
    -F "file=@$IMAGE;type=image/png" -F "patientId=$patient_id" -F "modality=CT" \
    -F "diseaseCategory=LUNG_CANCER" -F "bodyPart=Chest" -w $'\n%{http_code}') || upload=$'\n000'
  local upload_status="${upload##*$'\n'}"
  IMAGE_ID=$(json_field "${upload%$'\n'*}" id)
  call POST /api/reports "$RAJ_TOKEN" \
    "{\"imageId\":\"$IMAGE_ID\",\"findings\":\"Synthetic event-check findings\",\"diagnosis\":\"Synthetic event-check diagnosis\"}"
  local draft_status="$RESPONSE_STATUS"
  REPORT_ID=$(json_field "$RESPONSE_BODY" id)
  call PUT "/api/reports/$REPORT_ID/confirm" "$DANA_TOKEN"
  local confirm_status="$RESPONSE_STATUS"
  echo "  upload=$upload_status draft=$draft_status confirm=$confirm_status imageId=$IMAGE_ID reportId=$REPORT_ID"
  [ "$upload_status" = "201" ] && [ "$draft_status" = "201" ] && [ "$confirm_status" = "200" ]
}

task_count() {
  call GET "/api/workflow/tasks?patientId=$1&order=asc" "$DANA_TOKEN"
  printf '%s' "$RESPONSE_BODY" | grep -o '"taskType"' | wc -l | tr -d ' '
}

bill_total() {
  call GET "/api/billing/patients/$1" "$DANA_TOKEN"
  [ "$RESPONSE_STATUS" = "200" ] && json_field "$RESPONSE_BODY" totalCost
}

# Waits for 3 tasks and £252.00 for patient $1; reports what it saw.
expect_tasks_and_bill() {
  local patient_id="$1" label="$2" tasks=0 total="" started
  started=$(date +%s)
  for _ in $(seq 1 "$WAIT_SECONDS"); do
    tasks=$(task_count "$patient_id")
    total=$(bill_total "$patient_id")
    [ "$tasks" = "$EXPECTED_TASKS" ] && [ "$total" = "$EXPECTED_TOTAL" ] && break
    sleep 1
  done
  local waited=$(( $(date +%s) - started ))
  if [ "$tasks" = "$EXPECTED_TASKS" ]; then pass "$label: $tasks workflow tasks (after ${waited}s)"
  else fail "$label: expected $EXPECTED_TASKS workflow tasks, found $tasks after ${waited}s"; fi
  if [ "$total" = "$EXPECTED_TOTAL" ]; then pass "$label: bill £$total"
  else fail "$label: expected bill £$EXPECTED_TOTAL, got '${total:-none}'"; fi
}

rabbit_publish_task() {
  local payload="$1" escaped
  escaped=$(printf '%s' "$payload" | sed 's/"/\\"/g')
  curl -s -u "$RABBIT_USER:$RABBIT_PASS" -H "Content-Type: application/json" \
    -X POST "$RABBIT_API/exchanges/%2F/ims.events/publish" \
    --data "{\"properties\":{\"content_type\":\"application/json\",\"delivery_mode\":2,\"headers\":{\"__TypeId__\":\"$TASK_EVENT_TYPE\"}},\"routing_key\":\"task.recorded\",\"payload\":\"$escaped\",\"payload_encoding\":\"string\"}"
}

dlq_depth() {
  json_field "$(curl -s -u "$RABBIT_USER:$RABBIT_PASS" "$RABBIT_API/queues/%2F/billing.tasks.dlq")" messages
}

[ -f "$IMAGE" ] || abort "sample image $IMAGE not found (run from the repository root)"

step "Log in (demo seed accounts)"
ADMIN_TOKEN=$(login admin 'Admin@123')
RAJ_TOKEN=$(login raj.radiologist 'Radio@123')
DANA_TOKEN=$(login dana.doctor 'Doctor@123')
echo "  ok"

for scenario in $SCENARIOS; do
  case "$scenario" in
    producer)
      step "Producer boundary: RabbitMQ stopped while image, report and confirmation are saved"
      PATIENT_ID=$(create_patient "p$(date +%s)")
      sleep 3 # let the patient's own CREATE records arrive first
      CREATES_BEFORE=$(audit_count "$PATIENT_ID" CREATE)
      UPDATES_BEFORE=$(audit_count "$PATIENT_ID" UPDATE)
      echo "  patientId=$PATIENT_ID audit CREATE=$CREATES_BEFORE UPDATE=$UPDATES_BEFORE before the outage"
      docker compose stop rabbitmq >/dev/null 2>&1 || abort "cannot stop rabbitmq"
      if run_ct_flow "$PATIENT_ID"; then pass "flow accepted while the broker is down"
      else fail "flow refused while the broker is down"; fi
      if [ "$RESTART_PRODUCERS" = "1" ]; then
        # kill (no graceful shutdown, like a crash), then start again while the broker is still down;
        # --no-deps because their depends_on would wait for a healthy broker
        echo "  killing and restarting imaging, diagnosis and workflow services during the outage"
        docker compose kill imaging-service diagnosis-service workflow-service >/dev/null 2>&1
        docker compose up -d --no-deps imaging-service diagnosis-service workflow-service >/dev/null 2>&1
        sleep 20
      fi
      docker compose start rabbitmq >/dev/null 2>&1 || abort "cannot start rabbitmq"
      wait_healthy rabbitmq
      for service in imaging-service diagnosis-service workflow-service; do wait_healthy "$service"; done
      wait_gateway
      expect_tasks_and_bill "$PATIENT_ID" "after broker outage"
      sleep 5 # audit events travel on their own queue
      CREATES_AFTER=$(audit_count "$PATIENT_ID" CREATE)
      UPDATES_AFTER=$(audit_count "$PATIENT_ID" UPDATE)
      # during the outage: image CREATE and report CREATE (2), report confirmation UPDATE (1)
      if [ "$CREATES_AFTER" -eq $((CREATES_BEFORE + 2)) ] 2>/dev/null && [ "$UPDATES_AFTER" -eq $((UPDATES_BEFORE + 1)) ] 2>/dev/null; then
        pass "audit records written during the outage arrived (CREATE $CREATES_BEFORE -> $CREATES_AFTER, UPDATE $UPDATES_BEFORE -> $UPDATES_AFTER)"
      else
        fail "audit records written during the outage missing (CREATE $CREATES_BEFORE -> $CREATES_AFTER expected +2, UPDATE $UPDATES_BEFORE -> $UPDATES_AFTER expected +1)"
      fi
      ;;
    consumer)
      step "Consumer outage: billing-service stopped during the flow, then started again"
      PATIENT_ID=$(create_patient "c$(date +%s)")
      docker compose stop billing-service >/dev/null 2>&1 || abort "cannot stop billing-service"
      if run_ct_flow "$PATIENT_ID"; then pass "flow accepted while billing is down"
      else fail "flow refused while billing is down"; fi
      docker compose start billing-service >/dev/null 2>&1
      wait_healthy billing-service
      expect_tasks_and_bill "$PATIENT_ID" "after billing restart"
      ;;
    duplicate)
      # The management API is a diagnostic port: docker-compose.dev.yml (R04).
      curl -fs -o /dev/null -m 5 -u "$RABBIT_USER:$RABBIT_PASS" "$RABBIT_API/overview" \
        || abort "RabbitMQ management API not reachable at $RABBIT_API; start the stack with docker-compose.dev.yml (COMPOSE_FILE in .env)"
      step "Replay: the same task announced again must not charge twice"
      PATIENT_ID=$(create_patient "d$(date +%s)")
      run_ct_flow "$PATIENT_ID" >/dev/null || fail "flow refused"
      expect_tasks_and_bill "$PATIENT_ID" "before replay"
      call GET "/api/workflow/tasks?patientId=$PATIENT_ID&order=asc" "$DANA_TOKEN"
      TASK_ID=$(json_field "$RESPONSE_BODY" id)
      NOW=$(date -u +%Y-%m-%dT%H:%M:%SZ)
      ROUTED=$(rabbit_publish_task "{\"eventId\":\"$(cat /proc/sys/kernel/random/uuid 2>/dev/null || echo 3f1c2b9e-0000-4000-8000-$(date +%s)00)\",\"occurredAt\":\"$NOW\",\"taskId\":$TASK_ID,\"patientId\":$PATIENT_ID,\"imageId\":\"$IMAGE_ID\",\"taskType\":\"IMAGE_UPLOAD\",\"modality\":\"CT\",\"performedBy\":1}")
      echo "  replayed taskId=$TASK_ID: $ROUTED"
      sleep 5
      TOTAL=$(bill_total "$PATIENT_ID")
      if [ "$TOTAL" = "$EXPECTED_TOTAL" ]; then pass "replayed task not charged again (still £$TOTAL)"
      else fail "replayed task changed the bill to '${TOTAL:-none}'"; fi

      step "Poison message: an unpriceable task goes to the dead-letter queue"
      DLQ_BEFORE=$(dlq_depth)
      rabbit_publish_task "{\"eventId\":\"$(cat /proc/sys/kernel/random/uuid 2>/dev/null || echo 3f1c2b9e-0000-4000-8001-$(date +%s)00)\",\"occurredAt\":\"$NOW\",\"taskId\":999999999,\"patientId\":$PATIENT_ID,\"imageId\":null,\"taskType\":\"NOT_A_TASK\",\"modality\":\"CT\",\"performedBy\":1}" >/dev/null
      # the management API refreshes queue statistics about every 5 s, so poll
      DLQ_AFTER="$DLQ_BEFORE"
      for _ in $(seq 1 20); do
        sleep 1
        DLQ_AFTER=$(dlq_depth)
        [ "${DLQ_AFTER:-0}" -gt "${DLQ_BEFORE:-0}" ] 2>/dev/null && break
      done
      if [ "${DLQ_AFTER:-0}" -gt "${DLQ_BEFORE:-0}" ] 2>/dev/null; then pass "billing.tasks.dlq holds it ($DLQ_BEFORE -> $DLQ_AFTER)"
      else fail "billing.tasks.dlq did not grow ($DLQ_BEFORE -> $DLQ_AFTER)"; fi
      TOTAL=$(bill_total "$PATIENT_ID")
      if [ "$TOTAL" = "$EXPECTED_TOTAL" ]; then pass "poison message did not change the bill"
      else fail "poison message changed the bill to '${TOTAL:-none}'"; fi
      ;;
    *) abort "unknown scenario $scenario" ;;
  esac
done

docker compose start rabbitmq >/dev/null 2>&1
docker compose start >/dev/null 2>&1
echo
if [ "$FAILURES" -eq 0 ]; then echo "EVENT DELIVERY CHECK PASSED"; else echo "EVENT DELIVERY CHECK FAILED: $FAILURES check(s)"; fi
exit "$FAILURES"

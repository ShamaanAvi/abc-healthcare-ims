#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : client-consistency-check.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Full-stack checks that the two clients are two views of one
#               system: the web client's bundle and CSP point only at the
#               gateway; the CLI shows the same counts, totals and history
#               as the gateway API the web client calls; both are refused
#               the same things for a patient; the CLI ends a revoked
#               session and explains an unreachable gateway.
#  Design ref : Remediation R06, TRD Section 12 and 13, PRD FR14
#  Traces to  : FR4, FR11, FR12, FR14
# ============================================================================
#
# Usage (repository root, stack running, cli-client/target/cli-client.jar built):
#   ./scripts/client-consistency-check.sh
# The CLI runs in a Java 21 container on the compose network and calls
# http://api-gateway:8080, the same gateway the browser reaches as
# http://localhost:8080. Creates and deletes one synthetic patient.
set -uo pipefail

API="${API:-http://localhost:8080}"
WEB="${WEB:-http://localhost:5173}"
CLI_API="${CLI_API:-http://api-gateway:8080}"
NETWORK="${NETWORK:-ims_default}"
CLI_JAR_DIR="$(pwd -W 2>/dev/null || pwd)/cli-client/target"
SCRATCH="$(mktemp -d)"
trap '[ "${KEEP:-0}" = 1 ] || rm -rf "$SCRATCH"' EXIT

failures=0
pass() { printf '  PASS  %s\n' "$1"; }
fail() { printf '  FAIL  %s\n' "$1"; failures=$((failures + 1)); }
info() { printf '  INFO  %s\n' "$1"; }
die()  { printf 'CLIENT CHECK ABORTED: %s\n' "$1" >&2; exit 100; }
check() { if [ "$2" = "$3" ]; then pass "$1 -> $3"; else fail "$1 -> expected '$2', got '$3'"; fi; }

json_field() {
  printf '%s' "$1" | grep -o "\"$2\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/\"$2\":\"\{0,1\}//" || true
}
get() { curl -s -m 10 -H "Authorization: Bearer $1" "$API$2"; }
code() { curl -s -o /dev/null -m 10 -w '%{http_code}' -H "Authorization: Bearer $1" "$API$2"; }
login() {
  json_field "$(curl -s -m 10 -X POST "$API/api/auth/login" -H 'Content-Type: application/json' \
    --data "{\"username\":\"$1\",\"password\":\"$2\"}")" token
}

# cli API_URL: runs the CLI jar, menu input on stdin, output on stdout
cli() {
  MSYS_NO_PATHCONV=1 docker run --rm -i --network "$NETWORK" -v "$CLI_JAR_DIR:/app:ro" \
    eclipse-temurin:21-jre java -jar /app/cli-client.jar --api "$1" 2>&1
}

[ -f cli-client/target/cli-client.jar ] || die "build the CLI first: ./mvnw -pl cli-client -am package -DskipTests"
ADMIN=$(login admin 'Admin@123'); [ -n "$ADMIN" ] || die "admin login failed (is the stack up?)"
PAUL=$(login paul.patient 'Patient@123')

echo "==> 1. Both clients reach the system only through the gateway"
asset=$(curl -s -m 10 "$WEB/" | grep -o '/assets/[^"]*\.js' | head -1)
bundle=$(curl -s -m 10 "$WEB$asset")
check "web bundle calls the gateway $API" 1 "$(printf '%s' "$bundle" | grep -c "$API" || true)"
check "web bundle names no service port (8081-8088)" 0 "$(printf '%s' "$bundle" | grep -cE 'localhost:808[1-8]' || true)"
csp=$(curl -s -m 10 -D - -o /dev/null "$WEB/" | tr -d '\r' | grep -i '^content-security-policy:' | grep -o "connect-src [^;]*")
check "web CSP allows connections only to itself and the gateway" "connect-src 'self' $API" "$csp"
cli_deps=$(grep -c '<artifactId>' cli-client/pom.xml)
cli_direct=$(grep -rlE 'jdbc|amqp|rabbit|808[1-8]' cli-client/src/main | wc -l)
check "CLI sources name no database, broker or service port" 0 "$cli_direct"
info "CLI pom lists $cli_deps artifacts (Jackson, test libraries, build plugins); HTTP is java.net.http"

echo "==> 2. Same data in both clients (admin)"
api_count=$(json_field "$(get "$ADMIN" /api/patients/count)" activePatients)
api_total=$(json_field "$(get "$ADMIN" /api/billing/summary)" totalCost)
printf '1\nadmin\nAdmin@123\n5\n6\n0\n' | cli "$CLI_API" > "$SCRATCH/admin.txt"
cli_count=$(grep -o 'Active patients: *[0-9]*' "$SCRATCH/admin.txt" | grep -o '[0-9]*$')
cli_total=$(grep -o 'Total cost: *£[0-9.]*' "$SCRATCH/admin.txt" | grep -o '[0-9.]*$')
check "active patients: CLI equals API ($api_count)" "$api_count" "$cli_count"
check "total cost: CLI equals API (£$api_total)" "$api_total" "$cli_total"

echo "==> 3. Same history in both clients (patient 100000, own record)"
history_json=$(get "$PAUL" '/api/patients/100000/history?order=desc')
api_rows=$(printf '%s' "$history_json" | grep -o '"timestamp"' | wc -l | tr -d ' ')
api_history_total=$(json_field "$history_json" totalCost)
api_first_type=$(json_field "$history_json" type)
draft_in_api=$(printf '%s' "$history_json" | grep -c 'DRAFT' || true)
printf '1\npaul.patient\nPatient@123\n7\n\ny\n7\n100001\n\n2\n0\n' | cli "$CLI_API" > "$SCRATCH/paul.txt"
cli_rows=$(grep -cE '^20[0-9]{2}-[0-9]{2}-[0-9]{2} ' "$SCRATCH/paul.txt" || true)
cli_history_total=$(grep -o 'Total cost: £[0-9.]*' "$SCRATCH/paul.txt" | head -1 | grep -o '[0-9.]*$')
cli_first_type=$(grep -E '^20[0-9]{2}-[0-9]{2}-[0-9]{2} ' "$SCRATCH/paul.txt" | head -1 | awk '{print $3}')
check "history rows: CLI equals API ($api_rows)" "$api_rows" "$cli_rows"
check "history total: CLI equals API (£$api_history_total)" "$api_history_total" "$cli_history_total"
check "newest-first order: same first entry type" "$api_first_type" "$cli_first_type"
check "draft report hidden from the patient (API)" 0 "$draft_in_api"
check "draft report hidden from the patient (CLI)" 0 "$(grep -c 'DRAFT' "$SCRATCH/paul.txt" || true)"

echo "==> 4. Same refusals in both clients (patient)"
check "API: patient reads another patient's history" 403 "$(code "$PAUL" /api/patients/100001/history)"
check "CLI: patient reads another patient's history" 1 \
  "$(grep -c 'Access denied: You may only access your own patient records' "$SCRATCH/paul.txt" || true)"
check "API: patient searches patients" 403 "$(code "$PAUL" /api/patients)"
check "CLI: patient lists patients" 1 \
  "$(grep -c 'Access denied: You do not have permission to perform this action' "$SCRATCH/paul.txt" || true)"

echo "==> 5. CLI session ends when the account is disabled (R02)"
run_id=$(date +%s)
created=$(curl -s -m 10 -X POST "$API/api/patients" -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' \
  --data "{\"fullName\":\"Client Check $run_id\",\"address\":{\"line1\":\"1 Test Street\",\"city\":\"Kingston\",\"postcode\":\"KT1 1AA\",\"country\":\"UK\"},
  \"dateOfBirth\":\"1990-01-01\",\"email\":\"client.$run_id@example.test\",\"username\":\"client.$run_id\",\"password\":\"Client@12345\"}")
new_id=$(json_field "$created" id); [ -n "$new_id" ] || die "create patient failed: $created"
{ printf '1\nclient.%s\nClient@12345\n7\n\n\n' "$run_id"
  for _ in $(seq 1 60); do grep -q "Patient $new_id" "$SCRATCH/revoked.txt" 2>/dev/null && break; sleep 1; done
  curl -s -o /dev/null -m 10 -X DELETE -H "Authorization: Bearer $ADMIN" "$API/api/patients/$new_id"
  sleep 2
  printf '7\n\n\n0\n'
} | cli "$CLI_API" > "$SCRATCH/revoked.txt"
check "CLI read own history before the account was disabled" 1 "$(grep -c "Patient $new_id" "$SCRATCH/revoked.txt" || true)"
check "CLI after disabling: 'session expired ... log in' (401)" 1 \
  "$(grep -c 'Not logged in or session expired: Token has been revoked. Choose 1 to log in.' "$SCRATCH/revoked.txt" || true)"
check "CLI dropped the session (menu shows logged out)" 1 \
  "$(sed -n '/Token has been revoked/,$p' "$SCRATCH/revoked.txt" | grep -c '^Not logged in. API:' || true)"

echo "==> 6. CLI explains an unreachable gateway"
printf '1\nadmin\nAdmin@123\n0\n' | cli http://api-gateway:9 > "$SCRATCH/down.txt"
check "CLI with no gateway answering" 1 "$(grep -ci 'cannot reach\|could not reach\|unreachable\|not reachable' "$SCRATCH/down.txt" || true)"
info "CLI message: $(grep -iE 'reach' "$SCRATCH/down.txt" | head -1 | sed 's/^Choose: //;s/^Username: Password: //')"

echo
if [ "$failures" -eq 0 ]; then echo "CLIENT CONSISTENCY CHECK PASSED"; else echo "CLIENT CONSISTENCY CHECK FAILED: $failures check(s)"; fi
exit "$failures"

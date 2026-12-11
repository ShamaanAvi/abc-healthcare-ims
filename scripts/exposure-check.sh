#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : exposure-check.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Full-stack checks of the local deployment boundary: which
#               host ports are published and on which address, what the
#               gateway refuses (route list, internal routes, path
#               traversal, foreign CORS origins, bad tokens), that services
#               enforce authorisation themselves when called directly inside
#               the Docker network, image download ownership, per-service
#               database logins, and that no secret appears in the logs.
#  Design ref : Remediation R04, TRD Section 6 and 14, ADR-P3
#  Traces to  : FR4, FR5, NFR1, NFR2, S-3
# ============================================================================
#
# Usage (repository root, stack running with the default compose file):
#   ./scripts/exposure-check.sh
#   DEV=1 ./scripts/exposure-check.sh      # stack started with docker-compose.dev.yml
#   LAN_IP=192.168.1.20 ./scripts/exposure-check.sh   # also probe from a LAN address
# Read-only apart from logins; prints PASS/FAIL/INFO lines and exits with the
# number of failed checks. Secret values are compared, never printed.
set -uo pipefail

API="${API:-http://localhost:8080}"
WEB_ORIGIN="${WEB_ORIGIN:-http://localhost:5173}"
DEV="${DEV:-0}"
GATEWAY_CONTAINER=ims-api-gateway
POSTGRES_CONTAINER=ims-postgres
SERVICES="auth patient staff imaging workflow diagnosis billing audit"
DIAGNOSTIC_PORTS="8081 8082 8083 8084 8085 8086 8087 8088 8761 5672 15672 9000 9001"

failures=0
pass() { printf '  PASS  %s\n' "$1"; }
fail() { printf '  FAIL  %s\n' "$1"; failures=$((failures + 1)); }
info() { printf '  INFO  %s\n' "$1"; }
die()  { printf 'EXPOSURE CHECK ABORTED: %s\n' "$1" >&2; exit 100; }
check() { if [ "$2" = "$3" ]; then pass "$1 -> $3"; else fail "$1 -> expected $2, got $3"; fi; }

env_value() { [ -f .env ] && grep -E "^$1=" .env | head -1 | cut -d= -f2- | tr -d '\r'; }

json_field() {
  printf '%s' "$1" | grep -o "\"$2\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/\"$2\":\"\{0,1\}//" || true
}

# code [curl args...] -> HTTP status, 000 if nothing answered
code() { curl -s -o /dev/null -m 5 -w '%{http_code}' "$@" 2>/dev/null || true; }

# inside [curl args...] -> HTTP status of a call made from the gateway container
inside() { docker exec "$GATEWAY_CONTAINER" curl -s -o /dev/null -m 5 -w '%{http_code}' "$@" 2>/dev/null || true; }

login() {
  json_field "$(curl -s -m 10 -X POST "$API/api/auth/login" -H 'Content-Type: application/json' \
    --data "{\"username\":\"$1\",\"password\":\"$2\"}")" token
}

# HS256 token signed with the given secret (node is a web-client prerequisite)
forge() {
  FORGE_SECRET="$1" node -e '
    const crypto = require("crypto");
    const part = value => Buffer.from(JSON.stringify(value)).toString("base64url");
    const now = Math.floor(Date.now() / 1000);
    const unsigned = part({ alg: "HS256" }) + "." + part({ sub: "999999", username: "forged", role: "ADMIN", iat: now, exp: now + 300 });
    process.stdout.write(unsigned + "." + crypto.createHmac("sha256", process.env.FORGE_SECRET).update(unsigned).digest("base64url"));'
}

ADMIN=$(login admin 'Admin@123'); [ -n "$ADMIN" ] || die "admin login failed (is the stack up?)"
DOCTOR=$(login dana.doctor 'Doctor@123')
PAUL=$(login paul.patient 'Patient@123')
PRIYA=$(login priya.patient 'Patient@123')

echo "==> 1. Published host ports"
published=$(docker ps --filter name=ims- --format '{{.Names}} {{.Ports}}' | tr ',' '\n' | grep -o '[0-9.:]*:[0-9]*->' | sort -u | tr '\n' ' ')
info "published: ${published:-none}"
if [ "$DEV" = "1" ]; then
  wide=$(printf '%s' "$published" | tr ' ' '\n' | grep -v '^127\.0\.0\.1:' | grep -c . || true)
  check "every published port bound to 127.0.0.1 (dev override)" 0 "$wide"
else
  check "published ports are exactly the gateway and web client on 127.0.0.1" \
    "127.0.0.1:5173-> 127.0.0.1:8080-> " "$published"
  for port in $DIAGNOSTIC_PORTS; do
    check "localhost:$port not reachable" 000 "$(code "http://localhost:$port/")"
  done
fi
LAN_IP="${LAN_IP:-$(ipconfig 2>/dev/null | grep -a 'IPv4' | head -1 | sed 's/.*: //' | tr -d '\r')}"
if [ -n "$LAN_IP" ]; then
  for port in 8080 5173 8082 15672; do
    check "LAN address $LAN_IP:$port not reachable" 000 "$(code "http://$LAN_IP:$port/")"
  done
else
  info "no LAN address found; set LAN_IP to probe from the network side"
fi

echo "==> 2. Gateway restrictions"
if [ "$DEV" = "1" ]; then
  check "gateway route list (opted in by the dev override)" 200 "$(code "$API/actuator/gateway/routes")"
else
  check "gateway route list hidden" 404 "$(code "$API/actuator/gateway/routes")"
fi
check "gateway health stays public" 200 "$(code "$API/actuator/health")"
check "internal account route not exposed (admin token)" 404 \
  "$(code -X POST -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' --data '{}' "$API/internal/users")"
for path in '/api/auth/../../internal/users' '/api/auth/%2e%2e/%2e%2e/internal/users' '/api/auth/..;/..;/internal/users'; do
  check "path traversal $path rejected" 400 \
    "$(code --path-as-is -X POST -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' --data '{}' "$API$path")"
done
check "CORS pre-flight from a foreign origin" 403 \
  "$(code -X OPTIONS -H 'Origin: http://attacker.example' -H 'Access-Control-Request-Method: GET' "$API/api/patients")"
allowed=$(curl -s -m 5 -D - -o /dev/null -X OPTIONS -H "Origin: $WEB_ORIGIN" -H 'Access-Control-Request-Method: GET' \
  "$API/api/patients" | tr -d '\r' | grep -i '^access-control-allow-origin:' | sed 's/^[^:]*: //')
check "CORS pre-flight from the web client origin" "$WEB_ORIGIN" "$allowed"
check "no token" 401 "$(code "$API/api/patients")"
check "token signed with an unknown secret" 401 \
  "$(code -H "Authorization: Bearer $(forge "not-the-secret-$(date +%s)-padding-to-32-bytes")" "$API/api/patients")"
jwt_secret=$(env_value JWT_SECRET)
example_secret=$(grep -E '^JWT_SECRET=' .env.example | cut -d= -f2-)
if [ -n "$jwt_secret" ] && [ "$jwt_secret" = "$example_secret" ]; then
  info "JWT_SECRET is the published .env.example value: tokens can be forged by anyone who can reach the gateway (local demo only)"
fi

echo "==> 3. Services enforce access themselves (called inside the Docker network)"
check "patient-service direct, no token" 401 "$(inside http://patient-service:8082/api/patients)"
check "patient-service direct, patient reads another patient" 403 \
  "$(inside -H "Authorization: Bearer $PRIYA" http://patient-service:8082/api/patients/100000)"
check "auth-service /internal/users direct, no token" 401 \
  "$(inside -X POST -H 'Content-Type: application/json' --data '{}' http://auth-service:8081/internal/users)"
check "auth-service /internal/users direct, doctor token" 403 \
  "$(inside -X POST -H "Authorization: Bearer $DOCTOR" -H 'Content-Type: application/json' \
      --data '{"username":"r04.probe","password":"Probe@12345","role":"ADMIN"}' http://auth-service:8081/internal/users)"
check "billing-service direct, patient reads another account" 403 \
  "$(inside -H "Authorization: Bearer $PRIYA" http://billing-service:8087/api/billing/patients/100000)"

echo "==> 4. Image download ownership (FR5)"
IMAGE_ID=$(json_field "$(curl -s -m 5 -H "Authorization: Bearer $PAUL" "$API/api/images?patientId=100000")" id)
if [ -n "$IMAGE_ID" ]; then
  check "owner downloads own image" 200 "$(code -H "Authorization: Bearer $PAUL" "$API/api/images/$IMAGE_ID/content")"
  check "other patient downloads it" 403 "$(code -H "Authorization: Bearer $PRIYA" "$API/api/images/$IMAGE_ID/content")"
  check "anonymous download" 401 "$(code "$API/api/images/$IMAGE_ID/content")"
  nosniff=$(curl -s -m 5 -D - -o /dev/null -H "Authorization: Bearer $PAUL" "$API/api/images/$IMAGE_ID/content" \
    | tr -d '\r' | grep -ci '^x-content-type-options: nosniff' || true)
  check "download sent with X-Content-Type-Options: nosniff" 1 "$nosniff"
else
  fail "no seeded image found for patient 100000"
fi

echo "==> 5. Database logins (ADR-P3)"
db_user=$(env_value POSTGRES_USER); db_user="${db_user:-ims}"
psql_admin() { docker exec "$POSTGRES_CONTAINER" psql -X -At -U "$db_user" -d postgres -c "$1" 2>&1; }
sessions=$(psql_admin "SELECT string_agg(DISTINCT usename || '@' || datname, ' ' ORDER BY usename || '@' || datname)
  FROM pg_stat_activity WHERE datname LIKE '%\_db' AND backend_type = 'client backend' AND usename <> '$db_user'")
info "service sessions: $sessions"
as_superuser=$(psql_admin "SELECT count(*) FROM pg_stat_activity WHERE datname LIKE '%\_db' AND usename = '$db_user'
  AND application_name LIKE 'PostgreSQL JDBC%'")
check "no service connects as the bootstrap superuser $db_user" 0 "$as_superuser"
for service in $SERVICES; do
  owner=$(psql_admin "SELECT pg_get_userbyid(datdba) FROM pg_database WHERE datname = '${service}_db'")
  check "${service}_db owned by ${service}_svc" "${service}_svc" "$owner"
  others=$(printf '%s' "$sessions" | tr ' ' '\n' | grep "@${service}_db$" | grep -vc "^${service}_svc@" || true)
  check "only ${service}_svc connected to ${service}_db" 0 "$others"
done
superusers=$(psql_admin "SELECT count(*) FROM pg_roles WHERE rolname LIKE '%\_svc' AND (rolsuper OR rolcreatedb OR rolcreaterole)")
check "service logins have no superuser/createdb/createrole" 0 "$superusers"
cross=$(docker exec "$POSTGRES_CONTAINER" psql -X -At -h 127.0.0.1 -U patient_svc -d billing_db -c 'SELECT 1' 2>&1 | grep -c 'permission denied' || true)
check "patient_svc cannot connect to billing_db" 1 "$cross"

echo "==> 6. Secrets and credentials in container logs"
logs=$(docker compose logs --no-color 2>/dev/null)
leaks=0
for name in JWT_SECRET POSTGRES_PASSWORD RABBITMQ_DEFAULT_PASS MINIO_ROOT_PASSWORD \
            AUTH_DB_PASSWORD PATIENT_DB_PASSWORD STAFF_DB_PASSWORD IMAGING_DB_PASSWORD \
            WORKFLOW_DB_PASSWORD DIAGNOSIS_DB_PASSWORD BILLING_DB_PASSWORD AUDIT_DB_PASSWORD; do
  value=$(env_value "$name")
  [ "${#value}" -ge 8 ] || continue          # short values (e.g. guest) match ordinary words
  if printf '%s' "$logs" | grep -qF -- "$value"; then fail "$name value appears in the logs"; leaks=$((leaks + 1)); fi
done
for seed_password in 'Admin@123' 'Doctor@123' 'Radio@123' 'Patient@123'; do
  if printf '%s' "$logs" | grep -qF -- "$seed_password"; then fail "a seed password appears in the logs"; leaks=$((leaks + 1)); fi
done
tokens=$(printf '%s' "$logs" | grep -c 'eyJhbGciOi' || true)
check "no JWT in the logs" 0 "$tokens"
check "no configured secret or seed password in the logs" 0 "$leaks"
warned=$(printf '%s' "$logs" | grep -c 'Demo settings in use' || true)
[ "$warned" -gt 0 ] && info "demo-settings warning logged by $warned service start(s) (IMS_ENVIRONMENT=local)"

echo
if [ "$failures" -eq 0 ]; then echo "EXPOSURE CHECK PASSED"; else echo "EXPOSURE CHECK FAILED: $failures check(s)"; fi
exit "$failures"

#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : coverage-summary.sh
#  Author     : Shaamil
#  Created    : 2026-12-10
#  Purpose    : Reads each module's JaCoCo CSV (written by ./mvnw test) and
#               prints line coverage of the service and domain packages per
#               business service and in total. Exits 1 if any service is
#               below the target (default 70%, TRD 15).
#  Design ref : TRD 15 (>= 70% on service + domain), IMPLEMENTATION_PLAN 8.3
#  Traces to  : NFR6
# ============================================================================
# Usage: ./mvnw test && ./scripts/coverage-summary.sh [target-percent]
set -euo pipefail

TARGET="${1:-70}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERVICES="auth-service patient-service staff-service imaging-service workflow-service diagnosis-service billing-service audit-service"

printf '%-20s %8s %8s %8s\n' "module" "covered" "lines" "percent"
failed=0
total_covered=0
total_lines=0
for service in $SERVICES; do
  csv="$ROOT/$service/target/site/jacoco/jacoco.csv"
  if [[ ! -f "$csv" ]]; then
    printf '%-20s %s\n' "$service" "no report (run ./mvnw test first)"
    failed=1
    continue
  fi
  # CSV columns: GROUP,PACKAGE,CLASS,...,LINE_MISSED(8),LINE_COVERED(9),...
  read -r covered missed < <(awk -F, 'NR > 1 && $2 ~ /\.(service|domain)$/ { c += $9; m += $8 } END { print c + 0, m + 0 }' "$csv")
  lines=$((covered + missed))
  percent=$(awk -v c="$covered" -v l="$lines" 'BEGIN { printf "%.1f", l ? 100 * c / l : 0 }')
  marker=""
  if awk -v p="$percent" -v t="$TARGET" 'BEGIN { exit !(p < t) }'; then
    marker="  below ${TARGET}%"
    failed=1
  fi
  printf '%-20s %8d %8d %7s%%%s\n' "$service" "$covered" "$lines" "$percent" "$marker"
  total_covered=$((total_covered + covered))
  total_lines=$((total_lines + lines))
done
total_percent=$(awk -v c="$total_covered" -v l="$total_lines" 'BEGIN { printf "%.1f", l ? 100 * c / l : 0 }')
printf '%-20s %8d %8d %7s%%\n' "TOTAL" "$total_covered" "$total_lines" "$total_percent"
printf 'HTML reports: <module>/target/site/jacoco/index.html\n'
exit "$failed"

#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : storage-check.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Phase 8R R07 storage check, run against whichever ImageStorage
#               the running imaging-service uses (local volume, or MinIO with
#               profile s3). Through the gateway: upload a synthetic image for
#               a new synthetic patient, compare metadata and SHA-256 of every
#               authorised download, check refusals (401, 403, 400, 404).
#               In the store itself: the key has no patient details and the
#               stored bytes match. Then it makes the metadata insert fail
#               (a temporary trigger in imaging_db) and checks that the file
#               written before it was removed again. Needs bash, curl,
#               sha256sum, docker; no jq.
#  Design ref : CWK1 Fig. 3 (ImageStorage), TRD 7.6, ADR-P5
#  Traces to  : FR4, FR5, NFR2, NFR5
# ============================================================================
#
# Usage (repository root, stack running; the default is local storage):
#   ./scripts/storage-check.sh
#   API=http://host:8080 ./scripts/storage-check.sh
# For the S3 profile (PowerShell):
#   $env:IMAGING_PROFILES="s3"; docker compose --profile s3 up -d --build imaging-service minio
#   then run this script again. Exit code = number of failed checks.
set -uo pipefail

API="${API:-http://localhost:8080}"
IMAGE="${IMAGE:-seed/images/ct-lung-sample.png}"
IMAGING=ims-imaging-service
POSTGRES=ims-postgres
LOCAL_ROOT=/data/images
SEED_CT_IMAGE=00000000-0000-4000-8000-000000000102
KEY_PATTERN='^images/[0-9]{4}/[0-9]{2}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'

failures=0
pass() { printf '  PASS  %s\n' "$1"; }
fail() { printf '  FAIL  %s\n' "$1"; failures=$((failures + 1)); }
info() { printf '  INFO  %s\n' "$1"; }
die()  { printf 'STORAGE CHECK ABORTED: %s\n' "$1" >&2; exit 100; }
check() { if [ "$2" = "$3" ]; then pass "$1 -> $3"; else fail "$1 -> expected '$2', got '$3'"; fi; }
section() { printf '\n== %s\n' "$1"; }

json_field() {
  printf '%s' "$1" | grep -o "\"$2\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/\"$2\":\"\{0,1\}//" || true
}
login() {
  curl -s -m 10 -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"$2\"}" "$API/api/auth/login" | grep -o '"token":"[^"]*' | cut -d'"' -f4
}
code() { curl -s -o /dev/null -m 15 -w '%{http_code}' ${1:+-H "Authorization: Bearer $1"} "$API$2"; }
# upload TOKEN PATIENT FILE TYPE [FILENAME] -> prints body, then the status on the last line
upload() {
  curl -s -m 30 -w $'\n%{http_code}' -H "Authorization: Bearer $1" \
    -F "patientId=$2" -F "file=@$3;type=$4;filename=${5:-r07-upload.png}" \
    -F "modality=CT" -F "diseaseCategory=LUNG_CANCER" -F "bodyPart=Chest" "$API/api/images"
}
sha_of_download() { curl -s -m 30 -H "Authorization: Bearer $1" "$API/api/images/$2/content" | sha256sum | cut -d' ' -f1; }
imaging_sql() { docker exec "$POSTGRES" sh -c 'psql -X -q -tA -U "$POSTGRES_USER" -d imaging_db -c "$1"' _ "$1"; }

# ---- the store behind ImageStorage, read directly (never through the API) ----------------------
stored_sha() {
  if [ "$STORAGE" = s3 ]; then
    docker exec "$IMAGING" sh -c 'curl -s -f --aws-sigv4 "aws:amz:${S3_REGION:-eu-west-2}:s3" \
      --user "$S3_ACCESS_KEY:$S3_SECRET_KEY" "$S3_ENDPOINT/${S3_BUCKET:-ims-images}/$1" | sha256sum' _ "$1" | cut -d' ' -f1
  else
    # sh -c keeps Git Bash from rewriting /data/... into a Windows path
    docker exec "$IMAGING" sh -c "sha256sum \"$LOCAL_ROOT/\$1\"" _ "$1" | cut -d' ' -f1
  fi
}
object_count() {
  if [ "$STORAGE" = s3 ]; then
    docker exec "$IMAGING" sh -c 'curl -s -f --aws-sigv4 "aws:amz:${S3_REGION:-eu-west-2}:s3" \
      --user "$S3_ACCESS_KEY:$S3_SECRET_KEY" "$S3_ENDPOINT/${S3_BUCKET:-ims-images}?list-type=2&prefix=images/&max-keys=1000"' \
      | grep -o '<KeyCount>[0-9]*' | cut -d'>' -f2
  else
    docker exec "$IMAGING" sh -c "find $LOCAL_ROOT -type f | wc -l" | tr -d ' '
  fi
}

# ---------------------------------------------------------------------------------------------------
[ -f "$IMAGE" ] || die "sample image $IMAGE not found (run from the repository root)"
docker inspect "$IMAGING" >/dev/null 2>&1 || die "$IMAGING is not running"
case ",$(docker exec "$IMAGING" printenv SPRING_PROFILES_ACTIVE 2>/dev/null)," in
  *,s3,*) STORAGE=s3 ;;
  *)      STORAGE=local ;;
esac
SCRATCH=$(mktemp -d)
command -v cygpath >/dev/null && SCRATCH=$(cygpath -m "$SCRATCH")   # Git Bash: curl -F needs a Windows path
trap 'rm -rf "$SCRATCH"; imaging_sql "DROP TRIGGER IF EXISTS r07_fail_insert ON medical_image; DROP FUNCTION IF EXISTS r07_fail_insert();" >/dev/null 2>&1' EXIT

printf 'R07 storage check against %s, imaging-service storage profile: %s\n' "$API" "$STORAGE"

section "Setup: synthetic patient and a unique synthetic image"
ADMIN=$(login admin 'Admin@123');            [ -n "$ADMIN" ] || die "admin login failed"
RAJ=$(login raj.radiologist 'Radio@123');    [ -n "$RAJ" ]   || die "radiologist login failed"
DANA=$(login dana.doctor 'Doctor@123');      [ -n "$DANA" ]  || die "doctor login failed"
PRIYA=$(login priya.patient 'Patient@123');  [ -n "$PRIYA" ] || die "patient login failed"
RUN_ID="r07$(date +%s)"
PATIENT=$(curl -s -m 10 -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' "$API/api/patients" \
  -d "{\"fullName\":\"Storage Check $RUN_ID\",\"address\":{\"line1\":\"1 Test Street\",\"city\":\"Kingston\",
       \"postcode\":\"KT1 1AA\",\"country\":\"UK\"},\"dateOfBirth\":\"1990-01-01\",
       \"email\":\"$RUN_ID@example.test\",\"username\":\"$RUN_ID\",\"password\":\"Storage@12345\"}")
PATIENT_ID=$(json_field "$PATIENT" id)
[ -n "$PATIENT_ID" ] || die "could not create the synthetic patient: $PATIENT"
OWNER=$(login "$RUN_ID" 'Storage@12345');   [ -n "$OWNER" ] || die "synthetic patient login failed"
# Same PNG plus a unique trailer after IEND, so this run's bytes (and checksum) are its own
cp "$IMAGE" "$SCRATCH/upload.png" && printf 'r07-%s' "$RUN_ID" >> "$SCRATCH/upload.png"
ORIGINAL_SHA=$(sha256sum "$SCRATCH/upload.png" | cut -d' ' -f1)
ORIGINAL_SIZE=$(wc -c < "$SCRATCH/upload.png" | tr -d ' ')
info "patientId=$PATIENT_ID file=${ORIGINAL_SIZE} bytes sha256=${ORIGINAL_SHA:0:16}..."

section "Upload and metadata (FR5)"
OBJECTS_BEFORE=$(object_count)
RESULT=$(upload "$RAJ" "$PATIENT_ID" "$SCRATCH/upload.png" image/png)
check "radiologist uploads a PNG" 201 "${RESULT##*$'\n'}"
BODY="${RESULT%$'\n'*}"
IMAGE_ID=$(json_field "$BODY" id)
[ -n "$IMAGE_ID" ] || die "upload returned no image id: $BODY"
check "objects in the store after one upload" "$((OBJECTS_BEFORE + 1))" "$(object_count)"
META=$(curl -s -m 10 -H "Authorization: Bearer $DANA" "$API/api/images/$IMAGE_ID")
check "metadata patientId" "$PATIENT_ID" "$(json_field "$META" patientId)"
check "metadata modality" CT "$(json_field "$META" modality)"
check "metadata contentType" image/png "$(json_field "$META" contentType)"
check "metadata sizeBytes equals the file" "$ORIGINAL_SIZE" "$(json_field "$META" sizeBytes)"
check "metadata row persisted in imaging_db" 1 "$(imaging_sql "SELECT count(*) FROM medical_image WHERE id = '$IMAGE_ID'")"

section "The stored object ($STORAGE)"
KEY=$(imaging_sql "SELECT storage_key FROM medical_image WHERE id = '$IMAGE_ID'")
if printf '%s' "$KEY" | grep -Eq "$KEY_PATTERN"; then pass "key is images/yyyy/MM/<uuid> ($KEY)"; else fail "key format: '$KEY'"; fi
case "$KEY" in
  *"$PATIENT_ID"*|*storage*|*check*|*r07*) fail "key contains patient details: $KEY" ;;
  *) pass "key holds no patient id, name or file name" ;;
esac
check "stored bytes match the upload (SHA-256)" "$ORIGINAL_SHA" "$(stored_sha "$KEY")"
if [ "$STORAGE" = s3 ]; then
  check "anonymous read of the object at MinIO (bucket not public)" 403 \
    "$(docker exec "$IMAGING" sh -c 'curl -s -o /dev/null -w "%{http_code}" "$S3_ENDPOINT/${S3_BUCKET:-ims-images}/$1"' _ "$KEY")"
fi

section "Authorised downloads return the same bytes (FR4, FR5)"
check "radiologist download SHA-256" "$ORIGINAL_SHA" "$(sha_of_download "$RAJ" "$IMAGE_ID")"
check "doctor download SHA-256" "$ORIGINAL_SHA" "$(sha_of_download "$DANA" "$IMAGE_ID")"
check "admin download SHA-256" "$ORIGINAL_SHA" "$(sha_of_download "$ADMIN" "$IMAGE_ID")"
check "owning patient download SHA-256" "$ORIGINAL_SHA" "$(sha_of_download "$OWNER" "$IMAGE_ID")"

section "Refusals (FR4, FR5)"
check "download without a token" 401 "$(code "" "/api/images/$IMAGE_ID/content")"
check "another patient downloads it" 403 "$(code "$PRIYA" "/api/images/$IMAGE_ID/content")"
check "another patient reads its metadata" 403 "$(code "$PRIYA" "/api/images/$IMAGE_ID")"
check "unknown image id" 404 "$(code "$DANA" "/api/images/00000000-0000-4000-8000-0000000fffff/content")"
OBJECTS_BEFORE=$(object_count)
RESULT=$(upload "$DANA" "$PATIENT_ID" "$SCRATCH/upload.png" image/png)
check "doctor upload (role not allowed)" 403 "${RESULT##*$'\n'}"
RESULT=$(upload "$OWNER" "$PATIENT_ID" "$SCRATCH/upload.png" image/png)
check "patient upload (role not allowed)" 403 "${RESULT##*$'\n'}"
printf 'this is not an image' > "$SCRATCH/fake.png"
RESULT=$(upload "$RAJ" "$PATIENT_ID" "$SCRATCH/fake.png" image/png fake.png)
check "text file declared as PNG" 400 "${RESULT##*$'\n'}"
printf '%%PDF-1.4 synthetic' > "$SCRATCH/doc.pdf"
RESULT=$(upload "$RAJ" "$PATIENT_ID" "$SCRATCH/doc.pdf" application/pdf doc.pdf)
check "PDF upload" 400 "${RESULT##*$'\n'}"
: > "$SCRATCH/empty.png"
RESULT=$(upload "$RAJ" "$PATIENT_ID" "$SCRATCH/empty.png" image/png empty.png)
check "empty file" 400 "${RESULT##*$'\n'}"
RESULT=$(upload "$RAJ" 999999 "$SCRATCH/upload.png" image/png)
check "upload for a patient that does not exist" 404 "${RESULT##*$'\n'}"
check "refused uploads left no object in the store" "$OBJECTS_BEFORE" "$(object_count)"

section "Clean-up when the metadata cannot be saved"
imaging_sql "CREATE OR REPLACE FUNCTION r07_fail_insert() RETURNS trigger LANGUAGE plpgsql AS
  \$\$BEGIN RAISE EXCEPTION 'R07 injected metadata failure'; END\$\$;
  CREATE TRIGGER r07_fail_insert BEFORE INSERT ON medical_image FOR EACH ROW EXECUTE FUNCTION r07_fail_insert();" >/dev/null \
  || die "could not install the test trigger"
ROWS_BEFORE=$(imaging_sql "SELECT count(*) FROM medical_image")
OBJECTS_BEFORE=$(object_count)
RESULT=$(upload "$RAJ" "$PATIENT_ID" "$SCRATCH/upload.png" image/png)
check "upload while the metadata insert fails" 500 "${RESULT##*$'\n'}"
check "no metadata row added" "$ROWS_BEFORE" "$(imaging_sql "SELECT count(*) FROM medical_image")"
check "the file written before the insert was removed" "$OBJECTS_BEFORE" "$(object_count)"
imaging_sql "DROP TRIGGER r07_fail_insert ON medical_image; DROP FUNCTION r07_fail_insert();" >/dev/null
RESULT=$(upload "$RAJ" "$PATIENT_ID" "$SCRATCH/upload.png" image/png)
check "upload works again once the fault is removed" 201 "${RESULT##*$'\n'}"

section "Switching storage does not move existing files (documented limitation)"
SEED_KEY=$(imaging_sql "SELECT storage_key FROM medical_image WHERE id = '$SEED_CT_IMAGE'")
SEED_STATUS=$(code "$DANA" "/api/images/$SEED_CT_IMAGE/content")
if [ -z "$SEED_KEY" ]; then
  info "seed CT image not present (seed disabled); nothing to show"
elif [ "$STORAGE" = s3 ] && [ "$SEED_STATUS" = 500 ]; then
  info "seed CT image (stored before the switch to s3) -> $SEED_STATUS 'Image file is missing': not migrated, as documented"
else
  info "seed CT image download -> $SEED_STATUS"
fi

printf '\n%s\n' "$( [ "$failures" -eq 0 ] && echo "ALL STORAGE CHECKS PASSED ($STORAGE)" || echo "$failures STORAGE CHECK(S) FAILED ($STORAGE)")"
exit "$failures"

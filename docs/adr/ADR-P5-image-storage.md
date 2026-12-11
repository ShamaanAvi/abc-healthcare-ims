# ADR-P5: Local file storage by default, S3 adapter via profile

| Field | Value |
|---|---|
| Status | Accepted (Phase 4), revised in Phase 8R R07 |
| Date | 2026-12-09 |
| Related | TRD Section 7.6, CWK1 Fig. 3 (`ImageStorage`) |

## Context

CWK1 targets Amazon S3 for image storage. The prototype must run offline with one `docker compose up`.

## Decision

`ImageStorage` is an interface (Adapter pattern). `LocalImageStorage` (`@Profile("!s3")`) writes to a Docker volume and is the default. `S3ImageStorage` (`@Profile("s3")`) uses AWS SDK v2 and can point at MinIO locally. Storage keys are `images/{yyyy}/{MM}/{uuid}` and never contain patient names (NFR2).

## Consequences

- The default `docker compose up` needs nothing extra: files go to the named volume `imagedata` mounted at `/data/images`. The image creates that directory for the non-root `ims` user, so the volume is writable without running the service as root.
- The switch is one environment variable: `IMAGING_PROFILES=s3 docker compose --profile s3 up --build` activates `S3ImageStorage` and starts MinIO. No business code changes; `ImageServiceImpl` only sees `ImageStorage`. Verified in Phase 4: an upload landed in bucket `ims-images` under the same key format and downloaded byte-for-byte through the gateway.
- `S3ImageStorage` creates the bucket on start-up if it is missing. Storage is not migrated when switching: images uploaded under one profile are not visible to the other (acceptable for a demo; production uses S3 only).
- MinIO stopped publishing public community images (`minio/minio` is no longer on Docker Hub and `quay.io/minio/minio` needs a login), so compose uses Chainguard's free `cgr.dev/chainguard/minio` build. It has no shell, so it has no healthcheck, and it runs as root only to write its fresh named volume (local demo profile only).
- Since Phase 8R R04 the MinIO API (9000) and console (9001) are no longer published to the host by default: imaging-service reaches MinIO inside the Docker network. `docker-compose.dev.yml` publishes both on 127.0.0.1 for inspection. Outside a local demo `DemoDefaultsGuard` refuses a `change-me` S3 secret key (`ims.storage.s3.secret-key`).
- For real AWS S3: leave `S3_ENDPOINT` empty, set `S3_REGION`, and omit the static keys so the SDK's default credentials chain (an IAM role on ECS/EC2) is used.

## Revision (Phase 8R R07, 2026-12-11)

Status: Accepted, revised. Evidence: `docs/remediation/R07-storage-cloud.md`.

- Both profiles were re-verified against the running stack with `scripts/storage-check.sh` (local 29/29, MinIO 30/30): SHA-256 equality of the stored object and of every authorised download, private keys, refusals, and removal of the stored file when the metadata insert fails.
- Fixed: on the S3 profile, an upload while MinIO was unreachable ended in a generic 500. The SDK retried, the one-shot upload stream could not be re-read, and the resulting `IllegalStateException` was not wrapped. `S3ImageStorage.store` now maps it to `ImageStorageException` ("Image could not be stored").
- Start-up with the S3 profile fails fast if the store is unreachable. Compose restarts the service, and it recovers without a manual step once MinIO is back.
- Compose gives imaging-service the same MinIO credential defaults as the `minio` service and starts it after MinIO when the profile is on. `S3_PATH_STYLE` (default `true`) is now an environment setting; use `false` for AWS S3.
- The statement above about not migrating is confirmed at run time: after a switch, earlier images answer 500 "Image file is missing". The requirements for a real migration (copy, verify, keep keys, cut-over and rollback, access control) are in the R07 evidence, section 4. No migration is implemented.
- For AWS S3, create the bucket beforehand (SSE-KMS, versioning, public access blocked). The automatic `createBucket` is for a fresh MinIO and sends no location constraint. `S3ImageStorage` has **not** been run against AWS S3; the system is cloud-ready and verified locally, not cloud-deployed.

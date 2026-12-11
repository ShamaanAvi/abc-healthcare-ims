# ADR-P5: Local file storage by default, S3 adapter via profile

| Field | Value |
|---|---|
| Status | Accepted (Phase 4) |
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

# ADR-P5: Local file storage by default, S3 adapter via profile

| Field | Value |
|---|---|
| Status | Proposed (to be confirmed in Phase 4) |
| Date | 2026-12-09 |
| Related | TRD Section 7.6, CWK1 Fig. 3 (`ImageStorage`) |

## Context

CWK1 targets Amazon S3 for image storage. The prototype must run offline with one `docker compose up`.

## Decision

`ImageStorage` is an interface (Adapter pattern). `LocalImageStorage` (`@Profile("!s3")`) writes to a Docker volume and is the default. `S3ImageStorage` (`@Profile("s3")`) uses AWS SDK v2 and can point at MinIO locally. Storage keys are `images/{yyyy}/{MM}/{uuid}` and never contain patient names (NFR2).

## Consequences

- TODO: complete after Phase 4 (how the profile switch is demonstrated, what changes for real S3).

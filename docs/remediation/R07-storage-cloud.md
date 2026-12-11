# Phase 8R, R07: Storage portability and cloud-readiness

| Field | Value |
|---|---|
| Work package | R07 (gate 8R.4, conditional), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Done. Both storage profiles verified against the running stack (`scripts/storage-check.sh`: local 29/29, S3 profile on MinIO 30/30). One defect found and fixed: a store failure on the S3 profile returned the generic "An unexpected error occurred" instead of "Image could not be stored". The system is cloud-ready and verified locally. It is **not** deployed to AWS, and no cloud resources were provisioned |
| Check script | `scripts/storage-check.sh` (detects the active profile) |
| Unit tests | `S3ImageStorageTest` (9, new), `LocalImageStorageTest` (10), `ImageServiceImplTest` (9, includes the clean-up on a failed save) |

## 1. Scope and position

PRD 5.2 keeps AWS deployment out of scope ("future work, designed in CWK1"). R00 recorded this as open question 4. Nothing in the repository or from the module leader requires a live deployment, so this package follows `Remediation.md` R07:
- verify both `ImageStorage` implementations locally with synthetic data;
- separate the CWK1 cloud target from what runs today;
- provision nothing and incur no cost.

The phrase used from now on is **"cloud-ready, verified locally"**, never "cloud-deployed".

## 2. How the check works

`scripts/storage-check.sh` runs against the gateway. It also reads the store directly: through `docker exec` into the imaging-service container (a local file, or an S3 GET signed with SigV4 by `curl --aws-sigv4`), and the database through the PostgreSQL superuser.

For each run it:
1. Creates a new synthetic patient and appends a unique trailer to the synthetic sample PNG, so the run's bytes and checksum are its own. Seed patients are not touched; the desktop client's live test depends on them.
2. Uploads as the radiologist. It compares the metadata with the file and checks the metadata row in `imaging_db`.
3. Checks the storage key format and that the stored bytes match (SHA-256).
4. Downloads as radiologist, doctor, admin and the owning patient, comparing each SHA-256.
5. Runs the refusals: no token, another patient, unknown ID, wrong roles, fake and empty files, an unknown patient. It confirms that refused uploads leave no object behind.
6. Injects a fault: a temporary `BEFORE INSERT` trigger in `imaging_db` makes the metadata insert fail. The trigger is always removed, also on abort.
7. Reports whether the seed image is reachable, which shows the migration limitation.

## 3. Results

Measured on 2026-12-11 on the default compose stack (base commit `c45e8f7` plus this package), Windows 11, Docker Desktop.

| Check | Local volume (default) | S3 profile (MinIO) |
|---|---|---|
| Upload by radiologist | 201 | 201 |
| Object count after one upload | +1 | +1 |
| Metadata: patientId, modality, contentType, sizeBytes equal to the file; row in `imaging_db` | pass | pass |
| Key format `images/yyyy/MM/<uuid>`; no patient ID, name or file name | pass | pass |
| Stored bytes equal the upload (SHA-256) | pass | pass |
| Anonymous read straight from MinIO | not applicable | 403 (bucket not public) |
| Download SHA-256 for radiologist, doctor, admin, owning patient | 4 of 4 equal | 4 of 4 equal |
| No token / other patient (content and metadata) / unknown ID | 401 / 403, 403 / 404 | 401 / 403, 403 / 404 |
| Upload by doctor / by patient | 403 / 403 | 403 / 403 |
| Text declared as PNG / PDF / empty file / unknown patient | 400 / 400 / 400 / 404 | 400 / 400 / 400 / 404 |
| Refused uploads left no object | pass | pass |
| Metadata insert fails | 500, no row, file removed again | 500, no row, object removed again |
| Upload after the fault is removed | 201 | 201 |
| **Total** | **29/29** | **30/30** |

The synthetic patient name does not appear in the imaging-service or patient-service logs after these runs. The injected fault is logged as `R07 injected metadata failure` with the correlation ID only.

### Failure of the store itself (S3 profile)

| Scenario | Before | After the fix |
|---|---|---|
| MinIO stopped, upload through the gateway | 500 "An unexpected error occurred". The SDK retried the request, could not re-read the one-shot upload stream and threw `IllegalStateException`, which `S3ImageStorage.store` did not wrap. No row, no object | 500 "Image could not be stored" (`ImageStorageException`). No row, no object. Unit test `store_whenSdkRetryCannotRereadStream_throwsStorageException` |
| imaging-service started while MinIO is down | Start-up fails in `S3ImageStorage` (`SdkClientException: Unable to execute HTTP request: minio`, 3 SDK attempts). No credentials in the log. Compose restarts the container; the gateway answers 503 for `/api/images` meanwhile | unchanged (intended: fail fast) |
| MinIO started again | imaging-service became healthy after one restart, with no manual step | unchanged |

Compose changes made in this package:
- `S3_ACCESS_KEY` / `S3_SECRET_KEY` for imaging-service now fall back to the same defaults as the `minio` service. Before, a `.env` without `MINIO_ROOT_*` gave MinIO a user but gave the service empty keys, so the service fell back to the AWS default credentials chain and failed.
- imaging-service now waits for `minio` to start when the `s3` profile is on (`required: false`, so the default profile is unaffected).
- `S3_PATH_STYLE` (default `true`, MinIO) is now an environment setting. Set it to `false` for AWS S3, which expects virtual-hosted addressing.

### Regression after switching back to the default profile

| Check | Result |
|---|---|
| `scripts/storage-check.sh` (local) | 29/29 |
| `scripts/smoke-test.sh` | passed, £252.00 |
| imaging-service unit and integration tests | 41/41 (was 32; 9 new in `S3ImageStorageTest`) |

## 4. Switching storage does not migrate files (limitation)

This was confirmed at run time. The two seed images were stored on the local volume. After the switch to `s3`, `SeedImagesRunner` skips seeding because `medical_image` already has rows. Downloading the seed CT image (`...0102`) then returns 500 "Image file is missing": the metadata row exists, the object does not. Images uploaded under `s3` are likewise missing after switching back. Keys are the same in both stores (`images/yyyy/MM/<uuid>`), which is what makes a migration possible, but none is implemented.

A real migration would need:
1. **Copy:** every key from the source store to the target, with the same key and content type (for example `aws s3 sync` or DataSync from a volume, as in the CWK1 migration plan).
2. **Verify:** for every `medical_image` row, the object exists in the target with the same size and SHA-256. Mismatches are reported, not skipped.
3. **Key continuity:** keys are derived from the image ID and upload month (`MedicalImage.storageKeyFor`), so no metadata update is needed if keys are kept.
4. **Cut-over and rollback:** stop uploads (or dual-write), switch the profile, and keep the source read-only until the verification passes. Rollback is switching the profile back.
5. **Access control:** the bucket stays private, with no public ACLs and encryption at rest (SSE-KMS in the target). Only the imaging-service role may read and write. Images are never served directly from the bucket; access goes through the gateway so the ownership check and the audit record apply.

## 5. CWK1 cloud target versus the current prototype

`docs/architecture/aws.mmd` and `migration.mmd` show the **target** from CWK1. They are not a description of what runs today. Neither diagram was changed, because they trace to CWK1.

| Concern | CWK1 target (`aws.mmd`) | Current prototype (verified locally) | Gap or note |
|---|---|---|---|
| Compute | ECS on Fargate, private subnets, 2 AZs | Docker Compose on one host | Same container images could run on ECS; no task definitions or IaC exist |
| Ingress | Route 53, CloudFront + WAF, ALB | Gateway and web client on 127.0.0.1 (R04) | No TLS, WAF or DNS locally |
| Web client | S3 static site behind CloudFront | nginx container | Same build output; hosting differs |
| API gateway | Spring Cloud Gateway behind the ALB | Spring Cloud Gateway | Same |
| Service discovery | Not drawn (ECS service discovery / Cloud Map would replace Eureka) | Eureka | Design choice to revisit when deploying |
| Identity | Amazon Cognito, RS256, MFA | auth-service, HS256 shared secret (ADR-P2), revocation (ADR-P6) | Documented future work |
| Databases | RDS PostgreSQL Multi-AZ, one DB per service | One PostgreSQL container, one database and login per service (ADR-P3, R04) | Logical isolation only |
| Messaging | Amazon MQ for RabbitMQ | RabbitMQ container | Same protocol; outbox and DLQs unchanged (ADR-P4) |
| Image objects | Amazon S3 with SSE-KMS, versioning, lifecycle | Local volume (default) or MinIO through the same S3 API (this package) | `S3ImageStorage` works against the S3 API with MinIO; **not run against AWS S3**. KMS, versioning and lifecycle are bucket settings, not code |
| DICOM store | AWS HealthImaging | None; DICOM accepted by signature check only | Out of scope (PRD 5.2) |
| Secrets | KMS, Secrets Manager, IAM | `.env`; `DemoDefaultsGuard` refuses demo values outside `local` (R04) | Future work |
| Observability | CloudWatch, X-Ray, CloudTrail, GuardDuty | Logs with correlation IDs, actuator health, audit-service | Future work |
| Migration | DMS, DataSync, phased waves (`migration.mmd`) | No migration tooling (section 4) | Plan only |

### What the code already supports for AWS S3

These settings exist but were **not** exercised against AWS:
- Leave `S3_ENDPOINT` empty.
- Set `S3_REGION` and `S3_PATH_STYLE=false`.
- Leave `S3_ACCESS_KEY` empty. `StorageConfig` then uses the SDK default credentials chain, for example an ECS task role.

The bucket should be created beforehand, with encryption, versioning and public access blocked. Two reasons:
- The automatic `createBucket` in `S3ImageStorage` is a convenience for a fresh MinIO.
- In regions other than us-east-1, AWS requires a location constraint that the code does not send. With the bucket in place, start-up only performs `HeadBucket`, so the task role needs no `CreateBucket` permission.

## 6. Not done, and why

| Item | Reason |
|---|---|
| Live AWS deployment, Terraform or CloudFormation | Not required by PRD 5.2 or by a recorded instruction from the module leader. It would also need an approved account and budget. Not provisioned |
| `S3ImageStorage` against real AWS S3 | Needs an AWS account; MinIO verifies the same S3 API and SigV4 signing |
| Storage migration tool | Section 4 defines the requirements; implementing it is future work |

### Position on cloud deployment

Decided by Shaamil on 2026-12-11. No reading from the module leader is recorded.

**Position:** the prototype is described as "cloud-ready, verified locally", never as deployed. This follows the assessed scope in PRD 5.2, where AWS deployment is future work designed in CWK1.

The claim rests on the evidence in sections 3 to 5:
- both storage adapters are verified;
- every AWS-dependent setting is configuration, not code;
- the CWK1 target is compared item by item with the running system.

**Disclosure:** no clarification was requested or received, and no approval is claimed. If the module leader later asks for a live deployment, it needs an approved account and budget and a teardown plan (future-work row "Deployment of the CWK1 AWS target"). Record that request here with the date.

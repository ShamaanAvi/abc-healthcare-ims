# Phase 8R, R08: Final technical regression and independent verification

| Field | Value |
|---|---|
| Work package | R08 (gate 8R.5), see `Remediation.md` |
| Date | 2026-12-11 |
| Revision verified | `590d2cc` on `main`, clean working tree (commits since the R00 baseline `3117392`: 28) |
| Status | Done. Every mandatory FR passed on a fresh stack (disposable volumes, image rebuilt without cache): `fr-regression-check.mjs` 93/93. All earlier check scripts pass again. 366 Java tests (0 failures), 45 web tests, 24 desktop tests. Coverage 92.2%. **Not met:** the 300 s cold start-up target, now that Docker Desktop has 4 CPUs (577.7 s; section 4) |
| New check script | `scripts/fr-regression-check.mjs` (FR1 to FR16 on fresh synthetic records) |

## 1. Environment

| Item | Value |
|---|---|
| Host | Windows 11 Pro, i5-10310U, 15.7 GB RAM |
| Docker | Docker Desktop 4.96.1, Engine 29.9.2, Hyper-V VM with **4 CPUs** and 3.8 GB RAM (R01 used 8 CPUs; the CPU count was changed in Docker Desktop on 2026-12-11 before this run) |
| Java build | `eclipse-temurin:21-jdk` container (no local JDK), Maven wrapper, `ims-m2` cache volume |
| Node | 24.22.1 (host) |
| Data | Synthetic seed (`SEED_ENABLED=true`) plus records created by the scripts. No real patient data or images |

Two build attempts were cut off because Docker Desktop restarted its VM after settings changes in its GUI, as its backend log shows. They are not counted. The build that counts ran in a copy of the sources inside the container, so that host file sharing could not interfere. The reports and jars were copied back afterwards.

## 2. Build, unit and integration tests

| Suite | Command | Result | R00 baseline |
|---|---|---|---|
| Java, all modules | `./mvnw clean verify` | **366 run, 0 failures, 0 errors, 2 skipped**, `BUILD SUCCESS`, 8 min 3 s | 271 |
| per module | | ims-common 102, api-gateway 13, auth 32, patient 38, staff 20, imaging 41, workflow 19, diagnosis 24, billing 26, audit 7, cli-client 31, desktop-client 13 (2 skipped: the live tests need `-Dims.live.api`) | |
| Coverage | `./scripts/coverage-summary.sh` (lines of `*.service` + `*.domain`, 8 business services, same metric and scope as R00) | **92.2%** (979 of 1062 lines). auth 98.3, patient 89.5, staff 77.5, imaging 95.7, workflow 96.1, diagnosis 94.4, billing 100, audit 97.9. All at or above 70% | 90.7% (945 of 1042) |
| Desktop client, with fonts and the stack | `LIVE=1 ./scripts/desktop-client-test.sh` | **24/24** (UI 11, gateway client 7, launcher 4, live 2) | n/a (added in R06) |
| Web client | `npm test` / `npm run lint` / `npm run build` | **45/45** (13 files) / no findings / built (373 kB JS) | 42 after the R00 fix |

The extra Java tests come from the remediation packages:
- R01 to R05: outbox, revocation list, `DemoDefaultsGuard`, `AccessAuditor` and other regression tests;
- R06: the desktop client;
- R07: `S3ImageStorageTest`.

No test was removed or weakened. The coverage denominator grew by 20 lines of new service code, and the percentage rose.

## 3. Full-stack verification on a fresh environment

Order of the run:
1. `measure-startup.ps1 -Mode cold -Smoke` from the clean tree: `down -v`, build without cache, up, smoke.
2. The checks below, in order, against that stack.
3. The S3 profile, then the dev override for the broker check.
4. A warm restart.

| Check | Script | Result |
|---|---|---|
| Smoke (CT flow, FR1, FR5, FR7, FR9, FR10) | `smoke-test.sh` | pass, £252.00, 3 tasks, second confirm 409 |
| FR1 to FR16 matrix (section 5) | `fr-regression-check.mjs` | **93/93** |
| Revocation (R02) | `revocation-check.sh` | **13 pass, 2 skipped**: the direct service ports are not published since R04, which is the intended setup |
| Exposure (R04) | `exposure-check.sh` | **58/58** |
| Role/ownership matrix and audit, including audit-service and diagnosis-service outages (R05) | `access-audit-check.mjs` | **286/286** |
| Web and CLI consistency (R06) | `client-consistency-check.sh` | **19/19** |
| Storage, local volume (R07) | `storage-check.sh` | **29/29** |
| Storage, S3 profile on MinIO (R07) | `storage-check.sh` with `IMAGING_PROFILES=s3` | **30/30** |
| Event delivery: broker outage at the producer boundary, consumer outage, replay, poison message (R03) | `event-delivery-check.sh` with `docker-compose.dev.yml` | **12/12** |
| Warm restart and smoke | `measure-startup.ps1 -Mode warm -Smoke` | pass |

## 4. Start-up (R01 re-measured)

| Run | CPUs | Build | All healthy after `up` | Build to ready | Smoke |
|---|---|---|---|---|---|
| R01 after optimisation (median of 3) | 8 | | | **253 s** | pass |
| R08 cold, `590d2cc` | **4** | 226 s | 351.7 s | **577.7 s** | pass |
| R01 warm (median of 3) | 8 | | 124 s | | pass |
| R08 warm, `590d2cc` | **4** | | 171.0 s | | pass |

**Conclusion:** with 4 CPUs the 300 s target is **not met**. R01's finding that start-up is CPU-bound is confirmed: ten JVMs start together, and halving the CPUs roughly doubled both the build and the start phase. The R01 result (met with 8 CPUs) stands for its stated conditions.

These are single runs, not medians, and the condition changed, so they are not a like-for-like comparison. Raw rows are in `docs/benchmarks/startup-runs.csv`. Whether 4 or 8 CPUs represents the marker's machine is a choice for Shaamil (next steps in the plan).

## 5. Regression matrix (Remediation.md section 4)

"F" is `fr-regression-check.mjs`; other script names are as in section 3. Every row was observed on the fresh stack in this run.

| ID | Scenario | Observed result | Evidence |
|---|---|---|---|
| FR1 | Register patient and authenticate | 201. IDs numeric, at least 100000 and unique. Login works, `/api/auth/me` role PATIENT with `personId` = patient ID. Details persisted | F; `PatientServiceImplTest`, `PatientApiIntegrationTest` |
| FR2 | Update and deactivate patient | Update persisted. Active count +2, then -1. Login 401; existing token 401 (R02). Record hidden (404, PRD FR2); row kept in `patient_db` as INACTIVE | F; `revocation-check.sh` |
| FR3 | Add, update, deactivate doctor and radiologist | 201, IDs at least 500000. `canConfirmReports` true/false. Counts +1. Update persisted. A doctor who confirmed a report was deactivated: count back, login and token 401, row INACTIVE in `staff_db`, report keeps `confirmedBy`, task keeps `performedBy` | F |
| FR4 | Roles and ownership | No token 401, malformed 401, other patient 403. Full endpoint-by-role matrix | F; `access-audit-check.mjs` 286/286 |
| FR5 | Upload, view, download | Upload 201. Metadata equals the file. SHA-256 of stored and downloaded bytes equal for 4 roles. Invalid type, empty file and unknown patient refused | `storage-check.sh` 29/29 and 30/30; F |
| FR6 | Classify and filter | MRI, XRAY, CT (none), BRAIN_CANCER, FRACTURE filters exact. Owner sees only own images. Unknown modality 400 | F |
| FR7 | Image/report workflow tasks | IMAGE_UPLOAD x2, IMAGE_REVIEW, REPORT_CONFIRMATION, CONSULTATION, all time-stamped. Still 5 after a pause (no duplicates) | F; smoke (3 tasks); `event-delivery-check.sh` (replay) |
| FR8 | Draft and revise | Draft 201. Author revises (persisted). Another radiologist 403, doctor 403. Owner cannot see the draft (404) | F |
| FR9 | Confirm, confirm again | 200 CONFIRMED, second 409. Edit after confirm 409. Radiologist confirm 403. Owner then sees the report | F; smoke |
| FR10 | Costs | One charge per task, no task charged twice. MRI review £200.00, consultation £60.00. Total £430.00 = tariff (MRI 50 + 200 + 100, X-ray upload 20, consultation 60). CT flow £252.00. Replay does not double-charge | F; smoke; `event-delivery-check.sh` |
| FR11 | Patient count and billing summary | Summary total grew by exactly £430.00 and charge count by 5. Doctor 403, patient 403. Same values in web and CLI | F; `client-consistency-check.sh` |
| FR12 | History | Ascending and descending order correct. Total equals the bill. 5 entries carry amounts. Confirmed report listed for the owner. `partial=false`. Other patient 403. `partial=true` with diagnosis-service down | F; `access-audit-check.mjs` (outage) |
| FR13 | Search and filters | By name and by ID exactly one match. Patient search 403. Image filters as FR6 | F |
| FR14 | Same API through the clients | Web, CLI and desktop use only the gateway. Same data and refusals in web and CLI. Desktop live test: admin totals equal the API values, seed history £320.00 with no draft. Interpretation recorded as a position (R06 section 5) | `client-consistency-check.sh` 19/19; desktop 24/24 |
| FR15 | Audit trail | DENIED by a patient, READ and image CREATE present for the new patient. Doctor reading audit 403. Records arrive after an audit-service outage | F; `access-audit-check.mjs` |
| FR16 | Consultation | Doctor 201 and charge £60.00. Radiologist 403. Other task types 400 | F |
| R02 | Old token after deactivation | Refused at the gateway and in services at once | `revocation-check.sh`; F |
| R03 | Billing stopped, broker stopped, replay | Charges arrive once after restart, no duplicate task or charge, poison message dead-lettered | `event-delivery-check.sh` 12/12 |
| R04 | Exposure | Only 8080 and 5173 on 127.0.0.1. Per-service DB logins. Guard refuses demo secrets outside `local` | `exposure-check.sh` 58/58 |
| R05 | Audit outage, cross-patient access | Outcome unchanged, records delivered later, DENIED attributable | `access-audit-check.mjs` |
| R07 | Local and S3 storage | Both return the original bytes with access control | `storage-check.sh` |
| R01 | Cold and warm start | Healthy, registered, smoke passes. Timing in section 4 (target not met with 4 CPUs) | `measure-startup.ps1` |

## 6. Diff review against the baseline

| Check | Result |
|---|---|
| Files changed since `3117392` | 191 files, +11171 / -502 lines, 28 commits |
| Secrets | No `.env`, keys or certificates committed. The only password literals are the documented demo accounts and per-run synthetic passwords in check scripts. Compose and `.env.example` use `change-me` placeholders, and `DemoDefaultsGuard` refuses them outside `local` |
| Build outputs and data | No `target/`, `node_modules/`, jars or uploaded images committed. Only synthetic sample images under `seed/images` |
| Authorship | All 28 commits by `ShamaanAvi`, no co-author trailers |
| Deviations from the original architecture | Each is recorded where it was decided: transactional outbox (ADR-P4, R03); revocation list (ADR-P6, R02); per-service DB logins and loopback-only ports (ADR-P3, R04); audited role refusals (R05); the JavaFX desktop client (TRD 13a, R06); storage error mapping (ADR-P5, R07). The CWK1 AWS diagrams are unchanged and marked as the target (R07) |

## 7. Documentation consistency pass

All 26 tracked Markdown files were reviewed. Changed in R08:
- **R06 and R07 evidence:** the module-leader placeholders replaced with dated positions that disclose that no approval was sought or received. The matching lines in PRD FR14, TRD 13, the traceability row, IMPLEMENTATION_PLAN and the R00 open questions 3 and 4 were updated.
- **`docs/traceability.md`:** the stale FR11 row ("to follow") updated; NFR6 row and an R08 row added.
- **TRD:** Section 2 jjwt version (0.13.0 as built); Section 15 test count and coverage.
- **`PRESENTATION_AND_DEMO_GUIDE.md`:** technical claims only. Eureka and RabbitMQ need the dev override; the desktop client added to the CLI items; the outbox is no longer future work; "not deployed to AWS" added to the limitations; Swagger is dev-only.
- **`README_START_HERE.md`:** points to Phase 8R and `docs/remediation/`.
- **`CLAUDE.md`:** the commands block lists the Phase 8R check scripts. No instruction grants permission for assessed AI work.

Checked and left unchanged:
- ADR-P1 (versions match `pom.xml`);
- ADR-P2 to ADR-P6 (revised in their packages);
- `web-client/README.md` and `desktop-client/README.md`;
- `docs/future-work.md`;
- `Remediation.md` (the brief).

Phase 9 stays unchecked; no submission README was added.

## 8. Not verified, and open

| Item | Status |
|---|---|
| Cold start within 300 s with 4 CPUs | **Not met** (577.7 s). Met with 8 CPUs (R01). Needs Shaamil's choice of reference machine, or further start-up work |
| Desktop client on a physical display and on macOS | Tested headless (Monocle) in Linux containers only |
| `S3ImageStorage` against real AWS S3; any AWS deployment | Not done (R07 position) |
| CWK1 report comparison (R00 question 1) and permitted AI assistance (R00 question 2, R10) | Need Shaamil. Not resolved by technical work |

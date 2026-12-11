# Implementation Plan

Work top to bottom. Each task is sized for one focused Claude Code session (roughly 30 to 90 minutes). Tick boxes as you go. Do not start a phase until the previous phase's **Gate** passes.

Deadline: **15 January 2027**. Suggested calendar (adjust to your availability):

| Dates | Phases |
|---|---|
| 12 to 16 Dec 2026 | Phase 0, 1, 2 |
| 17 to 23 Dec | Phase 3, 4 |
| 27 Dec to 2 Jan 2027 | Phase 5, 6 |
| 3 to 7 Jan | Phase 7, 8 |
| 8 to 12 Jan | Phase 9 (presentation, video, README, zip) |
| 13 to 15 Jan | Buffer, final checks, submit |

---

## Phase 0: Repository skeleton

- [x] **0.1** Create repo layout from `TRD.md` Section 3. Parent `pom.xml` (Java 21, Spring Boot 4 parent, Spring Cloud BOM 2025.1.x, modules list), Maven Wrapper, `.gitignore`, `.editorconfig`, `.env.example`.
- [x] **0.2** Copy CWK1 diagram PNGs into `docs/architecture/`. Create `docs/traceability.md` (table header only) and `docs/adr/` with ADR-P1 to ADR-P5 stubs.
- [x] **0.3** `infra/postgres/init.sql` (8 databases), `docker-compose.yml` with postgres + rabbitmq only, healthchecks.
- [x] **0.4** Generate placeholder demo images into `seed/images/` (e.g. `xray-chest-sample.png`, `ct-lung-sample.png`, `mri-brain-sample.png`) with a small script; label them "SYNTHETIC SAMPLE".

**Gate 0:** `docker compose up postgres rabbitmq` healthy; `./mvnw validate` passes.

## Phase 1: Shared component and platform services

- [x] **1.1** `ims-common`: events (records), `EventRouting`, `Roles`, `ApiError` + exceptions + `GlobalExceptionHandler`, `CommonRabbitConfig`, auto-configuration imports file.
- [x] **1.2** `ims-common` security: `JwtService`, `AuthenticatedUser`, `JwtAuthenticationFilter`, `CurrentUser`, `TokenRelay`, base `SecurityFilterChain` helper (stateless, method security on).
- [x] **1.3** `ims-common` audit: `AuditPublisher` interface + `RabbitAuditPublisher`. Unit test `JwtService` (valid, expired, tampered).
- [x] **1.4** `discovery-server` (Eureka) + Dockerfile + compose entry.
- [x] **1.5** `api-gateway`: routes from TRD 7.2, `JwtGatewayFilter`, correlation-id filter, CORS, 50 MB limit, Dockerfile, compose entry.

**Gate 1:** Eureka shows `API-GATEWAY`; gateway returns 401 JSON for `/api/patients` without a token.

## Phase 2: Auth service

- [x] **2.1** `UserAccount`, `Role`, repository, `AuthService`/`AuthServiceImpl`, `TokenIssuer`, BCrypt.
- [x] **2.2** `AuthController` (`/login`, `/me`), `InternalUserController` (`/internal/users`, disable), validation, audit LOGIN event.
- [x] **2.3** Seed users from PRD Section 9 (fixed `personId`s). Tests: login success/failure, duplicate username 409.

**Gate 2:** `POST localhost:8080/api/auth/login` as `admin` returns a JWT; token accepted by gateway.

## Phase 3: Patient and staff services (registration, IDs, counts)

- [x] **3.1** patient-service domain: `Person` (`@MappedSuperclass`), `Address` (`@Embeddable`), `Patient` (sequence from 100000), `PatientStatus`. Repository with name search.
- [x] **3.2** `PatientService`/`PatientServiceImpl`: create (+`AuthClient.createUser`, compensation on failure), get, search, update, deactivate (+disable login), count. `AuthClient` HTTP interface + `TokenRelay`.
- [x] **3.3** `PatientController` + ownership rule + audit READ/CREATE/UPDATE/DELETE/DENIED. `/exists` endpoint. Unit tests (create, compensation, deactivate, ownership denial).
- [x] **3.4** staff-service: `Person`, `MedicalStaff` (abstract, single table), `Doctor`, `Radiologist`, `StaffFactory` (`switch`), service, controller, count, seeds 500000/500001, tests for `canConfirmReports()` polymorphism.
- [x] **3.5** Seed patients 100000 to 100002. Add requests to `http/ims-api.http`.

**Gate 3:** As admin via gateway: create patient → ID ≥ 100000, login works for new patient; delete → count decreases; patient token on another patient's ID → 403 and DENIED audit event published (visible in RabbitMQ).

## Phase 4: Imaging service (components and interfaces)

- [x] **4.1** Domain `MedicalImage`, `ImageModality`, `DiseaseCategory`; repository with filters (Specifications).
- [x] **4.2** `ImageStorage` interface; `LocalImageStorage` (default) and `S3ImageStorage` (`s3` profile, AWS SDK v2, MinIO endpoint override). Unit test `LocalImageStorage` with a temp dir.
- [x] **4.3** `ImageService`/`ImageServiceImpl`: validate file, `PatientClient.exists`, store, save, publish `ImageUploadedEvent` after commit. `ImageController` upload/list/get/content.
- [x] **4.4** Seed the sample images for patient 100000 (metadata + copy file into storage).
- [x] **4.5** Optional: MinIO in compose profile `s3`; verify upload lands in the bucket.

**Gate 4:** Upload via gateway as radiologist returns 201; file exists under a UUID key; `image.uploaded` message visible on the exchange.

## Phase 5: Workflow, diagnosis, billing (event-driven core)

- [x] **5.1** workflow-service: `WorkflowTask`, `TaskType`, repository (`findByPatientIdOrderByTimestampDesc/Asc`), `WorkflowEventListener` (3 event types, idempotent by `sourceEventId`), `TaskRecordedEvent` publisher, controller (list, manual CONSULTATION), DLQ config. Tests for idempotency.
- [x] **5.2** diagnosis-service: `DiagnosticReport` with `confirm()`/`revise()`, `ReportStatus`, `ImagingClient`, service, controller (create, revise, confirm, list, pending), events. Tests for state rules (409).
- [x] **5.3** billing-service: `Tariff`, `PricingStrategy`, `ModalityPricingStrategy`, `XRayPricing`, `CtPricing`, `MriPricing`, `PricingStrategyFactory`, `Charge` (unique `taskId`), `PatientAccount` read model, `TaskRecordedListener`, controller (patient account, summary, tariff). Parameterized tests for full tariff table.
- [x] **5.4** Seed tasks, reports and charges for patient 100000 consistent with seeded images.
- [x] **5.5** `scripts/smoke-test.sh`: login → create patient → upload CT → draft report → confirm → wait 2 s → assert patient total is `252.00`.

**Gate 5:** Smoke test passes. Stopping billing-service, uploading, then restarting billing still produces the charge.

## Phase 6: History composition and audit

- [x] **6.1** patient-service clients: `WorkflowClient`, `DiagnosisClient`, `BillingClient`. `PatientHistoryService` with parallel calls, timeouts, merge, sort, `partial` flag. `PatientHistoryController`.
- [x] **6.2** Tests: merge order asc/desc; partial result when billing client throws.
- [x] **6.3** audit-service: `AuditRecord` append-only, listener on `audit.#`, query endpoint with filters.
- [x] **6.4** Fill `docs/traceability.md` for all FRs (FR → class → endpoint → test).

**Gate 6:** History for patient 100000 shows date-ordered upload/review/confirmation entries with charges and correct total; audit endpoint lists READ and DENIED events.

## Phase 7: Web client

- [x] **7.1** Vite React TS scaffold, Tailwind, router, `AuthContext`, axios instance with JWT + 401 handling, `ProtectedRoute`, role-aware navbar, toast component.
- [x] **7.2** Login page; admin dashboard (stat cards from `/patients/count`, `/staff/count`, `/billing/summary`).
- [x] **7.3** Admin patients page (search, add modal, edit, delete with confirm) and staff page.
- [x] **7.4** Patient detail + history timeline (used by doctor, radiologist, admin, patient).
- [x] **7.5** Radiologist upload page and report draft form; doctor pending-reports page with confirm (handles 409).
- [x] **7.6** Admin audit page. Patient `/me` redirect. Access-denied page.
- [x] **7.7** Dockerfile (node build → nginx), compose entry on 5173.

**Gate 7:** Full demo scenario (PRD Section 10, steps 2 to 7) works in the browser.

## Phase 8: CLI client and hardening

- [x] **8.1** CLI: `ImsCliApplication`, `ConsoleMenu` (`switch`), `ApiClient`, `CliCommand` interface + one class per menu item, `TablePrinter`. Fat jar via maven-shade or spring-boot-maven-plugin-free assembly.
- [x] **8.2** Hardening: validation messages, 404/409 paths, correlation IDs in logs, healthchecks in compose, JVM memory limits.
- [x] **8.3** JaCoCo report; reach ≥ 70% on `service` + `domain` packages of core services.
- [x] **8.4** Clean-machine test: `docker compose down -v && docker compose up --build`; run smoke test; run CLI.

**Gate 8:** PRD Section 12 success criteria all true.

Gate 8 result (2026-12-10): Must FRs pass through the gateway (smoke test £252.00, Gate 7 browser run, CLI demo step 8 on fresh data); every CWK1 Figure 3 class exists under the same name; 270 tests pass and service/domain coverage is 90.7%. Open: a clean start took about 6 minutes on a 4 GB Docker VM (200 s image build + 157 s to healthy), above the 5-minute target; presentation and the README GAI section belong to Phase 9.

## Phase 8R: Remediation (see `Remediation.md`)

Technical remediation of Phases 0 to 8 after the 10 December 2026 review. It does not replace any earlier phase, and the Gate 8 result above stays as the historical record. Work one package at a time; record evidence in `docs/remediation/`.

- [x] **R00** Baseline and scope: revision, environment, versions, fresh test/coverage/start-up baseline, open questions. Evidence: `docs/remediation/R00-baseline.md`.
- [x] **R01** Measure and improve clean start-up (target 300 s cold build-to-ready; warm restart reported separately). Result: cold median 253 s (was 316 s), warm 124 s (was 134 s); first-ever start with downloads not measured. Evidence: `docs/remediation/R01-startup.md`.
- [x] **R02** Account disabling and revocation of already-issued tokens. Result: old tokens refused at once at the gateway and every service (14 of 14 checks, was 8 failures); worst case 90 s if events and snapshots both stop, then 503 (fail closed). Evidence: `docs/remediation/R02-revocation.md`, `docs/adr/ADR-P6-token-revocation.md`.
- [x] **R03** Event delivery reliability and billing consistency (ADR-P4). Result: transactional outbox with publisher confirms in every service with a database; with RabbitMQ down during the CT flow (producers killed and restarted) all 3 tasks, the £252.00 bill and the 3 audit records now arrive (before: 0 tasks, £0.00, 0 audit records); replay and DLQ checks pass. Evidence: `docs/remediation/R03-event-delivery.md`, `scripts/event-delivery-check.sh`.
- [x] **R04** Local deployment defaults (ports, secrets, CORS) and production boundary. Result: only the gateway and web client are published, on 127.0.0.1 (diagnostic ports in the opt-in `docker-compose.dev.yml`); gateway route list hidden; `DemoDefaultsGuard` warns about published demo secrets locally and refuses them (and the seed) outside `IMS_ENVIRONMENT=local`; one database login per service instead of the superuser for all. `scripts/exposure-check.sh`: 26 failures before, 58/58 after; smoke, revocation and event-delivery checks still pass; 304 Java tests. Production controls (TLS, secret manager, encryption at rest, backups) documented as prerequisites, not implemented. Evidence: `docs/remediation/R04-deployment-boundary.md`.
- [x] **R05** Role/ownership matrix and audit coverage, including negative paths. Result: the endpoint-by-role matrix (36 endpoints; anonymous, expired, admin, doctor, radiologist, own and other patient) matched the documented policy through the gateway. Four gaps closed: the ownership 403 no longer names the record's owner; role refusals (`@PreAuthorize`) and refused draft revisions are audited as DENIED; staff list and search reads record one READ per listed patient (`AccessAuditor`). Audit-service outage: requests keep their outcome and the records arrive after restart; history with diagnosis-service down returns `partial=true`. `scripts/access-audit-check.mjs`: 8 failures before, 286/286 after; smoke, exposure and revocation checks still pass. Accepted and documented: validation runs before the role check (400 instead of 403 for a malformed body); patients see the billed review task of a draft but not its content. Evidence: `docs/remediation/R05-access-audit.md`.
- [x] **R06** Graphical-interface interpretation (conditional). Result: the web client and CLI verified as two views of one system through the gateway (`scripts/client-consistency-check.sh` 19/19, web tests 45/45, CLI tests 31/31). Shaamil chose option B on 2026-12-11: a JavaFX desktop client (`desktop-client`, TRD 13a) was added and verified, 24/24 tests including 2 against the running stack (`scripts/desktop-client-test.sh`). Interpretation: position recorded on 2026-12-11 (web and desktop are two graphical clients; no module leader reading obtained, none claimed). Evidence: `docs/remediation/R06-clients.md`.
- [x] **R07** Storage portability and cloud-readiness claims. Result: both storage profiles verified against the running stack (`scripts/storage-check.sh`: local volume 29/29, S3 profile on MinIO 30/30: SHA-256 of stored and downloaded bytes, private keys, refusals, file removed when the metadata insert fails). Fixed: an S3 store failure during an SDK retry returned a generic 500 instead of "Image could not be stored" (`S3ImageStorageTest`, 9 new tests); compose MinIO credential defaults aligned; `S3_PATH_STYLE` added. Start-up with MinIO down fails fast and recovers. Switching profiles does not migrate files (confirmed; requirements documented). AWS diagrams marked as the CWK1 target: cloud-ready, verified locally, not deployed; nothing provisioned. Evidence: `docs/remediation/R07-storage-cloud.md`.
- [x] **R08** Full regression and independent verification; documentation consistency pass. Result at `590d2cc` on a fresh stack (volumes deleted, images rebuilt): FR1 to FR16 matrix 93/93 (`scripts/fr-regression-check.mjs`, new); smoke £252.00; revocation 13 + 2 skipped (unpublished ports), exposure 58/58, access and audit 286/286, clients 19/19, storage local 29/29 and MinIO 30/30, event delivery 12/12. Java 366 tests, 0 failures; coverage 92.2% (was 90.7%); web 45/45, lint clean, build ok; desktop 24/24. R06 and R07 interpretations recorded as positions (no approval claimed). **Not met:** cold start 577.7 s with Docker at 4 CPUs (253 s with 8 CPUs in R01). Open for Shaamil: reference machine for the start-up target, CWK1 comparison (done 2026-12-12: `docs/cwk1-comparison.md`), permitted AI use. Evidence: `docs/remediation/R08-regression.md`.

| Gate | Work | Pass condition |
|---|---|---|
| 8R.0 | R00 | Exact revision, current requirements, measured baseline and open questions recorded |
| 8R.1 | R02, R04, R05 | Disabled-token behaviour, network exposure, role/ownership and audit verification meet documented policy |
| 8R.2 | R03 | Normal and failure/replay scenarios verified; no silent failure in claimed reliable paths |
| 8R.3 | R01 | Comparable benchmark, healthy stack, passing smoke test; target met or limitation documented |
| 8R.4 | R06, R07 | Conditional requirements resolved or explicitly open; clients and storage portability verified |
| 8R.5 | R08 | Full regression evidence recorded; Markdown reconciled; governance questions resolved or disclosed |

## Phase 9: Submission package (see `PRESENTATION_AND_DEMO_GUIDE.md`)

- [ ] **9.1** README.md final (template in the guide), including credentials and the "Acknowledgement of GAI Contribution" section.
- [ ] **9.2** Capture screenshots (list in guide) into `docs/screenshots/`.
- [ ] **9.3** Build `Shaamil_CWK2_Presentation.pptx` (structure in guide).
- [ ] **9.4** Record `Shaamil_CWK2_Demo.mp4` (script in guide).
- [ ] **9.5** Package `Shaamil_CWK2_Practical_Report.zip` (exclude `node_modules`, `target`, `.env`, `.git` unless asked); unzip into a temp folder and re-run from scratch to prove it works.

# ABC Healthcare IMS — Phase 8 Remediation Plan

*Module:* CI7250 — Software Architecture and Programming Models  
*Assessment:* CWK2 Practical Report  
*Repository:* https://github.com/ShamaanAvi/abc-healthcare-ims  
*Baseline:* main branch reviewed on 10 December 2026; tree/commit reference returned by the repository inspection: 311739273e6b0075e7bbf0e9892050056a88a71a  
*Scope:* Technical remediation of Phases 0–8 only.  
*Status:* Proposed work; no fixes or new test results are claimed by this document.

## 1. Purpose and constraints

The repository already contains eight business microservices, an API gateway, service discovery, shared components, a React web client, a Java CLI, PostgreSQL, RabbitMQ and local/S3-compatible image storage. The core functional requirements are substantially addressed. The implementation plan reports 270 passing tests, 90.7% service/domain coverage and a successful £252.00 CT workflow, but these results have not been independently reproduced during the review.

The objective is to close the remaining technical gaps, validate existing functionality, improve reliability and align the repository documentation with the actual implementation. Treat this as *Phase 8R (remediation)* within the existing implementation plan, not as a replacement for the original phases or a new assignment requirement.

### Rules for the remediation

- Retain the existing architecture, service boundaries, public API contracts, role model, numeric identifiers and tariff calculations unless a verified defect requires a documented change.
- Do not replace working features, introduce unrelated functionality or adopt a different technology stack simply to increase complexity.
- Check the current repository state before acting; do not repeat work already completed since the baseline review.
- Keep all existing mandatory functional requirements (FR1–FR16) operational. Preserve existing data, patient confidentiality and the distinction between draft and confirmed reports.
- Use synthetic data only. Never commit real patient records, secrets, live credentials or generated build artifacts.
- Keep each work package small and independently verifiable. Record the reason for each change, its tests, observed results and any remaining limitation.
- Treat the original CWK1 design as the source of truth for design-to-code traceability. Where that report is unavailable, record the comparison as pending rather than inventing a match.
- Observe the university's GAI restrictions. This file is a review and planning aid, not an implementation or permission to generate assessed code. The student must carry out and understand the assessed work, confirm any uncertainty about permissible AI-assisted coding with the module leader, and maintain an accurate record of assistance. An acknowledgement alone does not override usage restrictions.

### Explicitly excluded (Phase 9)

Do not create the final submission README, presentation, recorded demonstration, presentation screenshots, final ZIP or final submission acknowledgement as part of Phase 8R. Updating existing repository Markdown files to reflect the technical work is in scope; creating the final submission package is not. Actual public cloud deployment and an additional graphical client are conditional enhancements, not automatic requirements.

## 2. Findings and priorities

| ID | Finding | Evidence / qualification | Priority | Target |
|---|---|---|---|---|
| R01 | Reported clean startup ~6 minutes versus a 5-minute internal target | IMPLEMENTATION_PLAN.md Gate 8 (200 s image build + 157 s to healthy, 4 GB Docker VM); reported, not independently measured | High | Reproducible benchmark and justified improvements |
| R02 | Existing JWTs may remain valid after an account is disabled | AuthServiceImpl disables account; JwtAuthenticationFilter validates JWT claims without a visible account-state check | High | Disabled accounts cannot continue authenticated operations within a documented bound |
| R03 | After-commit event publishing leaves a failure window | docs/adr/ADR-P4-events-after-commit.md is proposed and contains a TODO; imaging publishes after saving metadata | High | Verify delivery failure handling and close or explicitly bound the reliability gap |
| R04 | Internal/development services are exposed on host ports; transport/security configuration is demo-oriented | docker-compose.yml exposes gateway, service ports, Eureka, RabbitMQ and optional MinIO; production HTTPS/encryption not established | High | Safer local defaults and documented production controls |
| R05 | Audit completeness and access control need negative-path verification | Role/ownership checks exist; broad queries may not produce per-patient audit records; exact requirements and code paths need review | High | Explicitly defined, tested and documented access/audit semantics |
| R06 | Second client is a CLI, not a graphical client | React has distinct role-based screens; Java CLI accesses the same gateway | Conditional | Establish whether existing interfaces satisfy the brief; add a minimal GUI only if necessary |
| R07 | Cloud-ready rather than verified cloud-deployed | Docker Compose, S3 adapter, AWS/migration diagrams; no confirmed live AWS deployment or infrastructure-as-code | Medium / conditional | Verify storage portability and cloud-readiness; do not claim deployment without evidence |
| R08 | Full runtime and regression results are not independently verified in this review | Test files and Gate 8 claims exist | High | Fresh local verification, including negative paths and cross-service failure recovery |
| R09 | Documentation may be stale or inconsistent with implemented functionality | FR11 traceability row still says dashboard/CLI are to follow, though those clients exist; ADR-P4 TODO remains | High | Reconcile all relevant Markdown and architecture references with verified behavior |
| R10 | CWK1-to-CWK2 traceability and GAI usage constraints need confirmation | Original CWK1 report was not supplied; repository includes Claude Code planning instructions | High / governance | Student verifies design alignment and permitted use before further assessed work |

Priority reflects engineering impact and assignment relevance, not a university marking allocation. The five-minute startup target, exact audit coverage, token revocation method and any cloud-specific architecture are project design choices unless the original CWK1 report or lecturer explicitly requires them.

## 3. Work packages

### R00 — Establish the baseline and confirm scope

- [ ] Inspect main, relevant branches, recent commits and working tree; record the exact commit SHA used for remediation.
- [ ] Read PRD.md, TRD.md, CLAUDE.md, IMPLEMENTATION_PLAN.md, docs/traceability.md, all ADRs and relevant architecture diagrams. Confirm current Java/Maven, Spring Boot/Cloud, Node and Docker requirements from manifests and configuration rather than assuming versions.
- [ ] Compare the original CWK1 report with the repository diagrams, service boundaries, entities, APIs, tariff and migration decisions, if available. Identify actual mismatches and obtain clarification where required.
- [ ] Confirm the scope of permissible assessed AI assistance with the module leader if unclear. Keep the student's own design decisions and verification records.
- [ ] Record existing test commands, test counts, coverage metric and scope, startup timings and known limitations. Do not treat the previous reported numbers as newly verified results.
- [ ] Establish a reproducible baseline from a clean checkout with synthetic seed data; keep any destructive reset limited to disposable local test volumes.

*Exit criteria:* Current revision, environment, confirmed requirements, baseline results and unresolved questions are recorded. No Phase 9 deliverables are created.

### R01 — Improve and measure clean startup

*Relevant files:* docker-compose.yml, root pom.xml, .dockerignore, service Dockerfiles, Maven wrapper, web-client/Dockerfile, web-client/.dockerignore, service application.yml files, IMPLEMENTATION_PLAN.md.

*Problem:* The reported Gate 8 cold start took approximately 357 seconds (200 s build + 157 s startup/health) on a 4 GB Docker VM. This exceeds the project's five-minute target. The university brief itself does not impose that target.

- [ ] Measure a true cold build/start and a warm restart separately. Record host hardware, allocated CPU/RAM, Docker/Maven/Node versions, cached images/dependencies, network conditions and service health timestamps.
- [ ] Measure build duration, container creation, database readiness, RabbitMQ readiness, Eureka registration, service readiness and first successful gateway workflow separately.
- [ ] Inspect repeated Maven dependency downloads, repeated whole-repository copies or compilation per service, unnecessary build contexts and frontend dependency caching. Consider safe layer caching, reusable build artifacts or build-stage optimization only where measurements justify it.
- [ ] Inspect depends_on, healthcheck intervals/start periods/retries, Eureka registration timing, startup resource contention and redundant waits. Remove unnecessary serialization; never bypass real health or registration checks to meet a timing target.
- [ ] Compare sensible resource allocations with the original 4 GB VM baseline; avoid assuming faster hardware is available to the marker.
- [ ] Retain non-root runtime users, deterministic dependency resolution, required build validation and functional healthchecks. Do not skip tests or disable security to report a faster startup.
- [ ] Repeat comparable cold and warm runs (ideally three each if practical). Record raw measurements and median; explicitly label any change to benchmark conditions.

*Acceptance criteria:* All mandatory services become healthy, register and respond through the gateway. The smoke test succeeds. Aim for cold build-to-ready within 300 seconds on comparable conditions; if it cannot be met reliably, document measured timing, limiting factors and the justified revised target without falsely marking it met. Warm restart timing is reported separately.

### R02 — Correct account disabling and token revocation

*Relevant files:* auth-service (AuthServiceImpl, TokenIssuer, UserAccount, InternalUserController, relevant configuration); ims-common (JwtAuthenticationFilter, JwtService, JwtClaims, AuthenticatedUser, security configuration); api-gateway/JwtGatewayFilter; patient and staff service deactivation flows; React auth/session handling; CLI authentication.

*Problem:* Disabling an account prevents new logins, but stateless JWT verification alone may permit previously issued tokens until expiry. Confirm the current expiry and validation behavior before changing anything.

- [ ] Reproduce using a disposable patient and staff account: obtain a token, verify access, deactivate the account through the supported API and attempt to reuse the original token at the gateway and any directly reachable service endpoints.
- [ ] Compare approaches such as short-lived tokens with a bounded revocation delay, token version/account-state validation, or a centralized revocation store. Select the smallest reliable approach consistent with the project's existing architecture and CWK1 design; document the decision, dependencies and performance trade-offs.
- [ ] Define the expected revocation bound explicitly. Prefer immediate rejection of revoked credentials for this prototype if practical; if bounded caching is used, document its maximum delay and test that bound.
- [ ] Ensure existing-token invalidation is enforced wherever the backend accepts authentication, not solely in the UI. If revocation/account-state validation introduces a dependency, define safe behavior when that dependency is unavailable; do not silently grant access to protected clinical data.
- [ ] Ensure patient/staff deletion still retains historic clinical and billing records and updates active counts. Test both successful deactivation and partial downstream failures.
- [ ] Ensure the web client and CLI handle expired/revoked credentials predictably, clear invalid sessions and prompt for reauthentication.
- [ ] Check secret configuration and avoid logging tokens or passwords. Document rotation and the limitations of shared HS256 signing; consider asymmetric signing or a managed identity provider as a separate design decision, not an automatic rewrite.

*Acceptance criteria:* New login is refused after deactivation; previously issued tokens are refused within the stated revocation bound; unauthorized requests cannot access protected patient records; active users and existing permitted workflows continue to function. Add negative-path and regression tests for patient and staff roles, gateway and service-side enforcement, dependency failure and token expiry.

### R03 — Strengthen event delivery and billing consistency

*Relevant files:* docs/adr/ADR-P4-events-after-commit.md, ims-common/events/AfterCommit.java, Rabbit publishers/configuration, imaging-service, diagnosis-service, workflow-service, billing-service, audit-service, scripts/smoke-test.sh.

*Problem:* Publishing after a successful database commit avoids events for rolled-back records, but a crash or broker outage between commit and publication can lose events. Duplicate protection already exists in workflow/billing; preserve it. A durable RabbitMQ queue alone does not fix an event that was never published.

- [ ] Map all producers, consumers, event IDs, routing keys, queues, acknowledgements, retry policies and dead-letter queues. Confirm which code paths already provide publisher confirms or durable retry.
- [ ] Reproduce broker-unavailable conditions at the producer boundary as well as the existing billing-consumer outage scenario. Verify whether persisted images/reports/tasks can be left without downstream events/charges.
- [ ] Compare a transactional outbox against the existing after-commit approach and other bounded retry designs. Prefer a transactional outbox for state-changing business events if the failure is reproduced and the scope is justified. Do not claim exactly-once delivery.
- [ ] If an outbox is selected, define a durable record written in the same local database transaction as the business state, stable event IDs, safe relay/claiming, publisher confirmation, retry/backoff, failure visibility and retention. Apply it consistently to required producer transitions (image upload, report draft/confirmation, workflow task recording); avoid duplicating writes or routing changes. For image files stored outside the database, separately account for compensation and orphan cleanup.
- [ ] If a smaller alternative is selected, explicitly show what failure window remains, why it is acceptable for the prototype, and how an operator detects and reconciles affected records. Do not mark event-loss risk resolved merely because retries exist.
- [ ] Preserve consumer idempotency (sourceEventId, unique taskId) and test replay/duplicate delivery. Verify durable queues, correct acknowledgements, bounded retries and visible dead-letter handling for persistent failures.
- [ ] Clarify how audit events are handled during outages. Define whether protected actions fail closed or audit events are durably buffered; ensure failure is visible and policy-consistent rather than silently discarding security evidence.
- [ ] Verify that eventual consistency does not present an incomplete total as a final bill. Test delayed charges and document whether history/API/UI needs an explicit pending or partial indicator.
- [ ] Complete and update ADR-P4 with the actual selected decision, evidence and remaining limitations.

*Acceptance criteria:* The normal CT workflow still creates exactly three required task records and the expected £252.00 total (based on the existing tariff, not a university-prescribed value). Duplicate/replayed events do not double-charge. Billing stopped/restarted catches up. Broker failure at publication time and process restart are tested, with no silent loss for any path claimed reliable. Rolled-back transactions do not publish business events. Persistent failures are visible and recoverable, or the unresolved limitation is documented accurately.

### R04 — Harden local deployment defaults and document production boundaries

*Relevant files:* docker-compose.yml, .env.example, service application.yml files, api-gateway, web-client/nginx/default.conf.template, ims-common security configuration, docs/adr/ADR-P2-jwt-hs256.md, docs/adr/ADR-P3-single-postgres.md, docs/adr/ADR-P5-image-storage.md, TRD.md.

- [ ] Review all published ports, including service endpoints, Eureka, RabbitMQ AMQP/management and optional MinIO API/console. Distinguish ports needed by web/CLI users from those needed only by containers or local diagnostics.
- [ ] Make internal services private to the Compose network where feasible; bind explicitly required local diagnostic endpoints to loopback or use a documented development override/profile. Preserve access required for the existing local demo and tests; ensure the gateway remains the intended public API entry point.
- [ ] Check whether internal-only routes (e.g., account provisioning and service-to-service endpoints) are inaccessible through unintended public routes and enforce appropriate authorization within services. Do not assume the gateway alone guarantees security.
- [ ] Review .env.example, seeded demo credentials, JWT secret handling and database/broker access. Require environment-specific secrets for any non-local configuration; label demo accounts and local defaults as unsuitable for real deployments. Do not expose secrets in logs or commit .env.
- [ ] Review CORS, request/upload size limits, file-type validation, storage-key handling, access to downloaded images and error responses. Confirm the permitted frontend origin(s) and that the gateway is not open to unnecessary origins.
- [ ] Define the production security boundary: HTTPS/TLS at ingress and appropriate internal links, private service networking, secret management, database/object encryption at rest, least-privilege access, backups and monitoring. Verify any control claimed implemented; otherwise document it as a deployment prerequisite/future work.
- [ ] Confirm existing logical database-per-service separation on the single PostgreSQL instance; review service account privileges and document the shared-instance failure domain. Do not claim physical database isolation if the deployment uses one instance.
- [ ] Check that no real patient data is used and that logs/audit output avoid sensitive clinical details, passwords and raw credentials.

*Acceptance criteria:* Both clients work via the intended gateway; internal/diagnostic exposure is minimized and deliberate; unauthorized access to internal APIs, protected images and patient data is rejected; local developer access remains possible through documented configuration. Production-only safeguards are clearly distinguished from verified local controls. This is not a claim of regulatory or production healthcare compliance.

### R05 — Verify privacy, role permissions and audit coverage

*Relevant files:* ims-common/audit/PatientAccessGuard.java, AuthenticatedUser, RabbitAuditPublisher, service controllers and service implementations, audit-service, React protected routes and page tests, CLI API tests, docs/traceability.md.

- [ ] Build an endpoint-by-role access matrix for ADMIN, DOCTOR, RADIOLOGIST, PATIENT, anonymous, expired and revoked sessions. Compare it against the existing PRD/TRD and actual annotations/ownership checks.
- [ ] Verify that a patient can read only their own records, images, billing and confirmed reports through direct IDs, filtered lists, history composition and binary download endpoints. Ensure draft content is not indirectly exposed through history or another API; verify denied access is handled consistently without exposing unnecessary record existence.
- [ ] Test that doctors can confirm and radiologists can draft/revise only as permitted; retain the existing restriction on revising confirmed reports and the 409 response to duplicate confirmation.
- [ ] Verify that role restrictions are enforced in backend controllers/services regardless of the frontend and that UI/CLI behavior matches backend decisions.
- [ ] Review broad patient/image/report queries and pending-report endpoints. Determine which read/list operations emit audit events and whether events are attributable to the caller, resource/query scope and affected patient where the existing policy requires it. Implement or document an appropriate batch/query audit model if gaps are confirmed; avoid logging clinical content in event payloads.
- [ ] Check successful and denied audit records, audit access restrictions, consistent timestamps/correlation IDs, and behavior when the audit broker/service is unavailable.
- [ ] Verify patient search, date sorting, image classification (MRI/CT/X-ray and disease), report visibility and history responses when a downstream service is unavailable.

*Acceptance criteria:* Role matrix is validated by backend tests; cross-patient reads and unauthorized writes are refused; patient views exclude restricted draft information; permitted access works; required successful and denied access events are visible with adequate attribution. Any staff-wide access policy or audit scope limitation is documented rather than silently treated as a defect or a completed control.

### R06 — Resolve the multiple graphical interface ambiguity (conditional)

*Relevant files:* web-client/src/App.tsx, React role-specific pages, cli-client, PRD.md, TRD.md, docs/traceability.md, CWK1 design report.

The brief requests different clients and different graphical user interfaces. The current system offers several role-specific React screens and a separate Java CLI, which demonstrates distributed multi-client access. The CLI itself is not graphical. It is not established that a second standalone GUI is mandatory.

- [ ] Confirm whether the existing role-specific graphical views plus independent CLI satisfy CWK1 and the lecturer's interpretation of the brief.
- [ ] If sufficient, record the rationale and verify both existing clients connect to the same API and data without direct database access.
- [ ] If a second graphical client is required, compare a small JavaFX client with an existing alternative consistent with CWK1. Keep it minimal: login, patient search/detail/history and authorized totals (where applicable); reuse existing API contracts and authorization. Preserve the CLI. Do not create another backend or duplicate clinical business logic.
- [ ] Validate role-specific access, expired/revoked sessions, network failures and consistent patient/history data across clients. Update dependency/build instructions and design diagrams only if a client is actually added.

*Acceptance criteria:* The graphical-interface requirement is either confirmed satisfied with the existing design and recorded, or a second minimal GUI is verified against the existing gateway. If clarification is unavailable, retain the ambiguity as an open item; do not invent lecturer approval.

### R07 — Verify cloud-readiness and storage portability

*Relevant files:* imaging-service/storage/ImageStorage.java, LocalImageStorage.java, S3ImageStorage.java, StorageConfig, Compose S3 profile, docs/adr/ADR-P5-image-storage.md, docs/architecture/aws.mmd, docs/architecture/migration.mmd, TRD.md.

- [ ] Independently verify the default local storage profile and the S3-compatible profile using isolated synthetic data. Verify upload, metadata persistence, authorized download and byte equality/checksum; confirm denied access and invalid file handling.
- [ ] Verify documented profile/environment configuration, image keys without identifying names, startup failure handling and file cleanup if metadata persistence fails.
- [ ] Confirm and document the existing limitation that switching storage backends does not automatically migrate files. Define what a migration would require (copy/verification, metadata/key continuity, rollback and access controls) without claiming the migration has been implemented.
- [ ] Compare the AWS and migration diagrams with actual service boundaries, data stores, messaging and identity choices. Mark cloud target architecture separately from the current local prototype.
- [ ] Only if required by CWK1 or clarified by the lecturer: plan a controlled cloud deployment using synthetic data and approved budget/access; evaluate reproducible infrastructure configuration, HTTPS, private services, secret management, encryption and teardown. Do not provision public infrastructure or incur costs without authorization.
- [ ] If no live deployment is undertaken, explicitly state cloud-ready/local verification rather than cloud-deployed. Do not add a managed cloud dependency that prevents offline assessment.

*Acceptance criteria:* Both storage implementations are verified (or any unavailable profile is reported as blocked), the local setup remains usable, the cloud target and current implementation are distinguished, and documented migration limitations are accurate. A live AWS deployment or Terraform is not imposed by this remediation plan unless separately required.

### R08 — Final technical regression and independent verification

*Relevant files:* root Maven build, all service test directories, web-client/package.json and tests, CLI tests, scripts/smoke-test.sh, scripts/coverage-summary.sh, http/ims-api.http, docs/traceability.md.

- [ ] Run the full Maven test/build workflow using the command documented by the current project. Run the frontend's actual test, lint and production-build scripts as defined in package.json (inspect before execution). Verify CLI build and representative commands.
- [ ] Start the stack from a clean checkout and disposable volumes using the documented Compose configuration. Verify all required containers, registration, gateway routes and storage profiles.
- [ ] Run the existing smoke test and extend the test plan for confirmed defects from R01–R07. Keep separate evidence for unit, integration and full-stack tests; mocked integration tests are not substitutes for full cross-service execution.
- [ ] Compare observed test counts and coverage with the reported baseline of 270 tests and 90.7% service/domain coverage, using the same metric and scope. Investigate regressions; do not weaken assertions, remove tests or change the coverage denominator simply to maintain a percentage.
- [ ] Verify the full FR1–FR16 matrix below, including security and failure scenarios; record actual results, environment and relevant test names.
- [ ] Ensure no secrets, unrelated code, build outputs or real patient data are introduced. Review the final diff against the baseline and record any deviations from the original architecture.

*Acceptance criteria:* All mandatory functional requirements pass on a reproducible fresh environment; existing tests and new regression tests pass; coverage and startup results are measured and explained; failed or untested items are explicitly listed. No claim of complete verification is made if the environment or test prerequisites are unavailable.

## 4. Required regression matrix

| ID | Verification scenario | Expected result |
|---|---|---|
| FR1 | Register patient and authenticate | Unique numeric ID; valid account and patient details |
| FR2 | Update/deactivate patient | Changes persist; active count decreases; login blocked; existing tokens handled per R02 |
| FR3 | Add/update/deactivate doctor and radiologist | Correct role, numeric IDs, updated counts, retained history and account disabling |
| FR4 | Authenticate and exercise role/ownership restrictions | Permitted actions succeed; missing/invalid credentials rejected; other patient records forbidden |
| FR5 | Upload, view and download valid medical image | Metadata and file persist; byte content matches; invalid input rejected |
| FR6 | Classify and filter by modality/disease | MRI, CT, X-ray and supported disease categories return correct results |
| FR7 | Complete image/report workflow | Time-stamped tasks generated without duplicates |
| FR8 | Draft and revise report as authorized radiologist | Draft persists; unauthorized revision refused |
| FR9 | Confirm report as doctor; confirm again | First succeeds; second rejected with 409; confirmed report not editable |
| FR10 | Compute task and patient costs | Existing tariff applied; CT flow totals £252.00; replay does not double-charge |
| FR11 | Compare patient count and billing summary | Correct API, dashboard and CLI values for the same dataset |
| FR12 | Query patient history in date order | Correct ascending/descending order, associated charges, report visibility and partial-response handling |
| FR13 | Search patients and filter images by attributes | Correct patient/image matches; role and ownership restrictions enforced |
| FR14 | Access shared API through React and CLI | Consistent data and authorization; GUI interpretation resolved or documented per R06 |
| FR15 | Query audit trail as admin | Required successful/denied access evidence present; unauthorized audit reads refused |
| FR16 | Record consultation as authorized doctor | Task recorded and £60.00 charge under existing tariff |
| R02 | Reuse credentials after deactivation | Rejected within documented revocation bound |
| R03 | Stop billing; restart and replay events | Eventual charge appears once; no duplicate task or charge |
| R03 | Interrupt broker at publication boundary | No silent loss for paths claimed reliable; documented detection and recovery otherwise |
| R04 | Test direct service/management exposure and gateway restrictions | Internal access restricted as configured; required local clients still work |
| R05 | Test audit outage and cross-patient access attempts | Safe policy-consistent behavior and attributable evidence |
| R07 | Test local and S3-compatible storage separately | Both verified profiles return original image content with appropriate access control |
| R01 | Measure cold start and warm restart | Real health checks, successful smoke test, comparable timing evidence |

Use actual test identifiers and observed results to update docs/traceability.md. The table above is a proposed verification matrix, not a statement that every case has already been run.

## 5. Mandatory repository Markdown updates

*Update existing Markdown files as part of the work, not as a separate Phase 9 task.* Inspect every tracked .md file (including files nested under docs/ and client directories) for claims, commands, architecture references and status entries affected by remediation. Make substantive updates where necessary; do not mechanically rewrite unaffected documents. Preserve historical decisions and dates, adding superseding decisions or revision notes as appropriate.

| File | Required review / update |
|---|---|
| IMPLEMENTATION_PLAN.md | Add Phase 8R tasks, dependencies and acceptance gates; record measured results and outstanding limitations. Preserve historical Gate 8 results and Phase 9 unchecked status. |
| PRD.md | Reconcile FR1–FR16 and NFR acceptance criteria with verified behavior; document clarified client/security/reliability requirements without silently changing assignment scope. |
| TRD.md | Update actual security/revocation, ports/networking, event delivery, recovery, storage profiles, startup configuration and test commands; record any agreed API or architecture change. |
| CLAUDE.md | Review existing repository conventions and development/testing instructions for accuracy. Ensure no instruction implies permission for prohibited assessed AI work or overrides university rules. |
| README_START_HERE.md | Correct planning/development workflow references, remediation ordering and current prerequisites as needed. Do not convert it into the Phase 9 final submission README. |
| docs/traceability.md | Correct stale FR11 status (dashboard and CLI exist; confirm functionality); update FR4, FR7, FR10, FR14, FR15 and affected NFRs with verified implementation/test evidence; distinguish implemented from tested and pending. |
| docs/adr/ADR-P2-jwt-hs256.md | Record actual token invalidation/expiry decision and signing/security trade-offs; supersede if necessary. |
| docs/adr/ADR-P3-single-postgres.md | Reflect logical database isolation, permissions, shared instance limitations and verified deployment configuration. |
| docs/adr/ADR-P4-events-after-commit.md | Resolve the proposed/TODO state after the reliability decision; document evidence, failure window, outbox/retry trade-offs, operational recovery and remaining limitations. |
| docs/adr/ADR-P5-image-storage.md | Update verified local/S3 profile commands, test evidence and migration/cleanup limitations. |
| docs/adr/ADR-P1-framework-version.md | Verify version references against the actual build manifests; change only if inaccurate or affected. |
| web-client/README.md | Update development commands, gateway connection, environment variables and session handling where affected. |
| PRESENTATION_AND_DEMO_GUIDE.md | Only correct technical claims, commands and references made stale by Phase 8R; do not create slides, record a video or perform Phase 9 tasks. |
| Any other tracked or newly added .md file | Review for impacted ports, configuration, behavior, version references, tests, metrics, status or diagrams; update where relevant. |

If the selected reliability/security/client changes need new ADRs, follow the repository's existing naming and structure. Record date, context, alternatives, decision, consequences and verification evidence. Keep proposed, accepted and superseded statuses accurate.

Where an architectural change affects diagram content, also update the corresponding Mermaid .mmd sources and regenerate their paired PNGs under docs/architecture/ if required. These are technical design artifacts, not Phase 9 presentation screenshots. Compare them with CWK1 and explain any intentional deviation rather than rewriting historical CWK1 figures as if they had always matched.

### Documentation consistency checklist

- [ ] Inspect every tracked Markdown file for affected claims.
- [ ] Use consistent service names, APIs, roles, event routing keys, ports, environment variables and commands.
- [ ] Distinguish historical reported results from newly reproduced results.
- [ ] Record actual tests and coverage with metric scope and environment; avoid unverified percentages.
- [ ] Mark optional, pending, blocked and completed work accurately.
- [ ] Check internal links, relative paths and referenced code/test identifiers.
- [ ] Ensure no contradictory cloud deployment, security, GAI permission or runtime claims remain.
- [ ] Keep Phase 9 status unchanged; do not add the final submission README or other submission artifacts.

## 6. Execution order and technical gates

| Gate | Work | Pass condition |
|---|---|---|
| 8R.0 | R00: baseline and scope | Exact revision, current requirements, measured baseline and open questions recorded |
| 8R.1 | R02, R04, R05: security/privacy | Disabled-token behavior, network exposure, role/ownership and audit verification meet documented policy |
| 8R.2 | R03: messaging reliability | Normal and failure/replay scenarios verified; no silent failure in claimed reliable paths |
| 8R.3 | R01: startup optimization | Comparable benchmark, healthy stack and passing smoke test; target met or limitation documented |
| 8R.4 | R06, R07: GUI and cloud alignment | Conditional requirements resolved or explicitly open; existing clients and storage portability verified |
| 8R.5 | R08, R09, R10: regression, traceability and documentation | Full mandatory regression evidence recorded; relevant Markdown reconciled; governance questions resolved or disclosed |

R01 baseline measurements should be collected at 8R.0 and repeated after the security/reliability changes, because those changes may affect startup performance. Documentation updates must accompany each work package, with a final consistency pass at 8R.5. If a change breaks a mandatory workflow, stop that work package, identify the cause and restore the known-good behavior before proceeding.

## 7. Definition of done for Phase 8R

- [ ] All confirmed mandatory functional defects are fixed and covered by regression tests.
- [ ] Patient and staff account disabling is verified, including outstanding-token behavior.
- [ ] Workflow/billing event reliability is verified, including producer outages and duplicate delivery; remaining limitations are clearly stated.
- [ ] Privacy, authorization and audit expectations are tested; unnecessary development exposure is reduced.
- [ ] Cold startup and warm restart are measured honestly against the project's documented target.
- [ ] Local/S3-compatible storage and cloud-readiness claims match the available evidence.
- [ ] Multiple-GUI interpretation and CWK1 traceability are confirmed where source material/clarification is available; unresolved items remain explicit.
- [ ] Full regression/build results, actual test counts and coverage are recorded in the repository.
- [ ] All relevant existing Markdown files and affected technical diagrams are updated; original historical results are retained.
- [ ] No Phase 9 work has been performed, and no new assessed AI-generated implementation is authorized by this document.

*Completion rule:* Mark Phase 8R complete only after mandatory gates pass and evidence is available. Optional enhancements or unavailable external verification must be explicitly identified; an unresolved mandatory requirement prevents a claim of full completion. Once the technical scope is verified, the project can return to the original plan's Phase 9 at a separately authorized time.

## 8. Source basis and limitations

- Kingston University, CI7250 CWK2 - Assignment Brief 2026-2027.pdf, pp. 1–4: healthcare IMS workflow, costs, distributed clients, privacy, component/service architecture, coding and integration rubric, and GAI constraints.
- SAPM CWK submission information and steps.pdf, p. 1: individual work, CWK1/CWK2 distinction and submission deliverables. Phase 9 deliverables are excluded by request.
- Repository: https://github.com/ShamaanAvi/abc-healthcare-ims — source tree, selected Java and React implementations, docker-compose.yml, scripts/smoke-test.sh, docs/traceability.md, IMPLEMENTATION_PLAN.md, ADR-P4, ADR-P5 and supporting planning documents inspected in the preceding review.

This is a proposed remediation plan based on static review and repository-reported results. The application was not run by the reviewer, the original CWK1 report was not available, and no actual code or repository files were changed by generating this plan. Recheck the latest revision and confirm actual defects before implementation. The plan intentionally distinguishes assignment requirements from optional production hardening and project-defined targets
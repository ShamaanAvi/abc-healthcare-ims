# Phase 8R, R05: Role and ownership matrix and audit coverage

| Field | Value |
|---|---|
| Work package | R05 (gate 8R.1, with R02 and R04), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Done. The matrix matched the documented policy before the change; four audit and disclosure gaps were found and closed; two behaviours are documented as accepted |
| Check script | `scripts/access-audit-check.mjs` (286 checks: 36 endpoints x 7 callers, patient views, audit records, audit-service outage, downstream outage). Before the change: 8 failed. After: 0 failed |

## 1. Policy compared

The expected access comes from PRD FR4, FR8, FR9, FR12, FR13 and FR15, TRD Section 6 (ownership rule) and the "as implemented" notes in TRD Section 7. The access the code applies comes from each controller's `@PreAuthorize` annotation and the `PatientAccessGuard` calls in the service layer. The two agreed for every endpoint. The script then verified the same matrix against the running stack through the gateway (Section 2).

## 2. Endpoint by role matrix (verified through the gateway)

Callers: anonymous (no token) and an expired token signed with the stack's own secret get 401 on every row. "own" is the seed patient 100000 (`paul.patient`), "other" is patient 100001 (`priya.patient`) asking for patient 100000's data. `2xx` means allowed. For writes, an allowed role sends a malformed body and must get 400 or 404 (role check passed, nothing written); a refused role sends a well-formed body aimed at a missing record and must get 403.

| Endpoint | ADMIN | DOCTOR | RADIOLOGIST | PATIENT own | PATIENT other |
|---|---|---|---|---|---|
| `GET /api/auth/me` | 2xx | 2xx | 2xx | 2xx | 2xx |
| `GET /api/patients` (search) | 2xx | 2xx | 2xx | 403 | 403 |
| `GET /api/patients/{id}` | 2xx | 2xx | 2xx | 2xx | 403 |
| `GET /api/patients/{id}/history` | 2xx | 2xx | 2xx | 2xx | 403 |
| `GET /api/patients/{id}/exists` | 2xx | 2xx | 2xx | 403 | 403 |
| `GET /api/patients/count` | 2xx | 403 | 403 | 403 | 403 |
| `POST /api/patients` | 400 | 403 | 403 | 403 | 403 |
| `PUT /api/patients/{id}` | 400 | 403 | 403 | 403 | 403 |
| `DELETE /api/patients/{id}` (missing ID) | 404 | 403 | 403 | 403 | 403 |
| `GET /api/staff` | 2xx | 403 | 403 | 403 | 403 |
| `GET /api/staff/{id}` | 2xx | 2xx | 2xx | 403 | 403 |
| `GET /api/staff/count` | 2xx | 403 | 403 | 403 | 403 |
| `POST /api/staff` | 400 | 403 | 403 | 403 | 403 |
| `PUT /api/staff/{id}` | 400 | 403 | 403 | 403 | 403 |
| `DELETE /api/staff/{id}` (missing ID) | 404 | 403 | 403 | 403 | 403 |
| `GET /api/images?patientId=` | 2xx | 2xx | 2xx | 2xx | 403 |
| `GET /api/images` (no patient filter) | 2xx | 2xx | 2xx | 2xx (own only) | 2xx (own only) |
| `GET /api/images/{id}` | 2xx | 2xx | 2xx | 2xx | 403 |
| `GET /api/images/{id}/content` | 2xx | 2xx | 2xx | 2xx | 403 |
| `POST /api/images` | 400 | 403 | 400 | 403 | 403 |
| `GET /api/workflow/tasks?patientId=` | 2xx | 2xx | 2xx | 2xx | 403 |
| `GET /api/workflow/tasks` (no patient) | 400 | 400 | 400 | 2xx (own) | 2xx (own) |
| `GET /api/workflow/tasks/{id}` | 2xx | 2xx | 2xx | 403 | 403 |
| `POST /api/workflow/tasks` | 400 | 400 | 403 | 403 | 403 |
| `GET /api/reports?patientId=` | 2xx | 2xx | 2xx | 2xx (confirmed only) | 403 |
| `GET /api/reports` (no patient) | 2xx | 2xx | 2xx | 2xx (own confirmed) | 2xx (own confirmed) |
| `GET /api/reports/{id}` confirmed | 2xx | 2xx | 2xx | 2xx | 403 |
| `GET /api/reports/{id}` draft | 2xx | 2xx | 2xx | 404 | 403 |
| `GET /api/reports/pending` | 403 | 2xx | 403 | 403 | 403 |
| `POST /api/reports` | 403 | 403 | 400 | 403 | 403 |
| `PUT /api/reports/{id}` (revise) | 403 | 403 | 400 | 403 | 403 |
| `PUT /api/reports/{id}/confirm` (already confirmed) | 403 | 409 | 403 | 403 | 403 |
| `GET /api/billing/patients/{id}` | 2xx | 2xx | 403 | 2xx | 403 |
| `GET /api/billing/summary` | 2xx | 403 | 403 | 403 | 403 |
| `GET /api/billing/tariff` | 2xx | 2xx | 2xx | 2xx | 2xx |
| `GET /api/audit` | 2xx | 403 | 403 | 403 | 403 |

Not in the table:
- Revoked sessions are covered by R02 (`scripts/revocation-check.sh`, re-run here: PASS).
- `/internal/users` is not routed by the gateway (R04, `scripts/exposure-check.sh`, re-run here: PASS).
- Revising another radiologist's draft (403) is a service-layer rule, tested by `DiagnosisServiceImplTest.onlyTheAuthorMayRevise`.

Clients: the React routes (`ProtectedRoute`, TRD Section 12) only hide screens. Every decision above is made by the services, so a client that calls the API directly gets the same answers (verified by the script, which calls the gateway directly). The CLI shows a message chosen from the server's status (403, 409) and makes no access decision of its own.

## 3. Review findings (before the change)

| # | Found | Verdict |
|---|---|---|
| 1 | Role checks and ownership checks matched the documented policy on all 36 endpoints | Correct |
| 2 | Patient views: report lists are confirmed only; a draft by ID is 404; image and task lists without a patient ID are limited to the caller; history report entries come from diagnosis-service under the patient's own token, so drafts are never included | Correct |
| 3 | The ownership 403 said "Access to patient 100000 is not allowed". For a report (numeric ID) or image looked up by its own ID, that told the caller which patient owns the record | Disclosure: fixed |
| 4 | A 403 from a role check (`@PreAuthorize`) produced no audit record (documented in TRD 7.10 as a prototype limit) | Gap: fixed |
| 5 | A radiologist refused when revising another radiologist's draft produced no audit record | Gap: fixed |
| 6 | Staff list and search reads that name no patient (`GET /api/patients`, `GET /api/images` and `GET /api/reports` without `patientId`, `GET /api/reports/pending`) produced no audit record, so a patient's audit trail did not show that their name or draft report appeared in a staff list | Gap: fixed |
| 7 | Request-body and multipart validation runs before the role check (Spring binds and validates arguments before method security). A refused role sending a malformed body gets 400 with field names instead of 403, and the refusal is not audited | Accepted, see Section 6 |
| 8 | A patient's history and task list show the billed "image reviewed, report N drafted" task. The patient can see that a draft exists and what it cost, but not its findings or diagnosis (the draft itself is 404 for them) | Accepted: the charge must be explainable to the patient who pays it |
| 9 | Aggregate reads (`/api/patients/count`, `/api/staff/count`, `/api/billing/summary`) and staff records are not audited | Accepted: no patient is identified |
| 10 | A second confirmation (409) is not audited | Accepted: a rejected state change, not an access to data; the first confirmation is audited as UPDATE |
| 11 | Audit-service down: services keep serving and buffer audit events in their outbox (R03, ADR-P4); a failure to store the audit event locally fails the request | Correct, verified (Section 5) |
| 12 | History with a downstream service down: `partial=true` with a warning; ownership is applied before any downstream call | Correct, verified (Section 5) |
| 13 | Audit records hold IDs only (actor, resource, patient); no record contained clinical text | Correct |

## 4. Change

1. `ims-common`, `AccessAuditor` (new) has two operations:
   - `denied(resourceType, resourceId, patientId)` publishes a DENIED event attributed to the current caller.
   - `listRead(resourceType, resourceId, patientIds)` publishes one READ event per distinct patient in a result, through `AuditPublisher.publishAll`. In services with a database, `OutboxAuditPublisher.publishAll` stores the whole list in one transaction.
   - Resource IDs are cut to the 64 characters `audit_record` stores.
2. `PatientAccessGuard`:
   - The 403 message is now the same for every refusal: "You may only access your own patient records".
   - `recordDenied` and `recordListRead` delegate to `AccessAuditor`, so services need no new dependency.
3. `GlobalExceptionHandler`:
   - A role refusal (`AccessDeniedException`) is published as DENIED with resource type `ENDPOINT` and resource ID "METHOD path", e.g. `GET /api/patients/count`.
   - If that audit write fails, the 403 is still returned and the failure is logged at ERROR, since nothing was served.
   - audit-service audits refusals of `/api/audit` itself.
4. Services:
   - patient-service: search records `READ PATIENT search` for each patient on the returned page.
   - imaging-service and diagnosis-service: a staff list without a patient filter records `READ IMAGE query` or `READ REPORT query` for each patient in the result; the pending list records `READ REPORT pending`.
   - diagnosis-service: revising another radiologist's draft records `DENIED REPORT <id>` with the owning patient.
5. Javadoc of `AuditPublisher` corrected: it said implementations never throw, but the outbox publisher fails closed (R03).

## 5. Results

`scripts/access-audit-check.mjs` against the same stack, before (images from `c1ad1ab`) and after the rebuild:

| Section | Before | After |
|---|---|---|
| 1. Matrix, 36 endpoints x 7 callers (252 checks) | 252 PASS | 252 PASS |
| 2. Patient views and disclosure (11 checks) | 9 PASS, 2 FAIL (owner ID in the 403 for a report and for an image) | 11 PASS |
| 3. Audit records (13 checks; the search-by-ID check was added after the before run) | 6 FAIL: role refusals (3), staff search, pending list, staff image list | 13 PASS |
| 4. Audit-service stopped | PASS: refusal 403, own read 200, audit trail 5xx, both events arrive after restart | PASS |
| 5. diagnosis-service stopped | PASS: history 200 with `partial=true`, tasks and costs present, other patient still 403 | PASS |
| Total | 277 PASS, 8 FAIL | 286 PASS, 0 FAIL |

Examples of records written during the after run (`GET /api/audit`, IDs only):

| Action | Resource | Actor | Source |
|---|---|---|---|
| DENIED | `ENDPOINT GET /api/patients/count` | user 4 (PATIENT) | patient-service |
| DENIED | `ENDPOINT GET /api/audit` | user 4 (PATIENT) | audit-service |
| DENIED | `ENDPOINT PUT /api/reports/2` | user 2 (DOCTOR) | diagnosis-service |
| DENIED | `REPORT 1`, patient 100000 | user 5 (PATIENT) | diagnosis-service |
| READ | `PATIENT search`, patient 100000 | user 2 (DOCTOR) | patient-service |
| READ | `REPORT pending`, patient 100000 | user 2 (DOCTOR) | diagnosis-service |
| READ | `IMAGE query`, patient 100000 | user 3 (RADIOLOGIST) | imaging-service |

Regression on the rebuilt stack:

| Check | Result |
|---|---|
| `scripts/smoke-test.sh` | PASS, CT flow £252.00 (3 tasks) |
| `scripts/exposure-check.sh` (R04) | PASS |
| `scripts/revocation-check.sh` (R02) | PASS |
| `scripts/event-delivery-check.sh` (R03) | Not re-run: it needs the dev override, and R05 changes no event producer. The outbox path used by the new audit events is covered by section 4 of the R05 script and by `OutboxAuditPublisherTest` |
| Maven `package` (all modules, tests included) | BUILD SUCCESS, 313 server tests (was 304) plus 31 CLI tests: ims-common 102 (+6), api-gateway 13, auth 32, patient 38, staff 20, imaging 32 (+1), workflow 19, diagnosis 24 (+2), billing 26, audit 7 |

### Automated tests

| Test | What it proves |
|---|---|
| `AccessAuditorTest` (4) | refusals attributed to the caller; one READ per distinct patient; empty lists publish nothing; long resource IDs cut to 64 |
| `OutboxAuditPublisherTest.listReads_inAReadOnlyTransaction_areStoredTogether`, `listReads_bufferUnavailable_storeNoneAndFail` | list events are stored in one transaction and fail closed |
| `ImsCommonAutoConfigurationTest.wrongRole_returns403ApiError` | a role refusal is published as `DENIED ENDPOINT GET /api/admin-only` |
| `ImsCommonAutoConfigurationTest.patientReadingOtherPatient_returns403AndPublishesDenied` | the 403 carries the generic message |
| `PatientServiceImplTest.searchPatients_numericQuery_looksUpById` | search records `READ PATIENT search` per listed patient |
| `ImageServiceImplTest.listImages_staffWithoutPatientFilter_auditsEachPatientInThePage` | one READ per distinct patient, nothing per image |
| `DiagnosisServiceImplTest.staffListAcrossPatientsIsAuditedOncePerPatient`, `pendingListIsAuditedPerPatient`, `onlyTheAuthorMayRevise` | report lists and the pending list are audited per patient; a refused revision is DENIED |

## 6. Remaining limitations

- Validation runs before the role check (finding 7, also noted for `/internal/users` in R04). No data is written or returned, but a refused caller learns field names and the attempt is not audited. Fixing it would need URL-level role rules in each service's security filter chain in addition to the annotations. That is recorded here rather than duplicated in eight services.
- A list read is recorded per patient, not per record. The trail shows that a staff member saw a list containing a patient's records, not which images or reports were on screen.
- The audit trail is append-only in the application, but the `audit_svc` database login can still change rows (R04: one login per service). Tamper evidence (hash chain, WORM storage) is future work.
- The audit store keeps no request correlation ID. Records are matched to logs by time, actor and resource ID.
- Audit-service availability: while it is down, records wait in each service's outbox and the audit trail cannot be read (502/503 through the gateway). Nothing is lost (Section 5).

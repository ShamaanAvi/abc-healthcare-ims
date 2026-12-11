# PRD: ABC Healthcare Image Management System (IMS) Prototype

| Field | Value |
|---|---|
| Module | CI7250 Software Architecture and Programming Models |
| Assessment | CWK Part 2, Practical Report (50% of module) |
| Deadline | 15 January 2027, 23:59 |
| Author | Shaamil |
| Design source | CWK1 Research Report (`Shaamil_CWK1_Research_Report.docx`) |
| Companion docs | `TRD.md` (how to build), `CLAUDE.md` (rules for the coding agent), `IMPLEMENTATION_PLAN.md` (task order), `PRESENTATION_AND_DEMO_GUIDE.md` (slides and video) |

---

## 1. Purpose

Build a working, demonstrable prototype of the service-oriented IMS designed in CWK1. The prototype must prove, in running code, that the CWK1 architecture works: independent services with their own data, published interfaces, an API gateway, asynchronous events for the image-to-diagnosis-to-billing workflow, and two different clients talking to the same server.

The prototype is judged by the CWK2 rubric, so every requirement below is tagged with the rubric line it earns marks for.

## 2. Marking rubric this PRD is built around

| Rubric area | Weight | Rubric lines | Where this PRD covers it |
|---|---|---|---|
| Implementation: Coding Fundamentals | 30 | OO concepts, classes, method invocation, storage, interaction and selection, variables / header box / comments | Section 7, Section 8 (C-1 to C-8) |
| Implementation: Services/Components Integration | 50 | Functionality, completeness, service orientation, components, interfaces | Sections 5, 6, 8 (S-1 to S-8) |
| Presentation / demo | 20 | Quality, presentation, technology, traceability from design to code | Section 10, `PRESENTATION_AND_DEMO_GUIDE.md` |

## 3. Background (from CWK1)

ABC Healthcare's legacy IMS is a LAN-based monolith. CWK1 recommended a hybrid architecture: **service-oriented microservices** at system level, **layered OO design** inside each service, and **event-driven integration** for the workflow. The prototype implements that design locally with Docker Compose. It does not deploy to AWS (that is described in CWK1 Section 5), but it is built so that it could be (containers, PostgreSQL, RabbitMQ, a swappable S3 storage adapter).

## 4. Users and personas

| Persona | Role constant | Goals in the prototype |
|---|---|---|
| Administrator ("Alice Admin") | `ADMIN` | Register and delete patients and staff, see total patients and total cost, view audit log |
| Radiologist ("Raj Radiologist") | `RADIOLOGIST` | Upload and classify images, draft diagnostic reports |
| Doctor ("Dana Doctor") | `DOCTOR` | View a patient's date-ordered history, confirm draft reports |
| Patient ("Paul Patient") | `PATIENT` | View own history and own costs only |

## 5. Scope

### 5.1 In scope (must be demonstrable)

1. Eight business services: **auth, patient, staff, imaging, workflow, diagnosis, billing, audit**.
2. Infrastructure services: **api-gateway** (Spring Cloud Gateway) and **discovery-server** (Eureka).
3. Shared library **ims-common** holding only event contracts, security helpers and the error model.
4. Two clients: **web-client** (React + TypeScript) and **cli-client** (Java console app).
5. PostgreSQL (one database per service), RabbitMQ (events), local file storage for images (S3/MinIO adapter optional).
6. One-command start with `docker compose up --build`.
7. Seed data so the demo works immediately.

### 5.2 Out of scope

AWS deployment, real DICOM parsing, image viewers beyond showing the uploaded file, AI diagnosis, payments, email, password reset, MFA, mobile app. These are mentioned in the presentation as "future work, designed in CWK1".

## 6. Functional requirements and user stories

IDs match CWK1 Table 7 exactly. Keep them; they are the traceability thread.

| ID | User story | Acceptance criteria | Service | Priority |
|---|---|---|---|---|
| FR1 | As an admin I can register a patient with name, address, date of birth, contact details and conditions so they have an account. | `POST /api/patients` returns 201 with a numeric `id` ≥ 100000; login is created for the patient; patient appears in list. | patient (+auth) | Must |
| FR2 | As an admin I can update and delete a patient. | `PUT` updates fields; `DELETE` sets status `INACTIVE`, disables the login, hides the patient from list and count; data remains in DB (retention). | patient (+auth) | Must |
| FR3 | As an admin I can add, update and delete doctors and radiologists. | `POST /api/staff` with `staffType` `DOCTOR` or `RADIOLOGIST` returns numeric `id` ≥ 500000 and creates a login; `DELETE` deactivates. | staff (+auth) | Must |
| FR4 | As any user I log in and only see what my role allows. | `POST /api/auth/login` returns JWT; wrong role gets 403; no token gets 401; patient reading another patient gets 403 and an audit event. | auth, gateway, all | Must |
| FR5 | As a radiologist I upload an image for a patient. | `POST /api/images` multipart (png, jpg, dcm; ≤ 50 MB) returns 201 with UUID; file stored under a UUID key; unknown patient gives 404. | imaging | Must |
| FR6 | As a radiologist I classify the image by modality and disease. | Request must include `modality` ∈ {MRI, CT, XRAY} and `diseaseCategory` ∈ {LUNG_CANCER, BRAIN_CANCER, BREAST_CANCER, FRACTURE, OTHER}; filterable via query params. | imaging | Must |
| FR7 | As the system I record every workflow step as a time-stamped task. | Upload, report draft and report confirm each create exactly one `WorkflowTask` automatically via events within 2 s. | workflow | Must |
| FR8 | As a radiologist I draft a diagnostic report for an image. | `POST /api/reports` creates report with status `DRAFT`, linked to image and patient. | diagnosis | Must |
| FR9 | As a doctor I confirm a draft report. | `PUT /api/reports/{id}/confirm` sets `CONFIRMED`, `confirmedBy`, `confirmedAt`; confirming again gives 409; confirmed report cannot be edited. | diagnosis | Must |
| FR10 | As finance I see the cost of each task and each patient's total. | Each `TaskRecorded` event creates one `Charge` using the tariff (CWK1 Table 11); `GET /api/billing/patients/{id}` returns charges + total. Duplicate events do not double-charge. | billing | Must |
| FR11 | As an admin I see total number of patients and total cost. | `GET /api/patients/count` and `GET /api/billing/summary` return correct numbers; shown on admin dashboard and in CLI. | patient, billing | Must |
| FR12 | As a doctor or patient I see the patient history ordered by date. | `GET /api/patients/{id}/history` merges tasks, reports and charges into one list sorted by timestamp (newest first, with option `order=asc`), plus total cost. | patient | Must |
| FR13 | As staff I can query patients and images by attributes. | Patients by name fragment or ID; images by patientId, modality, diseaseCategory, date range. | patient, imaging | Should |
| FR14 | As the business I can reach the system from different clients. | Same API used by web client and CLI client; both shown in demo. Verified in Phase 8R R06 (same data and refusals in both clients, `scripts/client-consistency-check.sh`); a third client, the JavaFX desktop client (TRD 13a), was added as a second graphical interface (Shaamil's decision, 2026-12-11); the interpretation is recorded as a position, not an approval (`docs/remediation/R06-clients.md` section 5). | gateway, clients | Must |
| FR15 | As a DPO I can see who accessed patient data. | Reads and changes of patient data publish `AuditEvent`; `GET /api/audit?patientId=` lists them (ADMIN only). | audit | Should |
| FR16 | As a doctor I can record a consultation task. | `POST /api/workflow/tasks` with `taskType=CONSULTATION` creates task and charge (£60). | workflow | Could |

### 6.1 Tariff (must match CWK1 Table 11)

| Task type | Base (GBP) | XRAY ×1.0 | CT ×1.8 | MRI ×2.5 |
|---|---|---|---|---|
| IMAGE_UPLOAD | 20.00 | 20.00 | 36.00 | 50.00 |
| IMAGE_REVIEW | 80.00 | 80.00 | 144.00 | 200.00 |
| REPORT_CONFIRMATION | 40.00 | 40.00 | 72.00 | 100.00 |
| CONSULTATION | 60.00 | 60.00 (no modality multiplier) | | |

Worked example for the demo: one CT image uploaded, reported and confirmed = 36 + 144 + 72 = **£252.00**.

## 7. Non-functional requirements for the prototype

| ID | Requirement | Verification |
|---|---|---|
| NFR1 | Passwords hashed with BCrypt; JWT signed; tokens expire after 60 minutes. | Inspect DB; decode token. |
| NFR2 | Patient can access only own data; image storage keys are UUIDs with no names. | Demo step; inspect storage folder. |
| NFR4 | Metadata endpoints respond < 500 ms locally. | Timings in demo / logs. |
| NFR5 | Imaging service can run 2 instances behind the gateway. | `docker compose up --scale imaging-service=2` and show Eureka. |
| NFR6 | Each service builds and runs on its own; unit tests for core logic. | `mvn -pl <service> test`. |
| NFR7 | Every service exposes OpenAPI docs. | `/swagger-ui.html` per service. |
| NFR9 | All services containerised. | `docker compose ps`. |
| NFR-Q1 | Every source file starts with a header box comment and traces to FR/CWK1 figure. | Code review. |
| NFR-Q2 | Consistent error JSON `{timestamp,status,error,message,path}`. | Call with bad input. |

## 8. Rubric-driven quality requirements

### 8.1 Coding fundamentals (30 marks)

| ID | Rubric line | What the code must visibly show |
|---|---|---|
| C-1 | Use of OO concepts | Abstract `Person` (`@MappedSuperclass`) extended by `Patient`; abstract `MedicalStaff` with `Doctor` and `Radiologist` subclasses (JPA single-table inheritance); polymorphic `canConfirmReports()`; encapsulation (private fields, behaviour methods like `DiagnosticReport.confirm()`); composition (`Address` `@Embeddable`). |
| C-2 | Use of classes | Clear class per responsibility: entity, repository, service, controller, DTO (Java `record`), mapper, exception, config. |
| C-3 | Use of method invocation | Layered calls controller → service → repository; inter-service calls via HTTP interface clients; strategy invocation in billing. |
| C-4 | Use of storage | PostgreSQL via Spring Data JPA (one DB per service), file storage via `ImageStorage`, RabbitMQ durable queues. |
| C-5 | Interaction and selection | REST + web UI forms + CLI menu with `switch`; validation branches; `switch` on `ImageModality` in pricing factory; role-based branching. |
| C-6 | Variables, header box, comments | Meaningful names, constants for magic numbers, header box on every file, Javadoc on public methods, `// Traces: FRx` comments at key points. |
| C-7 | Error handling | Custom exceptions + `@RestControllerAdvice`. |
| C-8 | Tests | JUnit 5 unit tests for pricing, report confirmation, patient service, history merge. |

### 8.2 Services / components integration (50 marks)

| ID | Rubric line | What must exist |
|---|---|---|
| S-1 | Functionality | All Must FRs working end to end through the gateway. |
| S-2 | Completeness | All 10 backend modules + 2 clients run from one compose file with seed data; README complete. |
| S-3 | Use of service orientation | Gateway, service registry, database per service, stateless services, REST contracts, async events, API composition for history. |
| S-4 | Use of components | Maven multi-module; `ims-common` shared component; swappable `ImageStorage` components (Local and S3) chosen by Spring profile; pricing strategy components. |
| S-5 | Use of interfaces | Java interfaces for `ImageStorage`, `PricingStrategy`, repositories, `@HttpExchange` clients (`PatientClient`, `ImagingClient`, `WorkflowClient`, `DiagnosisClient`, `BillingClient`, `AuthClient`), service interfaces (`PatientService` interface + `PatientServiceImpl`), OpenAPI contracts. |

## 9. Seed data (must exist on first start)

| Account | Username / password | Linked ID |
|---|---|---|
| Admin | `admin` / `Admin@123` | n/a |
| Doctor | `dana.doctor` / `Doctor@123` | staff 500000 |
| Radiologist | `raj.radiologist` / `Radio@123` | staff 500001 |
| Patient | `paul.patient` / `Patient@123` | patient 100000 |
| Patient | `priya.patient` / `Patient@123` | patient 100001 |
| Patient | `peter.patient` / `Patient@123` | patient 100002 |

Plus: one sample X-ray image and one CT image for patient 100000, one draft and one confirmed report, and the resulting tasks and charges, so the history and totals screens are not empty. Put sample image files in `seed/images/` (generated placeholder PNGs are fine; no real patient images).

## 10. Demo scenarios (these drive the video)

1. **Start**: `docker compose up --build`, show Eureka dashboard with all services registered, RabbitMQ console with queues.
2. **Admin (web)**: log in, dashboard shows total patients and total cost; register patient "Grace Hopper", note the numeric ID; register a radiologist; delete a patient and show the count drop.
3. **Radiologist (web)**: upload a CT image for Grace, classify as `LUNG_CANCER`; draft a report.
4. **Doctor (web)**: open Grace's history (date-ordered: upload, review); confirm the report; show the confirm-again 409 message.
5. **Events**: show RabbitMQ message counts / service logs proving workflow and billing reacted.
6. **Billing**: Grace's total is £252.00; system total updated.
7. **Patient (web)**: log in as Paul, see own history; try another patient's URL, get "Access denied"; admin audit view shows the denied attempt.
8. **CLI client**: log in as admin, list patients, count patients, total cost, view history for a patient. Same data, different client.
9. **Resilience (optional, strong marks)**: stop billing-service, upload an image, restart billing, show the charge appears (queued event).
10. **Scaling (optional)**: `--scale imaging-service=2`, show two instances in Eureka.

## 11. Deliverables (submission format from module guidance)

One zip named **`Shaamil_CWK2_Practical_Report.zip`** containing:

```
Shaamil_CWK2_Practical_Report/
├── code/                      # the whole repository (no node_modules, no target/)
├── Shaamil_CWK2_Presentation.pptx
├── Shaamil_CWK2_Demo.mp4      # short recorded demo (aim 6 to 8 minutes)
└── README.md                  # install, configure, run, credentials, GAI acknowledgement
```

## 12. Success criteria

- All Must FRs pass the acceptance criteria above through the gateway.
- `docker compose up --build` on a clean machine starts everything in under 5 minutes.
- Every class/interface named in CWK1 Figure 3 exists in code with the same name.
- Presentation follows the 4-part structure in the module guidance (CWK1 architecture overview, technology justification, code snapshots, UI snapshots).
- README contains the "Acknowledgement of GAI Contribution" section.

## 13. Risks

| Risk | Mitigation |
|---|---|
| Spring Boot 4 / Spring Cloud 2025.1 dependency friction | Pin versions from start.spring.io; fallback ADR to Boot 3.5.x + Cloud 2025.0.x documented in TRD. |
| Too many containers for a laptop | Set `-Xmx256m` per JVM; total < 6 GB RAM. |
| Time | Follow `IMPLEMENTATION_PLAN.md` order; Musts first; audit and CLI after core flow works. |

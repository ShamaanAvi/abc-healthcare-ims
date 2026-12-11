# CWK1 design compared with the CWK2 code

Resolves R00 open question 1 (`docs/remediation/R00-baseline.md`, section 8) and the first R00 task in `Remediation.md` ("Compare the original CWK1 report with the repository diagrams, service boundaries, entities, APIs, tariff ...").

- **Source:** Shaamil's CWK1 research report (`Shaamil_CWK1_Research_Report.docx`), read on 2026-12-12. Figure 2 (component diagram), Figure 3 (class diagram) and Tables 10 to 13 are used here. Table 10 lists the services, Table 11 the tariff, Table 12 the endpoints and Table 13 the traceability.
- **Where the report is kept:** a local copy is in `docs/cwk1-source/`, and that folder is gitignored. The GitHub repository is public, so the submitted report is not committed. That keeps it from being copied or matched by a plagiarism checker against the student's own submission. The comparison below quotes only names, values and short phrases from it.
- **Method:** each name in the figures and tables was looked up in the code (`git ls-files`, `grep`). Fields, methods and enum values were read from the source files. Tariff values were read from `Tariff` and the pricing strategies. Endpoints were read from the controller mappings, and roles from the R05 access matrix (`docs/remediation/R05-access-audit.md`), which `scripts/access-audit-check.mjs` checks against the running stack.
- **Verdict key:** **Match** means the same name and the same meaning. **Extended** means a match with extra members or values that the design does not forbid. **Deviation** means the code differs on purpose, and the reason is given. **Gap** means the design asks for something the code does not do.

## 1. Summary

| Area | Result |
|---|---|
| Figure 3 classes, interfaces and enums (24 names) | 24 of 24 exist under the CWK1 name. 4 deviations, all deliberate (section 2) |
| Figure 2 components, interfaces and connectors | All 8 services, gateway, registry, broker (`ims.events`) and the 9 databases present. 1 naming gap **fixed** (`IReportAPI`), 1 gap **open** (gateway rate limiting) |
| Table 10 service boundaries | Match, one service per bounded context, each owning the listed data |
| Table 11 tariff | Match, every value and multiplier (section 4) |
| Table 12 endpoints | Every endpoint present. Some roles are wider or narrower than Table 12; each one is listed with its reason (section 5) |
| Table 13 traceability | 10 of 10 rows traceable; one class name differs by convention (`PatientHistoryDto` is `PatientHistoryResponse`) |

## 2. Figure 3 (class diagram)

| CWK1 element | Code | Verdict |
|---|---|---|
| `UserAccount` (id, username, passwordHash, role, personId) | `auth-service/.../auth/domain/UserAccount.java` | Extended: adds `enabled` and `createdAt`, and `disable()` (needed for R02 revocation) |
| `Role` {ADMIN, DOCTOR, RADIOLOGIST, PATIENT} | `auth/domain/Role.java` | Match |
| «abstract» `Person` (id, fullName, address, dateOfBirth, email, phone, createdAt; `getDisplayName()`) | `patient-service/.../domain/Person.java` and `staff-service/.../domain/Person.java`, both `@MappedSuperclass` | Deviation 1 and 2 (below) |
| «value object» `Address` (line1, city, postcode, country) | `Address.java` in patient-service and staff-service, `@Embeddable` | Match (composition kept: `Person` owns an `Address`) |
| `Patient` (nhsNumber, conditions, status; `addCondition`) | `patient/domain/Patient.java` | Extended: adds `deactivate()`, `isActive()`, `updateDetails()` |
| `PatientStatus` | `patient/domain/PatientStatus.java` {ACTIVE, INACTIVE} | Match (values are not drawn in Fig. 3; they follow the "logical delete" in CWK1 section 4.13) |
| «abstract» `MedicalStaff` (registrationNumber, department; abstract `canConfirmReports()`) | `staff/domain/MedicalStaff.java` | Extended: adds `status`, `deactivate()` and abstract `getStaffType()` / `getSpecialisation()` |
| `Doctor` (specialty; `canConfirmReports()`) | `staff/domain/Doctor.java` (returns `true`) | Match |
| `Radiologist` (subSpecialty; `canConfirmReports()`) | `staff/domain/Radiologist.java` (returns `false`) | Match |
| `MedicalImage` (id UUID, patientId, modality, diseaseCategory, bodyPart, storageKey, uploadedBy, uploadedAt) | `imaging/domain/MedicalImage.java` | Extended: adds `originalFilename`, `contentType`, `sizeBytes` |
| `ImageModality` {MRI, CT, XRAY} | `imaging/domain/ImageModality.java`; a copy in billing-service | Match (copy: deviation 2) |
| `DiseaseCategory` {LUNG_CANCER, BRAIN_CANCER, BREAST_CANCER, FRACTURE, OTHER} | `imaging/domain/DiseaseCategory.java` | Match |
| `WorkflowTask` (id, patientId, imageId, taskType, modality, performedBy, timestamp) | `workflow/domain/WorkflowTask.java` | Extended: adds `reportId`, `notes`, `sourceEventId` (idempotent event handling, R03). Deviation 3 on `modality` |
| `TaskType` {IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION, CONSULTATION} | `workflow/domain/TaskType.java`; a copy in billing-service | Match |
| `DiagnosticReport` (id, patientId, imageId, radiologistId, findings, diagnosis, status, confirmedBy, confirmedAt; `confirm(Long doctorId)`) | `diagnosis/domain/DiagnosticReport.java` | Extended: adds `createdAt`, `updatedAt`, `modality`, `version`, `revise()`. `confirm` refuses a confirmed report (`// Traces: FR9`) |
| `ReportStatus` | `diagnosis/domain/ReportStatus.java` {DRAFT, CONFIRMED} | Match |
| `PatientAccount` (patientId, charges; `getTotalCost()`) | `billing/domain/PatientAccount.java` | Match (aggregation of `Charge`); built on read, not stored (deviation 4) |
| `Charge` (id, patientId, taskId, amount, createdAt) | `billing/domain/Charge.java` | Extended: adds `taskType`, `modality` |
| «interface» `PricingStrategy` (`calculate(TaskType): BigDecimal`) | `billing/pricing/PricingStrategy.java`, same signature | Extended: adds `modality()` so the factory can select a strategy |
| `XRayPricing`, `CtPricing`, `MriPricing` | `billing/pricing/*.java`, through the abstract `ModalityPricingStrategy` | Match. The extra abstract class is the "abstract class + inheritance" required by CLAUDE.md; `BaseTariffPricing` covers consultations (Table 11 note) |
| «interface» `ImageStorage` (`store(key, bytes)`, `load(key)`, `delete(key)`) | `imaging/storage/ImageStorage.java` | Match in intent. Streams instead of `byte[]` (`store(key, InputStream, size, contentType)`, `load` returns `InputStream`) so a large image is never held in memory whole |
| `LocalImageStorage`, `S3ImageStorage` | `imaging/storage/*.java` | Match (Adapter pattern, chosen by profile, ADR-P5, R07) |

Deviations, each deliberate:

1. **`Person.id`.** Figure 3 puts `id` in `Person`. The code declares `public abstract Long getId()` in `Person` and keeps the field in `Patient` and `MedicalStaff`. Each has its own ID sequence (patients from 100000, staff from 500000, CWK1 section 4.12), and that is clearer when the ID lives on the subclass that owns the sequence.
2. **`Person`, `Address`, `ImageModality` and `TaskType` appear in two services.** CWK1 section 4.9 says "each class lives in the service that owns it". `Person` and `Address` are needed by both patient-service and staff-service. Shared JPA entities would break database-per-service (CLAUDE.md golden rule 5), so each service has its own copy. Billing keeps its own `ImageModality` and `TaskType` for the same reason.
3. **`WorkflowTask.modality` is a `String`.** Figure 3 types it as `ImageModality`. The workflow-service has no `ImageModality` enum of its own, and the event contracts in `ims-common` carry modality as text (TRD section 6). The value is copied from the event unchanged.
4. **`PatientAccount` is built on read.** It is composed from the stored `Charge` rows when a bill is requested, so the total can never disagree with the charges.

## 3. Figure 2 (component diagram) and Table 10 (services)

| CWK1 element | Code | Verdict |
|---|---|---|
| React Web Client, Admin CLI Client | `web-client`, `cli-client` | Match. `desktop-client` (JavaFX, Phase 8R R06) is an addition the figure does not show |
| API Gateway: routing, JWT validation | `api-gateway` (Spring Cloud Gateway, `JwtGatewayFilter`) | Match |
| API Gateway: rate limiting | not implemented | **Gap, open.** Recorded in `docs/future-work.md`; CLAUDE.md golden rule 10 rules out adding Redis for the prototype |
| Service Registry (Eureka) | `discovery-server` | Match |
| Auth Service / IAuthAPI | `AuthController`, `AuthService` | Match |
| Patient Service / IPatientAPI, IHistoryAPI | `PatientController`, `PatientService`; `PatientHistoryController`, `PatientHistoryService` | Match |
| Staff Service / IStaffAPI | `StaffController`, `StaffService` | Match |
| Imaging Service / IImageAPI | `ImageController`, `ImageService` | Match |
| Workflow Service / IWorkflowAPI | `WorkflowController`, `WorkflowService` | Match |
| Diagnosis Service / IReportAPI | `ReportController`, `DiagnosisService` | **Fixed** on 2026-12-12: the headers of `ReportController`, `DiagnosisService` and `DiagnosisClient`, and two `docs/traceability.md` rows, cited "IDiagnosisAPI". They now cite `IReportAPI`, the CWK1 name |
| Billing Service / IBillingAPI | `BillingController`, `BillingService` | Match |
| Audit Service / IAuditAPI | `AuditController`, `AuditService` | Match |
| Message Broker (RabbitMQ), `ims.events` topic exchange | `CommonRabbitConfig`, `ImsQueues` | Match. Dead-letter exchange `ims.dlx` added in R03 |
| Events `ImageUploaded`, `ReportDrafted` / `ReportConfirmed`, `TaskRecorded`, `AuditEvent` | `ImageUploadedEvent`, `ReportDraftedEvent`, `ReportConfirmedEvent`, `TaskRecordedEvent`, `AuditEvent` in `ims-common/events` | Match (the `Event` suffix is the Java record name) |
| Sync REST for history composition (Patient to Workflow, Diagnosis, Billing) | `WorkflowClient`, `DiagnosisClient`, `BillingClient` (HTTP Service Clients) | Match |
| Data tier: auth_db, patient_db, staff_db, imaging_db, workflow_db, diagnosis_db, billing_db, audit_db, object store | 8 databases in one PostgreSQL container (ADR-P3); local volume or S3 / MinIO (ADR-P5) | Match. One container instead of eight is a prototype choice recorded in ADR-P3 |

Table 10 (services derived from bounded contexts) matches: the same eight services, each owning the data listed there.

## 4. Table 11 (tariff)

| Task type | CWK1 base | Code (`Tariff`) | X-ray x1.0 | CT x1.8 | MRI x2.5 |
|---|---|---|---|---|---|
| IMAGE_UPLOAD | 20.00 | `IMAGE_UPLOAD = 20.00` | 20.00 | 36.00 | 50.00 |
| IMAGE_REVIEW | 80.00 | `IMAGE_REVIEW = 80.00` | 80.00 | 144.00 | 200.00 |
| REPORT_CONFIRMATION | 40.00 | `REPORT_CONFIRMATION = 40.00` | 40.00 | 72.00 | 100.00 |
| CONSULTATION | 60.00 | `CONSULTATION = 60.00` | 60.00 | 60.00 | 60.00 |

The multipliers are `XRayPricing.MULTIPLIER = 1.0`, `CtPricing.MULTIPLIER = 1.8` and `MriPricing.MULTIPLIER = 2.5`. Consultations are charged at base cost by `BaseTariffPricing`, as the note under Table 11 says. Verdict: **Match**. Checked by `PricingStrategyTest` and on the running stack by the smoke test: the CT flow is 36.00 + 144.00 + 72.00 = £252.00.

## 5. Table 12 (endpoints and roles)

Every endpoint in Table 12 exists at the same path. The code adds `GET /api/auth/me`, `GET /api/patients/{id}/exists`, `GET /api/staff/{id}`, `PUT /api/staff/{id}`, `GET /api/images/{id}`, `GET /api/images/{id}/content`, `GET /api/workflow/tasks/{id}`, `PUT /api/reports/{id}`, `GET /api/reports`, `GET /api/reports/{id}`, `GET /api/reports/pending` and `GET /api/billing/tariff`.

Roles that differ from Table 12:

| Endpoint | Table 12 | Code (R05 matrix) | Reason |
|---|---|---|---|
| `GET /api/patients` (search) | Admin (Doctor read) | also RADIOLOGIST | UC3 (Table 9) step 1: "Actor selects a patient" before uploading, which a radiologist cannot do without read access |
| `GET /api/patients/{id}` | Admin (Doctor read) | also RADIOLOGIST; PATIENT own record only | As above, and a patient reads their own record for FR12 |
| `GET /api/staff/{id}` | Admin | also DOCTOR, RADIOLOGIST | Granted by TRD 7.5; no reason is recorded there. No client calls it today, so it could be narrowed to ADMIN without breaking a flow |
| `GET /api/images` | Radiologist, Admin; Doctor read | also PATIENT, own images only | FR12 (a patient's own history includes images) and NFR2 (own records only) |
| `GET /api/workflow/tasks` | Clinical staff | also ADMIN, and PATIENT own only | FR12; the admin oversees the workflow |
| `POST /api/workflow/tasks` | Clinical staff | ADMIN and DOCTOR; RADIOLOGIST refused (403) | Only consultations are recorded by hand (FR16), and a consultation is a doctor's task; radiologist tasks come from events |
| `GET /api/billing/patients/{id}` | Admin, Patient (own) | also DOCTOR | TRD 7.9. The patient history (FR12, which lists costs) calls billing with the caller's own token, so a doctor opening a history needs read access here |

These are recorded here as positions, not as approved changes to CWK1. Each one is enforced in code and checked by `scripts/access-audit-check.mjs` (286/286 in R08).

## 6. Table 13 (traceability matrix)

| Req. | CWK1 key classes and interface | Code | Verdict |
|---|---|---|---|
| FR1, FR2 | Patient, Person, Address; IPatientAPI `/api/patients` | as named; `PatientController` | Match |
| FR3 | MedicalStaff, Doctor, Radiologist; IStaffAPI `/api/staff` | as named; `StaffController` | Match |
| FR4 | UserAccount; IAuthAPI `/api/auth/login` | as named; `AuthController.login` | Match |
| FR5, FR6 | MedicalImage, ImageStorage; IImageAPI `/api/images` | as named; `ImageController` | Match |
| FR7 | WorkflowTask, TaskType; IWorkflowAPI, ImageUploaded event | as named; `WorkflowEventListener` consumes `ImageUploadedEvent` | Match |
| FR8, FR9 | DiagnosticReport; IReportAPI `/api/reports` | as named; `ReportController` | Match (interface name fixed, section 3) |
| FR10, FR11 | Charge, PatientAccount, PricingStrategy; IBillingAPI, TaskRecorded event | as named; `TaskRecordedListener` | Match |
| FR12 | PatientHistoryDto; IHistoryAPI `/api/patients/{id}/history` | `PatientHistoryResponse` (API record) and `PatientHistory` (service result) | Deviation by naming convention: CLAUDE.md asks for DTOs named `XxxResponse` |
| FR14 | REST + JSON for web and CLI | web, CLI and desktop clients through the gateway only | Match, extended by the desktop client |
| FR15 | AuditEvent message | `AuditEvent` on `ims.events`, stored by audit-service | Match |

## 7. Effect on other Phase 8R positions

- **R06 (clients).** The CWK1 presentation tier is "multiple clients / GUIs" with two components, the React web client and the Admin CLI client, and FR14 asks for "more than one client type through a common API". The CWK1 design is therefore met by web and CLI alone. The JavaFX desktop client goes beyond the CWK1 design, to answer the brief's wording "different graphical user interfaces". The R06 position stands; whether the module leader agrees is still open.
- **R07 (cloud).** CWK1 Tables 16 and 17 and Figure 8 describe an AWS target. CWK1 itself separates the prototype from production: "Cognito (production), Auth Service (prototype)", and Amazon MQ is chosen for "protocol compatibility with the prototype". Its MoSCoW table also "separates CWK2 prototype scope (Must) from full system scope". So CWK1 does not ask CWK2 to deploy to AWS, and the "cloud-ready, verified locally" position is consistent with it.

## 8. Changes made with this comparison

- `ReportController`, `DiagnosisService` and `DiagnosisClient` header "Design ref" now cite `IReportAPI` (comments only).
- `docs/traceability.md`: two rows corrected to `IReportAPI`, and a row for this comparison added.
- `TRD.md` section 17: rows added for the CWK1 elements the table did not list, and a pointer to this file.
- `docs/future-work.md`: gateway rate limiting added.
- `docs/remediation/R00-baseline.md` open question 1 and `docs/remediation/R06-clients.md`: marked as resolved by this file.
- `.gitignore`: `docs/cwk1-source/` added, so the report stays local.

# Presentation, Demo and Submission Guide (CWK2)

The presentation/demo is worth **20%** (quality, presentation, technology, traceability from design to code). It also lets the marker see the 80% implementation working. The module's submission guidance fixes the presentation structure; this guide follows it exactly.

## 1. Submission package

```
Shaamil_CWK2_Practical_Report.zip
└── Shaamil_CWK2_Practical_Report/
    ├── code/                           # repository, without node_modules/, target/, .env
    ├── Shaamil_CWK2_Presentation.pptx
    ├── Shaamil_CWK2_Demo.mp4           # 6 to 8 minutes, 1080p, with voice-over
    └── README.md                       # install / configure / run instructions
```

## 2. PowerPoint structure (about 14 to 16 slides)

The module guidance requires four parts in this order. Slide numbers are suggestions.

### Part 1: Architecture overview from CWK1 (traceability)
1. **Title**: "ABC Healthcare IMS: Service-Oriented Prototype", CI7250 CWK2, Shaamil, K-number.
2. **Problem recap**: legacy LAN IMS, goals (multi-client access, privacy, cloud-ready). One sentence per goal.
3. **CWK1 component diagram** (Figure 2) with the eight services highlighted. Caption: "Designed in CWK1, implemented 1:1".
4. **CWK1 class diagram** (Figure 3), annotated with which service owns which classes.
5. **Traceability table**: FR → service → class → endpoint (6 to 8 key rows from `docs/traceability.md`).

### Part 2: Technologies and justification
6. **Stack diagram**: Java 21, Spring Boot 4, Spring Cloud Gateway, Eureka, Spring Data JPA, PostgreSQL, RabbitMQ, React + TS, Docker Compose.
7. **Why these choices**: table "Need → Technology → Why → Alternative considered" (e.g. async workflow → RabbitMQ → durable queues, maps to Amazon MQ → Kafka rejected as heavier).
8. **Service orientation concepts shown**: gateway, registry, DB per service, stateless JWT, events, API composition, fault isolation.

### Part 3: Code snapshots (components, modules, interfaces)
Use real screenshots from the IDE with the header box visible. One concept per slide, 15 to 30 lines of code max.
9. **Interfaces and components**: `ImageStorage` interface + `LocalImageStorage` / `S3ImageStorage` selected by profile.
10. **OO concepts**: `Person` → `Patient`; `MedicalStaff` → `Doctor`/`Radiologist` with `canConfirmReports()`; `DiagnosticReport.confirm()` encapsulating the rule.
11. **Strategy pattern**: `PricingStrategy`, `ModalityPricingStrategy`, `CtPricing`, `PricingStrategyFactory` + the parameterized test output.
12. **Inter-service communication**: `@HttpExchange PatientClient` (sync) and `ImageUploadedEvent` publish + `WorkflowEventListener` (async).
13. **Server and client sides**: gateway route config + React axios API module + CLI `ConsoleMenu` switch.

### Part 4: Running software
14. **Infrastructure running**: Eureka dashboard (all services UP) and RabbitMQ queues (start with `docker-compose.dev.yml`: since Phase 8R R04 these ports are not published by default).
15. **Web UI**: 4-panel collage: admin dashboard, upload form, patient history timeline, doctor confirm screen.
16. **CLI and desktop client** output and **resilience** proof (billing stopped, event queued, charge appears after restart).
17. **Conclusion and future work**: what was built, limitations (HS256 shared secret with a revocation list, single Postgres container with one login per service, no DICOM viewer, not deployed to AWS: cloud-ready, verified locally), next steps (AWS deployment per CWK1 Section 5, Cognito, HealthImaging, storage migration tool). The outbox pattern is implemented since Phase 8R R03.
18. **Acknowledgement of GAI Contribution** (short, see Section 6).

Design tips: one message per slide, large readable code (≥ 14 pt), consistent colour per service across all slides, slide numbers, no paragraphs of text.

## 3. Screenshot checklist (`docs/screenshots/`)

- [ ] `01-eureka.png` all services registered
- [ ] `02-rabbitmq-queues.png` exchange `ims.events` and queues with DLQs
- [ ] `03-login.png`
- [ ] `04-admin-dashboard.png` totals visible
- [ ] `05-admin-patients.png` with a newly created numeric ID
- [ ] `06-upload.png` modality + disease selects
- [ ] `07-history-timeline.png` date-ordered entries + total £252.00
- [ ] `08-doctor-confirm.png` and `09-confirm-409.png`
- [ ] `10-patient-denied.png` and `11-audit-denied.png`
- [ ] `12-cli.png`
- [ ] `13-swagger.png` one service's OpenAPI page
- [ ] `14-tests.png` test run summary / JaCoCo
- [ ] `15-compose-ps.png` all containers healthy

## 4. Demo video script (6 to 8 minutes)

Record screen at 1080p with microphone (OBS Studio or PowerPoint's screen recording). Pre-start the system before recording to avoid waiting; show `docker compose ps` instead.

| Time | Show | Say (in your own words) |
|---|---|---|
| 0:00 to 0:30 | Title slide, CWK1 component diagram | What the system is; that the code implements the CWK1 design. |
| 0:30 to 1:00 | `docker compose ps`, Eureka, RabbitMQ | Each service is independent with its own database; registry and broker. |
| 1:00 to 2:00 | Admin in web: dashboard, create patient "Grace Hopper", create radiologist, delete a patient | Numeric IDs, counts updating, login created via the auth service. |
| 2:00 to 3:00 | Radiologist: upload CT for Grace (LUNG_CANCER), draft report | Image stored under UUID key (show folder), event published. |
| 3:00 to 4:00 | Doctor: Grace's history (date-ordered), confirm report, try again → 409 | Workflow tasks recorded automatically by events; business rule in the entity. |
| 4:00 to 4:40 | History again: total £252.00; admin total cost | Billing strategies per modality; show tariff endpoint. |
| 4:40 to 5:20 | Patient Paul: own history OK, another patient → denied; admin audit shows DENIED | Privacy and confidentiality (FR4, FR15). |
| 5:20 to 6:00 | CLI client: login, list, count, total cost, history | Same API, different client (FR14). |
| 6:00 to 6:50 | Stop billing-service, upload, restart, charge appears | Fault isolation and durable messaging. |
| 6:50 to 7:30 | IDE: interface + strategy + header box; tests passing | Components, interfaces, OO, tests. |

## 5. README.md template (goes in the zip root and repo root)

```markdown
# ABC Healthcare IMS: CI7250 CWK2 Practical Project
Author: Shaamil (K-number) | Module: CI7250 | Submission: 15 January 2027

## 1. What this is
One paragraph + link to docs/architecture/component.png.

## 2. Prerequisites
Docker Desktop 4.x (8 GB RAM allocated), Java 21 (only for the CLI, the desktop client or a local build), Node 22 (only for web dev mode).

## 3. Quick start
cp .env.example .env
docker compose up --build
Open http://localhost:5173

## 4. Demo accounts
(table from PRD Section 9)

## 5. Service map
(table: service, port, database; Swagger URLs only with docker-compose.dev.yml since Phase 8R R04)

## 6. Running the CLI and desktop clients
## 7. Running tests and the smoke test
## 8. Configuration (env vars, s3 profile with MinIO)
## 9. Troubleshooting (ports in use, reset with docker compose down -v, slow first build)
## 10. Design traceability (link to docs/traceability.md)
## 11. Known limitations and future work
## 12. Acknowledgement of GAI Contribution
```

## 6. Acknowledgement of GAI Contribution (required)

Both briefs require a declaration at the end of the submission under the heading **"Acknowledgement of GAI Contribution"**, stating the extent of GAI use and how it was used at every stage. Put it at the end of the README and as the last slide. Write it yourself and make it accurate. It should cover: which tool(s) were used (for example Claude / Claude Code), for which stages (planning documents, code generation, debugging, test writing, slide outline), what you reviewed, changed and verified yourself, and that you take responsibility for the submission. Be specific: a vague or incomplete declaration is a bigger risk than an honest detailed one.

## 7. Final checklist before upload

- [ ] Zip named exactly `Shaamil_CWK2_Practical_Report.zip`; under Canvas size limit (compress video if needed: `ffmpeg -i in.mp4 -vcodec libx264 -crf 28 -preset veryfast out.mp4`).
- [ ] Unzipped copy runs from scratch with README steps only.
- [ ] Presentation opens in PowerPoint; fonts embedded or standard.
- [ ] Video plays and audio is clear.
- [ ] No `.env`, `node_modules`, `target`, real patient data.
- [ ] GAI acknowledgement present in README and slides.

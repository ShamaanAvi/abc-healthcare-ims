# TRD: Technical Requirements and Design, ABC Healthcare IMS Prototype

Read `PRD.md` first for the what and why. This document is the how. Names in this file (classes, endpoints, events, ports) are fixed: they trace to CWK1 and the presentation depends on them matching.

---

## 1. Architecture overview

```
           React web client (5173)          Java CLI client
                      \                      /
                       HTTPS/REST + JSON (JWT)
                                 |
                      api-gateway (8080)  <---- discovery-server / Eureka (8761)
                                 |
   ------------------------------------------------------------------------
   |        |        |         |           |           |          |       |
 auth    patient   staff    imaging    workflow   diagnosis   billing   audit
 8081     8082     8083      8084        8085        8086       8087     8088
   |        |        |         |  \         |           |          |       |
 auth_db patient_db staff_db imaging_db  workflow_db diagnosis_db billing_db audit_db
                               |
                         image files (volume, or MinIO/S3 via profile)

 RabbitMQ topic exchange "ims.events":
   imaging   --image.uploaded-->        workflow
   diagnosis --report.drafted-->        workflow
   diagnosis --report.confirmed-->      workflow
   workflow  --task.recorded-->         billing
   all       --audit.<service>-->       audit
```

Sync calls (HTTP interface clients via Eureka load balancing):

| Caller | Callee | Why |
|---|---|---|
| patient-service | auth-service | create / disable login when patient is created / deleted |
| staff-service | auth-service | create / disable login for staff |
| imaging-service | patient-service | verify patient exists and is active before upload |
| diagnosis-service | imaging-service | fetch image (patientId, modality) when drafting a report |
| patient-service | workflow, diagnosis, billing | compose patient history (parallel) |

## 2. Technology versions

Verify on https://start.spring.io before generating; use the newest patch of each line that is mutually compatible.

| Item | Version |
|---|---|
| Java | 21 (LTS). Java 25 also acceptable. |
| Spring Boot | 4.0.x (or 4.1.x if Spring Cloud release train supports it) |
| Spring Cloud | 2025.1.x "Oakwood" |
| Build | Maven 3.9+, multi-module, Maven Wrapper committed |
| DB | PostgreSQL 16 (single container, eight databases) |
| Broker | RabbitMQ 4.x with management plugin |
| JWT | `io.jsonwebtoken:jjwt-api/impl/jackson` 0.13.0 as built (ADR-P1; the plan said 0.12.x) |
| API docs | `springdoc-openapi-starter-webmvc-ui` (version compatible with Boot 4) |
| Tests | JUnit 5, Mockito, AssertJ, Spring Boot Test, Testcontainers (optional) |
| Web | Node 22 LTS, React 19, TypeScript 5, Vite, React Router, Axios, Tailwind CSS |
| CLI | Java 21, `java.net.http.HttpClient`, Jackson, no framework |
| Containers | Docker, Docker Compose v2 |

**Spring Boot 4 notes for the agent:** Boot 4 uses Jackson 3 (package `tools.jackson.*`), modular starters (check exact starter names on start.spring.io, e.g. web MVC starter), Jakarta EE 11, and built-in HTTP Service Client support for `@HttpExchange` interfaces. Spring Cloud Gateway's server starter is `spring-cloud-starter-gateway-server-webflux`.

**Fallback (ADR-P1):** if Boot 4 + Cloud 2025.1 cannot be made to work within 2 hours, switch the parent to Spring Boot 3.5.x + Spring Cloud 2025.0.x, record the decision in `docs/adr/ADR-P1-framework-version.md`, and continue. Do not mix generations.

## 3. Repository layout

```
ims/
├── pom.xml                         # parent POM (packaging pom), dependencyManagement, modules
├── mvnw, .mvn/
├── docker-compose.yml
├── .env.example                    # JWT_SECRET, DB creds; copy to .env
├── README.md
├── CLAUDE.md, PRD.md, TRD.md, IMPLEMENTATION_PLAN.md, PRESENTATION_AND_DEMO_GUIDE.md
├── docs/
│   ├── architecture/               # CWK1 diagrams (PNG) for traceability
│   ├── adr/                        # ADR-P1.. for prototype decisions
│   └── traceability.md             # FR -> class -> endpoint -> test table
├── infra/
│   ├── postgres/init.sql           # CREATE DATABASE x8
│   └── rabbitmq/definitions.json   # optional: pre-declared exchange/queues
├── seed/images/                    # placeholder PNGs for demo
├── ims-common/                     # shared component (jar)
├── discovery-server/
├── api-gateway/
├── auth-service/
├── patient-service/
├── staff-service/
├── imaging-service/
├── workflow-service/
├── diagnosis-service/
├── billing-service/
├── audit-service/
├── cli-client/
├── desktop-client/                 # JavaFX desktop client (Phase 8R R06, TRD 13a)
├── web-client/                     # Vite React app (own Dockerfile, nginx)
└── http/ims-api.http               # runnable request collection (IntelliJ/VS Code REST Client)
```

## 4. Package structure inside every service

Base package: `uk.ac.kingston.ims.<service>` (e.g. `uk.ac.kingston.ims.patient`).

```
<service>/src/main/java/uk/ac/kingston/ims/<service>/
├── <Service>Application.java
├── api/            # @RestController classes + request/response DTO records
├── domain/         # entities, value objects, enums (no Spring web imports)
├── repository/     # Spring Data interfaces
├── service/        # service interfaces + *Impl classes (business rules)
├── client/         # @HttpExchange interfaces to other services
├── messaging/      # event publishers and @RabbitListener consumers
├── config/         # security, RabbitMQ, client beans, OpenAPI
└── exception/      # domain exceptions (handler lives in ims-common)
```

Rule: `domain` must not import from `api`, `client`, `messaging` or Spring web. Controllers never call repositories directly.

## 5. ims-common (shared component)

Kept deliberately small, to avoid coupling services (justify in presentation).

| Class / interface | Purpose |
|---|---|
| `events.ImageUploadedEvent` (record) | `eventId UUID, occurredAt Instant, imageId UUID, patientId long, modality String, diseaseCategory String, uploadedBy long` |
| `events.ReportDraftedEvent` | `eventId, occurredAt, reportId long, imageId UUID, patientId long, modality String, radiologistId long` |
| `events.ReportConfirmedEvent` | `eventId, occurredAt, reportId, imageId, patientId, modality, doctorId long` |
| `events.TaskRecordedEvent` | `eventId, occurredAt, taskId long, patientId long, imageId UUID (nullable), taskType String, modality String (nullable), performedBy long` |
| `events.AuditEvent` | `eventId, occurredAt, actorId Long, actorRole String, action String (READ/CREATE/UPDATE/DELETE/DENIED/LOGIN), resourceType String, resourceId String, patientId Long, sourceService String, outcome String` |
| `events.EventRouting` | constants: `EXCHANGE="ims.events"`, routing keys `image.uploaded`, `report.drafted`, `report.confirmed`, `task.recorded`, `audit.` prefix |
| `security.Roles` | constants `ADMIN, DOCTOR, RADIOLOGIST, PATIENT` |
| `security.JwtService` | `parse(token)`, `validate(token)` returning `AuthenticatedUser(userId, username, role, personId)` |
| `security.JwtAuthenticationFilter` | `OncePerRequestFilter` that sets Spring Security context from Bearer token |
| `security.CurrentUser` | helper to get `AuthenticatedUser` from context |
| `security.TokenRelay` | `ClientHttpRequestInterceptor` that forwards the incoming `Authorization` header on outgoing HTTP client calls |
| `audit.AuditPublisher` (interface) + `RabbitAuditPublisher` | `publish(AuditEvent)`; services call it on patient-data reads/changes and on denials |
| `error.ApiError` (record) + `error.GlobalExceptionHandler` (`@RestControllerAdvice`) + `error.NotFoundException`, `ConflictException`, `ForbiddenException`, `ValidationException` | uniform error JSON |
| `config.CommonRabbitConfig` | declares `TopicExchange ims.events`, `Jackson` JSON message converter |

Supporting classes added during Phase 1 (helpers around the contracts above; no TRD name was changed):

| Class / interface | Purpose |
|---|---|
| `events.AuditAction` (enum) | `READ, CREATE, UPDATE, DELETE, DENIED, LOGIN`; `AuditEvent.create(...)` stores its name in the `action` string |
| `security.JwtClaims` | claim name constants (`username`, `role`, `personId`) shared by `TokenIssuer` and `JwtService` |
| `security.JwtProperties` (record) | `ims.jwt.secret` (env `JWT_SECRET`), `ims.jwt.expiry` (default 60m) |
| `security.InvalidTokenException` | thrown by `JwtService.parse`; always 401. `JwtService.validate` returns `Optional<AuthenticatedUser>` |
| `security.JsonSecurityErrorHandler` | `AuthenticationEntryPoint` + `AccessDeniedHandler` writing 401/403 as `ApiError` |
| `security.ImsSecurityConfigurer` | builds the base `SecurityFilterChain` (the "base SecurityFilterChain helper") |
| `security.ImsSecurityProperties` (record) | `ims.security.public-paths`: extra paths a service opens without a token (e.g. login) |
| `audit.PatientAccessGuard` | `checkAccess(patientId, resourceType, resourceId)`: ownership rule + `AuditEvent(DENIED)` + `ForbiddenException`, used by every service with patient data |
| `audit.AccessAuditor` | Phase 8R (R05): `denied(resourceType, resourceId, patientId)` and `listRead(resourceType, resourceId, patientIds)` (one READ per distinct patient, through `AuditPublisher.publishAll`); used by `PatientAccessGuard.recordDenied` / `recordListRead` and by `GlobalExceptionHandler` for role refusals |
| `error.ImsException` (abstract) | base of the business exceptions |
| `error.DownstreamServiceException` | 502 when another IMS service fails (e.g. patient compensation) |
| `error.UnauthorizedException` | 401 for failed logins ("Invalid username or password", "Account is disabled"); added in Phase 2 |
| `config.ImsOpenApiAutoConfiguration` | OpenAPI title + "Bearer JWT" security scheme for Swagger UI in every service (active only when springdoc is present); added in Phase 2 |
| `config.ImsDeploymentAutoConfiguration`, `config.DemoDefaultsGuard` | Start-up check for published demo values (placeholder secrets, RabbitMQ guest, seed): warns when `ims.environment=local`, refuses to start otherwise; names settings, never values (Phase 8R, R04) |
| `config.ImsHttpClientAutoConfiguration` | `RestClientHttpServiceGroupConfigurer` that adds `TokenRelay` to every HTTP Service Client group (Section 8); added in Phase 3 |
| `web.PageResponse<T>` (record) | `{content, page, size, totalElements, totalPages}`: stable JSON for paged lists instead of serialising Spring's `Page`; added in Phase 3 |
| `web.CorrelationId`, `web.CorrelationIdFilter` | `X-Correlation-Id` header / MDC key; servlet filter binding it to logs |
| `config.ImsJwtAutoConfiguration`, `ImsWebAutoConfiguration`, `ImsSecurityAutoConfiguration`, `ImsAuditAutoConfiguration` | the auto-configurations listed in the imports file, each gated on its classes so the reactive gateway only gets `JwtService` |

Token revocation classes added in Phase 8R (R02, ADR-P6):

| Class / interface | Purpose |
|---|---|
| `events.AccountDisabledEvent` (record) | `eventId, occurredAt, userId long`; routing key `account.disabled` |
| `events.RevokedAccountsSnapshot` (record) | `eventId, occurredAt, disabledUserIds Set<Long>` (every disabled account); routing key `account.revocations` |
| `events.RevocationSnapshotRequest` (record) | `eventId, occurredAt, sourceService`; routing key `account.revocations.request`, answered by auth-service |
| `security.RevocationList` (interface) + `InMemoryRevocationList` | `isRevoked(userId)`, `isCurrent()`; the in-memory list is fed by events and snapshots and is current while the last snapshot is younger than `ims.revocation.max-staleness` (90 s) |
| `security.AccessTokenVerifier` | the one token check used by `JwtAuthenticationFilter` and `JwtGatewayFilter`: parse with `JwtService`, then 503 if the list is not current, 401 "Token has been revoked" if the user is revoked |
| `security.RevocationStateUnavailableException` | answered with 503 `ApiError` (fail closed) |
| `security.RevocationProperties` (record) | `ims.revocation.enabled` (default true; false only in broker-less test profiles), `ims.revocation.max-staleness` |
| `messaging.RevocationEventListener` | listens on the instance's own exclusive auto-delete queue `ims.revocation.<app>.<random>`; requests a snapshot when its consumer starts |
| `config.ImsRevocationAutoConfiguration` | declares the list, queue, bindings and listener when a `RabbitTemplate` is present (servlet services and the gateway) |

Transactional outbox classes added in Phase 8R (R03, ADR-P4):

| Class / interface | Purpose |
|---|---|
| `outbox.EventOutbox` (interface) + `TransactionalEventOutbox` | `enqueue(routingKey, eventId, event)`: stores the event JSON in the caller's transaction (refuses without one) and wakes the relay after commit |
| `outbox.OutboxRepository` (interface) + `JdbcOutboxRepository` | the `ims_event_outbox` table in the service's own database (plain JDBC, created on start-up): insert, lock due rows (`FOR UPDATE SKIP LOCKED` on PostgreSQL), mark sent or failed, backlog, retention |
| `outbox.OutboxMessage` (record) | one stored event: `eventId, routingKey, eventType, payload, correlationId, attempts` |
| `outbox.EventSender` (interface) + `RabbitEventSender` | sends one stored event with publisher confirms and `mandatory`; anything but a confirmed, routed message throws `EventNotDeliveredException` |
| `outbox.OutboxRelay` | lifecycle bean with its own thread: after each commit and every `ims.outbox.poll-interval` (1 s) sends due events, retries with backoff (1 s doubling to 60 s), logs a stuck backlog at ERROR, deletes sent rows after 7 days |
| `outbox.OutboxProperties` (record) | `ims.outbox.*` settings, all with defaults |
| `audit.OutboxAuditPublisher` | `AuditPublisher` for services with a database: successful-change audits commit with the change; denials, failures, reads and logins get their own transaction; never dropped |
| `config.ImsOutboxAutoConfiguration` | wires the above when a `DataSource`, a Rabbit `ConnectionFactory` and a transaction manager exist (every business service, not the gateway) |

Auto-configuration: expose via `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` so services just add the dependency.

## 6. Security design

- **auth-service** issues JWT (HS256) with claims: `sub`=userId, `username`, `role`, `personId` (patient or staff ID, null for admin), `iat`, `exp` (+60 min). Secret from env `JWT_SECRET` (≥ 32 bytes).
- **api-gateway** validates the token on every route except `POST /api/auth/login`, `/actuator/health`, Swagger paths. Invalid → 401 JSON.
- **Every service** also validates the token (`JwtAuthenticationFilter` from ims-common) and enforces roles with `@PreAuthorize` (enable method security). This is defence in depth (CWK1 ADR-05).
- **Ownership rule** (FR4, NFR2): when role is `PATIENT`, any endpoint with a `patientId` must check `currentUser.personId == patientId`, else throw `ForbiddenException` and publish an `AuditEvent` with `action=DENIED`.
- As implemented (Phase 8R, R05; evidence in `docs/remediation/R05-access-audit.md`):
  - The ownership 403 message is the same for every refusal ("You may only access your own patient records"), so a record looked up by its own ID does not reveal its owner.
  - A role refusal (`@PreAuthorize`) is audited too, by `GlobalExceptionHandler` through `AccessAuditor`: `DENIED`, resource type `ENDPOINT`, resource ID "METHOD path".
  - A refused revision of another radiologist's draft is audited as `DENIED REPORT <id>`.
  - Staff list and search reads that name no patient record one `READ` per distinct patient in the result (`PatientAccessGuard.recordListRead`), with resource ID `search`, `query` or `pending`.
  - Request-body validation still runs before the role check, so a refused role sending a malformed body gets 400 and is not audited.
  - The verified endpoint-by-role matrix is in the R05 evidence document (`scripts/access-audit-check.mjs`).
- Passwords: `BCryptPasswordEncoder`.
- Internal endpoints (`/internal/**`) are only called service-to-service with the forwarded admin JWT; they still require `ADMIN`.
- CORS: gateway allows `http://localhost:5173`.
- **Revocation** (Phase 8R, ADR-P6): disabling an account publishes `AccountDisabledEvent`; auth-service also publishes a `RevokedAccountsSnapshot` every 30 s. The gateway and every service reject a disabled user's existing token with 401 "Token has been revoked" at once, at most 30 s later if an event is lost, and answer 503 to every authenticated request when no snapshot is younger than 90 s (fail closed).
- **Deployment boundary** (Phase 8R, R04): the gateway routes only `/api/**`. `/internal/**`, actuator endpoints other than health and info, and each service's Swagger UI are not reachable through it, and path traversal (`..`, `%2e%2e`, `..;`) is rejected with 400 before routing. Services still check the token and role themselves, so a direct call inside the Docker network gets the same 401/403. CORS origins come from `CORS_ALLOWED_ORIGINS` (default `http://localhost:5173`); any other origin gets 403 on pre-flight. `DemoDefaultsGuard` warns about the published demo secrets, the RabbitMQ `guest` account and the seed when `IMS_ENVIRONMENT=local`, and refuses to start with them otherwise (ADR-P2 revision).
- Note for presentation: in AWS this maps to Amazon Cognito + RS256 + JWKS (CWK1 Table 17).

## 7. Service specifications

Common to every business service: Eureka client, Actuator (`/actuator/health`), springdoc, ims-common, PostgreSQL datasource `jdbc:postgresql://postgres:5432/<db>`, `spring.jpa.hibernate.ddl-auto=update` (acceptable for prototype; mention Flyway as improvement), JSON logs not required.

### 7.1 discovery-server (8761)
Eureka server, `@EnableEurekaServer`, self-preservation off for local.

### 7.2 api-gateway (8080)

Routes (no path rewriting; services expose `/api/...` themselves):

| Route id | Path predicate | Target |
|---|---|---|
| auth | `/api/auth/**` | `lb://auth-service` |
| patients | `/api/patients/**` | `lb://patient-service` |
| staff | `/api/staff/**` | `lb://staff-service` |
| images | `/api/images/**` | `lb://imaging-service` |
| workflow | `/api/workflow/**` | `lb://workflow-service` |
| reports | `/api/reports/**` | `lb://diagnosis-service` |
| billing | `/api/billing/**` | `lb://billing-service` |
| audit | `/api/audit/**` | `lb://audit-service` |

Also: global JWT validation filter (`JwtGatewayFilter` implements `GlobalFilter, Ordered`), request logging filter with a generated `X-Correlation-Id` header passed downstream, CORS config, max request size 50 MB for image upload.

The gateway uses RabbitMQ only for the revocation list (Phase 8R, ADR-P6) and starts after the broker is healthy.

Implemented as: `filter.JwtGatewayFilter`, `filter.RequestLoggingFilter` (correlation ID + one access-log line, path only, never the query string), `error.GatewayErrorHandler` (`ErrorWebExceptionHandler`: no route 404, service not registered 503, unreachable 502, timeout 504) and `error.ApiErrorWriter` (writes `ApiError` on the reactive response). Route properties use the prefix `spring.cloud.gateway.server.webflux.*`.

### 7.3 auth-service (8081, db `auth_db`)

Entity `UserAccount`: `id Long (identity)`, `username String unique`, `passwordHash String`, `role Role (enum)`, `personId Long nullable`, `enabled boolean`, `createdAt Instant`.

| Method | Path | Role | Body / result |
|---|---|---|---|
| POST | `/api/auth/login` | public | `{username,password}` → `{token, expiresAt, userId, username, role, personId}`; publishes `AuditEvent(LOGIN)` |
| GET | `/api/auth/me` | any | current user |
| POST | `/internal/users` | ADMIN | `{username,password,role,personId}` → 201 `UserAccountResponse`; 409 if username exists |
| PUT | `/internal/users/person/{personId}/disable` | ADMIN | disables login for that person |

Classes: `AuthController`, `InternalUserController`, `AuthService` (interface) / `AuthServiceImpl`, `UserAccountRepository`, `TokenIssuer`, `SeedUsersRunner`.

As implemented (Phase 2):
- Supporting classes: `domain.Role` (`requiresPersonId()`: every role except ADMIN), `service.IssuedToken(token, expiresAt)`, `service.AuthenticationResult(account, token)` (keeps the service layer free of web DTOs), `config.AuthConfig` (`BCryptPasswordEncoder` strength 10, `Clock`), `api.UserAccountMapper`, DTO records `LoginRequest`, `LoginResponse`, `CreateUserRequest`, `UserAccountResponse` (never contains the hash). `SeedUsersRunner` lives in package `seed`, guarded by `ims.seed.enabled`.
- `UserAccount` is encapsulated: `create(...)` factory (enforces the personId rule, 400 otherwise), `disable()`, no setters. `personId` is unique (one login per person).
- `TokenIssuer` pins `HS256` explicitly (jjwt would otherwise choose HS384/512 for secrets of 48+ bytes).
- Login: unknown user and wrong password give the same 401 message (no username probing); a disabled account gives 401 "Account is disabled" only after the correct password. Each attempt publishes `AuditEvent(LOGIN)` with outcome `SUCCESS`, `FAILURE` or `DENIED`; the typed username is never recorded or logged.
- `POST /internal/users` validates username (3 to 50 of `[A-Za-z0-9._-]`), password (8 to 72 chars) and role; 409 for a taken username or a person who already has a login. `PUT /internal/users/person/{personId}/disable` returns 204 (idempotent) or 404. Both publish `AuditEvent` (CREATE / UPDATE) after commit.
- `/internal/**` is not routed by the gateway (404 there); it is reached service-to-service only.
- Phase 8R (R02, ADR-P6): `disableByPersonId` publishes `AccountDisabledEvent` after commit through `messaging.AccountEventPublisher` (interface) / `RabbitAccountEventPublisher`. `AuthService.publishRevocationSnapshot()` reads `UserAccountRepository.findDisabledUserIds()` and publishes the snapshot; `messaging.RevocationSnapshotTrigger` calls it every `ims.revocation.snapshot-interval` (30 s) and on each `RevocationSnapshotRequest` (queue declared in `config.RevocationMessagingConfig`). A broker failure never undoes the disable.

### 7.4 patient-service (8082, db `patient_db`)

Domain:
- `Person` (abstract, `@MappedSuperclass`): `fullName`, `address Address (@Embedded)`, `dateOfBirth LocalDate`, `email`, `phone`, `createdAt Instant`; method `getDisplayName()`.
- `Address` (`@Embeddable`): `line1, city, postcode, country`.
- `Patient extends Person` (`@Entity`): `id Long` from sequence `patient_id_seq` starting **100000**, allocationSize 1; `nhsNumber String`; `conditions List<String>` (`@ElementCollection`); `status PatientStatus {ACTIVE, INACTIVE}`; methods `addCondition(String)`, `deactivate()`, `isActive()`.

| Method | Path | Roles | Notes |
|---|---|---|---|
| POST | `/api/patients` | ADMIN | body `CreatePatientRequest{fullName, address, dateOfBirth, email, phone, nhsNumber, conditions[], username, password}`; creates patient, then calls `AuthClient.createUser(... role PATIENT, personId)`; if auth fails, delete the patient row and return 502 (compensation) |
| GET | `/api/patients` | ADMIN, DOCTOR, RADIOLOGIST | params `q` (name contains, case-insensitive), `page`, `size`, `sort=createdAt,desc`; ACTIVE only |
| GET | `/api/patients/{id}` | ADMIN, DOCTOR, RADIOLOGIST, PATIENT(own) | audit READ |
| PUT | `/api/patients/{id}` | ADMIN | update fields (not id) |
| DELETE | `/api/patients/{id}` | ADMIN | `deactivate()`, `AuthClient.disableUser(personId)`, 204 |
| GET | `/api/patients/count` | ADMIN | `{ "activePatients": n }` |
| GET | `/api/patients/{id}/history` | ADMIN, DOCTOR, RADIOLOGIST, PATIENT(own) | API composition, see 7.4.1 |
| GET | `/api/patients/{id}/exists` | any staff (internal use) | `{exists, active}` |

As implemented (Phase 3):
- Layers: `api` (`PatientController`, `PatientMapper`, request/response records `CreatePatientRequest`, `UpdatePatientRequest`, `AddressRequest`, `PatientResponse`, `AddressResponse`, `PatientCountResponse`, `PatientExistsResponse`), `service` (`PatientService` / `PatientServiceImpl`, `AuthClientErrors`), `repository` (`PatientRepository`), `client` (`AuthClient`, `CreateUserRequest`, `UserAccountResponse`), `config` (`HttpClientsConfig`), `seed` (`SeedPatientsRunner`). Lists return `PageResponse<PatientResponse>`.
- `Patient` also has `updateDetails(...)` and `MAX_CONDITIONS = 20` (`addCondition` ignores blanks and duplicates; over the limit is 400). Conditions are an ordered `@ElementCollection` in table `patient_condition`.
- Create is a two-step saga: the row is saved first (its ID is needed for the login), then `AuthClient.createUser`. On failure the row is deleted. A taken username stays **409** for the caller and a rejected login 400; anything else (auth down, timeout) is **502**. CREATE is audited only after both steps succeed.
- Delete calls `AuthClient.disableUser` **before** `deactivate()`, so an auth outage changes nothing (502) instead of leaving an inactive patient with a working login. A 404 from auth (no login) is tolerated.
- `GET /api/patients`: `q` matches a name fragment (any case) or, when all digits, an exact patient ID (FR13). `sort=field,dir` with field one of `id, fullName, createdAt, dateOfBirth` (default `createdAt,desc`); other fields give 400. `size` 1 to 100.
- `GET /api/patients/{id}`: the ownership check runs before the lookup, so a patient cannot probe whether other IDs exist (always 403). READ is audited; UPDATE after commit; DELETE after the login is disabled.
- `/history` is added in Phase 6 (see 7.4.1).

#### 7.4.1 History composition (`PatientHistoryService`)

1. Authorise (ownership rule).
2. Call in parallel (use `CompletableFuture.supplyAsync` with a bounded executor; or virtual threads): `WorkflowClient.getTasks(patientId)`, `DiagnosisClient.getReports(patientId)`, `BillingClient.getAccount(patientId)`. Timeout 3 s each.
3. Map each to `HistoryEntry(timestamp Instant, type String, description String, imageId UUID?, taskId Long?, reportId Long?, amount BigDecimal?)`.
4. Merge into one `List<HistoryEntry>`, sort by timestamp (desc default, `order=asc` param).
5. Return `PatientHistoryResponse(patient summary, entries, totalCost, partial boolean, warnings[])`. If billing is down, return entries with `partial=true` and a warning instead of failing (CWK1 Section 3.4 S5).

As implemented (Phase 6):
- Classes: `client` (`WorkflowClient`, `DiagnosisClient`, `BillingClient` with own copies of the response records `WorkflowTaskResponse`, `DiagnosticReportResponse`, `BillingAccountResponse`), `service` (`PatientHistoryService` / `PatientHistoryServiceImpl`, records `HistoryEntry`, `PatientHistory`), `api` (`PatientHistoryController`, `HistoryMapper`, `PatientHistoryResponse`, `PatientSummaryResponse`, `HistoryEntryResponse`). The three clients are registered as groups `workflow-service`, `diagnosis-service`, `billing-service` (2 s connect, 3 s read timeout).
- Step 1 reuses `PatientService.getPatient` (ownership rule first, 404 for an unknown or inactive patient, READ audit), so no downstream call is made for a refused request.
- Step 2 runs on a virtual-thread executor (`historyExecutor` bean). Each call carries the caller's `SecurityContext` and MDC to its worker thread, so `TokenRelay` forwards the caller's JWT and correlation ID and every service applies its own access rules (a PATIENT receives only their own confirmed reports). Each result is awaited for at most `ims.history.call-timeout` (3 s); the total wait is the slowest call, not the sum.
- Step 3: a task becomes an entry whose `type` is the task type, with the amount charged for that task joined by `taskId`; a report becomes a `REPORT` entry at its confirmation time (or drafting time); a charge whose task is not in the timeline (workflow unavailable) becomes a `CHARGE` entry, so money is never hidden.
- Step 5: any failed or slow source adds a warning and sets `partial=true`; `totalCost` is null when billing is unavailable. A RADIOLOGIST gets the history without charges (billing does not serve that role), so billing is not called and `totalCost` is null without a warning. The patient part of the response is a summary (ID, name, date of birth, status) without address, contact details or conditions.

### 7.5 staff-service (8083, db `staff_db`)

Domain: `Person` (same mapped superclass shape, own copy in this service or from a small `domain` package; do NOT share entities through ims-common), `MedicalStaff` (abstract `@Entity`, `@Inheritance(SINGLE_TABLE)`, `@DiscriminatorColumn("staff_type")`, id sequence `staff_id_seq` starting **500000**, `registrationNumber`, `department`, `status`, abstract `boolean canConfirmReports()`), `Doctor` (`specialty`, returns true), `Radiologist` (`subSpecialty`, returns false).

| Method | Path | Roles |
|---|---|---|
| POST | `/api/staff` | ADMIN; body includes `staffType` DOCTOR/RADIOLOGIST, `username`, `password`; factory method `StaffFactory.create(request)` uses `switch` on staffType; creates login via `AuthClient` |
| GET | `/api/staff` | ADMIN; filter `type` |
| GET | `/api/staff/{id}` | ADMIN, DOCTOR, RADIOLOGIST |
| PUT | `/api/staff/{id}` | ADMIN |
| DELETE | `/api/staff/{id}` | ADMIN (deactivate + disable login) |
| GET | `/api/staff/count` | ADMIN, `{doctors, radiologists, total}` |

As implemented (Phase 3):
- Classes: `domain` (`Person`, `Address` own copies, `MedicalStaff`, `Doctor`, `Radiologist`, `StaffType {DOCTOR, RADIOLOGIST}` with `entityClass()`, `StaffStatus {ACTIVE, INACTIVE}`), `repository.MedicalStaffRepository` (JPQL `type(s) = :staffClass` for type filters and counts), `service` (`StaffFactory`, `StaffService` / `StaffServiceImpl`, `StaffCount`, `AuthClientErrors`), `api` (`StaffController`, `StaffMapper`, `CreateStaffRequest`, `UpdateStaffRequest`, `AddressRequest`, `StaffResponse`, `AddressResponse`, `StaffCountResponse`), `client.AuthClient`, `config.HttpClientsConfig`, `seed.SeedStaffRunner`.
- `MedicalStaff` (table `medical_staff`) also declares abstract `getStaffType()`, `getSpecialisation()` and `updateSpecialisation(String)`, so mappers and updates never need `instanceof`. `StaffResponse` includes `canConfirmReports`.
- `CreateStaffRequest` uses one `specialisation` field, stored as `specialty` (doctor) or `subSpecialty` (radiologist). `registrationNumber` is unique (409 if repeated) and cannot be changed by PUT.
- The login role equals the staff type (`DOCTOR` / `RADIOLOGIST`) and `personId` is the staff ID. Create and delete use the same compensation and ordering as patient-service.
- `GET /api/staff` returns `PageResponse<StaffResponse>` ordered by name; `type` outside DOCTOR / RADIOLOGIST is 400. Seeds: Dana Demo-Doctor 500000, Raj Demo-Radiologist 500001 (synthetic).

### 7.6 imaging-service (8084, db `imaging_db`)

Domain: `MedicalImage` (`id UUID`, `patientId Long`, `modality ImageModality`, `diseaseCategory DiseaseCategory`, `bodyPart String`, `originalFilename String`, `contentType String`, `sizeBytes long`, `storageKey String`, `uploadedBy Long`, `uploadedAt Instant`). Enums `ImageModality {MRI, CT, XRAY}` and `DiseaseCategory {LUNG_CANCER, BRAIN_CANCER, BREAST_CANCER, FRACTURE, OTHER}`.

Component interface:
```java
public interface ImageStorage {
    String store(String key, InputStream data, long size, String contentType);
    InputStream load(String key);
    void delete(String key);
}
```
Implementations: `LocalImageStorage` (`@Profile("!s3")`, root dir from `ims.storage.local-root`, default `/data/images`) and `S3ImageStorage` (`@Profile("s3")`, AWS SDK v2 `S3Client`, endpoint override for MinIO). Storage key format: `images/{yyyy}/{MM}/{uuid}` (no patient names).

| Method | Path | Roles | Notes |
|---|---|---|---|
| POST | `/api/images` | RADIOLOGIST, ADMIN | multipart: `file`, `patientId`, `modality`, `diseaseCategory`, `bodyPart`; validate type (png, jpeg, dicom `application/dicom` or `.dcm`), size ≤ 50 MB; `PatientClient.exists(patientId)` must be active; store file first, then save metadata, then publish `ImageUploadedEvent` |
| GET | `/api/images` | staff roles; PATIENT(own patientId) | filters `patientId, modality, diseaseCategory, from, to` (JPA Specification or derived queries) |
| GET | `/api/images/{id}` | staff; PATIENT(own) | metadata |
| GET | `/api/images/{id}/content` | staff; PATIENT(own) | streams file with content type |

As implemented (Phase 4):
- Packages: `domain` (`MedicalImage`, `ImageModality`, `DiseaseCategory`), `repository` (`MedicalImageRepository` with `JpaSpecificationExecutor`, `ImageSpecifications`), `storage` (`ImageStorage`, `LocalImageStorage`, `S3ImageStorage`, `StorageProperties`, `ImageStorageException`), `service` (`ImageService` / `ImageServiceImpl`, `ImageFileValidator`, records `ImageUpload`, `ImageFilter`, `ImageContent`), `client` (`PatientClient`, `PatientExistsResponse`), `messaging` (`ImageEventPublisher` interface, `OutboxImageEventPublisher` (Phase 8R; was `RabbitImageEventPublisher`)), `api` (`ImageController`, `ImageMapper`, `ImageResponse`), `config` (`HttpClientsConfig`, `StorageConfig`), `seed` (`SeedImagesRunner`).
- `MedicalImage` is immutable: factories `newUpload(...)` (random UUID, now) and `withId(...)` (fixed seed data). The storage key is derived from ID and upload month (`storageKeyFor`) and is never returned by the API; responses carry `contentUrl` instead.
- Upload (`ImageServiceImpl.upload`, CWK1 Fig. 4): `ImageFileValidator` (non-empty, at most 50 MB, declared type PNG / JPEG / DICOM or a `.dcm` name, and the file's first bytes must match that type), then `PatientClient.exists` (unknown or inactive patient: 404; patient-service failure or timeout: 502), then `ImageStorage.store`, then `save`. Upload is not one transaction: `save` commits by itself, so `ImageUploadedEvent` is published only for committed metadata (ADR-P4); if `save` fails the stored file is deleted again. `uploadedBy` is the caller's `personId` (staff ID); an ADMIN has none, so their user ID is used.
- The service layer takes Spring's `InputStreamSource` (a `MultipartFile` is one), so it does not depend on Spring MVC. The original file name is reduced to a printable base name and used for display only.
- `GET /api/images`: filters `patientId`, `modality`, `diseaseCategory`, `from` and `to` (ISO dates, UTC, both inclusive) combined with `Specification.allOf`; newest first; `page`, `size` 1 to 100. A PATIENT without `patientId` is restricted to their own ID; with another ID it is 403 + DENIED. Reads that name a patient are audited (READ); uploads are audited (CREATE).
- `GET /api/images/{id}/content` streams the file with its stored content type, `Content-Disposition: inline`, `Cache-Control: no-store, private` and `X-Content-Type-Options: nosniff`.
- `LocalImageStorage` only accepts keys of lower-case letters, digits, `-` and `/`, and checks that the resolved path stays under the root (no path traversal). It writes to a temp file and moves it into place.
- Storage profile and MinIO: see ADR-P5. Settings: `ims.storage.local-root` (`IMAGE_STORAGE_ROOT`), `ims.storage.s3.*` (`S3_BUCKET`, `S3_ENDPOINT`, `S3_REGION`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`). Multipart limits 50 MB file / 51 MB request.
- Seeds (no events, TRD 10): `00000000-0000-4000-8000-000000000101` X-ray, OTHER, Chest, 2026-12-01T09:00Z and `00000000-0000-4000-8000-000000000102` CT, LUNG_CANCER, Chest, 2026-12-02T10:30Z, both for patient 100000, uploaded by Raj (500001), files copied from `/seed/images`. Later seeds (reports, tasks, charges) must reuse these IDs.

As verified (Phase 8R R07, `docs/remediation/R07-storage-cloud.md`):
- `scripts/storage-check.sh` checks the active profile end to end: local 29/29, S3 profile on MinIO 30/30 (SHA-256 of the stored object and of every authorised download, key format, refusals, file removed when the metadata insert fails).
- Every S3 store failure, including an SDK retry that cannot re-read the upload stream, is an `ImageStorageException` (500 "Image could not be stored"). With the S3 profile, start-up fails fast while the store is unreachable and recovers on restart.
- `ims.storage.s3.path-style` (`S3_PATH_STYLE`, default `true` for MinIO; `false` for AWS S3). Switching profiles does not migrate files; migration requirements are in the R07 evidence. The AWS diagrams (`docs/architecture/aws.mmd`, `migration.mmd`) are the CWK1 target, not the running system: the prototype is cloud-ready and verified locally, not deployed.

### 7.7 workflow-service (8085, db `workflow_db`)

Domain: `WorkflowTask` (`id Long identity`, `patientId`, `imageId UUID nullable`, `reportId Long nullable`, `taskType TaskType`, `modality String nullable`, `performedBy Long`, `timestamp Instant`, `notes String`, `sourceEventId UUID unique` for idempotency). Enum `TaskType {IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION, CONSULTATION}`.

Consumers (`WorkflowEventListener`, queue `workflow.events.q` bound to `image.uploaded`, `report.drafted`, `report.confirmed`; DLQ `workflow.events.dlq`):

| Event | Task created |
|---|---|
| `ImageUploadedEvent` | IMAGE_UPLOAD, performedBy=uploadedBy |
| `ReportDraftedEvent` | IMAGE_REVIEW, performedBy=radiologistId |
| `ReportConfirmedEvent` | REPORT_CONFIRMATION, performedBy=doctorId |

After saving, publish `TaskRecordedEvent`. Skip if `sourceEventId` already processed.

| Method | Path | Roles |
|---|---|---|
| GET | `/api/workflow/tasks?patientId=&order=asc|desc` | staff; PATIENT(own). Repository: `findByPatientIdOrderByTimestampDesc/Asc` |
| POST | `/api/workflow/tasks` | DOCTOR, ADMIN; manual `CONSULTATION` only (FR16); publishes `TaskRecordedEvent` |
| GET | `/api/workflow/tasks/{id}` | staff |

Index: `(patient_id, timestamp)`.

As implemented (Phase 5):
- Packages: `domain` (`WorkflowTask`, `TaskType`), `repository` (`WorkflowTaskRepository`), `messaging` (`WorkflowEventListener`, `TaskEventPublisher` interface, `OutboxTaskEventPublisher` (Phase 8R; was `RabbitTaskEventPublisher`)), `service` (`WorkflowService` / `WorkflowServiceImpl`), `client` (`PatientClient`, `PatientExistsResponse`), `api` (`WorkflowController`, `TaskMapper`, `TaskRequest`, `TaskResponse`), `config` (`MessagingConfig`, `HttpClientsConfig`).
- The `timestamp` field is stored in column `task_timestamp` (`timestamp` is an SQL keyword); the index is `(patient_id, task_timestamp)`. Event tasks take their time from the event (`occurredAt`), so the timeline shows when the step happened, not when it was processed.
- `WorkflowEventListener` is a class-level `@RabbitListener(queues = "workflow.events.q")` with one `@RabbitHandler` per event type; the JSON converter picks the type from the `__TypeId__` header.
- Idempotency: `WorkflowTask.sourceEventId` is unique. A redelivered event finds its task (`findBySourceEventId`) and creates nothing; two copies processed at the same moment hit the unique constraint and the second is acknowledged as a duplicate. A duplicate is announced again with the same `taskId`; billing ignores a `taskId` it has charged, so this also recovers a `TaskRecordedEvent` that was lost after the commit.
- `TaskRecordedEvent` is published after the commit (`AfterCommit.run`, ADR-P4).
- `GET /api/workflow/tasks`: `order` is `desc` (default) or `asc`, anything else is 400. Staff must give `patientId` (400 otherwise). A PATIENT may omit it (own tasks); another patient's ID is 403 + DENIED. Reads are audited (READ, resource type `TASK`).
- `POST /api/workflow/tasks` body `{patientId, taskType?, notes?}`: `taskType` may be omitted or `CONSULTATION`, anything else is 400. The patient must be active (`PatientClient.exists`: 404 inactive, 502 unavailable). `performedBy` is the caller's staff ID (an ADMIN has none, so their user ID). Audited as CREATE. Notes (at most 500 characters) are never logged.

### 7.8 diagnosis-service (8086, db `diagnosis_db`)

Domain: `DiagnosticReport` (`id Long identity`, `patientId`, `imageId UUID`, `radiologistId Long`, `findings String (TEXT)`, `diagnosis String`, `status ReportStatus {DRAFT, CONFIRMED}`, `createdAt`, `updatedAt`, `confirmedBy Long`, `confirmedAt Instant`, `modality String`).

Behaviour on entity (encapsulation):
```java
public void confirm(Long doctorId) {           // name and signature match CWK1 Fig. 3
    if (status == ReportStatus.CONFIRMED) throw new ConflictException("Report already confirmed"); // Traces: FR9
    this.status = ReportStatus.CONFIRMED;
    this.confirmedBy = doctorId;
    this.confirmedAt = Instant.now();
}
public void revise(String findings, String diagnosis) { /* only when DRAFT, else ConflictException */ }
```

| Method | Path | Roles | Notes |
|---|---|---|---|
| POST | `/api/reports` | RADIOLOGIST | `{imageId, findings, diagnosis}`; `ImagingClient.getImage(imageId)` gives patientId + modality; publish `ReportDraftedEvent` |
| PUT | `/api/reports/{id}` | RADIOLOGIST | revise draft only |
| PUT | `/api/reports/{id}/confirm` | DOCTOR | 409 if already confirmed; publish `ReportConfirmedEvent` |
| GET | `/api/reports?patientId=&status=` | staff; PATIENT(own, CONFIRMED only) | |
| GET | `/api/reports/{id}` | staff; PATIENT(own) | |
| GET | `/api/reports/pending` | DOCTOR | status DRAFT, oldest first |

As implemented (Phase 5):
- Packages: `domain` (`DiagnosticReport`, `ReportStatus`), `repository` (`DiagnosticReportRepository`), `client` (`ImagingClient`, `ImageSummaryResponse`), `messaging` (`ReportEventPublisher` interface, `OutboxReportEventPublisher` (Phase 8R; was `RabbitReportEventPublisher`)), `service` (`DiagnosisService` / `DiagnosisServiceImpl`), `api` (`ReportController`, `ReportMapper`, `ReportRequest`, `ReportRevisionRequest`, `ReportResponse`), `config` (`HttpClientsConfig`), `seed` (`SeedReportsRunner`).
- `DiagnosticReport.confirm(Long doctorId)` and `revise(findings, diagnosis)` hold the state rules (409 "Report already confirmed"; a confirmed report cannot be revised). Overloads with a fixed time exist for the seed. A `@Version` column makes two simultaneous confirmations safe: the loser's optimistic-lock failure is turned into the same 409.
- One report per image: `image_id` is unique; drafting a second report is 409.
- `POST /api/reports` takes `patientId` and `modality` from `ImagingClient.getImage` (unknown image: 404; imaging-service failure: 502), never from the client. The radiologist ID is the caller's staff ID. `PUT /api/reports/{id}` is allowed only for the radiologist who drafted it (403 otherwise).
- `GET /api/reports?patientId=&status=` returns a list, newest first. A PATIENT always gets their own CONFIRMED reports only (asking for DRAFT returns an empty list); `GET /api/reports/{id}` of their own draft is 404, of another patient's report 403 + DENIED.
- Events: `ReportDraftedEvent` after the draft is saved, `ReportConfirmedEvent` after the confirm transaction commits (ADR-P4). A broker failure is logged and does not undo the report. Findings and diagnosis are never logged and are not in events.
- Audit: CREATE (draft), UPDATE (revise, confirm), READ (patient lists and single reports), resource type `REPORT`.

### 7.9 billing-service (8087, db `billing_db`)

Domain: `Charge` (`id`, `patientId`, `taskId Long unique` (idempotency), `taskType`, `modality`, `amount BigDecimal(10,2)`, `createdAt`). `PatientAccount` is a **read model built in the service layer**, not a table: `PatientAccount(patientId, List<Charge> charges)` with `getTotalCost()` summing amounts.

Strategy components:
```java
public interface PricingStrategy {
    ImageModality modality();                 // or null for non-image tasks
    BigDecimal calculate(TaskType taskType);
}
public abstract class ModalityPricingStrategy implements PricingStrategy {
    protected abstract BigDecimal multiplier();
    public BigDecimal calculate(TaskType t) { return Tariff.baseCost(t).multiply(multiplier()).setScale(2, HALF_UP); }
}
// XRayPricing (1.0), CtPricing (1.8), MriPricing (2.5) extend ModalityPricingStrategy; @Component each
public class PricingStrategyFactory { // injected List<PricingStrategy>, selects by modality; CONSULTATION -> base cost
```
`Tariff` holds base costs as constants (`IMAGE_UPLOAD=20.00`, `IMAGE_REVIEW=80.00`, `REPORT_CONFIRMATION=40.00`, `CONSULTATION=60.00`).

Consumer: `TaskRecordedListener` on queue `billing.tasks.q` (binding `task.recorded`, DLQ `billing.tasks.dlq`) → `BillingService.recordCharge(event)`; ignore duplicates by `taskId`.

| Method | Path | Roles |
|---|---|---|
| GET | `/api/billing/patients/{patientId}` | ADMIN, DOCTOR; PATIENT(own) → `{patientId, charges[], totalCost}` |
| GET | `/api/billing/summary` | ADMIN → `{totalCost, patientsBilled, chargeCount}` |
| GET | `/api/billing/tariff` | any → tariff table (shows strategy output) |

As implemented (Phase 5):
- Packages: `domain` (`Charge`, `PatientAccount`, `Tariff`, own `TaskType` and `ImageModality` copies), `pricing` (`PricingStrategy`, `ModalityPricingStrategy`, `XRayPricing`, `CtPricing`, `MriPricing`, `BaseTariffPricing`, `PricingStrategyFactory`), `repository` (`ChargeRepository`), `messaging` (`TaskRecordedListener`), `service` (`BillingService` / `BillingServiceImpl`, records `BillingSummary`, `TariffLine`), `api` (`BillingController`, `BillingMapper`, `PatientAccountResponse`, `ChargeResponse`, `BillingSummaryResponse`, `TariffLineResponse`), `config` (`MessagingConfig`), `seed` (`SeedChargesRunner`).
- `BaseTariffPricing` is the strategy with `modality() == null` (consultations, base cost unchanged). `PricingStrategyFactory` maps the injected strategies by modality and fails at startup if a modality has no strategy; `select(taskType, modality)` returns `BaseTariffPricing` for CONSULTATION. The selection is a map lookup over the injected components rather than a `switch`, so a new modality only needs a new `@Component`; `Tariff.baseCost` uses a `switch` expression over `TaskType`.
- Prices are `BigDecimal` with 2 decimal places, rounded half-up. Full table (GBP): upload 20.00 / 36.00 / 50.00, review 80.00 / 144.00 / 200.00, confirmation 40.00 / 72.00 / 100.00 for X-ray / CT / MRI; consultation 60.00.
- `TaskRecordedListener` is idempotent by `taskId` (check first, unique column as the backstop). An event that cannot be priced (unknown task type or modality, image task without modality) is rejected without requeue and ends in `billing.tasks.dlq`.
- `Charge.createdAt` is the event time. `GET /api/billing/patients/{id}` returns charges oldest first; an unknown patient has an empty account with `totalCost` 0.00. `GET /api/billing/tariff` returns one line per task type: `{taskType, baseCost, priceByModality}` (empty for CONSULTATION).
- Audit: READ of a patient account (resource type `BILLING`); a PATIENT asking for another account gets 403 + DENIED.

### 7.10 audit-service (8088, db `audit_db`)

Entity `AuditRecord` (all `AuditEvent` fields; append-only: no update/delete endpoints; repository extends `Repository` not `JpaRepository` with only `save` and finders). Consumer on `audit.q` bound to `audit.#`.

| Method | Path | Roles |
|---|---|---|
| GET | `/api/audit?patientId=&action=&from=&to=` | ADMIN, newest first, paged |

As implemented (Phase 6): `AuditRecord` is a Hibernate `@Immutable` entity whose columns are all `updatable = false`; `AuditRecordRepository` extends `Repository` and exposes only `save`, `existsByEventId` and the filtered `search`. Each record also keeps `receivedAt`. `event_id` is unique, so a redelivered event is stored once (checked first, and a unique-key clash from a concurrent copy is treated as a duplicate). An event with an unknown action or a missing required field is rejected with `AmqpRejectAndDontRequeueException` and goes straight to `audit.dlq`; other failures are retried 3 times first (TRD 9). `from` and `to` are ISO dates (UTC); `to` is inclusive. Results are sorted by `occurredAt` then `id`, newest first; default page size 50, maximum 200. Only patient-ownership refusals produced `DENIED` records up to Phase 8; since Phase 8R (R05) a 403 caused by a role check (`@PreAuthorize`) is recorded too (resource type `ENDPOINT`), and staff list reads record one `READ` per listed patient (TRD Section 6). Events published before `audit.q` existed (Phases 1 to 5) were dropped by the broker and are not in the log.

## 8. HTTP interface clients (Boot 4 HTTP Service Clients)

```java
@HttpExchange("/api/patients")
public interface PatientClient {
    @GetExchange("/{id}/exists") PatientExistsResponse exists(@PathVariable long id);
}
```
Register with `@ImportHttpServices(group = "patient", types = PatientClient.class)` and configure base URL `http://patient-service` with a `@LoadBalanced RestClient.Builder` (or set `spring.http.serviceclient.patient.base-url`). Add `TokenRelay` interceptor so the caller's JWT is forwarded. Set connect/read timeouts (2 s / 3 s). If HTTP Service Client auto-config is awkward, build proxies manually with `HttpServiceProxyFactory` + `RestClientAdapter`; keep the interface the same.

Clients to create: `AuthClient` (patient, staff), `PatientClient` (imaging), `ImagingClient` (diagnosis), `WorkflowClient`, `DiagnosisClient`, `BillingClient` (patient).

As implemented (Phase 3, Boot 4.1 / Cloud 2025.1): each service registers its clients with `@ImportHttpServices(group = "<eureka-service-id>", types = ...)` in `config.HttpClientsConfig`. Spring Cloud's `LoadBalancerRestClientHttpServiceGroupConfigurer` load-balances every group, and a group without a base URL resolves to `http://<group name>` through Eureka, so no `@LoadBalanced` builder or base-url property is needed. Timeouts are set per group with `spring.http.serviceclient.<group>.connect-timeout: 2s` and `read-timeout: 3s`. `TokenRelay` is added to every group by `ims-common`'s `ImsHttpClientAutoConfiguration`. Each service keeps its own copy of the request/response records (services share JSON contracts, not code).

## 9. Messaging configuration

- Exchange: `ims.events`, type topic, durable.
- Queues (durable, each with DLX `ims.dlx` and DLQ): `workflow.events.q`, `billing.tasks.q`, `audit.q`.
- Message converter: JSON (Jackson). Include `__TypeId__` mapping or use a per-listener typed method with `@Payload`. Prefer one listener method per event type with distinct routing keys.
- Publishing: through the transactional outbox (Phase 8R, ADR-P4). The event row commits with the business change, so events never reference rolled-back data and a committed change is never left unannounced; the relay sends it with publisher confirms and retries until confirmed. Delivery is at least once; consumers stay idempotent. (Phases 4 to 6 published directly after commit; R03 showed that loses events when the broker is down.)
- Retry: Spring AMQP retry 3 attempts with backoff, then DLQ.

As implemented (Phase 5): `ims-common` provides `ImsQueues.consumerQueue(queue, dlq, routingKeys...)`, which declares the durable queue with `x-dead-letter-exchange = ims.dlx` and `x-dead-letter-routing-key = <dlq>`, the DLQ bound to `ims.dlx`, and the bindings to `ims.events`; each consumer exposes the result as a `Declarables` bean (`workflow.events.q` / `workflow.events.dlq`, `billing.tasks.q` / `billing.tasks.dlq`; `audit.q` / `audit.dlq` in Phase 6). Queue names are constants in `EventRouting`. `AfterCommit.run(action)` registers a `TransactionSynchronization` (runs at once when no transaction is active). Consumers set `spring.rabbitmq.listener.simple.retry` (enabled, 3 attempts, 1 s initial interval, multiplier 2) and `default-requeue-rejected: false`, so a message that still fails goes to its DLQ instead of looping.

As implemented (Phase 8R, R03): every service with a database sets `spring.rabbitmq.publisher-confirm-type: correlated` and `spring.rabbitmq.publisher-returns: true`; the outbox refuses to start without them. The patient history (`GET /api/patients/{id}/history`) marks itself `partial`, with the warning "N recorded task(s) not charged yet; the total may still rise", while a task has no charge yet, so a lagging total is never shown as final. A message that keeps failing in a consumer ends in its `*.dlq`, visible in the RabbitMQ management UI, from where it can be moved back once fixed. Check: `scripts/event-delivery-check.sh`.

Revocation (Phase 8R, ADR-P6): routing keys `account.disabled`, `account.revocations` and `account.revocations.request` on `ims.events`. These are not work items, so they do not use durable queues or DLQs: each consuming instance (gateway and services) has its own exclusive, auto-delete queue, so every instance sees every message, and the 30 s snapshot replaces anything missed. auth-service answers requests from its own anonymous queue.

## 10. Data

`infra/postgres/init.sql`:
```sql
CREATE DATABASE auth_db; CREATE DATABASE patient_db; CREATE DATABASE staff_db; CREATE DATABASE imaging_db;
CREATE DATABASE workflow_db; CREATE DATABASE diagnosis_db; CREATE DATABASE billing_db; CREATE DATABASE audit_db;
```
One Postgres user `ims` for the prototype (state in README that production uses one user per service + RDS).

As implemented (Phase 8R, R04; ADR-P3 revision): `ims` is the bootstrap superuser and is no longer used by any service. The one-shot compose service `postgres-roles` runs `infra/postgres/service-roles.sh` on every `up`. It creates one login per service (`auth_svc` ... `audit_svc`, passwords `AUTH_DB_PASSWORD` ... in `.env`). Each login owns its own database and tables, has no superuser, CREATEDB or CREATEROLE right, and is the only login allowed to connect to that database (`CONNECT` revoked from `PUBLIC`). The script is idempotent and converts an existing volume. It is still one PostgreSQL instance and one failure domain.

Seeding: each service has a `@Profile("seed")`-guarded or `ims.seed.enabled=true` `CommandLineRunner` that inserts the PRD Section 9 data only if its table is empty. Seed IDs must be fixed (100000-100002, 500000-500001) so cross-service references line up. For seeded images/reports/tasks/charges, seed directly in each service's DB with consistent IDs and timestamps instead of relying on events (deterministic demo). Seeded image files are copied from `/seed/images` into storage on first start.


As implemented (Phase 5): the event-driven chain is seeded consistently without events. imaging: X-ray `...0101` (2026-12-01 09:00) and CT `...0102` (2026-12-02 10:30). diagnosis (`SeedReportsRunner`): report 1 on the X-ray, drafted 11:00 by Raj (500001) and CONFIRMED 15:00 by Dana (500000); report 2 on the CT, DRAFT since 2026-12-02 13:00. workflow (`SeedTasksRunner`, fixed source event IDs `...0201` to `...0205`): task 1 X-ray upload, 2 X-ray review (report 1), 3 X-ray confirmation (report 1), 4 CT upload, 5 CT review (report 2). billing (`SeedChargesRunner`, priced by the real strategies): 20.00 + 80.00 + 40.00 + 36.00 + 144.00 = 320.00 for patient 100000. Report and task IDs come from identity columns, so they match only on an empty database; each seed logs a warning if they differ.

## 11. Error model

All errors: `{"timestamp":"...","status":404,"error":"Not Found","message":"Patient 123 not found","path":"/api/patients/123","correlationId":"..."}`.

| Exception | Status |
|---|---|
| `ValidationException`, `MethodArgumentNotValidException` | 400 (include field errors) |
| unauthenticated, `UnauthorizedException` | 401 |
| `ForbiddenException`, `AccessDeniedException` | 403 |
| `NotFoundException` | 404 |
| `ConflictException` | 409 |
| downstream service failure | 502 |
| unexpected | 500 (no stack trace in body) |

Use Bean Validation (`@NotBlank`, `@Email`, `@Past`, `@Size`) on request records.

As implemented (Phase 8): `GlobalExceptionHandler` gives every standard Spring MVC 400/404 a message a client can act on, with `fieldErrors` where there is a field. A path or query parameter of the wrong type gives "Parameter 'id' must be a whole number" (or "must be one of [DOCTOR, RADIOLOGIST]" for an enum, "a UUID", "a date"); the rejected value is not echoed. An unreadable body gives "Request body is not valid JSON", or names the field (dotted path such as `address.postcode`) when Jackson knows it. Constraint annotations on controller parameters (`@Min(0) int page`) give one message per parameter. An unknown path inside a routed service gives "No endpoint GET /api/..." instead of Spring's "No static resource" text.

## 12. web-client

Vite + React + TS. Folder layout: `src/api/` (axios instance with JWT interceptor, one module per service), `src/auth/` (AuthContext, ProtectedRoute with allowed roles), `src/pages/`, `src/components/`, `src/types/` (TS types mirroring DTOs).

| Route | Roles | Content |
|---|---|---|
| `/login` | public | username/password form, error message |
| `/admin` | ADMIN | stat cards: active patients, staff total, total cost, charges; links |
| `/admin/patients` | ADMIN | table with search, add (modal form incl. username/password), edit, delete (confirm dialog) |
| `/admin/staff` | ADMIN | table, add doctor/radiologist, delete |
| `/admin/audit` | ADMIN | audit table with filters, DENIED rows highlighted |
| `/patients/:id` | staff, PATIENT(own) | patient card + history timeline (date ordered, icons per type) + total cost |
| `/radiology/upload` | RADIOLOGIST, ADMIN | patient picker, file input, modality and disease selects, submit |
| `/radiology/reports/new?imageId=` | RADIOLOGIST | findings/diagnosis form |
| `/doctor/pending` | DOCTOR | pending reports list, open, confirm button (shows 409 message if already confirmed) |
| `/me` | PATIENT | redirect to `/patients/{personId}` |

UX: role-aware nav bar, toast messages for success/error, loading states, accessible labels (WCAG basics: labels, focus states, contrast). Served in Docker by nginx on port 5173 (or 80 mapped to 5173) with `VITE_API_BASE=http://localhost:8080`.

As implemented (Phase 7): React 19.3, TypeScript 5.9 (typescript-eslint does not support TypeScript 7 yet), Vite 8, Tailwind CSS 4, React Router 8, axios 1.22; tests with Vitest 5 and Testing Library. The session (login response) is kept in `sessionStorage`, so it ends when the tab closes, and the client signs out when the token expires or any call returns 401. Routes are grouped by `ProtectedRoute` with the roles in the table above; a wrong role is sent to `/access-denied` without calling the server. One route was added: `/patients` (ADMIN, DOCTOR, RADIOLOGIST), a patient lookup and the landing page after login for DOCTOR and RADIOLOGIST, so a doctor can open a history (demo step 4). `/patients/:id` always calls the server, even for a patient opening another patient's ID, so the server refuses it with 403 and publishes `AuditEvent(DENIED)` (demo step 7); the page then shows "Access denied". On `/doctor/pending` a confirmed report stays on screen until refresh, and confirming it again shows the server's 409 as "already confirmed". The Docker image builds with `node:22-alpine` and serves with `nginxinc/nginx-unprivileged` (non-root, port 8080 published as 5173), with SPA fallback, security headers and a CSP whose `connect-src` is the gateway URL.

## 13. cli-client

Plain Java 21 console app (`uk.ac.kingston.ims.cli`). Classes: `ImsCliApplication` (main loop), `ConsoleMenu` (prints menu, reads choice with `Scanner`, `switch` on choice), `ApiClient` (wraps `HttpClient`, stores JWT, JSON via Jackson), `commands/` (one class per command implementing interface `CliCommand { String label(); void execute(ApiClient api, Scanner in); }`), `TablePrinter` (formatted output).

Menu:
```
=== ABC Healthcare IMS (CLI) ===
1. Login
2. List patients
3. Add patient
4. Delete patient
5. Count patients
6. Total cost (billing summary)
7. View patient history
8. List staff
0. Exit
```
Run: `java -jar cli-client/target/cli-client.jar --api http://localhost:8080`.

As implemented (Phase 8): no Spring in the CLI; `java.net.http.HttpClient` plus Jackson 3 (`tools.jackson.databind`), packed into one jar by `maven-shade-plugin` (`target/cli-client.jar`). The gateway address comes from `--api`, else the `IMS_API_URL` environment variable, else `http://localhost:8080`. `CliCommand` is the interface from this section plus a default `requiresLogin()` (false only for Login); the commands share an abstract `AbstractCommand`, and the menu picks one with a `switch` on the choice. Each command's prompts are in `ConsoleInput` (they ask again for bad numbers and dates). `ApiClient` keeps the login response in memory only, sends a new `X-Correlation-Id` (`cli-<uuid>`) on every request so CLI calls can be found in the service logs, forgets the session on any 401, and turns `ApiError` bodies into `ApiException`; the menu prints a short message chosen by HTTP status (field errors on 400, the correlation ID on 5xx). Passwords are read without echo when a terminal is attached (`PasswordReader`). A patient login gets their own ID as the default for "View patient history"; any other ID is refused by the server (403, audited). Leading byte order marks are dropped from input, because Windows PowerShell adds one to piped text.

As implemented (Phase 8R, R06; evidence in `docs/remediation/R06-clients.md`): `scripts/client-consistency-check.sh` runs the CLI on the compose network against the same gateway the browser uses. It checks that the CLI shows the same active-patient count, total cost and patient history (rows, total, order) as the API the web client calls. It also checks that a patient gets the same refusals in both clients, that the CLI ends a revoked session (401 "Token has been revoked") and that it explains an unreachable gateway. The web bundle and its CSP name only the gateway. Since R04 the gateway is published on 127.0.0.1 only, so a CLI on another machine needs `IMS_BIND_ADDRESS`. A second graphical client, the JavaFX `desktop-client`, was then added (Section 13a). The interpretation is recorded as a position, not an approval (R06 evidence, section 5).

## 13a. desktop-client (JavaFX, added in Phase 8R R06)

A second graphical client, added after the R06 review (option B in `docs/remediation/R06-clients.md`). It reuses the API and roles and has no backend of its own.

- Stack: Java 21, JavaFX 21 LTS (21.0.13; JavaFX 24+ needs a newer JDK), `java.net.http.HttpClient`, Jackson 3. No Spring. `maven-shade-plugin` builds `desktop-client/target/desktop-client.jar` with the JavaFX native libraries for Windows and Linux plus the build machine's own.
- Run: `java -jar desktop-client/target/desktop-client.jar [--api http://localhost:8080]`. The address comes from `--api`, else `IMS_API_URL`, else `http://localhost:8080`, as in the CLI.
- Screens:
  - **Login** (`LoginView`).
  - **Patient search** (`PatientSearchView`) for ADMIN, DOCTOR and RADIOLOGIST: search by name or ID, a table of matches, and "Open history" (or a double-click) on the selected patient. The admin also sees "Active patients" and "Total cost" (FR11).
  - **History** (`HistoryView`): header, date-ordered table with charges, total cost, newest or oldest first, and a warning when the history is partial. A patient goes straight to their own history; the server refuses any other with 403.
- Classes:
  - `ImsGateway` (interface) with `HttpImsGateway`: bearer token in memory, `X-Correlation-Id: desktop-<uuid>`, session dropped on any 401, `ApiError` bodies turned into `GatewayException`.
  - `View` (abstract), with subclasses `LoginView`, `PatientSearchView` and `HistoryView`.
  - `MainWindow`: chooses the first screen with a `switch` on `UserRole`. It runs every call off the JavaFX thread (`CallRunner`, `BackgroundCallRunner`). A 401 returns to login with "Your session has ended (...)"; 403, 404, 503 and an unreachable gateway are shown as sentences.
- Tests:
  - `HttpImsGatewayTest` (stub HTTP server) and `DesktopLauncherTest`.
  - `DesktopUiTest`: headless TestFX + Monocle against a fake gateway.
  - `DesktopLiveTest`: the real stack, with `-Dims.live.api`; it saves screenshots.
  - `scripts/desktop-client-test.sh` runs them in a Java 21 container. JavaFX needs Pango, FreeType and Fontconfig to draw text; without them the UI test classes are skipped with that reason, not failed.
- The ten service Dockerfiles build with `-pl '!cli-client,!desktop-client'`, and `.dockerignore` leaves out `desktop-client/src`, so the service images do not change.

## 14. docker-compose.yml requirements

- Services: `postgres` (mount init.sql, healthcheck `pg_isready`), `rabbitmq` (management image, ports 5672, 15672, healthcheck), `discovery-server`, `api-gateway`, eight business services, `web-client`. Optional `minio` under compose profile `s3`.
- Each Spring service: multi-stage Dockerfile (Maven build stage → `eclipse-temurin:21-jre` runtime), `JAVA_TOOL_OPTIONS=-Xmx256m`, env vars for DB URL, Rabbit host, Eureka URL, `JWT_SECRET`, `depends_on` with `condition: service_healthy` for postgres and rabbitmq, healthcheck on `/actuator/health`.
- Volumes: `pgdata`, `imagedata` (imaging-service `/data/images`), `./seed/images:/seed/images:ro`.
- Expose only gateway (8080), eureka (8761), rabbit UI (15672), web (5173) to host by default; business service ports may be exposed for Swagger during development.
- As implemented (Phase 8R, R04, superseding the line above): only the gateway (8080) and web client (5173) are published, bound to `${IMS_BIND_ADDRESS:-127.0.0.1}`. Eureka, RabbitMQ (AMQP and management), PostgreSQL, MinIO and the eight service ports are reachable only inside the Docker network. `docker-compose.dev.yml` is an opt-in override. It publishes those diagnostic ports on 127.0.0.1 and exposes the gateway route list. Use it with `docker compose -f docker-compose.yml -f docker-compose.dev.yml up`, or set `COMPOSE_FILE` in `.env`. Other compose variables: `IMS_ENVIRONMENT` (default `local`), `SEED_ENABLED` (default `true`), `CORS_ALLOWED_ORIGINS` and the per-service database passwords. `scripts/exposure-check.sh` checks the boundary. Evidence is in `docs/remediation/R04-deployment-boundary.md`.
- **Production boundary** (not implemented; prerequisites for any real deployment):
  - TLS at the ingress (load balancer or gateway), and TLS or a service mesh on internal links: database, broker and service to service.
  - Private subnets for everything except the ingress.
  - Secrets in a secret manager, rotated, with one RabbitMQ account per service.
  - Encryption at rest for the database, broker volumes and image bucket.
  - Least-privilege cloud IAM.
  - Automated backups with tested restore.
  - Centralised logs, metrics and alerts (including outbox backlog and DLQ depth).
  - RS256 tokens from a managed identity provider (ADR-P2).
  - `IMS_ENVIRONMENT` set to something other than `local`, with `SEED_ENABLED=false`.

  None of this is claimed as implemented, and the prototype is not presented as compliant with any healthcare regulation.

- As implemented (Phase 5): every Java container gets its JVM options from the `x-jvm-options` anchor in `docker-compose.yml`: `-Xmx128m -Xss512k -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:TieredStopAtLevel=1`, overridable with `IMS_JVM_OPTS` in `.env`. With the Dockerfile default (`-Xmx256m`) nine services did not fit in a 2 GB Docker Desktop VM: the VM's OOM killer stopped JVMs in a loop. With the smaller settings the whole stack runs in about 1.4 GB. The Dockerfiles keep `-Xmx256m` for use outside compose. As implemented (Phase 6): the Docker Desktop VM was raised to 4 GB and the compose default heap to `-Xmx256m` (other options unchanged; the stack then uses about 2.8 GB idle); the 2 GB settings are kept in `.env.example` as `IMS_JVM_OPTS`. As implemented (Phase 8, clean-machine test): `docker compose down -v && docker compose up --build` first failed because auth-service took about 180 s to start with every JVM booting at once, longer than its healthcheck allowed (40 s `start_period` + 12 retries × 10 s), so compose never started patient-service and staff-service. Every Java healthcheck now has `start_period: 180s` with `start_interval: 5s` (failures in the start period do not count, and a service is marked healthy as soon as it answers, so a fast start is not delayed). The root `.dockerignore` also leaves out `docker-compose.yml`, `cli-client/src` and `**/src/test`, so changing the compose file, the CLI or a test no longer rebuilds all ten images. Measured on a 4 GB Docker Desktop VM with a warm Maven cache: image build 200 s, then 157 s until all 13 containers are healthy (about 6 minutes in total); starting again with no changes (`up --build`) takes about 1 minute.

- As implemented (Phase 8R, R01; evidence in `docs/remediation/R01-startup.md`): the ten service Dockerfiles share a byte-identical build stage, one Maven reactor build of every server module (`-T 1C`, `-pl '!cli-client'`), which BuildKit runs once for all images; each runtime stage copies out its own jar. The Eureka server sets `use-read-only-response-cache: false` and the five services that call others set `spring.cloud.loadbalancer.cache.ttl: 5s`, so a new instance is visible within seconds (before this, calls between services could fail with "No instances available" for up to about 30 s after the stack reported ready). patient-service and staff-service no longer wait for auth-service. Healthchecks poll every 1 to 3 s during `start_period`, and the RabbitMQ check only runs once the broker's Erlang cookie exists (an earlier probe running as root created the cookie and crashed the broker). Measured with `scripts/measure-startup.ps1` on the same 4 GB VM, base images and Maven cache present, median of 3: cold `down -v` + `build --no-cache` + up to ready 253 s (was 316 s); warm restart 124 s (was 134 s). A first-ever start that also downloads base images and dependencies was not measured.

## 15. Testing

| Level | What | Tool |
|---|---|---|
| Unit | `PricingStrategyFactory` and each strategy (table-driven: 4 task types × 3 modalities, plus CONSULTATION) | JUnit 5 parameterized |
| Unit | `DiagnosticReport.confirm()` and `revise()` state rules | JUnit 5 |
| Unit | `PatientServiceImpl` create/deactivate with mocked repository and `AuthClient` (including compensation when auth fails) | Mockito |
| Unit | `PatientHistoryService` merge + sort + partial result when billing fails | Mockito |
| Unit | `WorkflowEventListener` idempotency | Mockito |
| Web slice | `@WebMvcTest` for one controller per service with security (401/403 cases) | Spring Boot Test |
| Integration (optional) | billing listener with real RabbitMQ and Postgres | Testcontainers |
| End to end | `http/ims-api.http` scripted flow: login → create patient → upload → report → confirm → history → totals | REST Client |
| Script | `scripts/smoke-test.sh` using curl + jq to run the same flow and assert £252.00 | bash |

Target: ≥ 70% line coverage on `service` and `domain` packages (JaCoCo report in parent build).

As implemented (Phase 8): the parent POM runs the JaCoCo agent with every module's tests and writes `<module>/target/site/jacoco/` (HTML and CSV) in the `test` phase. `scripts/coverage-summary.sh` adds up the `*.service` and `*.domain` packages of the eight business services and exits 1 if any is below 70%. Measured on 2026-12-10 (270 tests, 0 failures): auth 98.2%, patient 86.7%, staff 74.7%, imaging 95.6%, workflow 96.0%, diagnosis 92.6%, billing 100%, audit 97.9%; 90.7% overall (945 of 1042 lines). The build is slow when the whole stack is running in a 4 GB Docker VM (the VM swaps); stop the stack or give the VM 6 GB for faster test runs.

Re-measured in Phase 8R R08 (`docs/remediation/R08-regression.md`, revision `590d2cc`): 366 Java tests, 0 failures (2 desktop live tests skipped without a stack); service + domain coverage 92.2% (979 of 1062 lines), lowest staff-service 77.5%. Also: web 45 tests (`npm test`), desktop client 24 with fonts and the stack (`scripts/desktop-client-test.sh`), and the full-stack scripts listed in `CLAUDE.md` (Phase 8R regression checks), including `scripts/fr-regression-check.mjs` for FR1 to FR16.

## 16. Observability (lightweight)

- Actuator health on all services; gateway route list at `/actuator/gateway/routes` (since Phase 8R R04 only when `GATEWAY_ACTUATOR_ENDPOINTS` includes `gateway`, as `docker-compose.dev.yml` sets: the list is unauthenticated).
- Correlation ID filter: gateway adds `X-Correlation-Id`; services put it in MDC and log pattern; forward it on outgoing HTTP calls and as an AMQP header.
- Log one INFO line per event published/consumed: `event=ImageUploaded imageId=... patientId=...` (no names or conditions in logs: privacy).

As implemented (Phase 8): the gateway sets `X-Correlation-Id` (or keeps the caller's; the CLI sends `cli-<uuid>`), `CorrelationIdFilter` puts it in the MDC and every log line prints it (`%X{correlationId}`), `TokenRelay` forwards it on HTTP Service Client calls, and `ims-common` now also carries it over RabbitMQ: `CommonRabbitConfig` adds `CorrelationIdMessages.stampOutgoing()` to the `RabbitTemplate` (header from the MDC) and `bindIncoming()` to every listener container (header back into the MDC, or a new `amqp-<uuid>` if absent). One upload can therefore be followed through imaging, workflow, billing and audit logs with one ID. Health: every service has a compose healthcheck (`/actuator/health`, `pg_isready`, `rabbitmq-diagnostics`, and `GET /healthz` in the web-client image). Memory: each Java container is capped by `mem_limit` (`IMS_JAVA_MEM_LIMIT`, default 512m) on top of the heap settings in Section 14; PostgreSQL and RabbitMQ at 512m, the web client at 64m.

## 17. Design-to-code traceability (must be kept up to date in `docs/traceability.md`)

| CWK1 element | Code element |
|---|---|
| Fig. 2 component "Auth Service / IAuthAPI" | `auth-service`, `AuthController`, `AuthClient` |
| Fig. 2 "Patient Service / IPatientAPI, IHistoryAPI" | `PatientController`, `PatientHistoryController`, `PatientService`, `PatientHistoryService` |
| Fig. 2 "Staff Service / IStaffAPI" | `StaffController`, `StaffService` |
| Fig. 2 "Imaging Service / IImageAPI" | `ImageController`, `ImageService` |
| Fig. 2 "Workflow Service / IWorkflowAPI" | `WorkflowController`, `WorkflowService` |
| Fig. 2 "Diagnosis Service / IReportAPI" | `ReportController`, `DiagnosisService`, `DiagnosisClient` |
| Fig. 2 "Billing Service / IBillingAPI" | `BillingController`, `BillingService`, `BillingClient` |
| Fig. 2 "Audit Service / IAuditAPI" | `AuditController`, `AuditService` |
| Fig. 2 "Message Broker ims.events" | `EventRouting`, `CommonRabbitConfig` |
| Fig. 3 `Person`, `Address`, `Patient` | `patient-service/domain/Person.java`, `Address.java`, `Patient.java` |
| Fig. 3 `MedicalStaff`, `Doctor`, `Radiologist` | `staff-service/domain/*` |
| Fig. 3 `UserAccount` | `auth-service/domain/UserAccount.java` |
| Fig. 3 `MedicalImage`, `ImageModality`, `DiseaseCategory`, `ImageStorage`, `LocalImageStorage`, `S3ImageStorage` | `imaging-service/domain/*`, `imaging-service/storage/*` |
| Fig. 3 `WorkflowTask`, `TaskType` | `workflow-service/domain/*` |
| Fig. 3 `DiagnosticReport` | `diagnosis-service/domain/DiagnosticReport.java` |
| Fig. 3 `Charge`, `PatientAccount`, `PricingStrategy`, `XRayPricing`, `CtPricing`, `MriPricing` | `billing-service/domain/*`, `billing-service/pricing/*` |
| Fig. 4 upload sequence | `ImageController.upload` → `ImageServiceImpl.upload` → `ImageStorage.store` → `ImageEventPublisher` → `WorkflowEventListener` → `TaskRecordedListener` |
| Fig. 5 report sequence | `ReportController.create/confirm` → `DiagnosticReport.confirm` → events |
| Fig. 6 history sequence | `PatientHistoryService.getHistory` parallel clients |
| Table 11 tariff | `Tariff`, strategies, `PricingStrategyTest` |
| Table 12 endpoints | controllers listed in Section 7 |

Checked against the CWK1 report on 2026-12-12 (Phase 8R, R00 open question 1): every Fig. 3 name exists in the code, and the Table 11 tariff is identical. Deliberate deviations, role differences from Table 12, one corrected interface name (`IReportAPI`) and one open gap (gateway rate limiting) are recorded in `docs/cwk1-comparison.md`.

## 18. Prototype ADRs to write in `docs/adr/`

- ADR-P1 Framework versions (Boot 4 / Cloud 2025.1, or fallback).
- ADR-P2 HS256 shared secret in prototype vs Cognito RS256 in production.
- ADR-P3 Single Postgres container with 8 databases vs one per service.
- ADR-P4 Events published after commit vs transactional outbox (decided in Phase 8R: transactional outbox).
- ADR-P5 Local file storage default, S3 adapter via profile.
- ADR-P6 Revoking issued tokens when an account is disabled: events plus snapshot over RabbitMQ, fail closed (Phase 8R).

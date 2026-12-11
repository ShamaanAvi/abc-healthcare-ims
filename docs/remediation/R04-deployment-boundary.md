# Phase 8R, R04: Local deployment defaults and production boundary

| Field | Value |
|---|---|
| Work package | R04 (gate 8R.1), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Done for the local deployment. The production controls in section 6 are documented prerequisites, not implemented controls |
| Decision records | ADR-P2 (revision: published demo secret), ADR-P3 (revision: one database login per service), ADR-P5 (MinIO ports) |
| Check script | `scripts/exposure-check.sh` (58 checks; 26 failed before the change, 0 after) |

## 1. Review (before the change)

Environment: Docker Desktop on Windows 11, 4 GB VM, the R03 stack (commit `4538c93`), `.env` copied from `.env.example`.

| Area | Found | Verdict |
|---|---|---|
| Published ports | Gateway 8080, web 5173, all eight service ports 8081-8088, Eureka 8761, RabbitMQ 5672 and 15672 published on `0.0.0.0` (and `[::]`); MinIO 9000/9001 with profile `s3`. From the machine's LAN address `192.168.0.1`, port 8082 answered 401 and port 15672 answered 200 | Too wide: only the gateway and web client are needed by users |
| Demo JWT secret | The local `.env` still held the `.env.example` placeholder `JWT_SECRET`. A token signed with that public value (`role=ADMIN`, invented user 999999) got 200 on `GET /api/patients` and `GET /api/audit` | Serious once ports are reachable from the network |
| Gateway route list | `GET /actuator/gateway/routes` returned 200 without a token (route IDs, predicates, filters) | Unnecessary information disclosure |
| Database logins | All eight services connected as `ims`, the container's bootstrap superuser (80 JDBC sessions); every database owned by `ims` and open to `PUBLIC` for `CONNECT` | No least privilege: one compromised service could reach every database |
| RabbitMQ | `.env.example` used `guest`/`guest`, allowed from other containers by `loopback_users.guest = false` | Demo only; acceptable locally, not elsewhere |
| Internal routes | `/internal/users` is not routed by the gateway (404). Traversal attempts (`../`, `%2e%2e`, `..;`) are rejected with 400 before routing. Directly on auth-service: no token 401, doctor token 403 | Already correct |
| Service-side enforcement | Direct calls inside the Docker network: no token 401, patient reading another patient 403 (patient and billing services) | Already correct; the gateway is not the only control |
| CORS | Foreign origin pre-flight 403; `http://localhost:5173` allowed. The origin was fixed in `docker-compose.yml` although `.env.example` told users to change it | Correct; made configurable |
| Uploads and images | 50 MB limit at the gateway and in the service; PNG, JPEG and DICOM only, checked against the file signature; storage keys are UUID paths checked against a pattern and the storage root; download requires the owner, staff or admin, with `X-Content-Type-Options: nosniff` | Already correct |
| Error bodies | `ApiError` with a generic message for unexpected errors; no stack traces | Already correct |
| Web client | nginx (non-root) with CSP, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy: no-referrer`, `server_tokens off` | Already correct |
| Logs | No configured secret, seed password or JWT found in any container log | Already correct |
| Synthetic data | Seed data and images are synthetic (PRD Section 9, `scripts/generate-seed-images.mjs`) | Correct |

## 2. Change

1. Ports (`docker-compose.yml`):
   - Only the gateway and the web client are published. Both are bound to `${IMS_BIND_ADDRESS:-127.0.0.1}`.
   - The new `docker-compose.dev.yml` is opt-in. It publishes the diagnostic ports (service Swagger UIs, Eureka, RabbitMQ AMQP and management, MinIO) on 127.0.0.1 and turns the gateway route list back on.
   - To use it: `docker compose -f docker-compose.yml -f docker-compose.dev.yml up`, or set `COMPOSE_FILE` in `.env`.
2. Gateway: `management.endpoints.web.exposure.include` is now `${GATEWAY_ACTUATOR_ENDPOINTS:health,info}`. `CORS_ALLOWED_ORIGINS` is read from `.env`.
3. Demo values: `DemoDefaultsGuard` (ims-common, auto-configured in the gateway and every service) looks for:
   - placeholder secrets (`change-me...`) in the JWT secret, database password, RabbitMQ password and S3 secret key;
   - the RabbitMQ `guest` account;
   - `ims.seed.enabled=true`.

   What it does depends on `IMS_ENVIRONMENT`:
   - `local` (the default): it logs a warning that names the settings.
   - any other value: the application refuses to start.
   - In both cases it never prints the values.
4. Database (ADR-P3 revision):
   - The one-shot compose service `postgres-roles` runs `infra/postgres/service-roles.sh` after PostgreSQL is healthy and before any business service starts.
   - It creates `auth_svc` ... `audit_svc`, each with its own password from `.env`.
   - Each login owns only its database and tables. `CONNECT` is revoked from `PUBLIC`.
   - The script is idempotent. It converted the existing development volume in place (table and sequence ownership moved from `ims`), with no data loss: the seeded and earlier test data were still served afterwards.
5. `.env.example`:
   - The header states that every value is public.
   - New settings: `IMS_ENVIRONMENT`, `IMS_BIND_ADDRESS`, `SEED_ENABLED` and the eight database passwords.
   - The RabbitMQ account is now `ims` with a placeholder password instead of `guest`.
6. Scripts:
   - `scripts/exposure-check.sh` (new).
   - `scripts/measure-startup.ps1` reads Eureka from inside its container.
   - `scripts/event-delivery-check.sh` stops with a clear message when the RabbitMQ management API is not published.

## 3. Results after the change

| Check | Before | After |
|---|---|---|
| `scripts/exposure-check.sh` (default compose) | 26 FAIL | 58 PASS, 0 FAIL |
| Published ports | 13 on `0.0.0.0` and `[::]` | `127.0.0.1:8080`, `127.0.0.1:5173` |
| Diagnostic ports on localhost (8081-8088, 8761, 5672, 15672, 9000, 9001) | reachable | no answer |
| LAN address 192.168.0.1: 8080, 5173, 8082, 15672 | 404, 200, 401, 200 | no answer |
| Gateway route list | 200 | 404 (200 with the dev override, still loopback only) |
| JDBC sessions as superuser `ims` | 80 | 0; each database used only by its own login |
| `patient_svc` connecting to `billing_db` | (login did not exist) | "permission denied for database" |
| `audit-service` started with `IMS_ENVIRONMENT=staging` and the demo `.env` | (no check) | exits 1: "Refusing to start in environment 'staging' with demo settings: ims.jwt.secret, spring.datasource.password, spring.rabbitmq.password, spring.rabbitmq.username" |
| `DEV=1 scripts/exposure-check.sh` with `docker-compose.dev.yml` | n/a | PASS: every published port on 127.0.0.1, nothing on the LAN address |

Regression on the hardened stack:

| Check | Result |
|---|---|
| `scripts/smoke-test.sh` | PASS, CT flow £252.00 (3 tasks) |
| `scripts/revocation-check.sh` (R02) | PASS; the direct-to-service steps are skipped by default because those ports are no longer published (covered inside the network by `exposure-check.sh` section 3) |
| `scripts/event-delivery-check.sh` (R03, with the dev override) | 12/12 PASS |
| Web client `http://localhost:5173` | 200 |
| CLI (`cli-client.jar` run in a container on the compose network against `http://api-gateway:8080`) | login, count patients (18) and billing summary (£3344.00) work |
| Maven `verify` (server modules) | BUILD SUCCESS, 304 tests (was 297): ims-common 96 (+7 `DemoDefaultsGuardTest`), api-gateway 13, auth 32, patient 38, staff 20, imaging 31, workflow 19, diagnosis 22, billing 26, audit 7 |

### Automated tests

| Test | What it proves |
|---|---|
| `DemoDefaultsGuardTest.demoConfiguration_reportsEverySettingByName` | placeholder secrets, guest and the seed are all detected |
| `DemoDefaultsGuardTest.localEnvironment_isTheDefault_andOnlyWarns` | `cp .env.example .env && docker compose up` still works |
| `DemoDefaultsGuardTest.otherEnvironment_refusesDemoSettings_withoutPrintingValues` | refusal outside local; no secret value in the message |
| `DemoDefaultsGuardTest.otherEnvironment_refusesTheSeedAlone` | demo accounts are refused even with real secrets |
| `DemoDefaultsGuardTest.otherEnvironment_acceptsRealValues` | real configuration starts |
| `DemoDefaultsGuardTest.blankOrMissingSecrets_areLeftToTheComponentThatNeedsThem` | no false alarms; case-insensitive detection |
| `DemoDefaultsGuardTest.autoConfiguration_stopsTheContextOutsideLocal` | the auto-configuration fails the context, not just the class |

## 4. Behaviour changes for developers

- Swagger UIs, Eureka and the RabbitMQ UI need `docker-compose.dev.yml` (CLAUDE.md "Useful URLs", `http/ims-api.http`).
- A service run from the IDE against the Docker broker also needs the dev override, which publishes AMQP 5672 on loopback.
- To use the stack from another device, set `IMS_BIND_ADDRESS=0.0.0.0`. Set real secrets and `IMS_ENVIRONMENT` other than `local` first.
- An existing RabbitMQ volume keeps the account it was created with. An older `.env` with `guest` keeps working locally, and the guard warns about it.

## 5. Remaining limitations (local)

- With `IMS_ENVIRONMENT=local` the placeholder JWT secret is accepted, with a warning. Anyone who can reach the gateway can still forge a token. Loopback binding limits that to the local machine. The development `.env` used here still holds the placeholder (reported by `exposure-check.sh` as INFO).
- Inside the PostgreSQL container, loopback connections are trusted (official image default). Over the Docker network, passwords are checked.
- All services share one RabbitMQ account (ADR-P6 trust boundary). Per-service broker accounts are future work.
- It is still one PostgreSQL instance: one failure domain for all eight databases (ADR-P3).
- Plain HTTP everywhere, including between containers.
- A validation error on `/internal/users` is returned before the role check (method security runs after request-body binding). A non-admin with an empty body therefore sees the field names (400) instead of 403. No account is created and no data is exposed.

## 6. Production boundary (prerequisites, not implemented)

These are required before any real deployment. None is claimed as implemented. This prototype is not presented as compliant with any healthcare regulation.

| Control | Local prototype (verified) | Production prerequisite |
|---|---|---|
| Transport | Loopback-only ports; plain HTTP | TLS at the ingress; TLS or mTLS on internal links (services, PostgreSQL, RabbitMQ, object storage) |
| Network | Docker network; only gateway and web published | Private subnets for everything but the ingress; security groups per service |
| Identity | HS256 shared secret, revocation per ADR-P6 | Managed identity provider, RS256 + JWKS (ADR-P2) |
| Secrets | `.env`; guard refuses published values outside `local` | Secret manager with rotation; one account per service for database and broker |
| Data at rest | Docker volumes, unencrypted | Encrypted database, broker storage and image bucket (KMS) |
| Database | One instance, one login per service (verified) | One managed instance per service or group; migrations instead of `ddl-auto` |
| Backups | None | Automated backups and point-in-time recovery, restore tested |
| Monitoring | Logs, health checks, outbox ERROR lines | Central logs, metrics and alerts (outbox backlog, DLQ depth, auth failures) |
| Data | Synthetic seed only | Seed disabled (`SEED_ENABLED=false`, enforced by the guard) |

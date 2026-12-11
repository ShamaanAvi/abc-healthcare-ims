# CLAUDE.md

Instructions for Claude Code working in this repository. Read this file fully before every session. Then read `PRD.md`, `TRD.md` and `IMPLEMENTATION_PLAN.md`.

## Project in one paragraph

University coursework (Kingston University, CI7250 CWK2, worth 50% of the module, due 15 January 2027). We are building a working prototype of the ABC Healthcare Image Management System using a **service-oriented microservices architecture** designed in CWK1. Java 21 + Spring Boot 4 + Spring Cloud 2025.1 backend (8 business services + gateway + Eureka + shared `ims-common`), React + TypeScript web client, Java CLI client, JavaFX desktop client (Phase 8R R06), PostgreSQL, RabbitMQ, Docker Compose. The marker grades OO fundamentals, service/component/interface use, completeness, and traceability from the CWK1 design to code.

## Golden rules

1. **Names are contracts.** Class, interface, enum, endpoint, event, queue and port names in `TRD.md` trace to CWK1 diagrams. Do not rename them. If a name must change, update `TRD.md`, `docs/traceability.md` and tell the user.
2. **Every source file starts with a header box** (format below). Java, TypeScript, SQL, Dockerfiles and shell scripts all included. This is an explicit marking criterion.
3. **Layering is strict.** `api → service → repository/client/messaging`. Controllers never touch repositories. `domain` never imports Spring web, clients or messaging.
4. **Program to interfaces.** Service layer = interface + `Impl`. Storage, pricing, outbound HTTP calls and audit publishing are interfaces. This is an explicit marking criterion.
5. **Each service owns its data.** No service reads another service's database. No JPA entities in `ims-common`. Cross-service references are IDs only.
6. **Privacy by default.** Never log names, addresses, conditions, findings or diagnoses. Log IDs only. Patient-role users may only access their own `patientId`; violations throw `ForbiddenException` and publish an `AuditEvent` with `action=DENIED`.
7. **Keep it runnable.** After each task, `./mvnw -q -DskipTests package` must pass and `docker compose up --build` must still start. Never leave the build broken at the end of a session.
8. **Small, reviewable steps.** One `IMPLEMENTATION_PLAN.md` task at a time. Tick its checkbox when done. Commit after each task with a message like `feat(billing): pricing strategies (FR10)`.
9. **No secrets in git.** Use `.env` (gitignored) and `.env.example`. Seed passwords are demo-only and documented in README.
10. **Do not over-engineer.** No Kubernetes, no Kafka, no Config Server, no OAuth server, no CQRS frameworks. If tempted, write it as "future work" in `docs/future-work.md`.

## Header box format

Java / TypeScript / JS:
```java
/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Business rules for registering, updating, deactivating and
 *               counting patients; allocates numeric patient IDs (>= 100000).
 *  Design ref : CWK1 Fig. 3 (Patient, Person, Address), Table 12, Table 13
 *  Traces to  : FR1, FR2, FR11
 * ============================================================================
 */
```
SQL / YAML / Dockerfile / shell: same fields using `#` or `--` comment lines.

## Comment and naming conventions

- Javadoc on every public class and public method: what it does, params, returns, exceptions.
- Inline `// Traces: FR9` comment at the line that implements a key rule (e.g. the 409 check in `DiagnosticReport.confirm`).
- Constants for magic values (`Tariff.IMAGE_UPLOAD_BASE`, `PATIENT_ID_START = 100000`).
- Meaningful variable names (`activePatientCount`, not `c`). No single-letter names except loop indices and lambdas.
- DTOs are Java `record`s named `XxxRequest` / `XxxResponse`. Mappers are small classes `XxxMapper` with static or instance `toResponse` / `toEntity` methods.
- Enums in UPPER_SNAKE_CASE values matching `TRD.md`.
- Package base: `uk.ac.kingston.ims.<service>`.
- TypeScript: strict mode, no `any`, types in `src/types`.

## OO features that must be visible (marker looks for these)

- Abstract class + inheritance: `Person` → `Patient`; `MedicalStaff` (abstract) → `Doctor`, `Radiologist`; `ModalityPricingStrategy` (abstract) → `XRayPricing`, `CtPricing`, `MriPricing`.
- Polymorphism: `MedicalStaff.canConfirmReports()`; `PricingStrategy.calculate()` chosen at runtime; `CliCommand.execute()` in the CLI.
- Encapsulation: private fields, behaviour on entities (`Patient.deactivate()`, `DiagnosticReport.confirm()`), no public setters for invariants like `status`.
- Composition: `Address` embedded in `Person`; `PatientAccount` aggregates `Charge`s.
- Interfaces: listed in `TRD.md` Section 5, 7, 8.
- Selection: `switch` expressions on enums (staff factory, pricing factory, CLI menu); validation `if` branches.
- Design patterns: Strategy, Factory, Repository, Adapter (`ImageStorage`), API Gateway, Observer/pub-sub (events), API Composition.

## Commands

```bash
# build everything (from repo root)
./mvnw clean package -DskipTests
./mvnw test                                  # all unit tests
./mvnw -pl billing-service -am test          # one service

# run the whole system
cp .env.example .env
docker compose up --build                    # first run ~3-5 min
docker compose up --build billing-service    # rebuild one service
docker compose logs -f workflow-service
docker compose down -v                       # reset all data (re-seeds on next start)

# web client dev mode (optional, outside Docker)
cd web-client && npm ci && npm run dev       # http://localhost:5173

# CLI
./mvnw -pl cli-client -am package -DskipTests
java -jar cli-client/target/cli-client.jar --api http://localhost:8080

# JavaFX desktop client (Phase 8R R06)
./mvnw -pl desktop-client -am package -DskipTests
java -jar desktop-client/target/desktop-client.jar --api http://localhost:8080
./scripts/desktop-client-test.sh            # its tests, headless, in a container (LIVE=1: also against the stack)

# smoke test end to end (expects £252.00 for the CT flow)
./scripts/smoke-test.sh

# Phase 8R regression checks (stack running; see docs/remediation/R08-regression.md)
node scripts/fr-regression-check.mjs         # FR1 to FR16 on fresh synthetic records
./scripts/revocation-check.sh                # R02 disabled accounts and old tokens
./scripts/event-delivery-check.sh            # R03 outbox, replay, dead letters
./scripts/exposure-check.sh                  # R04 published ports, secrets, DB logins
node scripts/access-audit-check.mjs          # R05 role/ownership matrix and audit
./scripts/client-consistency-check.sh        # R06 web and CLI show the same data
./scripts/storage-check.sh                   # R07 active storage profile (local or s3)
./mvnw test && ./scripts/coverage-summary.sh # tests, then service + domain coverage
```

Useful URLs: gateway http://localhost:8080 and web http://localhost:5173 (the only published ports, on 127.0.0.1). With `docker-compose.dev.yml` (Phase 8R R04) also: Eureka http://localhost:8761, RabbitMQ http://localhost:15672 (user and password from `.env`), Swagger per service `http://localhost:<port>/swagger-ui.html`.

## Definition of done (per task)

- [ ] Code compiles; module tests pass.
- [ ] Header box on every new file; Javadoc on public API.
- [ ] Endpoint reachable through the gateway with the correct roles (401/403 checked).
- [ ] Errors return the standard `ApiError` JSON.
- [ ] Any event published is consumed and visible in logs.
- [ ] `docs/traceability.md` updated with new class → FR rows.
- [ ] `http/ims-api.http` has a request for any new endpoint.
- [ ] Checkbox ticked in `IMPLEMENTATION_PLAN.md`.

## Things to verify instead of guessing

- Spring Boot 4 starter names, Spring Cloud 2025.1 artifact names and springdoc version: check start.spring.io / Maven Central before writing POMs.
- Jackson 3 package names (`tools.jackson.databind`) in Boot 4 code.
- HTTP Service Client registration API (`@ImportHttpServices`) in the Boot version actually used.
If something cannot be confirmed, use the TRD fallback (ADR-P1) and record it.

## When the user asks for presentation material

Follow `PRESENTATION_AND_DEMO_GUIDE.md`. Capture screenshots from the running app, not mock-ups. Code snapshots must show header boxes and interfaces.

## Do not

- Do not commit `node_modules/`, `target/`, `.env`, uploaded images in `/data`.
- Do not use real patient data or real medical images.
- Do not disable security to "make it work"; fix the token or role instead.
- Do not use em dashes in documentation the user will submit (user preference).
- Do not write the GAI acknowledgement or any reflective text on the student's behalf; leave a clearly marked placeholder for Shaamil to write.

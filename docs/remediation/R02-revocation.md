# Phase 8R, R02: Account disabling and revocation of issued tokens

| Field | Value |
|---|---|
| Work package | R02 (gate 8R.1, with R04 and R05), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Done. Old tokens are refused at once in normal operation, with a documented worst case of 90 s followed by fail-closed behaviour |
| Decision record | `docs/adr/ADR-P6-token-revocation.md` |

## 1. Behaviour before the change

- Tokens: HS256, 60 minutes (`ims.jwt.expiry`), claims `sub`, `username`, `role`, `personId` (ADR-P2).
- Deleting a patient (`DELETE /api/patients/{id}`) or staff member calls auth-service `PUT /internal/users/person/{personId}/disable`, which sets `enabled=false`. Login then fails with 401 "Account is disabled".
- `JwtGatewayFilter` and `JwtAuthenticationFilter` checked only the signature and expiry. Nothing asked whether the account was still enabled.

## 2. Reproduction

Tool: `scripts/revocation-check.sh` (new, re-runnable). Against the running stack it:

1. creates a disposable patient and a disposable radiologist with logins, logs both in and checks that their tokens work;
2. deletes both through the normal admin API;
3. checks that new logins are refused;
4. replays the old tokens through the gateway and directly against patient-service (:8082) and imaging-service (:8084), allowing `BOUND_SECONDS` (default 2 s) for the refusal to take effect;
5. checks that active users (admin, seed patient 100000, seed radiologist) still work.

Result **before** the change (`38975e3`): **8 checks failed**. Every replay of an old token was accepted:

| Old token | Call | Expected | Got |
|---|---|---|---|
| patient | `GET /api/auth/me` (gateway) | 401 | 200 |
| patient | own bill (gateway) | 401 | 200 |
| patient | own record (gateway) | 401 | 404 (token accepted; record soft-deleted) |
| patient | own history (gateway) | 401 | 404 (token accepted) |
| patient | own record (patient-service direct) | 401 | 404 (token accepted) |
| radiologist | list images (gateway) | 401 | 200 |
| radiologist | patient 100000 record (gateway) | 401 | 200 |
| radiologist | images (imaging-service direct) | 401 | 200 |

The deleted radiologist could still read another patient's record, and the deleted patient could still read their bill. That is clinical and billing data reachable after the account was removed.

## 3. Change

Summary (full reasoning and alternatives in ADR-P6):

- auth-service publishes `AccountDisabledEvent` after the disable commits.
- auth-service also publishes a `RevokedAccountsSnapshot` every 30 s, at its own start-up, and whenever an instance asks for one.
- The gateway and every service keep an in-memory list fed from their own exclusive queue. `AccessTokenVerifier` is the single check used by both filters:
  - a revoked user gets 401 "Token has been revoked";
  - when no snapshot younger than 90 s has arrived, every authenticated request gets 503.
- A broker failure while disabling does not undo the disable: the next snapshot carries it.

Files: see `docs/traceability.md` (rows for Remediation R02) and TRD Sections 5, 6, 7.2, 7.3 and 9.

## 4. Results after the change

### 4.1 Reproduction script

`scripts/revocation-check.sh`: **14 of 14 pass**.

| Check | Result |
|---|---|
| deleted patient login, deleted radiologist login | 401, 401 |
| old patient token: `/api/auth/me`, own record, own history, own bill (gateway) | 401 each |
| old patient token: own record (patient-service direct) | 401 |
| old radiologist token: list images, patient 100000 (gateway) | 401 each |
| old radiologist token: images (imaging-service direct) | 401 |
| active users: admin counts patients, patient reads own record, seed patient 100000 reads own history, radiologist lists images | 200 each |

`scripts/smoke-test.sh` on the same stack: pass, CT flow total £252.00 (unchanged).

### 4.2 Dependency failures (fail closed)

Measured on the running stack with a seed doctor's valid token, calling through the gateway every few seconds.

| Scenario | While the dependency is down | After it returns |
|---|---|---|
| `docker compose stop rabbitmq` | 200 at first; 503 from about 80 s after the stop (the 90 s limit counts from the last snapshot, which arrived shortly before the stop) | 200 again 31 s after RabbitMQ was healthy (reconnect, then the next snapshot) |
| `docker compose stop auth-service` | same: 503 from about 79 s after the stop | 200 again 18 s after auth-service was healthy (its start-up snapshot) |
| `docker compose restart billing-service api-gateway` | the deleted patient's old token was refused (401) as soon as each instance was up: the snapshot request on consumer start worked | an admin call briefly got 503 from the gateway (billing-service not yet registered in Eureka, not a revocation effect), then 200 |

No request was served with an unknown revocation state.

### 4.3 Automated tests

| Module | Tests | Covers |
|---|---|---|
| ims-common | `AccessTokenVerifierTest`, `InMemoryRevocationListTest`, `RevocationEventListenerTest`, `RevocationAutoConfigurationTest` | revoked 401 for patient and staff roles; other users unaffected; stale or missing snapshot 503; a later snapshot keeps an event-revoked user revoked; expired token still 401; snapshot request on consumer start; broker down while requesting |
| api-gateway | `JwtGatewayFilterTest` | revoked 401 and 503 at the gateway; the chain is not called |
| auth-service | `AuthServiceImplTest`, `AuthApiIntegrationTest` | disable announces the user ID after commit; broker down still disables; snapshot contents; database down publishes nothing |
| web-client | `http.test.ts` | a 401 calls the sign-out hook; a failed login or a 503 does not |
| cli-client | `ApiClientTest.a401EndsTheSessionButAFailedLoginIsJustAnError` (existing) | a 401 ends the CLI session |

Existing tests still covering the deletion side (`PatientServiceImplTest`, `StaffServiceImplTest`):

- a deletion disables the login, then marks the record inactive (soft delete, so historic records stay);
- the active count counts only active records;
- when auth-service cannot disable the login, the deletion is refused with 502 and the record stays active (`deactivatePatient_authDown_leavesPatientActive`, `deactivateStaff_authDown_leavesStaffActive`).

Full run (`./mvnw verify`, all modules except the CLI) and `npm test`: see section 6.

## 5. Other R02 checks

- **Secrets and logging.** `JWT_SECRET` comes only from `.env` (gitignored), and Compose refuses to start without it. No code logs a token, an `Authorization` header or a password; log lines carry user IDs and event IDs only.
- **Rotation and HS256 limits.** Documented in ADR-P2 and ADR-P6. Rotating the secret means restarting every container and logs everyone out. RS256 with JWKS, or a managed identity provider, is recorded as future work (`docs/future-work.md`), not done here.
- **Clients.** Web: a 401 on any call except login clears the stored session and returns to the sign-in page; a 503 is shown as an error, and the session is kept. CLI: a 401 ends the session and asks the user to log in again.

## 6. Test run

| Run | Result |
|---|---|
| `./mvnw verify` (all server modules, in the `eclipse-temurin:21-jdk` container) | BUILD SUCCESS, 261 tests, 0 failures: ims-common 57, api-gateway 13, auth-service 32, patient-service 37, staff-service 20, imaging-service 31, workflow-service 16, diagnosis-service 22, billing-service 26, audit-service 7 |
| `./mvnw test -pl cli-client` | 31 tests, 0 failures |
| `npm test` (web-client), `tsc --noEmit`, `eslint` | 45 tests pass (was 42), no type or lint errors |
| `scripts/revocation-check.sh` on the rebuilt stack | 14 of 14 pass (was 8 failures) |
| `scripts/smoke-test.sh` on the rebuilt stack | pass, £252.00 |

Java total 292 tests (R00 baseline 271).

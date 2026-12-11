# Phase 8R, R06: Graphical-interface interpretation and client verification

| Field | Value |
|---|---|
| Work package | R06 (gate 8R.4, conditional), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Verification done: both existing clients use the same gateway, data and authorisation (`scripts/client-consistency-check.sh` 19/19). Interpretation of "different graphical user interfaces" is still **open**: it needs the module leader. No second graphical client was added |
| Check script | `scripts/client-consistency-check.sh` |

## 1. The question

The brief asks for access from different clients with different graphical user interfaces. The current design (PRD 5.1 item 4, FR14) has two clients:

| Client | Kind | Interfaces it offers |
|---|---|---|
| `web-client` | React + TypeScript single-page app, served by nginx | Role-specific graphical screens: admin dashboard, patient and staff management and audit trail (ADMIN); patient lookup and pending reports (DOCTOR); image upload and report drafting (RADIOLOGIST); own history (PATIENT) |
| `cli-client` | Java 21 console application | Text menu (TRD 13): login, list, add and delete patients, count patients, total cost, patient history, list staff |

The CLI is not graphical. Whether role-specific React screens plus an independent CLI meet "different graphical user interfaces" is not settled by the repository:
- The CWK1 report is not in the repository (R00 open question 1).
- No clarification from the module leader is recorded (R00 open question 3).

This document therefore does not claim that the requirement is met, and it does not claim lecturer approval.

## 2. What was verified

Measured on 2026-12-11 against the running stack (commit `a38cfd3`, default compose, seed data plus earlier test data).

| Check | Result |
|---|---|
| Web bundle calls only the gateway (`http://localhost:8080`); no service port in the bundle; CSP `connect-src 'self' http://localhost:8080` | PASS |
| CLI has no database, broker or service-port reference; only dependency is Jackson; HTTP through `java.net.http` | PASS |
| Same data, admin: active patients (CLI 23 = API 23), total cost (CLI £4604.00 = API £4604.00) | PASS |
| Same history, patient 100000 as `paul.patient`: 6 rows, total £320.00, newest-first order identical in CLI and API | PASS |
| Draft report hidden from the patient in both API and CLI (the admin sees "report 2 DRAFT"; the patient does not) | PASS |
| Same refusals for a patient: another patient's history (API 403, CLI "Access denied: You may only access your own patient records"); patient search (API 403, CLI "Access denied: You do not have permission to perform this action") | PASS |
| Revoked session: CLI logged in as a disposable patient, read own history, admin deleted the patient, next CLI command printed "Not logged in or session expired: Token has been revoked. Choose 1 to log in." and the menu returned to "Not logged in" | PASS |
| Unreachable gateway: CLI printed "Cannot reach the API at http://api-gateway:9 (ConnectException). Is the system running (docker compose up)?" | PASS |

The web client calls the same gateway endpoints (`/api/patients`, `/api/billing/summary`, `/api/patients/{id}/history` ...) whose values the script compared with the CLI, so the two clients show the same data for the same dataset.

Client unit tests (same date):

| Suite | Result | Cases relevant to R06 |
|---|---|---|
| web-client (Vitest) | 45/45 | `http.test.ts`: 401 ends the session, 503 keeps it, network failure explained; `authStorage` drops an expired session; `ProtectedRoute` / `roles`: wrong role sees access denied; history page: another patient's history shows access denied, billing outage warns |
| cli-client (JUnit) | 31/31 | `ApiClientTest`: a 401 ends the session, an expired token counts as logged out and is not sent, unreachable gateway gives status 0; `ConsoleMenuTest`: patient history defaults to own ID and other IDs are denied, demo step 8 shows the same data as the web client |

Run from the CLI container on the compose network (no JDK on the test machine). Since R04 the gateway is published only on 127.0.0.1. A CLI on the same machine uses `--api http://localhost:8080`. A CLI on another machine needs `IMS_BIND_ADDRESS` (see R04).

## 3. Options if a second graphical client is required

Only to be started after the module leader's answer. None has been built.

| Option | Scope | Notes |
|---|---|---|
| A. Keep the design: role-specific React screens + CLI | None | Justify in the report: several graphical interfaces (one per role) plus a non-graphical client, all through one gateway |
| B. Small JavaFX desktop client | Login, patient search and detail, history with total (patient: own history only) | Reuses the existing API and roles; no new backend; keeps the CLI. Adds a JavaFX dependency and its own build/run instructions |
| C. Second web front end (e.g. a separate patient portal) | Patient login and own history | Shares the stack's technology, so it shows less client diversity than B |

## 4. Open item (for Shaamil)

Decision on the interpretation of "different graphical user interfaces" (module leader's answer, date, and the option chosen):

> **[PLACEHOLDER: Shaamil to record the module leader's answer and the chosen option here.]**

Until this is filled in, R06 stays an open item in `IMPLEMENTATION_PLAN.md` and in the R08 regression matrix (FR14).

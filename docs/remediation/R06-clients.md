# Phase 8R, R06: Graphical-interface interpretation and client verification

| Field | Value |
|---|---|
| Work package | R06 (gate 8R.4, conditional), see `Remediation.md` |
| Date | 2026-12-11 |
| Status | Done. Both original clients verified (`scripts/client-consistency-check.sh` 19/19). On 2026-12-11 Shaamil chose option B: a JavaFX desktop client was added and verified (24/24 tests, including 2 against the running stack). Position recorded in section 5 (no module leader reading obtained; none claimed) |
| Check script | `scripts/client-consistency-check.sh` |

## 1. The question

The brief asks for access from different clients with different graphical user interfaces. The current design (PRD 5.1 item 4, FR14) has two clients:

| Client | Kind | Interfaces it offers |
|---|---|---|
| `web-client` | React + TypeScript single-page app, served by nginx | Role-specific graphical screens: admin dashboard, patient and staff management and audit trail (ADMIN); patient lookup and pending reports (DOCTOR); image upload and report drafting (RADIOLOGIST); own history (PATIENT) |
| `cli-client` | Java 21 console application | Text menu (TRD 13): login, list, add and delete patients, count patients, total cost, patient history, list staff |

The CLI is not graphical. Whether role-specific React screens plus an independent CLI meet "different graphical user interfaces" is not settled by the repository:
- The CWK1 design (Figure 2, "multiple clients / GUIs") shows a React web client and an Admin CLI client, and FR14 asks for "more than one client type"; so the CWK1 design is met by web and CLI (`docs/cwk1-comparison.md` section 7). The brief's wording "different graphical user interfaces" is what the desktop client answers.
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

Written before a decision was made. Shaamil chose option B on 2026-12-11 (section 4).

| Option | Scope | Notes |
|---|---|---|
| A. Keep the design: role-specific React screens + CLI | None | Justify in the report: several graphical interfaces (one per role) plus a non-graphical client, all through one gateway |
| B. Small JavaFX desktop client | Login, patient search and detail, history with total (patient: own history only) | Reuses the existing API and roles; no new backend; keeps the CLI. Adds a JavaFX dependency and its own build/run instructions |
| C. Second web front end (e.g. a separate patient portal) | Patient login and own history | Shares the stack's technology, so it shows less client diversity than B |

## 4. Option B: JavaFX desktop client (added 2026-12-11)

Decision: Shaamil chose option B on 2026-12-11. This is the project's decision, not a statement of the module leader's view.

What was built (`desktop-client`, TRD 13a):

- A JavaFX 21 window with three screens. Login. Patient search for ADMIN, DOCTOR and RADIOLOGIST, where the admin also sees "Active patients" and "Total cost". Patient history with charges, total, sort order and the partial warning; a patient goes straight to their own.
- It calls only the gateway, with the same endpoints and tokens as the web client and the CLI. No backend code changed.
- OO structure: `ImsGateway` interface with `HttpImsGateway`; abstract `View` with three subclasses; `switch` on `UserRole` for the first screen; `CallRunner` interface with `BackgroundCallRunner`.

Verification (2026-12-11):

| Check | Result |
|---|---|
| `HttpImsGatewayTest` (stub server): bearer token, `desktop-` correlation IDs, query and order parameters, admin totals, 401 ends the session, failed login does not, 403 and non-JSON errors, expired session not sent, unreachable gateway | 7/7 |
| `DesktopLauncherTest`: `--api`, `IMS_API_URL`, default, help, refusals | 4/4 |
| `DesktopUiTest` (headless TestFX + Monocle, fake gateway): each role's first screen, admin totals, search and open history, back, newest first, partial warning, wrong password, empty fields, 401 back to login with "Your session has ended (Token has been revoked)", 403 access denied, unreachable gateway, log out | 11/11 |
| `DesktopLiveTest` against the running gateway (`LIVE=1 scripts/desktop-client-test.sh`): admin totals equal the API (23 patients, £4604.00); search 100000 and open history, total £320.00; `paul.patient` sees only their own history, 6 entries, £320.00, no draft report | 2/2 |
| `java -jar desktop-client.jar --help` / `--bogus` | usage, exit 2 for an unknown option |
| Root `./mvnw -DskipTests package` and `docker compose build auth-service` | pass; service images unchanged (`-pl '!cli-client,!desktop-client'`) |

The live test saved three screenshots under `desktop-client/target/screenshots/` (admin search, admin history, patient history). These are build output, not submission screenshots (Phase 9).

Limits:

- The jar holds the JavaFX native libraries for Windows and Linux, plus those of the machine that built it. On a Mac, build it there.
- Running it needs a Java 21 runtime. The test machine has no local JDK, so the window was exercised headless (Monocle), not on a physical display.
- In a slim Linux container without Pango, FreeType and Fontconfig, JavaFX cannot draw text. The UI test classes then skip with that reason; `scripts/desktop-client-test.sh` installs the libraries and runs them.

## 5. Interpretation: position taken

Decided by Shaamil on 2026-12-11. No reading from the module leader is recorded.

**Position:** the system offers three clients of one gateway, two of them graphical:
- the React web client (browser);
- the JavaFX desktop client (native window);
- the CLI (text).

This meets "different graphical user interfaces" under both readings. If the phrase means several graphical screens, the role-specific React screens cover it. If it means more than one graphical client, the web and desktop clients cover it. Option B was chosen so that the requirement no longer depends on the lecturer's interpretation.

**Disclosure:** no clarification was requested or received. The report should state the position above rather than cite approval. If the module leader gives a reading later, add it here with the date. The verification in sections 2 to 4 stands either way.

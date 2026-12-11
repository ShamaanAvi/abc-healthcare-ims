# Phase 8R, R00: Baseline and scope

| Field | Value |
|---|---|
| Work package | R00 (gate 8R.0), see `Remediation.md` and `IMPLEMENTATION_PLAN.md` Phase 8R |
| Date | 2026-12-10 |
| Status | Done; open questions listed in section 8 |

All results below were measured on 2026-12-10 unless they are marked as *reported* (copied from the Gate 8 record and not re-measured).

## 1. Revision

| Item | Value |
|---|---|
| Baseline commit (review target) | `311739273e6b0075e7bbf0e9892050056a88a71a` on `main`, equal to `origin/main` after `git fetch` |
| Branches | `main` and `origin/main` only |
| Working tree at start | Clean except the untracked `Remediation.md` |
| Commits added during R00 | `4ff9661` (stale web test, section 5), `0f303aa`, `7f6b0e2`, `dfc302c`, `15800a3` (start-up benchmark script) |

## 2. Environment

| Item | Value |
|---|---|
| Host | Windows 11 Pro 10.0.26100, Intel Core i5-10310U (4 cores / 8 threads, 1.7 GHz base), 15.7 GB RAM |
| Docker | Docker Desktop, engine 29.9.2, Compose v5.6.0; Linux VM with 8 CPUs and 3.8 GiB (4 GB) RAM, the same memory as the Gate 8 run |
| Java on host | None. Maven runs in `eclipse-temurin:21-jdk` with a named `ims-m2` cache volume |
| Node on host | 24.22.1, npm 11.19.1 (the web image builds with `node:22-alpine`; `package.json` requires `>=22.12.0`) |
| Network | Home broadband. Base images and Maven/npm caches were already present, so no run below depends on download speed |

## 3. Versions confirmed from the manifests

| Item | Manifest value | Where | Matches docs? |
|---|---|---|---|
| Java | 21 | `pom.xml` `java.version`, Dockerfiles `eclipse-temurin:21-*` | Yes (TRD 2, ADR-P1) |
| Spring Boot | 4.1.3 | root `pom.xml` parent | Yes (ADR-P1; TRD 2 allows 4.1.x) |
| Spring Cloud | 2025.1.5 | `spring-cloud.version` | Yes |
| springdoc-openapi | 3.2.0 | `springdoc.version` | Yes |
| jjwt | 0.13.0 | `jjwt.version` | ADR-P1 yes; **TRD 2 still says 0.12.x** (fix in R08 documentation pass) |
| AWS SDK v2 | 2.60.2 | `awssdk.version` | Not listed in TRD 2 |
| Maven | 3.9.16 via wrapper 3.3.4 (script-only) | `.mvn/wrapper/maven-wrapper.properties` | Yes |
| PostgreSQL / RabbitMQ | `postgres:16-alpine`, `rabbitmq:4-management` | `docker-compose.yml` | Yes |
| Web build / runtime | `node:22-alpine`, `nginxinc/nginx-unprivileged:1.29-alpine` | `web-client/Dockerfile` | Yes (TRD 2: Node 22) |

## 4. Documents read and requirements confirmed

Read for R00: `PRD.md`, `TRD.md` (sections 2, 14, 15 and the overall structure), `CLAUDE.md`, `IMPLEMENTATION_PLAN.md`, `README_START_HERE.md`, `docs/traceability.md`, ADR-P1 to ADR-P5, and the list of `docs/architecture/*.mmd` diagrams.

Requirement sources, and how each remediation target is classed:

- **PRD 12 success criteria**: all Must FRs through the gateway; `docker compose up --build` on a clean machine in under 5 minutes; every CWK1 Figure 3 class exists under the same name. The 5-minute target is a **project-defined** criterion (PRD), not one from the university brief.
- **PRD 5.1 item 4** defines the two clients as `web-client` (React) and `cli-client` (Java console). This is the current design position for R06.
- **PRD 5.2** puts AWS deployment out of scope ("future work, designed in CWK1"). This is the current design position for R07.
- The CWK1 report was not in the repository at R00. It was read on 2026-12-12 and compared with the code in `docs/cwk1-comparison.md` (section 8, question 1).

## 5. Test baseline

| Suite | Command | Result at `3117392` | Result after R00 |
|---|---|---|---|
| Java, all modules | `./mvnw -B clean verify` (in the temurin container, stack stopped) | **271 tests, 0 failures, 0 errors, 0 skipped**; BUILD SUCCESS in 14 min 46 s | unchanged (no Java change) |
| Coverage | `./scripts/coverage-summary.sh` (line coverage of `*.service` + `*.domain` packages in the 8 business services) | **90.7%** (945 of 1042 lines); every service at or above 70%, lowest staff-service 74.7% | unchanged |
| Web tests | `npm test` (from `F:/Projects/ims/web-client`) | **40 passed, 1 failed** (41) | **42 passed** (13 files) |
| Web lint / types / build | `npm run lint`, `tsc -b`, `npm run build` | pass / pass / pass | pass / pass / pass |
| CLI jar | built by the Maven reactor | `cli-client/target/cli-client.jar` produced; its 31 tests are in the 271 | unchanged |
| Smoke test | `scripts/smoke-test.sh` | see section 6 | **pass** on 3 fresh starts (total 252.00, 3 tasks, 409 on second confirm) |

Per-module Java test counts: ims-common 42, api-gateway 11, auth 28, patient 37, staff 20, imaging 31, workflow 16, diagnosis 22, billing 26, audit 7, cli-client 31.

**Compared with the reported Gate 8 numbers** (270 tests, 90.7%): coverage is identical. The extra test is `ConsoleMenuTest`'s wrong-password case, added in `949fe00` after the Gate 8 count was taken, so 270 + 1 = 271. The web suite was not part of the 270.

**Defect found and fixed in R00.** Commit `3117392` changed the doctor landing page to `/patients` but did not update `web-client/src/App.test.tsx`. That test still expected the pending-reports page, so it failed at the baseline commit. The test now expects the patient lookup, and a separate test covers `/doctor/pending` (commit `4ff9661`). The app itself was not changed.

## 6. Start-up baseline

Tool: `scripts/measure-startup.ps1` (new in R00). It polls `docker inspect` health every 2 s while `docker compose up -d` runs, polls the Eureka registry, and times the first authenticated gateway call (admin login, then `GET /api/patients`). Raw rows are in `docs/benchmarks/startup-runs.csv`.

- **cold**: `docker compose down -v` (synthetic demo volumes only), `docker compose build --no-cache`, then up. Layer cache bypassed; base images and the BuildKit Maven/npm cache mounts **kept**, so this measures compile and start, not dependency download. A first-ever start on a marker's machine also downloads about 2.5 GB of base images and all Maven/npm dependencies, which these runs do not include.
- **warm**: `docker compose down` (images and volumes kept), then up.
- **ready**: every container is healthy **and** the gateway answers an authenticated call. Container health alone is not enough: the gateway routes only after Eureka lists the services.

| Run | Build | Postgres / RabbitMQ healthy | Gateway healthy | Last service healthy | Eureka all 9 UP | First gateway call OK | Build + ready | Smoke |
|---|---|---|---|---|---|---|---|---|
| cold 1 | 186.3 s | (not valid, see note) | | 111.3 s | 106.8 s | 107.2 s | **297.6 s** | pass |
| cold 2 | 209.9 s | 17.8 / 17.9 s | 74.1 s | 130.0 s (staff) | 155.6 s | 158.1 s | **368.0 s** | pass |
| warm 1 | none | 9.4 / 16.9 s | 54.9 s | 112.1 s (staff) | 135.6 s | 136.0 s | **136.0 s** | pass |

Times after the build are seconds from the start of `docker compose up -d`.

Note on cold 1: the first version of the script waited for `docker compose up -d` to return before polling. Because `up -d` blocks on `depends_on: service_healthy`, every service that became healthy in the first 74 s was recorded at 74 s. Its totals (build, last healthy, Eureka, gateway) are still valid; its per-service times are not, so its row was left out of the CSV. The script was fixed before cold 2.

**Reported (Gate 8, not re-measured):** about 357 s (200 s build + 157 s to healthy) on a 4 GB VM.

Observations for R01, not yet acted on:

1. The two cold runs differ by 70 s on the same machine (298 s and 368 s). Two samples are not enough to say whether the 300 s target is met; R01 needs at least three runs of each mode.
2. In every run, ready trails the last healthy container by about 24 to 28 s. That gap is Eureka registration plus the gateway's registry refresh, not service start-up.
3. patient-service and staff-service start only after auth-service is healthy (`depends_on`), so they are always last, about 35 s behind the rest.
4. The image build (186 to 210 s) is more than half of a cold start. Each service image runs its own Maven reactor build of `ims-common` plus the module.

## 7. Known limitations at baseline (to verify in later packages)

The `Remediation.md` findings are taken as **unverified** until their package reproduces them. Static evidence seen during R00:

| Finding | Seen in R00 | Package |
|---|---|---|
| R03 | ADR-P4 status is still "Proposed" with a TODO | R03 |
| R04 | Compose publishes the gateway 8080, every service port 8081 to 8088 ("dev only"), Eureka 8761, RabbitMQ 5672/15672, the web client 5173 and, in the `s3` profile, MinIO 9000/9001 on all host interfaces. Postgres is not published. | R04 |
| R09 | `docs/traceability.md` FR11 row still says "admin dashboard (Phase 7) and CLI (Phase 8) to follow", although later rows list both clients; ADR-P3 has a TODO; TRD 2 jjwt version; TRD 15 says 270 tests | R08 documentation pass |
| R01 | Measured, section 6 | R01 |
| R02, R05, R06, R07, R08 | Not examined in R00 | their packages |

## 8. Open questions (need Shaamil or the module leader)

1. **CWK1 report.** Resolved 2026-12-12: the report was read from a local copy (kept out of git because the repository is public) and compared with the code in `docs/cwk1-comparison.md`. Result: every Figure 3 name exists, the Table 11 tariff is identical, Table 12 role differences are listed with reasons, one interface name was corrected (`IReportAPI`) and one gap stays open (gateway rate limiting, `docs/future-work.md`).
2. **Permitted AI assistance.** `Remediation.md` (section 1 and the R10 row) asks Shaamil to confirm with the module leader what AI-assisted coding is allowed for the assessed work before more implementation is done. Only Shaamil can resolve this; it is recorded here as open.
3. **Second graphical client (R06).** PRD 5.1 defines React + CLI as the two clients. Whether that satisfies the brief's "different graphical user interfaces" needs the lecturer's interpretation. Resolved 2026-12-11 as a position, not an approval: a JavaFX desktop client was added, so web and desktop are two graphical clients (`docs/remediation/R06-clients.md` section 5).
4. **Cloud deployment (R07).** PRD 5.2 keeps AWS deployment out of scope. Confirm that "cloud-ready, verified locally" is acceptable. Resolved 2026-12-11 as a position, not an approval: "cloud-ready, verified locally" (`docs/remediation/R07-storage-cloud.md`, end).
5. **Start-up target.** The 300 s target is project-defined (PRD 12). R01 decides whether it is met under the conditions in section 6, or documents a justified revised target.

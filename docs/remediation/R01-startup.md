# Phase 8R, R01: Clean start-up, measured and improved

| Field | Value |
|---|---|
| Work package | R01 (gate 8R.3), see `Remediation.md` |
| Date | 2026-12-10 to 2026-12-11 |
| Status | Target met under the stated conditions; one condition not measured (section 6) |
| Commits | `2a46305` (build and discovery changes), `0d32b25` (RabbitMQ healthcheck fix), plus the benchmark script fixes |

## 1. Method

- Tool: `scripts/measure-startup.ps1` (R00). Raw rows: `docs/benchmarks/startup-runs.csv`.
- Machine: as in `R00-baseline.md` section 2 (i5-10310U, Docker Desktop VM with 8 CPUs and 4 GB RAM, the same memory as the Gate 8 run). No other containers running; other desktop applications open as normal.
- **cold** = `docker compose down -v`, `docker compose build --no-cache`, `docker compose up -d`. Base images and the BuildKit Maven/npm cache mounts stay present.
- **warm** = `docker compose down` (images and volumes kept), `docker compose up -d`.
- **ready** = every container healthy **and** the gateway answers an authenticated call (admin login, then `GET /api/patients`). Times after the build are seconds from the start of `up`.
- Every run is followed straight away by `scripts/smoke-test.sh`, which crosses imaging, patient, diagnosis, workflow and billing. That makes it a check that services can find each other, not only that they are healthy.
- Three runs per mode before and after the change. The table gives the median, with the individual runs in brackets.

## 2. Results

| Measure | Baseline (before R01) | After R01 (`0d32b25`) |
|---|---|---|
| Cold: build + ready | **316.0 s** (297.6, 368.0, 316.0) | **253.1 s** (253.5, 253.1, 232.4) |
| Cold: image build | 195.7 s (186.3, 209.9, 195.7) | 122.0 s (132.3, 122.0, 114.9) |
| Cold: ready after `up` | 120.3 s (111.3, 158.1, 120.3) | 121.2 s (121.2, 131.1, 117.5) |
| Warm: ready after `up` | **134.2 s** (136.0, 134.2, 128.0) | **124.4 s** (124.4, 123.9, 124.9) |
| Gap from "all healthy" to "gateway routes" | 0.4 to 28.1 s | none (the gateway routes before the last container reports healthy) |
| Smoke test straight after ready | 5 of 6 pass (warm 3 failed, section 3) | 6 of 6 pass |

The project target (PRD 12: under 5 minutes from a clean `docker compose up --build`) is **met under these conditions**: 253 s median, 254 s worst. Historical figure for comparison (Gate 8, reported, not re-measured): about 357 s.

## 3. Problems found

1. **Ten serial Maven builds.** Every service Dockerfile ran its own `mvnw -pl <module> -am package` under a cache mount with `sharing=locked`, so the builds queued for the lock, and each one compiled `ims-common` again. Finish times climbed in steps from 66 s to 193 s. Measured from the BuildKit log of baseline cold run 2.
2. **Stale service discovery after start-up (a functional defect, not only a speed issue).** The Eureka server answers reads from a read-only response cache that refreshes every 30 s, and the services that call other services kept Spring Cloud LoadBalancer's default 35 s instance cache (only the gateway had 5 s). In baseline warm run 3 the smoke test's image upload returned **HTTP 500** 5 s after "ready". The imaging-service log showed `No instances available for patient-service`: the gateway already knew about patient-service, but imaging-service did not. The same delay caused the 25 to 28 s gap between "all healthy" and "routable".
3. **Needless start-up ordering.** patient-service and staff-service waited for auth-service to be healthy, so they were always last (about 30 s later). Neither seeder calls auth-service, and runtime calls go through discovery.
4. **A healthcheck race that crashed RabbitMQ (found during R01).** After R01 first shortened RabbitMQ's probe interval during start-up, cold run 3 failed with `dependency failed to start: container ims-rabbitmq is unhealthy`. The cause: the healthcheck runs `rabbitmq-diagnostics` as root with `HOME=/var/lib/rabbitmq`. If it runs before the broker has written its Erlang cookie, it creates a root-owned cookie, and the broker then crashes with `.erlang.cookie: eacces`. In a throwaway container with a 1 s probe this happened in 3 of 3 runs, and with the guard below in 0 of 3. The original 10 s interval made the race unlikely but did not remove it.

## 4. Changes

| Change | Files | Why it is safe |
|---|---|---|
| The build stage is byte-identical in all ten service Dockerfiles and runs one reactor build of every server module (`mvnw -B -q -T 1C package -DskipTests -pl '!cli-client'`). Each runtime stage copies out its own jar. BuildKit runs identical steps once, so one build feeds all ten images. | `*/Dockerfile` | Same JDK/JRE images, the same non-root `ims` user and the same jars. Every image already did `COPY . .`, so any source change already rebuilt all ten; that is unchanged. |
| Eureka server: `use-read-only-response-cache: false`. | `discovery-server/.../application.yml` | Reads come from the read-write cache, which is invalidated on every registration. The registry has 9 applications, so the extra cost is negligible. |
| `spring.cloud.loadbalancer.cache.ttl: 5s` in the five services that call others (diagnosis, imaging, patient, staff, workflow), matching the gateway. | their `application.yml` | Only how often the instance list is refreshed; routing rules are unchanged. |
| patient-service and staff-service no longer `depends_on` auth-service. | `docker-compose.yml` | They still wait for Postgres, RabbitMQ and Eureka. If a call to auth-service is made before it registers, it fails with an error and nothing is written, as before. "Ready" still requires every service to be healthy. |
| Faster healthcheck polling during `start_period` only: Postgres 1 s, RabbitMQ 3 s, Java services 2 s. The 180 s start period and the retry counts are unchanged. | `docker-compose.yml` | The checks are the same; only the first-success detection is quicker. |
| RabbitMQ healthcheck guarded: `test -f /var/lib/rabbitmq/.erlang.cookie && rabbitmq-diagnostics -q check_port_connectivity`. | `docker-compose.yml` | The probe fails (which counts for nothing inside the start period) until the broker has made its own cookie; after that it is the same check as before. |

Nothing was skipped or weakened: tests still run in `./mvnw verify` (they are skipped only in the image build, as before), healthchecks are still real HTTP and broker checks, containers still run as non-root, and security is unchanged.

## 5. Where the time goes now (cold run, after R01)

| Phase | Typical |
|---|---|
| Image build (the single Maven reactor step ran once in every run, taking 58 to 91 s; the web image builds in parallel; then JRE layers and export) | 115 to 132 s |
| Postgres healthy | about 19 s after `up` |
| RabbitMQ and Eureka healthy | about 19 to 27 s |
| Gateway healthy | 81 to 89 s |
| All eight business services healthy and routable | 113 to 131 s |

The start phase is now limited by CPU: ten JVMs start together on a 4-core CPU and each takes about 90 s. The JVMs already use `-XX:TieredStopAtLevel=1` and Serial GC. The next steps would be class-data sharing (CDS) or Spring AOT. Both need a training run at image build time, and with JPA that needs a database, so neither was attempted. They are recorded as future work, not as needed for the target.

## 6. Limits of this evidence

- **Not measured: a first-ever start with nothing cached.** Every cold run above kept the base images (about 2.5 GB: temurin JDK and JRE, node, nginx, postgres, rabbitmq) and the Maven/npm dependency caches. A marker's first `docker compose up --build` also downloads all of these, and that time depends on their network. Measuring it here would mean deleting this machine's whole Docker build cache and base images, which affects other projects; it was not done without asking.
- The image build varied from 92 to 147 s on the same machine and commit, depending on other host load. One run near the top of that range would still be about 280 s overall.
- Cold run 3 of the first post-change series (`2a46305`) failed because of problem 4 and was not recorded in the CSV (the script stops before writing when `up` fails). The two runs of that series that did complete (221.6 s and 214.8 s) are in the CSV.
- Before the script fix in the R01 commits, a row was marked `+dirty` whenever the tracked results CSV itself had changed, so rows marked `+dirty` from the same commit ran unchanged code.

## Revision (Phase 8R R08, 2026-12-11)

Re-measured at `590d2cc` after Docker Desktop was changed to **4 CPUs** (this package used 8). Single runs: cold build to ready 577.7 s (build 226 s), warm 171.0 s, smoke passed both times. With 4 CPUs the 300 s target is **not met**; the result above (met with 8 CPUs) still holds for its stated conditions. Details: `docs/remediation/R08-regression.md` section 4.

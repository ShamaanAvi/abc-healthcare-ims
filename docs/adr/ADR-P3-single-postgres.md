# ADR-P3: Single PostgreSQL container with eight databases

| Field | Value |
|---|---|
| Status | Accepted (revised 2026-12-11, Phase 8R R04: one login per service) |
| Date | 2026-12-09 |
| Related | TRD Section 10 and 14, CLAUDE.md golden rule 5, `docs/remediation/R04-deployment-boundary.md` |

## Context

Each service must own its data (database per service). Running eight PostgreSQL containers on a student laptop costs memory and start-up time (PRD Section 13 risk: too many containers).

## Decision

One `postgres:16` container hosts eight separate databases (`auth_db`, `patient_db`, `staff_db`, `imaging_db`, `workflow_db`, `diagnosis_db`, `billing_db`, `audit_db`), created by `infra/postgres/init.sql`. Each service connects only to its own database.

Original prototype decision (2026-12-09): one database user (`ims`) for every service.

Revision (2026-12-11, Phase 8R R04). The R04 review found that `ims` is the container's bootstrap superuser, so every service connected as a superuser. A fault or injection in any one service could therefore have read or changed every other service's database. Now:

- Each business service has its own login (`auth_svc` ... `audit_svc`), with its own password (`AUTH_DB_PASSWORD` ... `AUDIT_DB_PASSWORD` in `.env`).
- Each login owns its service's database and the tables in it. It has no superuser, CREATEDB, CREATEROLE, replication or BYPASSRLS rights.
- `CONNECT` on every service database is revoked from `PUBLIC`. Only the owning login (and the bootstrap superuser) can connect.
- The one-shot compose service `postgres-roles` runs `infra/postgres/service-roles.sh` on every `docker compose up`, after PostgreSQL is healthy and before any business service starts. The script is idempotent, so the same run:
  - sets up a fresh volume;
  - converts an existing volume (moves the ownership of existing tables and sequences from `ims` to the service login);
  - applies password changes from `.env`.
- `ims` is now used only by the `postgres-roles` job and for manual inspection (`docker compose exec postgres psql -U ims`).

## Consequences

- Data ownership is enforced by the database, not only by configuration. Measured by `scripts/exposure-check.sh`:
  - Before: all 80 JDBC sessions connected as the superuser `ims`.
  - After: each database is owned by, and only reached by, its own service login, and `patient_svc` connecting to `billing_db` is refused with "permission denied for database".
- Still one instance. It is one failure domain, which separate logins do not change:
  - If PostgreSQL stops, runs out of memory or disk, or is restored from backup, all eight services are affected together.
  - Load on one database slows the others.
  - Backups are of the whole instance.
- This is logical isolation, not physical isolation; it is not claimed as physical database-per-service.
- Inside the PostgreSQL container, connections over loopback are trusted (default of the official image). Services connect over the Docker network, where passwords are checked (`scram-sha-256`). The database port is not published to the host.
- Production mapping (not implemented):
  - one Amazon RDS for PostgreSQL instance per service, or at least per group of services with similar availability needs;
  - credentials held in a secret manager and rotated;
  - TLS between services and the database;
  - storage encryption at rest;
  - automated backups with point-in-time recovery;
  - schema changes through migrations (Flyway) instead of `ddl-auto=update`, so the runtime login needs no DDL rights.

  See TRD Section 14 "Production boundary".

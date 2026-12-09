# ADR-P3: Single PostgreSQL container with eight databases

| Field | Value |
|---|---|
| Status | Accepted |
| Date | 2026-12-09 |
| Related | TRD Section 10 and 14, CLAUDE.md golden rule 5 |

## Context

Each service must own its data (database per service). Running eight PostgreSQL containers on a student laptop costs memory and start-up time (PRD Section 13 risk: too many containers).

## Decision

One `postgres:16` container hosts eight separate databases (`auth_db`, `patient_db`, `staff_db`, `imaging_db`, `workflow_db`, `diagnosis_db`, `billing_db`, `audit_db`), created by `infra/postgres/init.sql`. Each service connects only to its own database. One database user (`ims`) is used in the prototype.

## Consequences

- Data ownership is still enforced logically: no service is configured with another service's database URL.
- TODO: note the production mapping (one user per service, Amazon RDS) and the shared-failure trade-off.

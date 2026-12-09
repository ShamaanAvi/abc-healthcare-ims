# ADR-P1: Framework versions

| Field | Value |
|---|---|
| Status | Accepted |
| Date | 2026-12-09 |
| Related | TRD Section 2, PRD Section 13 (risk: dependency friction) |

## Context

The TRD targets Spring Boot 4 with the Spring Cloud 2025.1 "Oakwood" release train, and allows Boot 4.1.x if the release train supports it. It also defines a fallback (Boot 3.5.x with Cloud 2025.0.x) if Boot 4 cannot be made to work within two hours.

Versions were checked against Maven Central and the start.spring.io compatibility metadata on 2026-12-09:

- Spring Cloud `2025.1.5` declares support for Spring Boot `>=4.0.0 and <4.2.0-M1`.
- Spring Cloud `2026.0.0` requires Spring Boot 4.2, which is outside the TRD's 2025.1 target.
- springdoc-openapi `3.2.0` is built against Spring Boot 4.1.2 (3.2.1 moved to Boot 4.2).

## Decision

| Item | Version |
|---|---|
| Java | 21 |
| Spring Boot (parent) | 4.1.3 |
| Spring Cloud BOM | 2025.1.5 |
| springdoc-openapi | 3.2.0 |
| jjwt | 0.13.0 |
| Maven (via wrapper 3.3.4, script-only) | 3.9.16 |

Versions are pinned in the root `pom.xml`. The fallback to Boot 3.5.x is **not** used. If a later phase forces the fallback, this ADR is superseded by a new record rather than edited.

## Consequences

- Boot 4 brings Jackson 3 (`tools.jackson.*`), modular starters and built-in HTTP Service Clients (`@ImportHttpServices`), which the TRD design relies on.
- Upgrading to Boot 4.2 later requires moving to Spring Cloud 2026.0.x and springdoc 3.2.1+ together.

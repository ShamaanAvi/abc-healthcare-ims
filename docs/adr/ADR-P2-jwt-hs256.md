# ADR-P2: HS256 shared secret in the prototype vs Cognito RS256 in production

| Field | Value |
|---|---|
| Status | Accepted (verification side implemented in Phase 1; issuing in Phase 2; revised in Phase 8R R04) |
| Date | 2026-12-09 |
| Related | TRD Section 6, CWK1 Table 17, CWK1 ADR-05 |

## Context

Every service validates the JWT itself (defence in depth, CWK1 ADR-05). In production CWK1 proposes Amazon Cognito issuing RS256 tokens verified against a JWKS endpoint. The prototype runs locally without an identity provider.

## Decision

- auth-service signs tokens with HS256 using a shared secret from the `JWT_SECRET` environment variable (at least 32 bytes). The gateway (`JwtGatewayFilter`) and all services (`JwtAuthenticationFilter`) verify with the same secret through `JwtService` in `ims-common`.
- Claims: `sub` (user ID), `username`, `role`, `personId`, `iat`, `exp` (60 minutes). Claim names live in `JwtClaims` so issuer and verifiers cannot drift.
- Library: jjwt 0.13.0. Its `jjwt-jackson` module is still built on Jackson 2, while Spring Boot 4 uses Jackson 3. Both lines are managed by the Boot BOM and live in different packages (`com.fasterxml.jackson` vs `tools.jackson`), so they coexist; jjwt uses Jackson 2 internally only, and all IMS code uses Jackson 3. The TRD alternative (Spring Security `NimbusJwtDecoder`) was not needed.
- `JwtService` refuses to start with a missing or short secret (fail fast), so a misconfigured container stops at start-up instead of accepting forged tokens.

## Consequences

- Simple to run: one secret in `.env`, no key server.
- Any service holding the secret could mint tokens. Acceptable for a local prototype; in production only the identity provider holds the private key and services verify with the public key (RS256 + JWKS, CWK1 Table 17).
- Rotation means restarting every container with a new secret, which invalidates all tokens. With JWKS, keys rotate without restarts.
- A token stays cryptographically valid until it expires, even after the account is disabled. Since Phase 8R this is handled by revocation events and a snapshot checked by the gateway and every service (ADR-P6).
- Moving to RS256 changes only `JwtService` (key type) and `TokenIssuer`; filters, roles and claims stay the same.

## Revision (2026-12-11, Phase 8R R04): published demo secret

Finding: `.env.example` ships a placeholder `JWT_SECRET`, and the local `.env` used for development still held it. A token signed with that public value and `role=ADMIN` was accepted by the gateway: 200 on `GET /api/patients` and `GET /api/audit`. Before R04 the gateway and every service port were published on all interfaces, so anyone on the same network who had read the repository could have done this.

Decision:

- Only the gateway (8080) and web client (5173) are published, on `127.0.0.1` by default (`IMS_BIND_ADDRESS`). A demo secret is then only usable from the machine itself.
- `DemoDefaultsGuard` (ims-common) checks, at start-up of the gateway and every service:
  - the placeholder secrets (any value starting with `change-me`): JWT secret, database password, RabbitMQ password and S3 secret key;
  - the RabbitMQ `guest` account;
  - the demo seed.
- What the guard does depends on `IMS_ENVIRONMENT`:
  - `local` (the default): logs a warning naming the settings.
  - any other value: refuses to start.
  - It never prints the values.

Consequences:

- A real secret is still a manual step for a local demo (the placeholder keeps `cp .env.example .env && docker compose up` working). Generate one with `openssl rand -base64 48`.
- Rotation is unchanged: change `JWT_SECRET` and recreate every container. All issued tokens become invalid, and users log in again.
- The secret is shared by the issuer and all verifiers, so any compromised service could mint tokens. RS256 with a managed identity provider (CWK1 Table 17) remains the production answer and is not implemented.

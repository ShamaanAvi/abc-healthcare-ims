# ADR-P2: HS256 shared secret in the prototype vs Cognito RS256 in production

| Field | Value |
|---|---|
| Status | Accepted (verification side implemented in Phase 1; issuing in Phase 2) |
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

# ADR-P2: HS256 shared secret in the prototype vs Cognito RS256 in production

| Field | Value |
|---|---|
| Status | Proposed (to be confirmed in Phase 1 and 2) |
| Date | 2026-12-09 |
| Related | TRD Section 6, CWK1 Table 17, CWK1 ADR-05 |

## Context

Every service validates the JWT itself (defence in depth, CWK1 ADR-05). In production CWK1 proposes Amazon Cognito issuing RS256 tokens verified against a JWKS endpoint. The prototype runs locally without an identity provider.

## Decision

auth-service signs tokens with HS256 using a shared secret from the `JWT_SECRET` environment variable (at least 32 bytes). The gateway and all services verify with the same secret through `JwtService` in `ims-common`.

## Consequences

- TODO: complete after Phase 1 (key distribution, rotation, what changes for RS256/JWKS).

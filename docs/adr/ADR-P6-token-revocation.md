# ADR-P6: Revoking issued tokens when an account is disabled

| Field | Value |
|---|---|
| Status | Accepted (Phase 8R, R02) |
| Date | 2026-12-11 |
| Related | ADR-P2 (HS256 tokens), ADR-P4 (events after commit), TRD Sections 5, 6 and 9, `docs/remediation/R02-revocation.md` |

## Context

Tokens are stateless HS256 JWTs valid for 60 minutes (ADR-P2). The gateway and every service check the signature and expiry, but none of them checked whether the account was still enabled. Deleting a patient or staff member disables the login (`PUT /internal/users/person/{personId}/disable`), which stops new logins. However, a token issued before the deletion kept working for up to 60 minutes. The R02 reproduction showed it: before the fix, 8 of 8 replays of a deleted patient's or radiologist's old token were accepted. This included the deleted patient's own bill and, for the radiologist, another patient's record (`docs/remediation/R02-revocation.md`).

A fix had to:

- reject old tokens at the gateway **and** at every service, since services are also reachable directly and each one validates tokens itself (defence in depth, CWK1 ADR-05);
- stay inside the existing architecture: HS256, RabbitMQ, Eureka, no new infrastructure;
- fail closed: if the account state cannot be known, clinical data must not be served.

## Options considered

| Option | Revocation delay | New dependency on each request | Why not chosen / chosen |
|---|---|---|---|
| A. Short-lived access tokens (for example 5 minutes) plus refresh tokens | up to the access-token lifetime | none | Still leaves a window. Needs a refresh endpoint, refresh-token storage and rotation, and changes to both clients. Larger than the problem. |
| B. Each service calls auth-service to check the account on every request | none | synchronous call to auth-service on every request | Doubles the request count. Makes auth-service a single point of failure for every read. Internal calls would need their own service identity. |
| C. Token version claim checked against a shared store | none | shared database or cache | Breaks "each service owns its data" (golden rule 5), or needs Redis, which is new infrastructure. |
| D. Each service polls an auth-service endpoint for the disabled list | polling interval | none per request | Needs a service-to-service credential that the prototype does not have; adds HTTP polling traffic from every instance. |
| **E. Revocation events plus periodic snapshot over the existing broker (chosen)** | immediate in normal operation | none per request | Reuses RabbitMQ and the event style already in the design (Observer/pub-sub). Each instance checks an in-memory set, which costs a hash lookup. |

## Decision

Option E.

1. **Event.** When `AuthServiceImpl.disableByPersonId` commits, auth-service publishes `AccountDisabledEvent(userId)` with routing key `account.disabled`. Publishing happens after commit (`AfterCommit.run`, ADR-P4).
2. **Snapshot.** auth-service also publishes `RevokedAccountsSnapshot`, which holds every disabled user ID, on routing key `account.revocations`. It does this:
   - every 30 s (`ims.revocation.snapshot-interval`);
   - once at its own start-up;
   - whenever an instance asks for one with `RevocationSnapshotRequest` on `account.revocations.request`.

   The snapshot repairs a lost event and brings a restarted instance up to date.
3. **Per-instance list.** Each service instance and the gateway declares its own exclusive, auto-delete queue (`ims.revocation.<app>.<random>`) bound to both keys. This means every instance receives every message; a shared queue would deliver each message to only one instance. The queue feeds `InMemoryRevocationList`. When the listener container starts, the instance requests a snapshot, so it does not wait up to 30 s.
4. **One check, everywhere.** `AccessTokenVerifier` (ims-common) parses the token with `JwtService`, then consults `RevocationList`. `JwtAuthenticationFilter` (all servlet services) and `JwtGatewayFilter` (gateway) both call it, so the rule is identical at every entry point.
   - Revoked user: **401** `"Token has been revoked"`. The web client and CLI already treat a 401 as the end of the session.
   - No snapshot received yet, or the last one is older than `ims.revocation.max-staleness` (default 90 s): **503** `"Sign-in status cannot be checked right now, please retry shortly"` for every authenticated request. Public paths (login, health) still work.
5. **Test switch.** `ims.revocation.enabled=false` replaces the list with one that never revokes and logs a WARN at start-up. It is set only in the broker-less `test` profiles and the gateway context test; Docker Compose never sets it.

## Revocation bound

| Situation | Old token rejected |
|---|---|
| Normal operation | At once (the event arrives in milliseconds; measured within the 2 s check of `scripts/revocation-check.sh`) |
| The `account.disabled` event is lost | At the next snapshot, at most 30 s later |
| auth-service or RabbitMQ is down | No token is accepted once the last snapshot is more than 90 s old (503), until snapshots resume |
| Service instance restarts | At once: it requests a snapshot when its consumer starts, and answers 503 until the snapshot arrives |

Worst case: a disabled account's token can be used for at most 90 s, and only if the event is lost **and** snapshots stop at the same moment. After that, the instance fails closed.

## Consequences

- **Availability trade-off.** If auth-service or the broker is down for more than 90 s, every authenticated request gets 503, including from accounts that are still valid. This is intentional (Remediation R02: "do not silently grant access to protected clinical data"). Measured recovery after the dependency returns: 18 to 31 s (`R02-revocation.md`).
- The gateway now depends on RabbitMQ (Compose `depends_on: rabbitmq: service_healthy`).
- Request cost: a set lookup and a timestamp comparison. There is no network call on the request path.
- Re-enabling an account is not supported by the API, so the list only grows. The snapshot carries every disabled ID; at the prototype's scale this is a few bytes. In production the snapshot would hold only IDs disabled within the last token lifetime (60 minutes), since older tokens have expired anyway.
- Trust boundary: anyone who can publish to `ims.events` could revoke accounts (denial of service) or send an empty snapshot that un-revokes them until the next real snapshot (at most 30 s). The broker credentials are therefore security-relevant, like `JWT_SECRET`. In production the broker would use per-service users with publish rights only on their own routing keys.
- HS256 limits are unchanged (ADR-P2): every service holds the signing secret and could mint tokens, and rotating the secret means restarting all containers, which logs everyone out. Moving to RS256 with JWKS, or a managed identity provider such as Cognito, is a separate decision. With it, option A becomes the usual design and this list remains a fast-path complement.
- Production alternative: a managed identity provider's revocation or session-validity endpoint, or a shared cache such as Redis for option C. Recorded in `docs/future-work.md`.

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AccessTokenVerifier.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : The one place that decides whether a bearer token is
 *               accepted: signature, expiry and claims (JwtService), then
 *               the account's revocation state (RevocationList). Used by the
 *               servlet filter in every service and by the gateway filter.
 *  Design ref : ADR-P2, ADR-P6, CWK1 ADR-05 (every service validates)
 *  Traces to  : FR2, FR3, FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import java.util.Objects;

/**
 * Verifies bearer tokens, including revocation of disabled accounts.
 */
public class AccessTokenVerifier {

    /** Message for a token whose account has been disabled. */
    public static final String REVOKED_MESSAGE = "Token has been revoked";

    private final JwtService jwtService;
    private final RevocationList revocationList;

    /**
     * @param jwtService     signature, expiry and claim checks
     * @param revocationList disabled-account state
     */
    public AccessTokenVerifier(JwtService jwtService, RevocationList revocationList) {
        this.jwtService = Objects.requireNonNull(jwtService, "jwtService");
        this.revocationList = Objects.requireNonNull(revocationList, "revocationList");
    }

    /**
     * Verifies a raw token (without the {@code Bearer } prefix).
     *
     * @param token the compact JWT
     * @return the authenticated user
     * @throws InvalidTokenException               missing, malformed, tampered, expired or revoked (401)
     * @throws RevocationStateUnavailableException the revocation state is not current (503)
     */
    public AuthenticatedUser verify(String token) {
        AuthenticatedUser user = jwtService.parse(token);
        if (!revocationList.isCurrent()) { // Traces: NFR1 (fail closed, ADR-P6)
            throw new RevocationStateUnavailableException();
        }
        if (revocationList.isRevoked(user.userId())) { // Traces: FR2, FR3 (disabled login, old token)
            throw new InvalidTokenException(REVOKED_MESSAGE);
        }
        return user;
    }
}

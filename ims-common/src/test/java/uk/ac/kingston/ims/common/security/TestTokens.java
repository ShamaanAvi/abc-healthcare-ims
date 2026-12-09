/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : TestTokens.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Builds signed JWTs for tests, mirroring the claims that
 *               auth-service's TokenIssuer will produce.
 *  Design ref : TRD Section 6
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import io.jsonwebtoken.Jwts;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Test helper for creating tokens. */
public final class TestTokens {

    /** Demo-only secret used by all tests (exactly 32+ bytes). */
    public static final String SECRET = "test-secret-for-unit-tests-only-0123456789";

    private TestTokens() {
    }

    /**
     * @param userId    subject
     * @param role      role claim
     * @param personId  personId claim, nullable
     * @param issuedAt  iat
     * @param expiresAt exp
     * @param secret    signing secret
     * @return compact signed JWT
     */
    public static String token(long userId, String role, Long personId, Instant issuedAt, Instant expiresAt,
                               String secret) {
        return Jwts.builder()
                .subject(Long.toString(userId))
                .claim(JwtClaims.USERNAME, "user" + userId)
                .claim(JwtClaims.ROLE, role)
                .claim(JwtClaims.PERSON_ID, personId)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(JwtService.signingKey(secret))
                .compact();
    }

    /**
     * @param userId   subject
     * @param role     role claim
     * @param personId personId claim, nullable
     * @return a token valid for one hour, signed with {@link #SECRET}
     */
    public static String valid(long userId, String role, Long personId) {
        Instant now = Instant.now();
        return token(userId, role, personId, now, now.plus(Duration.ofHours(1)), SECRET);
    }
}

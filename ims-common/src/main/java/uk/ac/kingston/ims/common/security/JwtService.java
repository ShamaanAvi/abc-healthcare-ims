/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JwtService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Verifies HS256-signed JWTs and turns their claims into an
 *               AuthenticatedUser. Used by the api-gateway filter and by
 *               every service's JwtAuthenticationFilter (defence in depth).
 *  Design ref : TRD Section 5 and 6, CWK1 ADR-05, ADR-P2
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Stateless JWT verifier. Thread-safe; one instance per application.
 */
public class JwtService {

    /** HS256 needs a key of at least 256 bits. */
    public static final int MIN_SECRET_BYTES = 32;

    private final JwtParser parser;

    /**
     * @param secret shared HS256 secret (at least {@value #MIN_SECRET_BYTES} bytes)
     * @throws IllegalStateException if the secret is missing or too short
     */
    public JwtService(String secret) {
        this.parser = Jwts.parser().verifyWith(signingKey(secret)).build();
    }

    /**
     * Derives the HMAC key from the configured secret. Also used by auth-service's
     * TokenIssuer so issuer and verifiers always use the same key.
     *
     * @param secret shared secret text
     * @return HMAC-SHA key
     * @throws IllegalStateException if the secret is missing or shorter than 32 bytes
     */
    public static SecretKey signingKey(String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "ims.jwt.secret (env JWT_SECRET) must be set and at least " + MIN_SECRET_BYTES + " bytes long");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Verifies the signature and expiry of a token and reads its claims.
     *
     * @param token compact JWT (without the "Bearer " prefix)
     * @return the caller's identity
     * @throws InvalidTokenException if the token is expired, tampered with, malformed
     *                               or has missing/unknown claims
     */
    public AuthenticatedUser parse(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidTokenException("Missing token");
        }
        Claims claims;
        try {
            claims = parser.parseSignedClaims(token).getPayload();
        } catch (ExpiredJwtException expired) {
            throw new InvalidTokenException("Token has expired", expired);
        } catch (JwtException | IllegalArgumentException invalid) {
            throw new InvalidTokenException("Token is invalid", invalid);
        }
        return toUser(claims);
    }

    /**
     * Non-throwing variant of {@link #parse(String)}.
     *
     * @param token compact JWT
     * @return the caller's identity, or empty if the token is not valid
     */
    public Optional<AuthenticatedUser> validate(String token) {
        try {
            return Optional.of(parse(token));
        } catch (InvalidTokenException invalid) {
            return Optional.empty();
        }
    }

    private static AuthenticatedUser toUser(Claims claims) {
        String role = claims.get(JwtClaims.ROLE, String.class);
        if (!Roles.isValid(role)) {
            throw new InvalidTokenException("Token has an unknown role");
        }
        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException missingOrBadSubject) {
            throw new InvalidTokenException("Token has an invalid subject", missingOrBadSubject);
        }
        Number personId = claims.get(JwtClaims.PERSON_ID, Number.class);
        return new AuthenticatedUser(userId, claims.get(JwtClaims.USERNAME, String.class), role,
                personId == null ? null : personId.longValue());
    }
}

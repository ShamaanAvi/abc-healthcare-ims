/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : TokenIssuer.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Creates HS256-signed JWTs with the claims every service
 *               expects: sub=userId, username, role, personId, iat, exp
 *               (+60 minutes). Uses the same key derivation as JwtService.
 *  Design ref : TRD 6 and 7.3, ADR-P2
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.auth.domain.UserAccount;
import uk.ac.kingston.ims.common.security.JwtClaims;
import uk.ac.kingston.ims.common.security.JwtProperties;
import uk.ac.kingston.ims.common.security.JwtService;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Issues access tokens for authenticated accounts. */
@Component
public class TokenIssuer {

    private final SecretKey signingKey;
    private final Duration expiry;
    private final Clock clock;

    /**
     * @param jwtProperties shared secret and token lifetime ({@code ims.jwt.*})
     * @param clock         time source (fixed in tests)
     */
    public TokenIssuer(JwtProperties jwtProperties, Clock clock) {
        this.signingKey = JwtService.signingKey(jwtProperties.secret());
        this.expiry = jwtProperties.expiry();
        this.clock = clock;
    }

    /**
     * Signs a token for the given account.
     *
     * @param account an enabled account that has just authenticated
     * @return the token and its expiry time
     */
    public IssuedToken issue(UserAccount account) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(expiry); // Traces: NFR1 (60-minute tokens)
        String token = Jwts.builder()
                .subject(account.getId().toString())
                .claim(JwtClaims.USERNAME, account.getUsername())
                .claim(JwtClaims.ROLE, account.getRole().name())
                .claim(JwtClaims.PERSON_ID, account.getPersonId())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                // Pin HS256 explicitly: jjwt would otherwise pick HS384/512 for longer secrets
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
        return new IssuedToken(token, expiresAt);
    }
}

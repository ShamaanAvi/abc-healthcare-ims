/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service (tests)
 *  File       : TestTokens.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Builds signed HS256 test JWTs and security contexts for each role, so tests do not need auth-service.
 *  Design ref : TRD 7.2, 15
 *  Traces to  : NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.support;

import io.jsonwebtoken.Jwts;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.JwtClaims;
import uk.ac.kingston.ims.common.security.JwtService;
import uk.ac.kingston.ims.common.security.Roles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

/** Test helper; the secret matches application-test.yml. */
public final class TestTokens {

    public static final String TEST_SECRET = "diagnosis-service-test-secret-0123456789-abcdef";

    private TestTokens() {
    }

    /**
     * @return "Bearer ..." header value for the given identity
     */
    public static String bearer(long userId, String role, Long personId) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(Long.toString(userId))
                .claim(JwtClaims.USERNAME, "test-" + role.toLowerCase())
                .claim(JwtClaims.ROLE, role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(10, ChronoUnit.MINUTES)));
        if (personId != null) {
            builder.claim(JwtClaims.PERSON_ID, personId);
        }
        return "Bearer " + builder.signWith(JwtService.signingKey(TEST_SECRET), Jwts.SIG.HS256).compact();
    }

    /** @return admin bearer header */
    public static String admin() {
        return bearer(1L, Roles.ADMIN, null);
    }

    /** @return doctor bearer header */
    public static String doctor() {
        return bearer(2L, Roles.DOCTOR, 500000L);
    }

    /** @return radiologist bearer header (staff 500001) */
    public static String radiologist() {
        return bearer(3L, Roles.RADIOLOGIST, 500001L);
    }

    /** @return patient bearer header for the given patient ID */
    public static String patient(long patientId) {
        return bearer(10L, Roles.PATIENT, patientId);
    }

    /** Puts a caller into the security context for plain unit tests. */
    public static void signIn(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "token",
                List.of(new SimpleGrantedAuthority(Roles.authority(user.role())))));
    }

    /** Clears the security context. */
    public static void signOut() {
        SecurityContextHolder.clearContext();
    }
}

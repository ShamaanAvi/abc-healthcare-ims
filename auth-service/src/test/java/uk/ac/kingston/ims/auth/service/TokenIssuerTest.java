/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service (tests)
 *  File       : TokenIssuerTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Proves issued tokens carry the agreed claims, expire after 60
 *               minutes, and are accepted by the shared JwtService that the
 *               gateway and other services use.
 *  Design ref : TRD 6, ADR-P2
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import uk.ac.kingston.ims.auth.domain.Role;
import uk.ac.kingston.ims.auth.domain.UserAccount;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.JwtProperties;
import uk.ac.kingston.ims.common.security.JwtService;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Base64;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class TokenIssuerTest {

    private static final String SECRET = "auth-service-test-secret-0123456789-abcdef";
    private static final Instant NOW = Instant.now();

    private final TokenIssuer tokenIssuer = new TokenIssuer(
            new JwtProperties(SECRET, Duration.ofMinutes(60)), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void issue_patientToken_isVerifiedBySharedJwtService() {
        UserAccount paul = UserAccount.create("paul.patient", "$2a$hash", Role.PATIENT, 100000L);
        ReflectionTestUtils.setField(paul, "id", 4L);

        IssuedToken issued = tokenIssuer.issue(paul);
        AuthenticatedUser user = new JwtService(SECRET).parse(issued.token());

        assertThat(user).isEqualTo(new AuthenticatedUser(4L, "paul.patient", "PATIENT", 100000L));
    }

    @Test
    void issue_alwaysUsesHs256EvenWithLongSecret() {
        String longSecret = "a-much-longer-secret-that-would-qualify-for-hs512-signing-0123456789-abcdef";
        TokenIssuer issuer = new TokenIssuer(new JwtProperties(longSecret, Duration.ofMinutes(60)),
                Clock.fixed(NOW, ZoneOffset.UTC));
        UserAccount admin = UserAccount.create("admin", "$2a$hash", Role.ADMIN, null);
        ReflectionTestUtils.setField(admin, "id", 1L);

        String header = issuer.issue(admin).token().split("\\.")[0];

        assertThat(new String(Base64.getUrlDecoder().decode(header), StandardCharsets.UTF_8))
                .contains("\"alg\":\"HS256\"");
    }

    @Test
    void issue_expiresAfterSixtyMinutes() {
        UserAccount admin = UserAccount.create("admin", "$2a$hash", Role.ADMIN, null);
        ReflectionTestUtils.setField(admin, "id", 1L);

        IssuedToken issued = tokenIssuer.issue(admin);

        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(60)));
        assertThat(new JwtService(SECRET).parse(issued.token()).personId()).isNull();
    }
}

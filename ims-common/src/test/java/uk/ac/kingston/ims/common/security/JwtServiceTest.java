/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : JwtServiceTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for JwtService: valid, expired and tampered
 *               tokens, wrong key, bad claims and weak secrets.
 *  Design ref : TRD Section 6 and 15, IMPLEMENTATION_PLAN 1.3
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(TestTokens.SECRET);

    @Test
    void parse_validPatientToken_returnsAllClaims() {
        String token = TestTokens.valid(7L, Roles.PATIENT, 100000L);

        AuthenticatedUser user = jwtService.parse(token);

        assertThat(user).isEqualTo(new AuthenticatedUser(7L, "user7", Roles.PATIENT, 100000L));
    }

    @Test
    void parse_validAdminToken_hasNoPersonId() {
        AuthenticatedUser user = jwtService.parse(TestTokens.valid(1L, Roles.ADMIN, null));

        assertThat(user.role()).isEqualTo(Roles.ADMIN);
        assertThat(user.personId()).isNull();
    }

    @Test
    void parse_expiredToken_throwsWithExpiredReason() {
        Instant twoHoursAgo = Instant.now().minus(Duration.ofHours(2));
        String expired = TestTokens.token(1L, Roles.ADMIN, null, twoHoursAgo,
                twoHoursAgo.plus(Duration.ofMinutes(60)), TestTokens.SECRET);

        assertThatThrownBy(() -> jwtService.parse(expired))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Token has expired");
    }

    @Test
    void parse_tamperedPayload_isRejected() {
        String token = TestTokens.valid(7L, Roles.PATIENT, 100000L);
        String[] parts = token.split("\\.");
        // Swap in the payload of an ADMIN token but keep the PATIENT token's signature
        String adminPayload = TestTokens.valid(7L, Roles.ADMIN, null).split("\\.")[1];
        String tampered = parts[0] + "." + adminPayload + "." + parts[2];

        assertThatThrownBy(() -> jwtService.parse(tampered))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Token is invalid");
    }

    @Test
    void parse_tokenSignedWithOtherSecret_isRejected() {
        Instant now = Instant.now();
        String foreign = TestTokens.token(1L, Roles.ADMIN, null, now, now.plusSeconds(600),
                "a-completely-different-secret-of-32-bytes!!");

        assertThatThrownBy(() -> jwtService.parse(foreign)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void parse_garbageOrBlank_isRejected() {
        assertThatThrownBy(() -> jwtService.parse("not-a-jwt")).isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> jwtService.parse(" ")).hasMessage("Missing token");
    }

    @Test
    void parse_unknownRole_isRejected() {
        String token = TestTokens.valid(1L, "SUPERUSER", null);

        assertThatThrownBy(() -> jwtService.parse(token)).hasMessage("Token has an unknown role");
    }

    @Test
    void validate_returnsEmptyInsteadOfThrowing() {
        assertThat(jwtService.validate("not-a-jwt")).isEmpty();
        assertThat(jwtService.validate(TestTokens.valid(1L, Roles.DOCTOR, 500000L))).isPresent();
    }

    @Test
    void constructor_rejectsMissingOrShortSecret() {
        assertThatThrownBy(() -> new JwtService(null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService("too-short")).hasMessageContaining("at least 32 bytes");
    }
}

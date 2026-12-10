/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AccessTokenVerifierTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Unit tests for the token decision: valid token accepted,
 *               revoked account refused (401), unknown revocation state
 *               refused (503), and token problems still reported first.
 *  Design ref : ADR-P2, ADR-P6
 *  Traces to  : FR2, FR3, FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccessTokenVerifierTest {

    private final InMemoryRevocationList revocationList =
            new InMemoryRevocationList(Duration.ofSeconds(90), Clock.systemUTC());
    private final AccessTokenVerifier verifier =
            new AccessTokenVerifier(new JwtService(TestTokens.SECRET), revocationList);

    @Test
    void currentStateAndActiveAccount_acceptsToken() {
        revocationList.replaceAll(Set.of());

        AuthenticatedUser user = verifier.verify(TestTokens.valid(5L, Roles.RADIOLOGIST, 500001L));

        assertThat(user.userId()).isEqualTo(5L);
        assertThat(user.role()).isEqualTo(Roles.RADIOLOGIST);
    }

    @Test
    void disabledAccount_isRefusedAsRevoked() {
        revocationList.replaceAll(Set.of(5L));

        assertThatThrownBy(() -> verifier.verify(TestTokens.valid(5L, Roles.RADIOLOGIST, 500001L)))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage(AccessTokenVerifier.REVOKED_MESSAGE);
    }

    @Test
    void unknownRevocationState_isRefusedAsUnavailable() {
        assertThatThrownBy(() -> verifier.verify(TestTokens.valid(5L, Roles.RADIOLOGIST, 500001L)))
                .isInstanceOf(RevocationStateUnavailableException.class);
    }

    @Test
    void badToken_isReportedBeforeTheRevocationState() {
        Instant twoHoursAgo = Instant.now().minus(Duration.ofHours(2));
        String expired = TestTokens.token(5L, Roles.ADMIN, null, twoHoursAgo,
                twoHoursAgo.plus(Duration.ofHours(1)), TestTokens.SECRET);

        assertThatThrownBy(() -> verifier.verify(expired))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Token has expired");
        assertThatThrownBy(() -> verifier.verify("not-a-jwt"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Token is invalid");
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway (tests)
 *  File       : JwtGatewayFilterTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for JwtGatewayFilter: missing, expired and valid
 *               tokens, and the public login path.
 *  Design ref : TRD 6 and 7.2
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway.filter;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.security.AccessTokenVerifier;
import uk.ac.kingston.ims.common.security.InMemoryRevocationList;
import uk.ac.kingston.ims.common.security.JwtClaims;
import uk.ac.kingston.ims.common.security.JwtService;
import uk.ac.kingston.ims.gateway.error.ApiErrorWriter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtGatewayFilterTest {

    private static final String SECRET = "gateway-test-secret-0123456789-abcdef";

    private final InMemoryRevocationList revocationList =
            new InMemoryRevocationList(Duration.ofSeconds(90), Clock.systemUTC());
    private final JwtGatewayFilter filter = new JwtGatewayFilter(
            new AccessTokenVerifier(new JwtService(SECRET), revocationList),
            new ApiErrorWriter(JsonMapper.builder().build()));
    private final GatewayFilterChain chain = mock(GatewayFilterChain.class);

    JwtGatewayFilterTest() {
        when(chain.filter(any())).thenReturn(Mono.empty());
        revocationList.replaceAll(Set.of()); // the snapshot auth-service would send
    }

    @Test
    void missingToken_returns401JsonAndStopsChain() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/patients"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("\"status\":401", "\"message\":\"Authentication is required\"", "\"path\":\"/api/patients\"");
        verify(chain, never()).filter(any());
    }

    @Test
    void expiredToken_returns401WithReason() {
        Instant twoHoursAgo = Instant.now().minus(Duration.ofHours(2));
        String expired = token(twoHoursAgo, twoHoursAgo.plus(Duration.ofHours(1)));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/patients").header("Authorization", "Bearer " + expired));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("Token has expired");
    }

    @Test
    void validToken_continuesChain() {
        Instant now = Instant.now();
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/patients")
                .header("Authorization", "Bearer " + token(now, now.plus(Duration.ofHours(1)))));

        filter.filter(exchange, chain).block();

        verify(chain).filter(exchange);
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void tokenOfDisabledAccount_returns401RevokedAndStopsChain() {
        revocationList.revoke(1L); // what an account.disabled event does
        Instant now = Instant.now();
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/patients")
                .header("Authorization", "Bearer " + token(now, now.plus(Duration.ofHours(1)))));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains(AccessTokenVerifier.REVOKED_MESSAGE);
        verify(chain, never()).filter(any());
    }

    @Test
    void unknownRevocationState_returns503AndStopsChain() {
        InMemoryRevocationList neverSnapshotted =
                new InMemoryRevocationList(Duration.ofSeconds(90), Clock.systemUTC());
        JwtGatewayFilter staleFilter = new JwtGatewayFilter(
                new AccessTokenVerifier(new JwtService(SECRET), neverSnapshotted),
                new ApiErrorWriter(JsonMapper.builder().build()));
        Instant now = Instant.now();
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/patients")
                .header("Authorization", "Bearer " + token(now, now.plus(Duration.ofHours(1)))));

        staleFilter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("\"status\":503");
        verify(chain, never()).filter(any());
    }

    @Test
    void loginAndPreflight_arePublic() {
        assertThat(JwtGatewayFilter.isPublic(MockServerHttpRequest.post("/api/auth/login").build())).isTrue();
        assertThat(JwtGatewayFilter.isPublic(MockServerHttpRequest.options("/api/patients").build())).isTrue();
        assertThat(JwtGatewayFilter.isPublic(MockServerHttpRequest.get("/api/auth/login").build())).isFalse();
        assertThat(JwtGatewayFilter.isPublic(MockServerHttpRequest.get("/api/auth/me").build())).isFalse();
    }

    private static String token(Instant issuedAt, Instant expiresAt) {
        return Jwts.builder()
                .subject("1")
                .claim(JwtClaims.USERNAME, "admin")
                .claim(JwtClaims.ROLE, "ADMIN")
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(JwtService.signingKey(SECRET))
                .compact();
    }
}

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
import uk.ac.kingston.ims.common.security.JwtClaims;
import uk.ac.kingston.ims.common.security.JwtService;
import uk.ac.kingston.ims.gateway.error.ApiErrorWriter;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtGatewayFilterTest {

    private static final String SECRET = "gateway-test-secret-0123456789-abcdef";

    private final JwtGatewayFilter filter = new JwtGatewayFilter(new JwtService(SECRET),
            new ApiErrorWriter(JsonMapper.builder().build()));
    private final GatewayFilterChain chain = mock(GatewayFilterChain.class);

    JwtGatewayFilterTest() {
        when(chain.filter(any())).thenReturn(Mono.empty());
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

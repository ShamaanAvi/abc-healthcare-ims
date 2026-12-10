/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway (tests)
 *  File       : ApiGatewayApplicationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Boots the real gateway (Eureka off) on a random port and
 *               checks Gate 1 behaviour over HTTP: 401 JSON without a token,
 *               token accepted, CORS pre-flight, ApiError for no route and
 *               for a service that is not registered.
 *  Design ref : TRD 7.2, 11, IMPLEMENTATION_PLAN Gate 1
 *  Traces to  : FR4, FR14, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import uk.ac.kingston.ims.common.security.JwtClaims;
import uk.ac.kingston.ims.common.security.JwtService;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "ims.jwt.secret=" + ApiGatewayApplicationTest.SECRET,
        "eureka.client.enabled=false",
        "ims.revocation.enabled=false"
})
class ApiGatewayApplicationTest {

    static final String SECRET = "gateway-test-secret-0123456789-abcdef";

    @Value("${local.server.port}")
    private int port;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void patientsWithoutToken_returns401ApiError() {
        client.get().uri("/api/patients").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectHeader().exists(CorrelationId.HEADER)
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.error").isEqualTo("Unauthorized")
                .jsonPath("$.path").isEqualTo("/api/patients")
                .jsonPath("$.correlationId").exists();
    }

    @Test
    void validToken_passesGatewayAndReports503WhenServiceNotRegistered() {
        client.get().uri("/api/patients").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken()).exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.correlationId").exists()
                .jsonPath("$.message").isEqualTo("The target service is not available yet, please retry shortly");
    }

    @Test
    void unknownPath_returns404ApiError() {
        client.get().uri("/not-an-api").exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.status").isEqualTo(404);
    }

    @Test
    void corsPreflightFromWebClient_isAllowed() {
        client.options().uri("/api/patients")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
    }

    @Test
    void corsPreflightFromOtherOrigin_isRejected() {
        client.options().uri("/api/patients")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange()
                .expectStatus().isForbidden();
    }

    private static String adminToken() {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject("1")
                .claim(JwtClaims.USERNAME, "admin")
                .claim(JwtClaims.ROLE, "ADMIN")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofHours(1))))
                .signWith(JwtService.signingKey(SECRET))
                .compact();
    }
}

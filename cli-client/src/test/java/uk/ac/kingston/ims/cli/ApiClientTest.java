/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ApiClientTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Tests for ApiClient against StubApi: login keeps the token,
 *               bearer and correlation headers are sent, query strings are encoded,
 *               ApiError bodies become ApiException, 401 ends the session, expiry
 *               is honoured and an unreachable gateway gives status 0.
 *  Design ref : TRD 13, TRD 15 (testing)
 *  Traces to  : FR4, FR14, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import uk.ac.kingston.ims.cli.model.LoginResponse;
import uk.ac.kingston.ims.cli.model.PatientCountResponse;

class ApiClientTest {

    static final String LOGIN_JSON = """
            {"token":"jwt-abc","expiresAt":"2030-01-01T00:00:00Z","userId":1,"username":"admin",
             "role":"ADMIN","personId":null}""";

    private StubApi stub;
    private ApiClient api;

    @BeforeEach
    void startStub() throws Exception {
        stub = new StubApi().on("POST", "/api/auth/login", 200, LOGIN_JSON);
        api = new ApiClient(stub.baseUri());
    }

    @AfterEach
    void stopStub() {
        stub.close();
    }

    @Test
    void loginKeepsTheSessionAndLaterCallsSendTheBearerToken() {
        stub.on("GET", "/api/patients/count", 200, "{\"activePatients\":42}");

        LoginResponse session = api.login("admin", "secret");
        PatientCountResponse count = api.get("/api/patients/count", PatientCountResponse.class);

        assertThat(session.role()).isEqualTo("ADMIN");
        assertThat(api.isLoggedIn()).isTrue();
        assertThat(count.activePatients()).isEqualTo(42);
        assertThat(stub.requests().getFirst().header("Authorization")).isNull();
        assertThat(stub.requests().getFirst().body()).contains("\"username\":\"admin\"");
        assertThat(stub.last().header("Authorization")).isEqualTo("Bearer jwt-abc");
        assertThat(session.toString()).doesNotContain("jwt-abc");
    }

    @Test
    void everyRequestCarriesItsOwnCliCorrelationId() {
        api.login("admin", "secret");
        api.login("admin", "secret");

        String first = stub.requests().get(0).header(ApiClient.CORRELATION_HEADER);
        String second = stub.requests().get(1).header(ApiClient.CORRELATION_HEADER);
        assertThat(first).startsWith(ApiClient.CORRELATION_PREFIX);
        assertThat(second).startsWith(ApiClient.CORRELATION_PREFIX).isNotEqualTo(first);
    }

    @Test
    void errorBodiesBecomeApiExceptionsWithFieldErrors() {
        stub.on("POST", "/api/patients", 400, """
                {"status":400,"error":"Bad Request","message":"Validation failed","path":"/api/patients",
                 "correlationId":"corr-1","fieldErrors":{"email":"must be a well-formed email address"}}""");
        api.login("admin", "secret");

        assertThatThrownBy(() -> api.post("/api/patients", "{}", Object.class))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(400);
                    assertThat(ex.getMessage()).isEqualTo("Validation failed");
                    assertThat(ex.correlationId()).isEqualTo("corr-1");
                    assertThat(ex.fieldErrors()).containsEntry("email", "must be a well-formed email address");
                });
    }

    @Test
    void nonJsonErrorBodiesStillGiveTheStatus() {
        stub.on("GET", "/api/billing/summary", 502, "<html>Bad gateway</html>");
        api.login("admin", "secret");

        assertThatThrownBy(() -> api.get("/api/billing/summary", Object.class))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(502);
                    assertThat(ex.getMessage()).isEqualTo("HTTP 502");
                    assertThat(ex.correlationId()).startsWith(ApiClient.CORRELATION_PREFIX);
                });
    }

    @Test
    void a401EndsTheSessionButAFailedLoginIsJustAnError() {
        stub.on("GET", "/api/patients/count", 401,
                "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Token expired\"}");
        api.login("admin", "secret");

        assertThatThrownBy(() -> api.get("/api/patients/count", Object.class)).isInstanceOf(ApiException.class);
        assertThat(api.isLoggedIn()).isFalse();

        stub.on("POST", "/api/auth/login", 401,
                "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Invalid username or password\"}");
        assertThatThrownBy(() -> api.login("admin", "wrong"))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getMessage()).isEqualTo("Invalid username or password"));
    }

    @Test
    void anExpiredTokenCountsAsLoggedOutAndIsNotSent() {
        Clock afterExpiry = Clock.fixed(Instant.parse("2031-01-01T00:00:00Z"), ZoneOffset.UTC);
        ApiClient lateClient = new ApiClient(stub.baseUri(), HttpClient.newHttpClient(), afterExpiry);
        stub.on("GET", "/api/patients/count", 200, "{\"activePatients\":1}");

        lateClient.login("admin", "secret");
        assertThat(lateClient.isLoggedIn()).isFalse();
        lateClient.get("/api/patients/count", PatientCountResponse.class);
        assertThat(stub.last().header("Authorization")).isNull();
    }

    @Test
    void anUnreachableGatewayGivesStatusZero() {
        ApiClient offline = new ApiClient(URI.create("http://127.0.0.1:1/"));

        assertThatThrownBy(() -> offline.login("admin", "secret"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.status()).isEqualTo(ApiException.NO_RESPONSE);
                    assertThat(ex.getMessage()).contains("Cannot reach the API at http://127.0.0.1:1");
                });
    }

    @Test
    void buildsEncodedQueryStringsAndSkipsEmptyValues() {
        assertThat(ApiClient.withQuery("/api/patients", "q", "Grace Hopper&co", "page", 0, "type", null, "x", " "))
                .isEqualTo("/api/patients?q=Grace+Hopper%26co&page=0");
        assertThat(ApiClient.withQuery("/api/staff", "type", null)).isEqualTo("/api/staff");
    }
}

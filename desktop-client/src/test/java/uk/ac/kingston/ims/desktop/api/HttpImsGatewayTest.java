/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : HttpImsGatewayTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the HTTP gateway client against a local stub server:
 *               login keeps the session and later calls send the bearer
 *               token and a desktop correlation ID; query and order
 *               parameters; admin totals from two endpoints; ApiError bodies
 *               become GatewayException; a 401 ends the session but a
 *               failed login does not; expired sessions are not sent; an
 *               unreachable gateway gives status 0.
 *  Design ref : TRD 13a, TRD 11 (error model)
 *  Traces to  : FR4, FR11, FR12, FR13, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uk.ac.kingston.ims.desktop.api.model.PatientHistory;
import uk.ac.kingston.ims.desktop.api.model.PatientPage;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpImsGatewayTest {

    private static final String LOGIN_BODY = """
            {"token":"test-token","expiresAt":"2026-12-11T12:00:00Z","userId":1,"username":"admin","role":"ADMIN","personId":null}""";

    private HttpServer server;
    private final Map<String, String[]> responses = new ConcurrentHashMap<>();
    private final List<String> requests = new ArrayList<>();
    private final List<String> authorizations = new ArrayList<>();
    private final List<String> correlationIds = new ArrayList<>();

    @BeforeEach
    void startStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    @AfterEach
    void stopStub() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String target = exchange.getRequestMethod() + " " + exchange.getRequestURI();
        synchronized (requests) {
            requests.add(target);
            authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
            correlationIds.add(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
        }
        String[] reply = responses.getOrDefault(exchange.getRequestURI().getPath(), new String[]{"404",
                "{\"status\":404,\"message\":\"No stub\"}"});
        byte[] body = reply[1].getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(Integer.parseInt(reply[0]), body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private HttpImsGateway gateway(Instant now) {
        return new HttpImsGateway(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"),
                HttpClient.newHttpClient(), Clock.fixed(now, ZoneOffset.UTC));
    }

    private void reply(String path, int status, String body) {
        responses.put(path, new String[]{String.valueOf(status), body});
    }

    @Test
    void login_keepsTheSession_andLaterCallsSendTheBearerToken() {
        reply("/api/auth/login", 200, LOGIN_BODY);
        reply("/api/patients", 200, """
                {"content":[{"id":100000,"fullName":"Paul Demo-Patient","dateOfBirth":"1980-04-12","status":"ACTIVE","conditions":["x"]}],
                 "page":0,"size":50,"totalElements":1,"totalPages":1}""");
        HttpImsGateway gateway = gateway(Instant.parse("2026-12-11T11:00:00Z"));

        gateway.login("admin", "Admin@123");
        PatientPage page = gateway.searchPatients("Paul Demo", 0, 50);

        assertThat(gateway.session()).hasValueSatisfying(session -> assertThat(session.role()).isEqualTo("ADMIN"));
        assertThat(page.content()).singleElement().satisfies(patient -> assertThat(patient.id()).isEqualTo(100000L));
        assertThat(requests).containsExactly("POST /api/auth/login", "GET /api/patients?page=0&size=50&q=Paul+Demo");
        assertThat(authorizations).containsExactly(null, "Bearer test-token");
        assertThat(correlationIds).allSatisfy(id -> assertThat(id).startsWith("desktop-"));
        assertThat(gateway.session().orElseThrow().toString()).doesNotContain("test-token");
    }

    @Test
    void history_asksForTheChosenOrder_andReadsTheTotal() {
        reply("/api/auth/login", 200, LOGIN_BODY);
        reply("/api/patients/100000/history", 200, """
                {"patient":{"id":100000,"fullName":"Paul Demo-Patient","dateOfBirth":"1980-04-12","status":"ACTIVE"},
                 "entries":[{"timestamp":"2026-12-02T10:30:00Z","type":"IMAGE_UPLOAD","description":"CT image uploaded","amount":36.00}],
                 "totalCost":320.00,"partial":false,"warnings":[]}""");
        HttpImsGateway gateway = gateway(Instant.parse("2026-12-11T11:00:00Z"));
        gateway.login("admin", "Admin@123");

        PatientHistory history = gateway.history(100000, true);
        gateway.history(100000, false);

        assertThat(history.totalCost()).isEqualByComparingTo("320.00");
        assertThat(history.entries()).singleElement()
                .satisfies(entry -> assertThat(entry.amount()).isEqualByComparingTo("36.00"));
        assertThat(requests).contains("GET /api/patients/100000/history?order=desc",
                "GET /api/patients/100000/history?order=asc");
    }

    @Test
    void adminTotals_combineCountAndBillingSummary() {
        reply("/api/auth/login", 200, LOGIN_BODY);
        reply("/api/patients/count", 200, "{\"activePatients\":23}");
        reply("/api/billing/summary", 200, "{\"totalCost\":4604.00,\"patientsBilled\":18,\"chargeCount\":56}");
        HttpImsGateway gateway = gateway(Instant.parse("2026-12-11T11:00:00Z"));
        gateway.login("admin", "Admin@123");

        assertThat(gateway.adminTotals().activePatients()).isEqualTo(23);
        assertThat(gateway.adminTotals().totalCost()).isEqualByComparingTo(new BigDecimal("4604.00"));
    }

    @Test
    void a401EndsTheSession_butAFailedLoginIsJustAnError() {
        reply("/api/auth/login", 200, LOGIN_BODY);
        reply("/api/patients/100000/history", 401,
                "{\"status\":401,\"message\":\"Token has been revoked\",\"correlationId\":\"c-1\"}");
        HttpImsGateway gateway = gateway(Instant.parse("2026-12-11T11:00:00Z"));
        gateway.login("admin", "Admin@123");

        assertThatThrownBy(() -> gateway.history(100000, true))
                .isInstanceOfSatisfying(GatewayException.class, failure -> {
                    assertThat(failure.status()).isEqualTo(401);
                    assertThat(failure.getMessage()).isEqualTo("Token has been revoked");
                    assertThat(failure.correlationId()).isEqualTo("c-1");
                });
        assertThat(gateway.session()).isEmpty();

        reply("/api/auth/login", 401, "{\"status\":401,\"message\":\"Invalid username or password\"}");
        assertThatThrownBy(() -> gateway.login("admin", "wrong"))
                .isInstanceOfSatisfying(GatewayException.class,
                        failure -> assertThat(failure.getMessage()).isEqualTo("Invalid username or password"));
    }

    @Test
    void forbiddenAndNonJsonBodies_keepTheStatus() {
        reply("/api/auth/login", 200, LOGIN_BODY);
        reply("/api/patients/100001/history", 403,
                "{\"status\":403,\"message\":\"You may only access your own patient records\"}");
        reply("/api/patients/count", 502, "<html>Bad gateway</html>");
        HttpImsGateway gateway = gateway(Instant.parse("2026-12-11T11:00:00Z"));
        gateway.login("admin", "Admin@123");

        assertThatThrownBy(() -> gateway.history(100001, true)).isInstanceOfSatisfying(GatewayException.class,
                failure -> assertThat(failure.status()).isEqualTo(403));
        assertThatThrownBy(gateway::adminTotals).isInstanceOfSatisfying(GatewayException.class,
                failure -> assertThat(failure.getMessage()).isEqualTo("HTTP 502"));
        assertThat(gateway.session()).isPresent(); // only a 401 ends the session
    }

    @Test
    void anExpiredSession_countsAsLoggedOut_andIsNotSent() {
        reply("/api/auth/login", 200, LOGIN_BODY);
        reply("/api/patients/count", 200, "{\"activePatients\":1}");
        reply("/api/billing/summary", 200, "{\"totalCost\":0}");
        HttpImsGateway gateway = gateway(Instant.parse("2026-12-11T12:00:01Z"));
        gateway.login("admin", "Admin@123");

        assertThat(gateway.session()).isEmpty();
        gateway.adminTotals();
        assertThat(authorizations).containsOnlyNulls();
    }

    @Test
    void anUnreachableGateway_givesStatusZero() {
        HttpImsGateway gateway = new HttpImsGateway(URI.create("http://127.0.0.1:9"));

        assertThatThrownBy(() -> gateway.login("admin", "Admin@123"))
                .isInstanceOfSatisfying(GatewayException.class, failure -> {
                    assertThat(failure.status()).isEqualTo(GatewayException.NO_RESPONSE);
                    assertThat(failure.getMessage()).startsWith("Cannot reach the API at http://127.0.0.1:9");
                });
    }
}

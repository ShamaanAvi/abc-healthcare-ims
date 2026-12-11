/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : HttpImsGateway.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : ImsGateway over java.net.http.HttpClient: keeps the JWT
 *               from login in memory, sends it as the bearer token with a
 *               fresh X-Correlation-Id (desktop-<uuid>), maps JSON with
 *               Jackson 3, forgets the session on any 401 and turns error
 *               bodies into GatewayException.
 *  Design ref : CWK1 Fig. 2 (client to API gateway), TRD 13a
 *  Traces to  : FR4, FR11, FR12, FR13, FR14, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.desktop.api.model.AdminTotals;
import uk.ac.kingston.ims.desktop.api.model.ApiError;
import uk.ac.kingston.ims.desktop.api.model.LoginRequest;
import uk.ac.kingston.ims.desktop.api.model.PatientHistory;
import uk.ac.kingston.ims.desktop.api.model.PatientPage;
import uk.ac.kingston.ims.desktop.api.model.Session;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Talks to the IMS API gateway, the same entry point the web and CLI clients use.
 */
public class HttpImsGateway implements ImsGateway {

    /** Header that ties a desktop request to the gateway and service log lines. */
    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    /** Prefix that marks a correlation ID as coming from the desktop client. */
    public static final String CORRELATION_PREFIX = "desktop-";
    /** Login endpoint (the only call sent without a token). */
    public static final String LOGIN_PATH = "/api/auth/login";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final String JSON = "application/json";

    private final URI baseUri;
    private final HttpClient http;
    private final Clock clock;
    private final JsonMapper json = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();
    private volatile Session session;

    /**
     * @param baseUri gateway address, for example {@code http://localhost:8080}
     */
    public HttpImsGateway(URI baseUri) {
        this(baseUri, HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(), Clock.systemUTC());
    }

    /**
     * Creates a gateway client with a given HTTP client and clock (used by tests).
     *
     * @param baseUri gateway address
     * @param http    HTTP client to send with
     * @param clock   clock used to check token expiry
     */
    HttpImsGateway(URI baseUri, HttpClient http, Clock clock) {
        String text = baseUri.toString();
        this.baseUri = text.endsWith("/") ? URI.create(text.substring(0, text.length() - 1)) : baseUri;
        this.http = http;
        this.clock = clock;
    }

    /**
     * @return the gateway address this client talks to
     */
    public URI baseUri() {
        return baseUri;
    }

    @Override
    public Session login(String username, String password) {
        HttpRequest.Builder request = builder(LOGIN_PATH, false)
                .header("Content-Type", JSON)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(new LoginRequest(username, password))));
        Session loggedIn = json.readValue(send(request), Session.class);
        this.session = loggedIn;
        return loggedIn;
    }

    @Override
    public void logout() {
        this.session = null;
    }

    @Override
    public Optional<Session> session() {
        Session current = session;
        if (current != null && current.expiresAt() != null && !current.expiresAt().isAfter(clock.instant())) {
            session = null; // expired: the same as logged out
            return Optional.empty();
        }
        return Optional.ofNullable(current);
    }

    @Override
    public PatientPage searchPatients(String query, int page, int size) {
        String path = "/api/patients?page=" + page + "&size=" + size
                + (query == null || query.isBlank() ? "" : "&q=" + encode(query.trim()));
        return json.readValue(get(path), PatientPage.class);
    }

    @Override
    public PatientHistory history(long patientId, boolean newestFirst) {
        String path = "/api/patients/" + patientId + "/history?order=" + (newestFirst ? "desc" : "asc");
        return json.readValue(get(path), PatientHistory.class);
    }

    @Override
    public AdminTotals adminTotals() {
        JsonNode count = json.readTree(get("/api/patients/count"));
        JsonNode summary = json.readTree(get("/api/billing/summary"));
        return new AdminTotals(count.path("activePatients").asLong(),
                new BigDecimal(summary.path("totalCost").asString("0")));
    }

    private String get(String path) {
        return send(builder(path, true).GET());
    }

    private HttpRequest.Builder builder(String path, boolean withToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUri + path))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", JSON)
                .header(CORRELATION_HEADER, CORRELATION_PREFIX + UUID.randomUUID());
        if (withToken) {
            session().ifPresent(current -> builder.header("Authorization", "Bearer " + current.token()));
        }
        return builder;
    }

    private String send(HttpRequest.Builder builder) {
        HttpRequest request = builder.build();
        String correlationId = request.headers().firstValue(CORRELATION_HEADER).orElse(null);
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException unreachable) {
            throw new GatewayException(GatewayException.NO_RESPONSE,
                    "Cannot reach the API at " + baseUri + " (" + unreachable.getClass().getSimpleName() + ")",
                    correlationId);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new GatewayException(GatewayException.NO_RESPONSE, "Request interrupted", correlationId);
        }
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return response.body();
        }
        if (status == GatewayException.UNAUTHORIZED && !request.uri().getPath().endsWith(LOGIN_PATH)) {
            session = null; // Traces: FR4 (token expired, rejected or revoked: log in again)
        }
        throw toException(status, response.body(), correlationId);
    }

    private GatewayException toException(int status, String body, String correlationId) {
        try {
            ApiError error = json.readValue(body, ApiError.class);
            if (error != null && error.message() != null) {
                return new GatewayException(status, error.message(),
                        error.correlationId() != null ? error.correlationId() : correlationId);
            }
        } catch (JacksonException | IllegalArgumentException notApiError) {
            // not an ApiError body (for example a proxy page): use the status alone
        }
        return new GatewayException(status, "HTTP " + status, correlationId);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ApiClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Thin wrapper over java.net.http.HttpClient for the API
 *               gateway: keeps the JWT from login, adds the bearer token and a
 *               fresh X-Correlation-Id to every request, maps JSON with
 *               Jackson 3 and turns error responses into ApiException.
 *  Design ref : CWK1 Fig. 2 (client to API gateway), TRD 13
 *  Traces to  : FR4, FR14, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.cli.model.ApiErrorResponse;
import uk.ac.kingston.ims.cli.model.LoginRequest;
import uk.ac.kingston.ims.cli.model.LoginResponse;

/**
 * Client for the IMS REST API, reached only through the gateway (the same API the web client uses).
 */
public class ApiClient {

    /** Header that ties the CLI request to the gateway and service log lines. */
    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    /** Prefix that marks a correlation ID as coming from the CLI. */
    public static final String CORRELATION_PREFIX = "cli-";
    /** Login endpoint (the only call sent without a token). */
    public static final String LOGIN_PATH = "/api/auth/login";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final String JSON = "application/json";

    private final URI baseUri;
    private final HttpClient http;
    private final JsonMapper json;
    private final Clock clock;
    private LoginResponse session;

    /**
     * Creates a client for the gateway at the given address.
     *
     * @param baseUri gateway base address, for example {@code http://localhost:8080}
     */
    public ApiClient(URI baseUri) {
        this(baseUri, HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(), Clock.systemUTC());
    }

    /**
     * Creates a client with a given HTTP client and clock (used by tests).
     *
     * @param baseUri gateway base address
     * @param http    HTTP client to send with
     * @param clock   clock used to check token expiry
     */
    ApiClient(URI baseUri, HttpClient http, Clock clock) {
        this.baseUri = stripTrailingSlash(baseUri);
        this.http = http;
        this.clock = clock;
        this.json = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    /**
     * Returns the gateway address this client talks to.
     *
     * @return the base URI
     */
    public URI baseUri() {
        return baseUri;
    }

    /**
     * Logs in and keeps the session for later calls.
     *
     * @param username login name
     * @param password password
     * @return the session
     * @throws ApiException 401 for wrong credentials, or any other failure
     */
    public LoginResponse login(String username, String password) {
        LoginResponse response = post(LOGIN_PATH, new LoginRequest(username, password), LoginResponse.class);
        this.session = response;
        return response;
    }

    /** Forgets the current session. */
    public void logout() {
        this.session = null;
    }

    /**
     * Tells whether a session exists and its token has not expired.
     *
     * @return {@code true} if calls will carry a valid-looking token
     */
    public boolean isLoggedIn() {
        if (session == null) {
            return false;
        }
        if (session.expiresAt() != null && !session.expiresAt().isAfter(clock.instant())) {
            session = null; // expired: same as logged out
            return false;
        }
        return true;
    }

    /**
     * Returns the current session.
     *
     * @return the session, or empty when not logged in
     */
    public Optional<LoginResponse> session() {
        return isLoggedIn() ? Optional.of(session) : Optional.empty();
    }

    /**
     * Sends a GET and maps the JSON body.
     *
     * @param path         path and query, starting with {@code /api}
     * @param responseType class of the body
     * @param <T>          body type
     * @return the mapped body
     * @throws ApiException if the call fails
     */
    public <T> T get(String path, Class<T> responseType) {
        return json.readValue(send(builder(path).GET()), responseType);
    }

    /**
     * Sends a GET and maps a generic JSON body, such as a page of patients.
     *
     * @param path         path and query
     * @param responseType type reference of the body
     * @param <T>          body type
     * @return the mapped body
     * @throws ApiException if the call fails
     */
    public <T> T get(String path, TypeReference<T> responseType) {
        return json.readValue(send(builder(path).GET()), responseType);
    }

    /**
     * Sends a POST with a JSON body and maps the JSON response.
     *
     * @param path         path
     * @param body         request body, written as JSON
     * @param responseType class of the response body
     * @param <T>          response type
     * @return the mapped response
     * @throws ApiException if the call fails
     */
    public <T> T post(String path, Object body, Class<T> responseType) {
        HttpRequest.Builder request = builder(path)
                .header("Content-Type", JSON)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        return json.readValue(send(request), responseType);
    }

    /**
     * Sends a DELETE.
     *
     * @param path path
     * @throws ApiException if the call fails
     */
    public void delete(String path) {
        send(builder(path).DELETE());
    }

    /**
     * Builds a path with URL-encoded query parameters; {@code null} or blank values are left out.
     *
     * @param path   path without a query
     * @param params parameters in order
     * @return the path with its query string
     */
    public static String withQuery(String path, Map<String, ?> params) {
        StringJoiner query = new StringJoiner("&");
        params.forEach((name, value) -> {
            if (value != null && !value.toString().isBlank()) {
                query.add(encode(name) + "=" + encode(value.toString()));
            }
        });
        return query.length() == 0 ? path : path + "?" + query;
    }

    /**
     * Convenience for {@link #withQuery(String, Map)} with name/value pairs.
     *
     * @param path          path without a query
     * @param namesAndValues name, value, name, value...
     * @return the path with its query string
     */
    public static String withQuery(String path, Object... namesAndValues) {
        Map<String, Object> params = new LinkedHashMap<>();
        for (int index = 0; index + 1 < namesAndValues.length; index += 2) {
            params.put(namesAndValues[index].toString(), namesAndValues[index + 1]);
        }
        return withQuery(path, params);
    }

    private HttpRequest.Builder builder(String path) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUri + path))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", JSON)
                .header(CORRELATION_HEADER, CORRELATION_PREFIX + UUID.randomUUID());
        if (isLoggedIn() && !LOGIN_PATH.equals(path)) {
            builder.header("Authorization", "Bearer " + session.token());
        }
        return builder;
    }

    private String send(HttpRequest.Builder builder) {
        HttpRequest request = builder.build();
        String correlationId = request.headers().firstValue(CORRELATION_HEADER).orElse(null);
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new ApiException(ApiException.NO_RESPONSE,
                    "Cannot reach the API at " + baseUri + " (" + ex.getClass().getSimpleName() + ")",
                    correlationId, null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(ApiException.NO_RESPONSE, "Request interrupted", correlationId, null);
        }
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return response.body() == null || response.body().isBlank() ? "null" : response.body();
        }
        if (status == 401 && !request.uri().getPath().endsWith(LOGIN_PATH)) {
            session = null; // token rejected or expired: the user must log in again
        }
        throw toApiException(status, response.body(),
                response.headers().firstValue(CORRELATION_HEADER).orElse(correlationId));
    }

    private ApiException toApiException(int status, String body, String correlationId) {
        try {
            ApiErrorResponse error = json.readValue(body, ApiErrorResponse.class);
            if (error != null && error.message() != null) {
                String id = error.correlationId() != null ? error.correlationId() : correlationId;
                return new ApiException(status, error.message(), id, error.fieldErrors());
            }
        } catch (JacksonException | IllegalArgumentException ex) {
            // not an ApiError body (for example an HTML proxy page): fall through to a generic message
        }
        return new ApiException(status, "HTTP " + status, correlationId, null);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static URI stripTrailingSlash(URI uri) {
        String text = uri.toString();
        return text.endsWith("/") ? URI.create(text.substring(0, text.length() - 1)) : uri;
    }
}

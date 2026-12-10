/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway
 *  File       : JwtGatewayFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Global filter that rejects any routed request without a
 *               valid, unrevoked JWT (401 ApiError JSON; 503 when the
 *               revocation state is unknown) before it reaches a service.
 *               Only login and CORS pre-flight are let through. Services
 *               verify the token again (defence in depth).
 *  Design ref : TRD 6 and 7.2, CWK1 ADR-05, ADR-P6
 *  Traces to  : FR2, FR3, FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import uk.ac.kingston.ims.common.security.AccessTokenVerifier;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.InvalidTokenException;
import uk.ac.kingston.ims.common.security.RevocationStateUnavailableException;
import uk.ac.kingston.ims.gateway.error.ApiErrorWriter;

/** Gateway-level authentication check. */
@Component
public class JwtGatewayFilter implements GlobalFilter, Ordered {

    /** After {@link RequestLoggingFilter}, well before load balancing and routing. */
    public static final int ORDER = RequestLoggingFilter.ORDER + 10;

    /** The only business endpoint reachable without a token. */
    public static final String LOGIN_PATH = "/api/auth/login";

    private static final String BEARER_PREFIX = "Bearer ";

    private static final Logger log = LoggerFactory.getLogger(JwtGatewayFilter.class);

    private final AccessTokenVerifier tokenVerifier;
    private final ApiErrorWriter apiErrorWriter;

    /**
     * @param tokenVerifier  shared token and revocation checks from ims-common
     * @param apiErrorWriter writes the 401 and 503 bodies
     */
    public JwtGatewayFilter(AccessTokenVerifier tokenVerifier, ApiErrorWriter apiErrorWriter) {
        this.tokenVerifier = tokenVerifier;
        this.apiErrorWriter = apiErrorWriter;
    }

    /**
     * Lets public requests through, verifies the bearer token on all others.
     *
     * @param exchange current exchange
     * @param chain    remaining filters
     * @return completion signal
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        if (isPublic(request)) {
            return chain.filter(exchange);
        }
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return apiErrorWriter.write(exchange, HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        try {
            AuthenticatedUser user = tokenVerifier.verify(header.substring(BEARER_PREFIX.length()).trim());
            log.debug("Authenticated userId={} role={} path={}", user.userId(), user.role(), request.getPath());
            return chain.filter(exchange);
        } catch (InvalidTokenException invalidToken) {
            return apiErrorWriter.write(exchange, HttpStatus.UNAUTHORIZED, invalidToken.getMessage());
        } catch (RevocationStateUnavailableException unknownState) { // Traces: NFR1 (fail closed, ADR-P6)
            return apiErrorWriter.write(exchange, HttpStatus.SERVICE_UNAVAILABLE, unknownState.getMessage());
        }
    }

    /**
     * @param request incoming request
     * @return {@code true} for login and CORS pre-flight requests
     */
    static boolean isPublic(ServerHttpRequest request) {
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return true;
        }
        return HttpMethod.POST.equals(request.getMethod()) && LOGIN_PATH.equals(request.getPath().value());
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}

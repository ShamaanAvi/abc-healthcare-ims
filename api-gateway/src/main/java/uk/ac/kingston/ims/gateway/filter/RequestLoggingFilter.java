/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway
 *  File       : RequestLoggingFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : First filter on every routed request: assigns an
 *               X-Correlation-Id (or keeps the caller's), passes it to the
 *               downstream service and back to the client, and logs one line
 *               per request (method, path, status, duration). The query string
 *               is never logged because it can contain name searches.
 *  Design ref : TRD 7.2 and 16 (observability)
 *  Traces to  : NFR-Q2, NFR4, S-3
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.util.UUID;

/** Correlation ID assignment and access logging. */
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    /** Runs before every other filter so even rejected requests are logged. */
    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE;

    /** Longest correlation ID accepted from a caller; longer values are replaced. */
    private static final int MAX_ID_LENGTH = 64;
    private static final long NANOS_PER_MILLI = 1_000_000L;

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    /**
     * Tags the request with a correlation ID and logs it on completion.
     *
     * @param exchange current exchange
     * @param chain    remaining filters
     * @return completion signal
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(CorrelationId.HEADER);
        String correlationId = (incoming == null || incoming.isBlank() || incoming.length() > MAX_ID_LENGTH)
                ? UUID.randomUUID().toString()
                : incoming;

        ServerHttpRequest tagged = exchange.getRequest().mutate()
                .headers(headers -> headers.set(CorrelationId.HEADER, correlationId))
                .build();
        exchange.getResponse().getHeaders().set(CorrelationId.HEADER, correlationId);

        long startNanos = System.nanoTime();
        return chain.filter(exchange.mutate().request(tagged).build())
                .doFinally(signal -> log.info("method={} path={} status={} durationMs={} correlationId={}",
                        tagged.getMethod(), tagged.getPath().value(),
                        exchange.getResponse().getStatusCode(),
                        (System.nanoTime() - startNanos) / NANOS_PER_MILLI, correlationId));
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}

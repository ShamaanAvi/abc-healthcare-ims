/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway
 *  File       : GatewayErrorHandler.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Converts errors raised inside the gateway (no route, service
 *               not registered yet, service unreachable, timeout) into the
 *               standard ApiError JSON instead of WebFlux's default body.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;

/** Runs before Spring Boot's default handler (order -1). */
@Component
@Order(-2)
public class GatewayErrorHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);

    private final ApiErrorWriter apiErrorWriter;

    /**
     * @param apiErrorWriter writes the error body
     */
    public GatewayErrorHandler(ApiErrorWriter apiErrorWriter) {
        this.apiErrorWriter = apiErrorWriter;
    }

    /**
     * Chooses a status and caller-safe message for the failure.
     *
     * @param exchange  current exchange
     * @param throwable what went wrong
     * @return completion signal
     */
    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable throwable) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(throwable);
        }
        HttpStatus status;
        String message;
        if (throwable instanceof ResponseStatusException statusException) {
            status = HttpStatus.valueOf(statusException.getStatusCode().value());
            message = switch (status) {
                case NOT_FOUND -> "No API route matches this path";
                case SERVICE_UNAVAILABLE -> "The target service is not available yet, please retry shortly";
                default -> status.getReasonPhrase();
            };
        } else if (hasCause(throwable, ConnectException.class)) {
            status = HttpStatus.BAD_GATEWAY;
            message = "The target service could not be reached";
        } else if (hasCause(throwable, TimeoutException.class)) {
            status = HttpStatus.GATEWAY_TIMEOUT;
            message = "The target service did not respond in time";
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
            message = "An unexpected error occurred";
        }
        if (status.is5xxServerError()) {
            log.warn("Gateway error status={} path={} reason={}", status.value(),
                    exchange.getRequest().getPath(), throwable.toString());
        }
        return apiErrorWriter.write(exchange, status, message);
    }

    private static boolean hasCause(Throwable throwable, Class<? extends Throwable> type) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return true;
            }
        }
        return false;
    }
}

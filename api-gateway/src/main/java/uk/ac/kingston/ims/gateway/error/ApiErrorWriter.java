/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway
 *  File       : ApiErrorWriter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Writes the shared ApiError JSON on a reactive response, so
 *               errors raised in the gateway look exactly like errors raised
 *               by the services behind it.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway.error;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.error.ApiError;
import uk.ac.kingston.ims.common.web.CorrelationId;

/** Serialises {@link ApiError} bodies for the reactive stack. */
@Component
public class ApiErrorWriter {

    private final JsonMapper jsonMapper;

    /**
     * @param jsonMapper Boot-configured Jackson 3 mapper
     */
    public ApiErrorWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * Completes the exchange with an error response.
     *
     * @param exchange current exchange
     * @param status   HTTP status to return
     * @param message  caller-safe message
     * @return completion signal
     */
    public Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String message) {
        // RequestLoggingFilter sets the ID on the (shared) response; error handlers
        // may see the original request without the mutated header.
        String correlationId = exchange.getResponse().getHeaders().getFirst(CorrelationId.HEADER);
        if (correlationId == null) {
            correlationId = exchange.getRequest().getHeaders().getFirst(CorrelationId.HEADER);
        }
        ApiError body = ApiError.of(status.value(), status.getReasonPhrase(), message,
                exchange.getRequest().getPath().value(), correlationId);
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = response.bufferFactory().wrap(jsonMapper.writeValueAsBytes(body));
        return response.writeWith(Mono.just(buffer));
    }
}

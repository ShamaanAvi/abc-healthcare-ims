/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : TokenRelay.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Outgoing HTTP interceptor that forwards the caller's JWT and
 *               the correlation ID on service-to-service calls, so the called
 *               service can apply its own role checks.
 *  Design ref : TRD Section 5 and 8 (HTTP interface clients)
 *  Traces to  : FR4, S-5
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.io.IOException;

/**
 * Add to a {@code RestClient.Builder} with {@code requestInterceptor(tokenRelay)}.
 * Reads the token from the security context (not the servlet request), so it
 * also works on worker threads that carry the context, e.g. parallel history calls.
 */
public class TokenRelay implements ClientHttpRequestInterceptor {

    /**
     * Adds the Authorization and correlation headers when not already set.
     *
     * @param request   outgoing request
     * @param body      request body
     * @param execution continues the call
     * @return the response
     * @throws IOException on I/O failure
     */
    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        HttpHeaders headers = request.getHeaders();
        if (headers.getFirst(HttpHeaders.AUTHORIZATION) == null) {
            CurrentUser.token().ifPresent(headers::setBearerAuth);
        }
        String correlationId = MDC.get(CorrelationId.MDC_KEY);
        if (correlationId != null && headers.getFirst(CorrelationId.HEADER) == null) {
            headers.set(CorrelationId.HEADER, correlationId);
        }
        return execution.execute(request, body);
    }
}

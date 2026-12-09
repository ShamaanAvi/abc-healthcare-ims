/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : CorrelationIdFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Servlet filter that takes the X-Correlation-Id header set by
 *               the gateway (or creates one), puts it in the logging context
 *               for the duration of the request and echoes it back.
 *  Design ref : TRD Section 16 (observability)
 *  Traces to  : NFR-Q2, S-3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/** Binds the request's correlation ID to the SLF4J MDC. */
public class CorrelationIdFilter extends OncePerRequestFilter {

    /** Longest correlation ID accepted from a caller; longer values are replaced. */
    private static final int MAX_ID_LENGTH = 64;

    /**
     * Reads or creates the correlation ID, then continues the chain.
     *
     * @param request     incoming request
     * @param response    outgoing response
     * @param filterChain remaining filters
     * @throws ServletException if a later filter fails
     * @throws IOException      on I/O failure
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = request.getHeader(CorrelationId.HEADER);
        if (correlationId == null || correlationId.isBlank() || correlationId.length() > MAX_ID_LENGTH) {
            correlationId = UUID.randomUUID().toString();
        }
        MDC.put(CorrelationId.MDC_KEY, correlationId);
        response.setHeader(CorrelationId.HEADER, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}

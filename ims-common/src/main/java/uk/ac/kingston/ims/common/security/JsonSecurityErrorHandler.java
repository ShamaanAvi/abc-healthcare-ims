/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JsonSecurityErrorHandler.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Writes 401, 403 and (unknown revocation state) 503
 *               responses from the security filter chain as the standard
 *               ApiError JSON, instead of Spring Security's default empty
 *               body or HTML.
 *  Design ref : TRD Section 6 and 11, ADR-P6
 *  Traces to  : FR4, NFR1, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.error.ApiError;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.io.IOException;

/**
 * Implements both Spring Security error interfaces so the two cases share one
 * JSON writer.
 */
public class JsonSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    /**
     * @param jsonMapper Jackson 3 mapper used to serialise {@link ApiError}
     */
    public JsonSecurityErrorHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * No or invalid credentials: 401. A rejected token's reason (e.g. expired)
     * is returned; anything else gets a generic message.
     */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        String message = authException instanceof BadCredentialsException
                ? authException.getMessage()
                : "Authentication is required";
        write(response, request, HttpStatus.UNAUTHORIZED, message);
    }

    /** Authenticated but not allowed: 403. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        write(response, request, HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
    }

    /**
     * The caller's sign-in status cannot be checked (revocation state not
     * current, ADR-P6): 503, so clients retry instead of signing the user out.
     *
     * @param request  the refused request
     * @param response where the ApiError is written
     * @param message  reason shown to the client
     * @throws IOException if the response cannot be written
     */
    public void serviceUnavailable(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        write(response, request, HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    private void write(HttpServletResponse response, HttpServletRequest request, HttpStatus status,
                       String message) throws IOException {
        ApiError body = ApiError.of(status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), MDC.get(CorrelationId.MDC_KEY));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(jsonMapper.writeValueAsString(body));
    }
}

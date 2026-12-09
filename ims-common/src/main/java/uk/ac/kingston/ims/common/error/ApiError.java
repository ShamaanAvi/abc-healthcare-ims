/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ApiError.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The one JSON error shape returned by the gateway and every
 *               service, so both clients can show errors the same way.
 *  Design ref : CWK1 Table 12 (API contracts), TRD Section 11
 *  Traces to  : NFR-Q2, C-7
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/**
 * Standard error body:
 * {@code {"timestamp","status","error","message","path","correlationId","fieldErrors"}}.
 * Never contains stack traces.
 *
 * @param timestamp     when the error was produced
 * @param status        HTTP status code
 * @param error         HTTP reason phrase, e.g. "Not Found"
 * @param message       human-readable explanation, safe to show to users
 * @param path          request path that failed
 * @param correlationId request correlation ID, if known
 * @param fieldErrors   validation errors by field name (400 only), omitted when empty
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String correlationId,
        Map<String, String> fieldErrors) {

    /**
     * Creates an error without field errors, stamped with the current time.
     *
     * @param status        HTTP status code
     * @param error         HTTP reason phrase
     * @param message       explanation for the caller
     * @param path          request path
     * @param correlationId correlation ID, nullable
     * @return the error body
     */
    public static ApiError of(int status, String error, String message, String path,
                              String correlationId) {
        return new ApiError(Instant.now(), status, error, message, path, correlationId, Map.of());
    }
}

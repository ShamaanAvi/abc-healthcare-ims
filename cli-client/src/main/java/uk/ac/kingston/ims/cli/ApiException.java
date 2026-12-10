/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ApiException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Unchecked exception for a failed API call: carries the HTTP
 *               status, the server's ApiError message, field errors and the
 *               correlation ID. Status 0 means the API could not be reached.
 *  Design ref : TRD 11 (error model), TRD 13
 *  Traces to  : NFR-Q2, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import java.util.Map;

/**
 * A call to the gateway that did not succeed.
 */
public class ApiException extends RuntimeException {

    /** Status used when no HTTP response was received (connection refused, timeout). */
    public static final int NO_RESPONSE = 0;

    private final int status;
    private final String correlationId;
    private final Map<String, String> fieldErrors;

    /**
     * Creates the exception.
     *
     * @param status        HTTP status, or {@link #NO_RESPONSE}
     * @param message       readable message (the server's ApiError message when there is one)
     * @param correlationId correlation ID of the request, may be {@code null}
     * @param fieldErrors   validation errors by field, may be {@code null}
     */
    public ApiException(int status, String message, String correlationId, Map<String, String> fieldErrors) {
        super(message);
        this.status = status;
        this.correlationId = correlationId;
        this.fieldErrors = fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors);
    }

    /**
     * Returns the HTTP status.
     *
     * @return the status, or {@link #NO_RESPONSE} if the API could not be reached
     */
    public int status() {
        return status;
    }

    /**
     * Returns the correlation ID of the failed request.
     *
     * @return the ID to search the service logs with, may be {@code null}
     */
    public String correlationId() {
        return correlationId;
    }

    /**
     * Returns the validation errors.
     *
     * @return field name to message, empty if none
     */
    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}

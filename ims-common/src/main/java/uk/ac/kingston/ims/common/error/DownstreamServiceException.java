/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : DownstreamServiceException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown when a call to another IMS service fails.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : C-7, FR1 (compensation when auth-service fails)
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Thrown when a call to another IMS service fails.
 * Mapped to HTTP 502 Bad Gateway by {@link GlobalExceptionHandler}.
 * Example: {@code throw new DownstreamServiceException("auth-service unavailable", cause)}
 */
public class DownstreamServiceException extends ImsException {

    /**
     * @param message caller-safe explanation
     */
    public DownstreamServiceException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    public DownstreamServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}

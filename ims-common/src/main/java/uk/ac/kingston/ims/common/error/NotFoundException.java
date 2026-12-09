/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : NotFoundException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown when a requested record does not exist (or is inactive).
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : C-7, FR5 (unknown patient gives 404)
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Thrown when a requested record does not exist (or is inactive).
 * Mapped to HTTP 404 Not Found by {@link GlobalExceptionHandler}.
 * Example: {@code throw new NotFoundException("Patient 123 not found")}
 */
public class NotFoundException extends ImsException {

    /**
     * @param message caller-safe explanation
     */
    public NotFoundException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    public NotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}

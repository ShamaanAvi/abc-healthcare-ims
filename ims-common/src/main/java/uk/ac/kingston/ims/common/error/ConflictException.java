/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ConflictException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown when a request clashes with the current state of a record.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : C-7, FR9 (confirm twice gives 409)
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Thrown when a request clashes with the current state of a record.
 * Mapped to HTTP 409 Conflict by {@link GlobalExceptionHandler}.
 * Example: {@code throw new ConflictException("Report already confirmed")}
 */
public class ConflictException extends ImsException {

    /**
     * @param message caller-safe explanation
     */
    public ConflictException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    public ConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}

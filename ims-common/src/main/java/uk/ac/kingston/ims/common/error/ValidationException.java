/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ValidationException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown when input breaks a business validation rule.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : C-7, FR5, FR6 (file type, size, classification)
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Thrown when input breaks a business validation rule.
 * Mapped to HTTP 400 Bad Request by {@link GlobalExceptionHandler}.
 * Example: {@code throw new ValidationException("File type image/gif is not supported")}
 */
public class ValidationException extends ImsException {

    /**
     * @param message caller-safe explanation
     */
    public ValidationException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}

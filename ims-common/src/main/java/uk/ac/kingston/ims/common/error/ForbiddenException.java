/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ForbiddenException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown when an authenticated user may not access a resource.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : C-7, FR4, NFR2 (patient ownership rule)
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Thrown when an authenticated user may not access a resource.
 * Mapped to HTTP 403 Forbidden by {@link GlobalExceptionHandler}.
 * Example: {@code throw new ForbiddenException("You may only access your own patient records")}
 */
public class ForbiddenException extends ImsException {

    /**
     * @param message caller-safe explanation
     */
    public ForbiddenException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    public ForbiddenException(String message, Throwable cause) {
        super(message, cause);
    }
}

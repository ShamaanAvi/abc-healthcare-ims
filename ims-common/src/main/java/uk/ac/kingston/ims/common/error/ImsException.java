/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Abstract base for the IMS business exceptions. Each subclass
 *               maps to one HTTP status in GlobalExceptionHandler, so domain
 *               code can fail with meaning without importing Spring web.
 *  Design ref : TRD Section 11
 *  Traces to  : C-7, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Base class of all IMS exceptions. Messages must be safe to return to the
 * caller: IDs are fine, names and clinical details are not (privacy).
 */
public abstract class ImsException extends RuntimeException {

    /**
     * @param message caller-safe explanation
     */
    protected ImsException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    protected ImsException(String message, Throwable cause) {
        super(message, cause);
    }
}

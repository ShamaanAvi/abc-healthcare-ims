/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : InvalidTokenException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Signals that a bearer token is missing, malformed, tampered
 *               with or expired. Always results in HTTP 401.
 *  Design ref : TRD Section 6
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

/** Thrown by {@link JwtService#parse(String)} when a token cannot be trusted. */
public class InvalidTokenException extends RuntimeException {

    /**
     * @param message caller-safe reason, e.g. "Token has expired"
     */
    public InvalidTokenException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe reason
     * @param cause   underlying JWT library exception
     */
    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}

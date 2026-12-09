/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : UnauthorizedException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Thrown when credentials are wrong or the account cannot log in.
 *  Design ref : TRD Section 11 (error model)
 *  Traces to  : C-7, FR4 (login failure gives 401)
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

/**
 * Thrown when credentials are wrong or the account cannot log in.
 * Mapped to HTTP 401 Unauthorized by {@link GlobalExceptionHandler}.
 * Example: {@code throw new UnauthorizedException("Invalid username or password")}
 */
public class UnauthorizedException extends ImsException {

    /**
     * @param message caller-safe explanation
     */
    public UnauthorizedException(String message) {
        super(message);
    }

    /**
     * @param message caller-safe explanation
     * @param cause   underlying cause (logged, never returned)
     */
    public UnauthorizedException(String message, Throwable cause) {
        super(message, cause);
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationStateUnavailableException.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Thrown when a token is valid but this instance cannot tell
 *               whether its account has been disabled (no recent revocation
 *               snapshot). Mapped to 503 by the gateway and the services:
 *               access is refused rather than granted on stale state.
 *  Design ref : ADR-P6
 *  Traces to  : NFR1, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

/**
 * The account-state check is unavailable; the request is refused (fail closed).
 */
public class RevocationStateUnavailableException extends RuntimeException {

    /** Message returned to clients in the 503 {@code ApiError}. */
    public static final String MESSAGE =
            "Sign-in status cannot be checked right now, please retry shortly";

    /** Creates the exception with {@link #MESSAGE}. */
    public RevocationStateUnavailableException() {
        super(MESSAGE);
    }
}

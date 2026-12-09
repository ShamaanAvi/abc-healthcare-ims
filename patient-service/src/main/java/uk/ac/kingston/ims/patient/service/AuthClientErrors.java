/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : AuthClientErrors.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Translates failures of calls to auth-service into IMS
 *               exceptions: a taken username stays a 409 for the caller,
 *               a rejected request a 400, anything else becomes 502.
 *  Design ref : TRD 7.4 (compensation returns 502), TRD 11
 *  Traces to  : FR1, FR2, C-7
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import org.springframework.web.client.HttpClientErrorException;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.ImsException;
import uk.ac.kingston.ims.common.error.ValidationException;

/** Selection on the kind of downstream failure. */
final class AuthClientErrors {

    private AuthClientErrors() {
        // static helpers only
    }

    /**
     * @param failure exception thrown by {@code AuthClient}
     * @param action  what was being attempted, for the message (e.g. "create the login")
     * @return the IMS exception to throw to the caller
     */
    static ImsException translate(RuntimeException failure, String action) {
        if (failure instanceof HttpClientErrorException.Conflict) {
            return new ConflictException("Username is already taken");
        }
        if (failure instanceof HttpClientErrorException.BadRequest) {
            return new ValidationException("auth-service rejected the login details");
        }
        return new DownstreamServiceException("auth-service could not " + action + "; please retry", failure);
    }

    /**
     * @param failure exception thrown by {@code AuthClient}
     * @return {@code true} if auth-service answered 404 (no such login)
     */
    static boolean isNotFound(RuntimeException failure) {
        return failure instanceof HttpClientErrorException.NotFound;
    }
}

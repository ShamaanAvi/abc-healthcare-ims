/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : CurrentUser.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Convenience access to the AuthenticatedUser (and raw token)
 *               of the request being handled, from any layer.
 *  Design ref : TRD Section 5 and 6
 *  Traces to  : FR4, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/** Static helpers over the Spring Security context. */
public final class CurrentUser {

    private CurrentUser() {
        // static helpers only
    }

    /**
     * @return the caller, or empty if the request is anonymous
     */
    public static Optional<AuthenticatedUser> optional() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /**
     * @return the caller
     * @throws AuthenticationCredentialsNotFoundException if the request is anonymous (results in 401)
     */
    public static AuthenticatedUser get() {
        return optional().orElseThrow(() ->
                new AuthenticationCredentialsNotFoundException("No authenticated user"));
    }

    /**
     * @return the caller's raw JWT, or empty if the request is anonymous
     */
    public static Optional<String> token() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getCredentials() instanceof String token) {
            return Optional.of(token);
        }
        return Optional.empty();
    }
}

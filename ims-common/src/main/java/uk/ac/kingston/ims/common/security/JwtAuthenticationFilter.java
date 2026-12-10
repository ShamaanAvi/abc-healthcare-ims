/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JwtAuthenticationFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Reads "Authorization: Bearer <jwt>", verifies it with
 *               AccessTokenVerifier (signature, expiry, claims and account
 *               revocation) and puts the caller into the Spring Security
 *               context. Every service re-checks the token even though the
 *               gateway already did (defence in depth).
 *  Design ref : TRD Section 5 and 6, CWK1 ADR-05, ADR-P6
 *  Traces to  : FR2, FR3, FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Bearer-token authentication. Requests without a token continue anonymously
 * (and are rejected later if the path is protected); requests with a bad or
 * revoked token are rejected immediately with 401 and the reason; when the
 * revocation state is unknown the request is refused with 503 (fail closed).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Scheme prefix of the Authorization header. */
    public static final String BEARER_PREFIX = "Bearer ";

    private final AccessTokenVerifier tokenVerifier;
    private final JsonSecurityErrorHandler errorHandler;

    /**
     * @param tokenVerifier token and revocation checks
     * @param errorHandler  writes the 401 and 503 responses
     */
    public JwtAuthenticationFilter(AccessTokenVerifier tokenVerifier, JsonSecurityErrorHandler errorHandler) {
        this.tokenVerifier = tokenVerifier;
        this.errorHandler = errorHandler;
    }

    /**
     * Authenticates the request from its bearer token, if present.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        try {
            AuthenticatedUser user = tokenVerifier.verify(token);
            // Principal = identity, credentials = raw token (TokenRelay forwards it on outgoing calls)
            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                    user, token, List.of(new SimpleGrantedAuthority(Roles.authority(user.role()))));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
        } catch (InvalidTokenException invalidToken) {
            SecurityContextHolder.clearContext();
            errorHandler.commence(request, response,
                    new BadCredentialsException(invalidToken.getMessage(), invalidToken));
            return;
        } catch (RevocationStateUnavailableException unknownState) {
            SecurityContextHolder.clearContext();
            errorHandler.serviceUnavailable(request, response, unknownState.getMessage());
            return;
        }
        filterChain.doFilter(request, response);
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JwtAuthenticationFilter.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Reads "Authorization: Bearer <jwt>", verifies it with
 *               JwtService and puts the caller into the Spring Security
 *               context. Every service re-checks the token even though the
 *               gateway already did (defence in depth).
 *  Design ref : TRD Section 5 and 6, CWK1 ADR-05
 *  Traces to  : FR4, NFR1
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
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Bearer-token authentication. Requests without a token continue anonymously
 * (and are rejected later if the path is protected); requests with a bad
 * token are rejected immediately with 401 and the reason.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Scheme prefix of the Authorization header. */
    public static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AuthenticationEntryPoint authenticationEntryPoint;

    /**
     * @param jwtService               token verifier
     * @param authenticationEntryPoint writes the 401 response for bad tokens
     */
    public JwtAuthenticationFilter(JwtService jwtService, AuthenticationEntryPoint authenticationEntryPoint) {
        this.jwtService = jwtService;
        this.authenticationEntryPoint = authenticationEntryPoint;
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
            AuthenticatedUser user = jwtService.parse(token);
            // Principal = identity, credentials = raw token (TokenRelay forwards it on outgoing calls)
            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                    user, token, List.of(new SimpleGrantedAuthority(Roles.authority(user.role()))));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
        } catch (InvalidTokenException invalidToken) {
            SecurityContextHolder.clearContext();
            authenticationEntryPoint.commence(request, response,
                    new BadCredentialsException(invalidToken.getMessage(), invalidToken));
            return;
        }
        filterChain.doFilter(request, response);
    }
}

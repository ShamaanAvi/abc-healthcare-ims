/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsSecurityConfigurer.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Builds the base SecurityFilterChain every service uses:
 *               stateless, no sessions/CSRF/forms, JWT filter, JSON 401/403,
 *               health and Swagger open, everything else authenticated.
 *  Design ref : TRD Section 6, CWK1 ADR-05 (defence in depth), ADR-P6
 *  Traces to  : FR4, NFR1, NFR7
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.List;
import java.util.stream.Stream;

/**
 * Base security policy. Auto-configured by default; a service that needs a
 * custom chain can declare its own {@code SecurityFilterChain} bean and call
 * {@link #build} to keep the same defaults.
 */
public final class ImsSecurityConfigurer {

    /** Paths that never need a token: health checks, error page and OpenAPI docs (NFR7). */
    public static final List<String> DEFAULT_PUBLIC_PATHS = List.of(
            "/actuator/health", "/actuator/health/**", "/actuator/info",
            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**",
            "/error");

    private ImsSecurityConfigurer() {
        // static builder only
    }

    /**
     * Applies the IMS defaults to {@code http} and builds the chain.
     *
     * @param http             Spring Security builder
     * @param tokenVerifier    token and revocation checks (ADR-P6)
     * @param errorHandler     JSON 401/403/503 writer
     * @param extraPublicPaths service-specific paths that need no token
     * @return the filter chain
     * @throws Exception if Spring Security rejects the configuration
     */
    public static SecurityFilterChain build(HttpSecurity http, AccessTokenVerifier tokenVerifier,
                                            JsonSecurityErrorHandler errorHandler,
                                            List<String> extraPublicPaths) throws Exception {
        String[] publicPaths = Stream.concat(DEFAULT_PUBLIC_PATHS.stream(), extraPublicPaths.stream())
                .toArray(String[]::new);
        http
                .csrf(AbstractHttpConfigurer::disable)          // stateless JWT API, no cookies
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(publicPaths).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .addFilterBefore(new JwtAuthenticationFilter(tokenVerifier, errorHandler),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}

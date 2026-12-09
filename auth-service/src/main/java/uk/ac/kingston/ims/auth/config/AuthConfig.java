/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : AuthConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Beans specific to auth-service: the BCrypt password encoder
 *               and the clock used to time-stamp tokens.
 *  Design ref : TRD 6 (BCryptPasswordEncoder), TRD 7.3
 *  Traces to  : NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

/** auth-service configuration. Security filter chain comes from ims-common. */
@Configuration
public class AuthConfig {

    /** BCrypt cost factor (2^10 rounds): Spring's default, about 100 ms per hash. */
    private static final int BCRYPT_STRENGTH = 10;

    /**
     * @return BCrypt encoder used to hash and check passwords (NFR1)
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    /**
     * @return system UTC clock (replaced by a fixed clock in tests)
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

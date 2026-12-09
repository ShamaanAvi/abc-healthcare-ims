/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsJwtAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Creates the JwtService bean from ims.jwt.* properties for
 *               any application (servlet services and the reactive gateway).
 *               Fails fast at start-up if JWT_SECRET is missing or weak.
 *  Design ref : TRD Section 5 and 6, ADR-P2
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import uk.ac.kingston.ims.common.security.JwtProperties;
import uk.ac.kingston.ims.common.security.JwtService;

/** Token verification, independent of the web stack. */
@AutoConfiguration
@EnableConfigurationProperties(JwtProperties.class)
public class ImsJwtAutoConfiguration {

    /**
     * @param jwtProperties bound {@code ims.jwt.*} settings
     * @return the shared token verifier
     */
    @Bean
    @ConditionalOnMissingBean
    public JwtService jwtService(JwtProperties jwtProperties) {
        return new JwtService(jwtProperties.secret());
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsSecurityAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Default security for every servlet service: the base JWT
 *               SecurityFilterChain, method security (@PreAuthorize), JSON
 *               401/403 handling and the TokenRelay interceptor. Runs before
 *               Spring Boot's own security defaults so those back off.
 *  Design ref : TRD Section 6, CWK1 ADR-05
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.security.AccessTokenVerifier;
import uk.ac.kingston.ims.common.security.ImsSecurityConfigurer;
import uk.ac.kingston.ims.common.security.ImsSecurityProperties;
import uk.ac.kingston.ims.common.security.JsonSecurityErrorHandler;
import uk.ac.kingston.ims.common.security.TokenRelay;

/** Servlet security defaults shared by all business services. */
@AutoConfiguration(
        after = ImsJwtAutoConfiguration.class,
        beforeName = {
                "org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration",
                "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration",
                "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
                "org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration"
        })
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({SecurityFilterChain.class, HttpSecurity.class})
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(ImsSecurityProperties.class)
public class ImsSecurityAutoConfiguration {

    /**
     * @param jsonMapper the Boot-configured Jackson 3 mapper, if any
     * @return writer for JSON 401/403 responses
     */
    @Bean
    @ConditionalOnMissingBean
    public JsonSecurityErrorHandler jsonSecurityErrorHandler(ObjectProvider<JsonMapper> jsonMapper) {
        return new JsonSecurityErrorHandler(jsonMapper.getIfAvailable(JsonMapper::new));
    }

    /**
     * The base IMS filter chain; services override by declaring their own.
     *
     * @param http               Spring Security builder
     * @param tokenVerifier      token and revocation checks (ADR-P6)
     * @param errorHandler       JSON 401/403 writer
     * @param securityProperties extra public paths
     * @return the filter chain
     * @throws Exception if the configuration is rejected
     */
    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain imsSecurityFilterChain(HttpSecurity http, AccessTokenVerifier tokenVerifier,
                                                      JsonSecurityErrorHandler errorHandler,
                                                      ImsSecurityProperties securityProperties) throws Exception {
        return ImsSecurityConfigurer.build(http, tokenVerifier, errorHandler, securityProperties.publicPaths());
    }

    /**
     * Services authenticate only with JWTs, never with username/password in the
     * filter chain. Declaring this bean also stops Spring Boot from creating a
     * default in-memory user with a generated password.
     *
     * @return an authentication manager that rejects every attempt
     */
    @Bean
    @ConditionalOnMissingBean
    public AuthenticationManager jwtOnlyAuthenticationManager() {
        return authentication -> {
            throw new AuthenticationServiceException("Only JWT bearer authentication is supported");
        };
    }

    /**
     * @return interceptor that forwards the caller's JWT on outgoing HTTP calls
     */
    @Bean
    @ConditionalOnMissingBean
    public TokenRelay tokenRelay() {
        return new TokenRelay();
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsDeploymentAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Runs the DemoDefaultsGuard at start-up in every application
 *               that uses ims-common (servlet services and the reactive
 *               gateway), before any request is served.
 *  Design ref : TRD Section 14, Remediation R04
 *  Traces to  : NFR1, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** Deployment safety checks, independent of the web stack. */
@AutoConfiguration
public class ImsDeploymentAutoConfiguration {

    /**
     * Checks the configuration for demo values and applies the environment
     * policy straight away, so a refused configuration stops the start-up.
     *
     * @param environment resolved configuration
     * @return the guard, kept as a bean so tests and diagnostics can query it
     * @throws IllegalStateException if demo values are used outside the local environment
     */
    @Bean
    public DemoDefaultsGuard demoDefaultsGuard(Environment environment) {
        DemoDefaultsGuard guard = new DemoDefaultsGuard(environment);
        guard.enforce();
        return guard;
    }
}

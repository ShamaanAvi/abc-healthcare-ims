/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : DemoDefaultsGuard.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Start-up check for demo-only settings: the placeholder
 *               secrets from .env.example, the RabbitMQ guest account and
 *               the seeded demo accounts. In the local environment it warns;
 *               in any other environment (IMS_ENVIRONMENT) it stops the
 *               application. Names the settings, never their values.
 *  Design ref : TRD Section 6 and 14, ADR-P2, Remediation R04
 *  Traces to  : NFR1, NFR2, CLAUDE.md golden rule 9
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Detects demo-only configuration and decides whether the application may
 * start with it.
 *
 * <p>The repository publishes its demo values ({@code .env.example}, the
 * seed passwords in the README). Anyone who has read them can, for example,
 * sign an ADMIN token with the demo JWT secret, so these values are only safe
 * on a stack that nobody else can reach. {@value #ENVIRONMENT_PROPERTY}
 * ({@code IMS_ENVIRONMENT}) states which case applies: {@value #LOCAL} (the
 * default) logs a warning, anything else refuses to start.</p>
 */
public class DemoDefaultsGuard {

    /** Property naming the deployment environment; env var {@code IMS_ENVIRONMENT}. */
    public static final String ENVIRONMENT_PROPERTY = "ims.environment";

    /** The only environment in which demo values are accepted. */
    public static final String LOCAL = "local";

    /** Every placeholder secret in {@code .env.example} starts with this. */
    public static final String PLACEHOLDER_PREFIX = "change-me";

    /** RabbitMQ's built-in demo account (user and password). */
    public static final String RABBIT_DEMO_ACCOUNT = "guest";

    /** Secret settings that must not hold a published demo value outside local use. */
    public static final List<String> SECRET_PROPERTIES = List.of(
            "ims.jwt.secret",
            "spring.datasource.password",
            "spring.rabbitmq.password",
            "ims.storage.s3.secret-key");

    static final String RABBIT_USERNAME_PROPERTY = "spring.rabbitmq.username";
    static final String SEED_PROPERTY = "ims.seed.enabled";

    private static final Logger log = LoggerFactory.getLogger(DemoDefaultsGuard.class);

    private final Environment environment;

    /**
     * @param environment the application's resolved configuration
     */
    public DemoDefaultsGuard(Environment environment) {
        this.environment = environment;
    }

    /**
     * @return the configured environment name, {@value #LOCAL} if unset
     */
    public String environmentName() {
        String name = environment.getProperty(ENVIRONMENT_PROPERTY, LOCAL).trim();
        return name.isEmpty() ? LOCAL : name.toLowerCase(Locale.ROOT);
    }

    /**
     * Lists the settings that still hold demo values. Only property names are
     * returned, so the result is safe to log.
     *
     * @return names of demo-valued settings, empty if none
     */
    public List<String> demoSettings() {
        List<String> found = new ArrayList<>();
        for (String property : SECRET_PROPERTIES) {
            if (isDemoSecret(environment.getProperty(property))) {
                found.add(property);
            }
        }
        if (RABBIT_DEMO_ACCOUNT.equalsIgnoreCase(environment.getProperty(RABBIT_USERNAME_PROPERTY, ""))) {
            found.add(RABBIT_USERNAME_PROPERTY);
        }
        if (environment.getProperty(SEED_PROPERTY, Boolean.class, false)) {
            found.add(SEED_PROPERTY + " (demo accounts with published passwords)");
        }
        return found;
    }

    /**
     * Applies the policy: warn in the local environment, refuse elsewhere.
     *
     * @throws IllegalStateException if demo values are configured outside the local environment
     */
    public void enforce() {
        List<String> found = demoSettings();
        if (found.isEmpty()) {
            return;
        }
        String environmentName = environmentName();
        if (LOCAL.equals(environmentName)) {
            log.warn("Demo settings in use: {}. Their values are published in the repository, so they are only "
                    + "safe while nobody else can reach this stack (local demo, loopback ports). Set {}=<name> to "
                    + "make the application refuse them.", String.join(", ", found), ENVIRONMENT_PROPERTY);
            return;
        }
        // Traces: NFR1 (no published secrets outside a local demo)
        throw new IllegalStateException("Refusing to start in environment '" + environmentName
                + "' with demo settings: " + String.join(", ", found)
                + ". Set real secrets (see .env.example) and SEED_ENABLED=false.");
    }

    /**
     * @param value a configured secret, possibly {@code null}
     * @return {@code true} for a published placeholder or the RabbitMQ guest password
     */
    static boolean isDemoSecret(String value) {
        if (value == null || value.isBlank()) {
            return false; // absent settings are reported by the component that needs them
        }
        String normalised = value.trim().toLowerCase(Locale.ROOT);
        return normalised.startsWith(PLACEHOLDER_PREFIX) || RABBIT_DEMO_ACCOUNT.equals(normalised);
    }
}

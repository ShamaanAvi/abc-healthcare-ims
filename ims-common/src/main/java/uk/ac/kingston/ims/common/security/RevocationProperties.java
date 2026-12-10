/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationProperties.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Settings for token revocation (prefix ims.revocation).
 *               enabled=false is only for test profiles that run without a
 *               broker; max-staleness is the longest a verifier trusts its
 *               last snapshot before refusing tokens (fail closed).
 *  Design ref : ADR-P6
 *  Traces to  : NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Token revocation settings.
 *
 * @param enabled      check revocation (default {@code true}); {@code false} only in broker-less tests
 * @param maxStaleness how long a snapshot stays valid; three missed 30 s snapshots by default
 */
@ConfigurationProperties(prefix = "ims.revocation")
public record RevocationProperties(@DefaultValue("true") boolean enabled,
                                   @DefaultValue("90s") Duration maxStaleness) {
}

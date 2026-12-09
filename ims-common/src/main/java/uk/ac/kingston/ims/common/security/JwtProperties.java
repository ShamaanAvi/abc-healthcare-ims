/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : JwtProperties.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Typed configuration for JWT signing and verification
 *               (ims.jwt.secret from the JWT_SECRET environment variable,
 *               ims.jwt.expiry defaulting to 60 minutes).
 *  Design ref : TRD Section 6, ADR-P2
 *  Traces to  : NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * JWT settings shared by auth-service (issuing) and every verifier.
 *
 * @param secret HS256 shared secret, at least 32 bytes (set via {@code JWT_SECRET})
 * @param expiry token lifetime, default 60 minutes (NFR1)
 */
@ConfigurationProperties(prefix = "ims.jwt")
public record JwtProperties(String secret, @DefaultValue("60m") Duration expiry) {
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsSecurityProperties.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Lets a service open extra paths without a token (e.g.
 *               auth-service sets ims.security.public-paths=/api/auth/login).
 *  Design ref : TRD Section 6
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * @param publicPaths extra Ant/path patterns that need no token, in addition
 *                    to {@link ImsSecurityConfigurer#DEFAULT_PUBLIC_PATHS}
 */
@ConfigurationProperties(prefix = "ims.security")
public record ImsSecurityProperties(@DefaultValue List<String> publicPaths) {
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : IssuedToken.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : A signed JWT together with its expiry time, as produced by
 *               TokenIssuer.
 *  Design ref : TRD 6 and 7.3
 *  Traces to  : FR4, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import java.time.Instant;

/**
 * @param token     compact signed JWT
 * @param expiresAt instant after which the token is rejected
 */
public record IssuedToken(String token, Instant expiresAt) {
}

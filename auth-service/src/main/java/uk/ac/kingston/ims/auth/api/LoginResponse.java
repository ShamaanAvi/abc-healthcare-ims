/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : LoginResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Result of a successful login: the JWT plus the identity the
 *               clients need for role-aware navigation.
 *  Design ref : TRD 7.3 ({token, expiresAt, userId, username, role, personId})
 *  Traces to  : FR4, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import java.time.Instant;

/**
 * @param token     bearer token for the Authorization header
 * @param expiresAt when the token stops being accepted
 * @param userId    account ID
 * @param username  login name
 * @param role      ADMIN, DOCTOR, RADIOLOGIST or PATIENT
 * @param personId  patient or staff ID, {@code null} for ADMIN
 */
public record LoginResponse(String token, Instant expiresAt, Long userId, String username, String role,
                            Long personId) {
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : LoginResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Session returned by POST /api/auth/login: JWT, expiry, role and
 *               linked person ID.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.time.Instant;

/**
 * Login result. The CLI keeps it in memory only, for the life of the process.
 *
 * @param token     signed JWT sent as the bearer token on later calls
 * @param expiresAt when the token stops being accepted
 * @param userId    auth-service user ID
 * @param username  login name
 * @param role      ADMIN, DOCTOR, RADIOLOGIST or PATIENT
 * @param personId  linked patient or staff ID; {@code null} for an admin
 */
public record LoginResponse(String token, Instant expiresAt, Long userId, String username, String role,
                            Long personId) {

    /** Keeps the token out of anything that prints the record. */
    @Override
    public String toString() {
        return "LoginResponse[userId=" + userId + ", role=" + role + "]";
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : Session.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Login result kept in memory for the life of the window;
 *               never written to disk.
 *  Design ref : TRD 6 (JWT claims), TRD 13a
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

import java.time.Instant;

/**
 * Signed-in session returned by the gateway's login endpoint.
 *
 * @param token     signed JWT sent as the bearer token on later calls
 * @param expiresAt when the token stops being accepted
 * @param userId    auth-service user ID
 * @param username  login name
 * @param role      ADMIN, DOCTOR, RADIOLOGIST or PATIENT
 * @param personId  linked patient or staff ID; {@code null} for an admin
 */
public record Session(String token, Instant expiresAt, Long userId, String username, String role, Long personId) {

    /** Keeps the token out of anything that prints the record. */
    @Override
    public String toString() {
        return "Session[userId=" + userId + ", role=" + role + "]";
    }
}

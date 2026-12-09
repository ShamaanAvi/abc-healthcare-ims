/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : LoginRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of POST /api/auth/login.
 *  Design ref : TRD 7.3, CWK1 Table 12
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import jakarta.validation.constraints.NotBlank;

/**
 * @param username login name
 * @param password raw password (sent over HTTPS in production; never logged)
 */
public record LoginRequest(
        @NotBlank(message = "username is required") String username,
        @NotBlank(message = "password is required") String password) {

    /** Hides the password if the record is ever printed. */
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=***]";
    }
}

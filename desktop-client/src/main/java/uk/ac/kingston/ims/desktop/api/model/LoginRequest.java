/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : LoginRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Body of POST /api/auth/login.
 *  Design ref : CWK1 Table 12 (IAuthAPI), TRD 7.3
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

/**
 * Login request sent to the gateway.
 *
 * @param username login name
 * @param password password (never logged or stored by the client)
 */
public record LoginRequest(String username, String password) {

    /** Keeps the password out of anything that prints the record. */
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}

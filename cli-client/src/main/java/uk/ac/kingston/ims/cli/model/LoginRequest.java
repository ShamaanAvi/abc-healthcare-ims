/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : LoginRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Body of POST /api/auth/login.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

/**
 * Credentials sent to the auth service.
 *
 * @param username login name
 * @param password plain password (sent over the gateway, never printed)
 */
public record LoginRequest(String username, String password) {
}

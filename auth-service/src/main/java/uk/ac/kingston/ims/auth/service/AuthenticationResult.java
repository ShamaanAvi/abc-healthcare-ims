/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : AuthenticationResult.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Outcome of a successful login: the account and its token.
 *               Keeps the service layer free of web DTOs.
 *  Design ref : TRD 7.3
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import uk.ac.kingston.ims.auth.domain.UserAccount;

/**
 * @param account the authenticated account
 * @param token   the issued access token
 */
public record AuthenticationResult(UserAccount account, IssuedToken token) {
}

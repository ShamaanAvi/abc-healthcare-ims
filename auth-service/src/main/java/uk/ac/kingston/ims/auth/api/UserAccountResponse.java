/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : UserAccountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Public view of a user account (never includes the password
 *               hash). Returned by /internal/users and /api/auth/me.
 *  Design ref : TRD 7.3
 *  Traces to  : FR1, FR3, FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import java.time.Instant;

/**
 * @param id        account ID
 * @param username  login name
 * @param role      account role
 * @param personId  patient or staff ID, {@code null} for ADMIN
 * @param enabled   whether the account may log in
 * @param createdAt when the account was created
 */
public record UserAccountResponse(Long id, String username, String role, Long personId, boolean enabled,
                                  Instant createdAt) {
}

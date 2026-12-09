/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : UserAccountMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Converts UserAccount entities and login results into
 *               response DTOs, so entities never leave the service.
 *  Design ref : TRD 7.3, CLAUDE.md naming conventions (XxxMapper)
 *  Traces to  : FR4, C-2
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import uk.ac.kingston.ims.auth.domain.UserAccount;
import uk.ac.kingston.ims.auth.service.AuthenticationResult;

/** Static entity-to-DTO mapping. */
public final class UserAccountMapper {

    private UserAccountMapper() {
        // static helpers only
    }

    /**
     * @param account the entity
     * @return its public view (no password hash)
     */
    public static UserAccountResponse toResponse(UserAccount account) {
        return new UserAccountResponse(account.getId(), account.getUsername(), account.getRole().name(),
                account.getPersonId(), account.isEnabled(), account.getCreatedAt());
    }

    /**
     * @param result a successful login
     * @return the login response with token and identity
     */
    public static LoginResponse toLoginResponse(AuthenticationResult result) {
        UserAccount account = result.account();
        return new LoginResponse(result.token().token(), result.token().expiresAt(), account.getId(),
                account.getUsername(), account.getRole().name(), account.getPersonId());
    }
}

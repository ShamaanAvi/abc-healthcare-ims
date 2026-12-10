/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : AuthService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business interface of the auth-service (CWK1 IAuthAPI):
 *               login, look up the current account, create and disable
 *               logins for patients and staff.
 *  Design ref : CWK1 Fig. 2 (IAuthAPI), TRD 7.3
 *  Traces to  : FR1, FR2, FR3, FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.service;

import uk.ac.kingston.ims.auth.domain.Role;
import uk.ac.kingston.ims.auth.domain.UserAccount;

/** Program to this interface; {@link AuthServiceImpl} is the implementation. */
public interface AuthService {

    /**
     * Checks credentials and issues a JWT. Publishes a LOGIN audit event.
     *
     * @param username login name
     * @param password raw password
     * @return the account and its token
     * @throws uk.ac.kingston.ims.common.error.UnauthorizedException if the credentials are wrong
     *         or the account is disabled
     */
    AuthenticationResult login(String username, String password);

    /**
     * @param userId account ID (JWT subject)
     * @return the account
     * @throws uk.ac.kingston.ims.common.error.NotFoundException if no such account exists
     */
    UserAccount getAccount(long userId);

    /**
     * Creates an enabled login for a person (called by patient- and staff-service).
     *
     * @param username    unique login name
     * @param rawPassword password to hash with BCrypt
     * @param role        account role
     * @param personId    patient or staff ID; {@code null} only for ADMIN
     * @return the saved account
     * @throws uk.ac.kingston.ims.common.error.ConflictException   if the username or person already has a login
     * @throws uk.ac.kingston.ims.common.error.ValidationException if the personId does not suit the role
     */
    UserAccount createUser(String username, String rawPassword, Role role, Long personId);

    /**
     * Disables the login of a person (patient or staff deleted). Idempotent.
     * After commit, announces the disabled account so tokens it already holds
     * are refused by the gateway and every service (ADR-P6).
     *
     * @param personId patient or staff ID
     * @throws uk.ac.kingston.ims.common.error.NotFoundException if that person has no login
     */
    void disableByPersonId(long personId);

    /**
     * Publishes the set of all disabled logins (periodically and on request),
     * so every token verifier stays current (ADR-P6).
     *
     * @return {@code true} if the snapshot was published
     */
    boolean publishRevocationSnapshot();
}

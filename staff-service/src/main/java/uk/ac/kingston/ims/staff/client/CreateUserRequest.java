/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : CreateUserRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body sent to auth-service POST /internal/users. A copy of
 *               the auth-service contract: services share JSON contracts,
 *               not code.
 *  Design ref : TRD 7.3 and 8
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.client;

/**
 * @param username login name chosen by the admin
 * @param password initial password (never logged)
 * @param role     DOCTOR or RADIOLOGIST (the staff type)
 * @param personId the new staff member's ID (500000+)
 */
public record CreateUserRequest(String username, String password, String role, Long personId) {

    /** Hides the password if the record is ever printed. */
    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username + ", password=***, role=" + role
                + ", personId=" + personId + "]";
    }
}

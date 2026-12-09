/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : CreateUserRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body sent to auth-service POST /internal/users. A copy of
 *               the auth-service contract: services share JSON contracts,
 *               not code.
 *  Design ref : TRD 7.3 and 8
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

/**
 * @param username login name chosen by the admin
 * @param password initial password (never logged)
 * @param role     always PATIENT from this service
 * @param personId the new patient's ID
 */
public record CreateUserRequest(String username, String password, String role, Long personId) {

    /** Role name used for patient logins. */
    public static final String PATIENT_ROLE = "PATIENT";

    /** Hides the password if the record is ever printed. */
    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username + ", password=***, role=" + role
                + ", personId=" + personId + "]";
    }
}

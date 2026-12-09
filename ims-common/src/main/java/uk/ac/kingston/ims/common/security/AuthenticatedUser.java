/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AuthenticatedUser.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The caller's identity taken from a verified JWT, plus the
 *               patient ownership rule (a PATIENT may only access their own
 *               patientId).
 *  Design ref : CWK1 Fig. 3 (UserAccount), TRD Section 6
 *  Traces to  : FR4, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

/**
 * Identity of the current caller.
 *
 * @param userId   auth-service user ID (JWT {@code sub})
 * @param username login name
 * @param role     one of {@link Roles#ALL}
 * @param personId patient ID (for PATIENT) or staff ID (for DOCTOR/RADIOLOGIST); {@code null} for ADMIN
 */
public record AuthenticatedUser(Long userId, String username, String role, Long personId) {

    /**
     * @param expectedRole role to compare with
     * @return {@code true} if this user has exactly that role
     */
    public boolean hasRole(String expectedRole) {
        return role != null && role.equals(expectedRole);
    }

    /**
     * @return {@code true} if this user is a patient
     */
    public boolean isPatient() {
        return hasRole(Roles.PATIENT);
    }

    /**
     * Ownership rule: staff may access any patient; a patient only their own record.
     *
     * @param patientId the patient whose data is requested
     * @return {@code true} if access is allowed
     */
    public boolean canAccessPatient(long patientId) {
        if (!isPatient()) {
            return Roles.STAFF.contains(role);
        }
        return personId != null && personId == patientId; // Traces: FR4, NFR2
    }
}

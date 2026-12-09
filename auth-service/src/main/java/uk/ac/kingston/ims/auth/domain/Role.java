/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : Role.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The role of a user account. Names match the shared
 *               Roles constants used in JWT claims and @PreAuthorize.
 *  Design ref : CWK1 Fig. 3 (UserAccount.role), PRD Section 4, TRD 7.3
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.domain;

/** User account role. Stored by name (EnumType.STRING). */
public enum Role {
    /** Manages patients, staff, totals and audit log; has no personId. */
    ADMIN,
    /** Doctor; personId is a staff ID (&gt;= 500000). */
    DOCTOR,
    /** Radiologist; personId is a staff ID (&gt;= 500000). */
    RADIOLOGIST,
    /** Patient; personId is a patient ID (&gt;= 100000). */
    PATIENT;

    /**
     * Every role except ADMIN belongs to a person record in another service.
     *
     * @return {@code true} if accounts with this role must carry a personId
     */
    public boolean requiresPersonId() {
        return this != ADMIN;
    }
}

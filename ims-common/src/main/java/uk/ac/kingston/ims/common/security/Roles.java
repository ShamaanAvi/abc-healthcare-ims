/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : Roles.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The four user roles of the IMS as constants, used in JWT
 *               claims, @PreAuthorize expressions and ownership checks.
 *  Design ref : CWK1 Fig. 1 (use case actors), PRD Section 4, TRD Section 6
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.security;

import java.util.List;

/**
 * Role constants. Use in annotations as {@code @PreAuthorize("hasRole('ADMIN')")}
 * or, type-safely, {@code hasRole(T(uk.ac.kingston.ims.common.security.Roles).ADMIN)}.
 */
public final class Roles {

    /** Administrator: manages patients and staff, sees totals and audit log. */
    public static final String ADMIN = "ADMIN";
    /** Doctor: views histories and confirms reports. */
    public static final String DOCTOR = "DOCTOR";
    /** Radiologist: uploads images and drafts reports. */
    public static final String RADIOLOGIST = "RADIOLOGIST";
    /** Patient: may only see their own data. */
    public static final String PATIENT = "PATIENT";

    /** Prefix Spring Security adds to role names to form authorities. */
    public static final String ROLE_PREFIX = "ROLE_";

    /** Every valid role. */
    public static final List<String> ALL = List.of(ADMIN, DOCTOR, RADIOLOGIST, PATIENT);

    /** Roles that belong to hospital staff (not patients). */
    public static final List<String> STAFF = List.of(ADMIN, DOCTOR, RADIOLOGIST);

    private Roles() {
        // constants only
    }

    /**
     * Checks whether a string is one of the defined roles.
     *
     * @param role role name to test
     * @return {@code true} if the role is known
     */
    public static boolean isValid(String role) {
        return role != null && ALL.contains(role);
    }

    /**
     * Converts a role name to a Spring Security authority, e.g. {@code ROLE_ADMIN}.
     *
     * @param role role name
     * @return the authority string
     */
    public static String authority(String role) {
        return ROLE_PREFIX + role;
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : UserRole.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : The four IMS roles and what each one may open in the
 *               desktop client. The server still decides every request;
 *               this only chooses the first screen and hides buttons.
 *  Design ref : TRD 6 (roles), TRD 13a
 *  Traces to  : FR4
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import java.util.Locale;

/** Role from the login response (claim {@code role}). */
public enum UserRole {
    ADMIN, DOCTOR, RADIOLOGIST, PATIENT;

    /**
     * @param name role name from the server, any case
     * @return the role
     * @throws IllegalArgumentException for an unknown or missing role
     */
    public static UserRole from(String name) {
        if (name == null) {
            throw new IllegalArgumentException("The login response has no role");
        }
        return valueOf(name.trim().toUpperCase(Locale.ROOT));
    }

    /**
     * @return {@code true} if the role may search patients (staff and admin)
     */
    public boolean canSearchPatients() {
        return switch (this) {
            case ADMIN, DOCTOR, RADIOLOGIST -> true;
            case PATIENT -> false;
        };
    }

    /**
     * @return {@code true} if the role sees the active-patient count and total cost (FR11)
     */
    public boolean seesAdminTotals() {
        return this == ADMIN;
    }
}

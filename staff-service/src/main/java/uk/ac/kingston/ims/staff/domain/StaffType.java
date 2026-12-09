/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffType.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Kinds of medical staff; the value is also the JPA discriminator and the auth role of the staff member's login.
 *  Design ref : CWK1 Fig. 3, TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.domain;

/** Selection: used by {@code StaffFactory} and type filters. */
public enum StaffType {
    DOCTOR,
    RADIOLOGIST;

    /**
     * @return the entity subclass stored for this type
     */
    public Class<? extends MedicalStaff> entityClass() {
        return switch (this) {
            case DOCTOR -> Doctor.class;
            case RADIOLOGIST -> Radiologist.class;
        };
    }
}

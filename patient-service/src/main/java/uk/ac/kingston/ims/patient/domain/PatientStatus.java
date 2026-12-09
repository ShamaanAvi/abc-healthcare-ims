/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientStatus.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Lifecycle state of a patient record. "Deleting" a patient
 *               sets INACTIVE so the data is retained (GDPR retention).
 *  Design ref : CWK1 Fig. 3 (Patient), TRD 7.4
 *  Traces to  : FR2, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.domain;

/** Stored by name (EnumType.STRING). */
public enum PatientStatus {
    /** Visible in lists and counted. */
    ACTIVE,
    /** Deleted by an admin: hidden from lists and counts, kept in the database. */
    INACTIVE
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientCountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of GET /api/patients/count.
 *  Design ref : TRD 7.4
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

/**
 * @param activePatients number of ACTIVE patients
 */
public record PatientCountResponse(long activePatients) {
}

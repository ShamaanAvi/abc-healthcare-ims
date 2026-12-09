/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientExistsResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of GET /api/patients/{id}/exists, used by other services.
 *  Design ref : TRD 7.4
 *  Traces to  : FR5, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

/**
 * @param exists {@code true} if the ID was ever registered
 * @param active {@code true} if the patient is ACTIVE
 */
public record PatientExistsResponse(boolean exists, boolean active) {
}

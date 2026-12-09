/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : PatientExistsResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of patient-service GET /api/patients/{id}/exists. A copy
 *               of the JSON contract: services share contracts, not code.
 *  Design ref : TRD 7.4, 7.6
 *  Traces to  : FR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.client;

/**
 * @param exists {@code true} if the ID was ever registered
 * @param active {@code true} if the patient is ACTIVE
 */
public record PatientExistsResponse(boolean exists, boolean active) {
}

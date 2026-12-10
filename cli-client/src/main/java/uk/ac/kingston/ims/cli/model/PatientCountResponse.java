/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : PatientCountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Body of GET /api/patients/count.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

/**
 * Number of active patients.
 *
 * @param activePatients active patient count
 */
public record PatientCountResponse(long activePatients) {
}

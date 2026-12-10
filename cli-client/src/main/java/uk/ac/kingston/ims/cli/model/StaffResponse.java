/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : StaffResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Staff member as returned by GET /api/staff.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

/**
 * Medical staff record shown in the staff list (other JSON fields are ignored).
 *
 * @param id                 staff ID
 * @param staffType          DOCTOR or RADIOLOGIST
 * @param fullName           full name
 * @param registrationNumber professional registration number
 * @param department         department, may be {@code null}
 * @param canConfirmReports  whether this staff type may confirm reports
 * @param status             ACTIVE or INACTIVE
 */
public record StaffResponse(Long id, String staffType, String fullName, String registrationNumber,
                            String department, boolean canConfirmReports, String status) {
}

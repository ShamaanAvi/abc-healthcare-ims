/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : PatientResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Patient as returned by GET /api/patients and POST /api/patients.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR1, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.time.LocalDate;

/**
 * Patient record shown in the CLI lists (other JSON fields are ignored).
 *
 * @param id          numeric patient ID (100000 and up)
 * @param fullName    full name
 * @param dateOfBirth date of birth
 * @param email       email address
 * @param status      ACTIVE or INACTIVE
 */
public record PatientResponse(Long id, String fullName, LocalDate dateOfBirth, String email, String status) {
}

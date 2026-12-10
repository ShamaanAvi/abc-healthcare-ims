/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : PatientSummary.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Patient header inside a history response.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.time.LocalDate;

/**
 * Short patient details shown above a history.
 *
 * @param id          patient ID
 * @param fullName    full name
 * @param dateOfBirth date of birth
 * @param status      ACTIVE or INACTIVE
 */
public record PatientSummary(Long id, String fullName, LocalDate dateOfBirth, String status) {
}

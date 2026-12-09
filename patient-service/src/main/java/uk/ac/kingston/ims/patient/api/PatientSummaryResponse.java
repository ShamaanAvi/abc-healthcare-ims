/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientSummaryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The patient part of the history: identity only, no address,
 *               contact details or conditions.
 *  Design ref : CWK1 Fig. 6, TRD 7.4.1
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import java.time.LocalDate;

/**
 * @param id          patient ID
 * @param fullName    full name
 * @param dateOfBirth date of birth
 * @param status      ACTIVE or INACTIVE
 */
public record PatientSummaryResponse(Long id, String fullName, LocalDate dateOfBirth, String status) {

    /** Hides personal details if the record is ever printed or logged. */
    @Override
    public String toString() {
        return "PatientSummaryResponse[id=" + id + ", details=***]";
    }
}

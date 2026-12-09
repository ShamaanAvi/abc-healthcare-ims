/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Patient record as returned by the patient API.
 *  Design ref : CWK1 Fig. 3 (Patient), TRD 7.4
 *  Traces to  : FR1, FR4, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * @param id          patient ID (&gt;= 100000)
 * @param fullName    full name
 * @param address     postal address
 * @param dateOfBirth date of birth
 * @param email       e-mail address
 * @param phone       phone number
 * @param nhsNumber   NHS number
 * @param conditions  recorded conditions
 * @param status      ACTIVE or INACTIVE
 * @param createdAt   when the record was created
 */
public record PatientResponse(Long id, String fullName, AddressResponse address, LocalDate dateOfBirth,
                              String email, String phone, String nhsNumber, List<String> conditions,
                              String status, Instant createdAt) {

    /** Hides personal details if the record is ever printed or logged. */
    @Override
    public String toString() {
        return "PatientResponse[id=" + id + ", details=***]";
    }
}

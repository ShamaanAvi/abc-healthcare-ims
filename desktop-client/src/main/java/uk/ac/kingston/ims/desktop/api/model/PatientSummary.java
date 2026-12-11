/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : PatientSummary.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Patient fields the desktop client shows (search rows and the
 *               history header). Other fields in the response are ignored.
 *  Design ref : CWK1 Fig. 3 (Patient), TRD 7.4
 *  Traces to  : FR12, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

import java.time.LocalDate;

/**
 * Patient as listed by search and shown above a history.
 *
 * @param id          numeric patient ID (100000 and up)
 * @param fullName    full name
 * @param dateOfBirth date of birth
 * @param status      ACTIVE or INACTIVE
 */
public record PatientSummary(Long id, String fullName, LocalDate dateOfBirth, String status) {
}

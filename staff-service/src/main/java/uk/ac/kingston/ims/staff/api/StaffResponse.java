/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Staff member as returned by the staff API, including the
 *               polymorphic canConfirmReports flag.
 *  Design ref : CWK1 Fig. 3, TRD 7.5
 *  Traces to  : FR3, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

import java.time.Instant;
import java.time.LocalDate;

/**
 * @param id                 staff ID (&gt;= 500000)
 * @param staffType          DOCTOR or RADIOLOGIST
 * @param fullName           full name
 * @param address            postal address, may be null
 * @param dateOfBirth        date of birth, may be null
 * @param email              work e-mail
 * @param phone              phone
 * @param registrationNumber registration number
 * @param department         department
 * @param specialisation     specialty or sub-specialty
 * @param canConfirmReports  {@code true} for doctors
 * @param status             ACTIVE or INACTIVE
 * @param createdAt          when the record was created
 */
public record StaffResponse(Long id, String staffType, String fullName, AddressResponse address,
                            LocalDate dateOfBirth, String email, String phone, String registrationNumber,
                            String department, String specialisation, boolean canConfirmReports, String status,
                            Instant createdAt) {
}

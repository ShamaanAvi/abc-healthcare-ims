/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : UpdatePatientRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of PUT /api/patients/{id}: every editable field (not
 *               the ID, status or login).
 *  Design ref : TRD 7.4
 *  Traces to  : FR2
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * @param fullName    full name
 * @param address     postal address
 * @param dateOfBirth date of birth (in the past)
 * @param email       e-mail address
 * @param phone       phone number
 * @param nhsNumber   optional 10-digit NHS number
 * @param conditions  full replacement list of conditions
 */
public record UpdatePatientRequest(
        @NotBlank(message = "fullName is required") @Size(max = 100) String fullName,
        @NotNull(message = "address is required") @Valid AddressRequest address,
        @NotNull(message = "dateOfBirth is required") @Past(message = "dateOfBirth must be in the past")
        LocalDate dateOfBirth,
        @NotBlank(message = "email is required") @Email(message = "email must be a valid address") @Size(max = 120)
        String email,
        @Pattern(regexp = "^[0-9+ ()-]{6,30}$", message = "phone may contain digits, spaces, +, - and brackets")
        String phone,
        @Pattern(regexp = "^\\d{10}$", message = "nhsNumber must be 10 digits") String nhsNumber,
        @Size(max = 20, message = "at most 20 conditions") List<@NotBlank @Size(max = 100) String> conditions) {

    /** Hides personal details if the record is ever printed. */
    @Override
    public String toString() {
        return "UpdatePatientRequest[details=***]";
    }
}

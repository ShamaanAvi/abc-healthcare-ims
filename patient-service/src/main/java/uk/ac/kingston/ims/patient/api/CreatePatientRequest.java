/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : CreatePatientRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of POST /api/patients: personal details, conditions and
 *               the login (username/password) to create in auth-service.
 *  Design ref : TRD 7.4, CWK1 Table 12
 *  Traces to  : FR1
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
 * @param conditions  medical conditions (up to 20)
 * @param username    login name for the patient
 * @param password    initial password (8 to 72 characters)
 */
public record CreatePatientRequest(
        @NotBlank(message = "fullName is required") @Size(max = 100) String fullName,
        @NotNull(message = "address is required") @Valid AddressRequest address,
        @NotNull(message = "dateOfBirth is required") @Past(message = "dateOfBirth must be in the past")
        LocalDate dateOfBirth,
        @NotBlank(message = "email is required") @Email(message = "email must be a valid address") @Size(max = 120)
        String email,
        @Pattern(regexp = "^[0-9+ ()-]{6,30}$", message = "phone may contain digits, spaces, +, - and brackets")
        String phone,
        @Pattern(regexp = "^\\d{10}$", message = "nhsNumber must be 10 digits") String nhsNumber,
        @Size(max = 20, message = "at most 20 conditions") List<@NotBlank @Size(max = 100) String> conditions,
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 50, message = "username must be 3 to 50 characters")
        @Pattern(regexp = "[A-Za-z0-9._-]+", message = "username may contain letters, digits, '.', '_' and '-' only")
        String username,
        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be 8 to 72 characters")
        String password) {

    /** Hides the password (and personal details) if the record is ever printed. */
    @Override
    public String toString() {
        return "CreatePatientRequest[username=" + username + ", details=***]";
    }
}

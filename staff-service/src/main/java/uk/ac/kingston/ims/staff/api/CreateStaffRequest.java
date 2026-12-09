/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : CreateStaffRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Validated body of POST /api/staff: staff type, personal and
 *               professional details, and the login to create.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import uk.ac.kingston.ims.staff.domain.StaffType;

import java.time.LocalDate;

/**
 * @param staffType          DOCTOR or RADIOLOGIST
 * @param fullName           full name
 * @param address            postal address, optional
 * @param dateOfBirth        date of birth, optional
 * @param email              work e-mail
 * @param phone              phone, optional
 * @param registrationNumber professional registration number, unique
 * @param department         department, optional
 * @param specialisation     specialty (doctor) or sub-specialty (radiologist)
 * @param username           login name
 * @param password           initial password
 */
public record CreateStaffRequest(
        @NotNull(message = "staffType is required (DOCTOR or RADIOLOGIST)") StaffType staffType,
        @NotBlank(message = "fullName is required") @Size(max = 100) String fullName,
        @Valid AddressRequest address,
        @Past(message = "dateOfBirth must be in the past") LocalDate dateOfBirth,
        @NotBlank(message = "email is required") @Email(message = "email must be a valid address") @Size(max = 120)
        String email,
        @Pattern(regexp = "^[0-9+ ()-]{6,30}$", message = "phone may contain digits, spaces, +, - and brackets")
        String phone,
        @NotBlank(message = "registrationNumber is required") @Size(max = 20) String registrationNumber,
        @Size(max = 60) String department,
        @Size(max = 60) String specialisation,
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 50, message = "username must be 3 to 50 characters")
        @Pattern(regexp = "[A-Za-z0-9._-]+", message = "username may contain letters, digits, '.', '_' and '-' only")
        String username,
        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be 8 to 72 characters")
        String password) {

    /** Hides the password if the record is ever printed. */
    @Override
    public String toString() {
        return "CreateStaffRequest[staffType=" + staffType + ", username=" + username + ", details=***]";
    }
}

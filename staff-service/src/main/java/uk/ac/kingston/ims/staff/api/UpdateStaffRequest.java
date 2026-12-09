/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : UpdateStaffRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Validated body of PUT /api/staff/{id}. Type, registration
 *               number and status cannot be changed here.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * @param fullName       full name
 * @param address        postal address, optional
 * @param dateOfBirth    date of birth, optional
 * @param email          work e-mail
 * @param phone          phone, optional
 * @param department     department, optional
 * @param specialisation specialty or sub-specialty
 */
public record UpdateStaffRequest(
        @NotBlank(message = "fullName is required") @Size(max = 100) String fullName,
        @Valid AddressRequest address,
        @Past(message = "dateOfBirth must be in the past") LocalDate dateOfBirth,
        @NotBlank(message = "email is required") @Email(message = "email must be a valid address") @Size(max = 120)
        String email,
        @Pattern(regexp = "^[0-9+ ()-]{6,30}$", message = "phone may contain digits, spaces, +, - and brackets")
        String phone,
        @Size(max = 60) String department,
        @Size(max = 60) String specialisation) {
}

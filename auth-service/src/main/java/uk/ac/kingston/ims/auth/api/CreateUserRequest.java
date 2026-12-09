/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : CreateUserRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of POST /internal/users, sent by patient-service and
 *               staff-service when they register a person.
 *  Design ref : TRD 7.3
 *  Traces to  : FR1, FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import uk.ac.kingston.ims.auth.domain.Role;

/**
 * @param username unique login name: 3 to 50 letters, digits, dots, dashes or underscores
 * @param password raw password, 8 to 72 characters (BCrypt uses at most 72 bytes)
 * @param role     account role
 * @param personId patient or staff ID; omit for ADMIN
 */
public record CreateUserRequest(
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 50, message = "username must be 3 to 50 characters")
        @Pattern(regexp = "[A-Za-z0-9._-]+", message = "username may contain letters, digits, '.', '_' and '-' only")
        String username,

        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be 8 to 72 characters")
        String password,

        @NotNull(message = "role is required")
        Role role,

        @Positive(message = "personId must be positive")
        Long personId) {

    /** Hides the password if the record is ever printed. */
    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username + ", password=***, role=" + role
                + ", personId=" + personId + "]";
    }
}

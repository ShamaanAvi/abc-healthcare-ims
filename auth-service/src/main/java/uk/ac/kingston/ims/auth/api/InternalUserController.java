/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : InternalUserController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Service-to-service API used by patient-service and
 *               staff-service (through AuthClient, with the admin's JWT
 *               relayed) to create and disable logins. Not routed by the
 *               gateway; still requires the ADMIN role.
 *  Design ref : TRD 6 (internal endpoints) and 7.3
 *  Traces to  : FR1, FR2, FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uk.ac.kingston.ims.auth.service.AuthService;

/** {@code /internal/users}: login management for other services. */
@RestController
@RequestMapping("/internal/users")
@PreAuthorize("hasRole(T(uk.ac.kingston.ims.common.security.Roles).ADMIN)")
public class InternalUserController {

    private final AuthService authService;

    /**
     * @param authService auth business logic
     */
    public InternalUserController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Creates a login for a patient, staff member or admin.
     *
     * @param request username, password, role and personId
     * @return the new account (201); 409 if the username or person already has one
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a login (ADMIN, internal)")
    public UserAccountResponse create(@Valid @RequestBody CreateUserRequest request) {
        return UserAccountMapper.toResponse(authService.createUser(
                request.username(), request.password(), request.role(), request.personId()));
    }

    /**
     * Disables the login of a deleted patient or staff member.
     *
     * @param personId patient or staff ID
     */
    @PutMapping("/person/{personId}/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Disable a person's login (ADMIN, internal)")
    public void disable(@PathVariable long personId) {
        authService.disableByPersonId(personId);
    }
}

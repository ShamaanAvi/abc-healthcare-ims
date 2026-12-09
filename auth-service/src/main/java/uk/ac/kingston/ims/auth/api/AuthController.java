/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : AuthController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Public auth API reached through the gateway: log in (no
 *               token needed) and read the current user's account.
 *  Design ref : CWK1 Fig. 2 (IAuthAPI), Table 12, TRD 7.3
 *  Traces to  : FR4, FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.ac.kingston.ims.auth.service.AuthService;
import uk.ac.kingston.ims.common.security.CurrentUser;

/** {@code /api/auth}: login and current user. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    /**
     * @param authService auth business logic
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Exchanges username and password for a JWT. Public endpoint.
     *
     * @param request credentials
     * @return token and identity (200), or 401 ApiError
     */
    @PostMapping("/login")
    @Operation(summary = "Log in and receive a JWT (valid 60 minutes)")
    @SecurityRequirements // no token needed
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return UserAccountMapper.toLoginResponse(authService.login(request.username(), request.password()));
    }

    /**
     * Returns the account of the caller identified by the bearer token.
     *
     * @return the current user's account
     */
    @GetMapping("/me")
    @Operation(summary = "Current user's account")
    public UserAccountResponse me() {
        return UserAccountMapper.toResponse(authService.getAccount(CurrentUser.get().userId()));
    }
}

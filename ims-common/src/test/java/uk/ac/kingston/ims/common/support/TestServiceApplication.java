/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : TestServiceApplication.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Minimal Spring Boot "service" used to prove that adding the
 *               ims-common dependency alone gives JWT security, method
 *               security, the ownership guard and ApiError handling.
 *  Design ref : TRD Section 5 (auto-configuration)
 *  Traces to  : S-4, FR4, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.support;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;

/** Test-only application; never packaged. */
@SpringBootApplication
public class TestServiceApplication {

    /** Body for the validation test. */
    public record ThingRequest(@NotBlank(message = "name is required") String name) {
    }

    /** Endpoints that exercise each shared behaviour. */
    @RestController
    static class TestController {

        private final PatientAccessGuard patientAccessGuard;

        TestController(PatientAccessGuard patientAccessGuard) {
            this.patientAccessGuard = patientAccessGuard;
        }

        @GetMapping("/public/ping")
        String ping() {
            return "pong";
        }

        @GetMapping("/api/me")
        AuthenticatedUser me() {
            return CurrentUser.get();
        }

        @GetMapping("/api/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        String adminOnly() {
            return "secret";
        }

        @GetMapping("/api/things/{id}")
        String thing(@PathVariable long id) {
            throw new NotFoundException("Thing " + id + " not found");
        }

        @PostMapping("/api/things")
        String create(@Valid @RequestBody ThingRequest request) {
            return "created";
        }

        @GetMapping("/api/patients/{patientId}/data")
        String patientData(@PathVariable long patientId) {
            patientAccessGuard.checkAccess(patientId, "PATIENT", Long.toString(patientId));
            return "data";
        }

        @GetMapping("/api/boom")
        String boom() {
            throw new IllegalStateException("internal detail that must not leak");
        }
    }
}

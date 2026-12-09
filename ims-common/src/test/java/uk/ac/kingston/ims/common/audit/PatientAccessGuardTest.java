/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : PatientAccessGuardTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for PatientAccessGuard: own data allowed, other
 *               patient's data refused with 403 and a DENIED audit event.
 *  Design ref : TRD Section 6
 *  Traces to  : FR4, FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.Roles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

class PatientAccessGuardTest {

    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);
    private final PatientAccessGuard guard = new PatientAccessGuard(auditPublisher, "patient-service");

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void patientReadingOwnRecord_isAllowedAndNotAudited() {
        loginAs(new AuthenticatedUser(4L, "paul.patient", Roles.PATIENT, 100000L));

        AuthenticatedUser caller = guard.checkAccess(100000L, "PATIENT", "100000");

        assertThat(caller.personId()).isEqualTo(100000L);
        verify(auditPublisher, never()).publish(any());
    }

    @Test
    void patientReadingOtherPatient_isDeniedAndAudited() {
        loginAs(new AuthenticatedUser(4L, "paul.patient", Roles.PATIENT, 100000L));

        assertThatThrownBy(() -> guard.checkAccess(100001L, "PATIENT", "100001"))
                .isInstanceOf(ForbiddenException.class);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(captor.capture());
        AuditEvent denied = captor.getValue();
        assertThat(denied.action()).isEqualTo("DENIED");
        assertThat(denied.outcome()).isEqualTo(AuditEvent.OUTCOME_DENIED);
        assertThat(denied.patientId()).isEqualTo(100001L);
        assertThat(denied.actorId()).isEqualTo(4L);
        assertThat(denied.sourceService()).isEqualTo("patient-service");
    }

    @Test
    void doctorReadingAnyPatient_isAllowed() {
        loginAs(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));

        guard.checkAccess(100002L, "PATIENT", "100002");

        verify(auditPublisher, never()).publish(any());
    }

    private static void loginAs(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user, "token", List.of()));
    }
}

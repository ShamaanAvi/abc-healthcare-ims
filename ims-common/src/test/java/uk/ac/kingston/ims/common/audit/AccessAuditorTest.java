/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AccessAuditorTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Unit tests for AccessAuditor: refusals become DENIED events
 *               attributed to the caller; a list read becomes one READ per
 *               distinct patient; long resource IDs are cut to the stored
 *               length.
 *  Design ref : TRD Section 7.10, Remediation R05
 *  Traces to  : FR4, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.Roles;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AccessAuditorTest {

    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);
    private final AccessAuditor auditor = new AccessAuditor(auditPublisher, "diagnosis-service");

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void denied_isAttributedToTheCaller() {
        loginAs(new AuthenticatedUser(5L, "rita.radiologist", Roles.RADIOLOGIST, 600001L));

        auditor.denied("REPORT", "42", 100001L);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(captor.capture());
        AuditEvent denied = captor.getValue();
        assertThat(denied.action()).isEqualTo("DENIED");
        assertThat(denied.outcome()).isEqualTo(AuditEvent.OUTCOME_DENIED);
        assertThat(denied.actorId()).isEqualTo(5L);
        assertThat(denied.actorRole()).isEqualTo(Roles.RADIOLOGIST);
        assertThat(denied.resourceId()).isEqualTo("42");
        assertThat(denied.patientId()).isEqualTo(100001L);
        assertThat(denied.sourceService()).isEqualTo("diagnosis-service");
    }

    @Test
    void denied_cutsLongResourceIdToTheStoredLength() {
        loginAs(new AuthenticatedUser(4L, "paul.patient", Roles.PATIENT, 100000L));

        auditor.denied(AccessAuditor.ENDPOINT_RESOURCE_TYPE, "GET /api/" + "x".repeat(100), null);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(captor.capture());
        assertThat(captor.getValue().resourceId()).hasSize(AccessAuditor.MAX_RESOURCE_ID_LENGTH);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listRead_publishesOneReadPerDistinctPatient() {
        loginAs(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));

        auditor.listRead("REPORT", "pending", Arrays.asList(100001L, 100002L, 100001L, null));

        ArgumentCaptor<List<AuditEvent>> captor = ArgumentCaptor.forClass(List.class);
        verify(auditPublisher).publishAll(captor.capture());
        List<AuditEvent> events = captor.getValue();
        assertThat(events).extracting(AuditEvent::patientId).containsExactly(100001L, 100002L);
        assertThat(events).allSatisfy(event -> {
            assertThat(event.action()).isEqualTo("READ");
            assertThat(event.outcome()).isEqualTo(AuditEvent.OUTCOME_SUCCESS);
            assertThat(event.actorId()).isEqualTo(2L);
            assertThat(event.resourceId()).isEqualTo("pending");
        });
    }

    @Test
    void listRead_ofAnEmptyResult_publishesNothing() {
        loginAs(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));

        auditor.listRead("IMAGE", "list", List.of());

        verify(auditPublisher, never()).publishAll(anyList());
    }

    private static void loginAs(AuthenticatedUser user) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user, "token", List.of()));
    }
}

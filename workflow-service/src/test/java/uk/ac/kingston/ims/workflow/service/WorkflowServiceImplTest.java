/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service (tests)
 *  File       : WorkflowServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the workflow rules with mocks: event to task
 *               mapping, idempotency, TaskRecordedEvent contents,
 *               consultation checks and patient ownership.
 *  Design ref : TRD 7.7, TRD 15
 *  Traces to  : FR4, FR7, FR12, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.transaction.support.TransactionOperations;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.workflow.client.PatientClient;
import uk.ac.kingston.ims.workflow.client.PatientExistsResponse;
import uk.ac.kingston.ims.workflow.domain.TaskType;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;
import uk.ac.kingston.ims.workflow.messaging.TaskEventPublisher;
import uk.ac.kingston.ims.workflow.repository.WorkflowTaskRepository;
import uk.ac.kingston.ims.workflow.support.TestTokens;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkflowServiceImplTest {

    private static final UUID IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000102");

    private final WorkflowTaskRepository repository = mock(WorkflowTaskRepository.class);
    private final TaskEventPublisher eventPublisher = mock(TaskEventPublisher.class);
    private final PatientClient patientClient = mock(PatientClient.class);
    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);
    private final AtomicLong nextId = new AtomicLong(1);

    private WorkflowServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WorkflowServiceImpl(repository, eventPublisher, patientClient,
                new PatientAccessGuard(auditPublisher, "workflow-service"), auditPublisher,
                TransactionOperations.withoutTransaction());
        when(repository.findBySourceEventId(any())).thenReturn(Optional.empty());
        when(repository.save(any(WorkflowTask.class))).thenAnswer(invocation -> {
            WorkflowTask task = invocation.getArgument(0);
            ReflectionTestUtils.setField(task, "id", nextId.getAndIncrement()); // what the IDENTITY column does
            return task;
        });
    }

    @AfterEach
    void tearDown() {
        TestTokens.signOut();
    }

    @Test
    void imageUploadedEventBecomesUploadTaskAndIsAnnounced() {
        ImageUploadedEvent event = ImageUploadedEvent.create(IMAGE_ID, 100000L, "CT", "LUNG_CANCER", 500001L);

        WorkflowTask task = service.recordImageUpload(event);

        assertThat(task.getTaskType()).isEqualTo(TaskType.IMAGE_UPLOAD);
        assertThat(task.getPatientId()).isEqualTo(100000L);
        assertThat(task.getImageId()).isEqualTo(IMAGE_ID);
        assertThat(task.getModality()).isEqualTo("CT");
        assertThat(task.getPerformedBy()).isEqualTo(500001L);
        assertThat(task.getTimestamp()).isEqualTo(event.occurredAt());
        assertThat(task.getSourceEventId()).isEqualTo(event.eventId());

        ArgumentCaptor<TaskRecordedEvent> published = ArgumentCaptor.forClass(TaskRecordedEvent.class);
        verify(eventPublisher).publishTaskRecorded(published.capture());
        assertThat(published.getValue().taskId()).isEqualTo(task.getId());
        assertThat(published.getValue().taskType()).isEqualTo("IMAGE_UPLOAD");
        assertThat(published.getValue().modality()).isEqualTo("CT");
        assertThat(published.getValue().patientId()).isEqualTo(100000L);
    }

    @Test
    void reportEventsBecomeReviewAndConfirmationTasks() {
        WorkflowTask review = service.recordImageReview(
                ReportDraftedEvent.create(7L, IMAGE_ID, 100000L, "CT", 500001L));
        WorkflowTask confirmation = service.recordReportConfirmation(
                ReportConfirmedEvent.create(7L, IMAGE_ID, 100000L, "CT", 500000L));

        assertThat(review.getTaskType()).isEqualTo(TaskType.IMAGE_REVIEW);
        assertThat(review.getReportId()).isEqualTo(7L);
        assertThat(review.getPerformedBy()).isEqualTo(500001L);
        assertThat(confirmation.getTaskType()).isEqualTo(TaskType.REPORT_CONFIRMATION);
        assertThat(confirmation.getPerformedBy()).isEqualTo(500000L);
    }

    @Test
    void redeliveredEventCreatesNoSecondTaskButIsAnnouncedAgain() {
        ImageUploadedEvent event = ImageUploadedEvent.create(IMAGE_ID, 100000L, "CT", "LUNG_CANCER", 500001L);
        WorkflowTask existing = WorkflowTask.fromEvent(event.eventId(), 100000L, IMAGE_ID, null,
                TaskType.IMAGE_UPLOAD, "CT", 500001L, event.occurredAt());
        ReflectionTestUtils.setField(existing, "id", 42L);
        when(repository.findBySourceEventId(event.eventId())).thenReturn(Optional.of(existing));

        WorkflowTask task = service.recordImageUpload(event);

        assertThat(task).isSameAs(existing);
        verify(repository, never()).save(any());
        ArgumentCaptor<TaskRecordedEvent> published = ArgumentCaptor.forClass(TaskRecordedEvent.class);
        verify(eventPublisher).publishTaskRecorded(published.capture());
        assertThat(published.getValue().taskId()).isEqualTo(42L); // same taskId: billing ignores it
    }

    @Test
    void doctorRecordsConsultationForActivePatient() {
        TestTokens.signIn(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));
        when(patientClient.exists(100000L)).thenReturn(new PatientExistsResponse(true, true));

        WorkflowTask task = service.recordConsultation(100000L, "  Follow-up  ");

        assertThat(task.getTaskType()).isEqualTo(TaskType.CONSULTATION);
        assertThat(task.getPerformedBy()).isEqualTo(500000L);
        assertThat(task.getModality()).isNull();
        assertThat(task.getNotes()).isEqualTo("Follow-up");
        verify(eventPublisher).publishTaskRecorded(any());
    }

    @Test
    void consultationForInactivePatientIsNotFound() {
        TestTokens.signIn(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));
        when(patientClient.exists(100009L)).thenReturn(new PatientExistsResponse(true, false));

        assertThatThrownBy(() -> service.recordConsultation(100009L, null)).isInstanceOf(NotFoundException.class);
        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishTaskRecorded(any());
    }

    @Test
    void consultationWhenPatientServiceIsDownIsBadGateway() {
        TestTokens.signIn(new AuthenticatedUser(1L, "admin", Roles.ADMIN, null));
        when(patientClient.exists(100000L)).thenThrow(new ResourceAccessException("timeout"));

        assertThatThrownBy(() -> service.recordConsultation(100000L, null))
                .isInstanceOf(DownstreamServiceException.class);
    }

    @Test
    void patientListsOwnTasksWithoutPatientId() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));
        when(repository.findByPatientIdOrderByTimestampAsc(100000L)).thenReturn(List.of());

        service.listTasks(null, true);

        verify(repository).findByPatientIdOrderByTimestampAsc(100000L);
    }

    @Test
    void patientCannotListAnotherPatientsTasksAndIsAudited() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));

        assertThatThrownBy(() -> service.listTasks(100001L, false)).isInstanceOf(ForbiddenException.class);

        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("DENIED");
        assertThat(audit.getValue().patientId()).isEqualTo(100001L);
        verify(repository, never()).findByPatientIdOrderByTimestampDesc(any());
    }

    @Test
    void staffMustNamePatient() {
        TestTokens.signIn(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));

        assertThatThrownBy(() -> service.listTasks(null, false)).isInstanceOf(ValidationException.class);
    }
}

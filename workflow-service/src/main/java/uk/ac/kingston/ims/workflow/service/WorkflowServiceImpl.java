/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Turns imaging and diagnosis events into workflow tasks, once
 *               per event (sourceEventId), records consultations and lists a
 *               patient's timeline. Announces every task with
 *               TaskRecordedEvent through the transactional outbox, in the
 *               same transaction as the task (ADR-P4).
 *  Design ref : CWK1 Fig. 4 and 5, TRD 7.7, TRD 9
 *  Traces to  : FR4, FR7, FR12, FR13, FR15, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.client.RestClientException;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.workflow.client.PatientClient;
import uk.ac.kingston.ims.workflow.client.PatientExistsResponse;
import uk.ac.kingston.ims.workflow.domain.TaskType;
import uk.ac.kingston.ims.workflow.domain.WorkflowTask;
import uk.ac.kingston.ims.workflow.messaging.TaskEventPublisher;
import uk.ac.kingston.ims.workflow.repository.WorkflowTaskRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Implementation of {@link WorkflowService}. */
@Service
public class WorkflowServiceImpl implements WorkflowService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "workflow-service";
    /** {@code resourceType} used in audit events. */
    public static final String RESOURCE_TYPE = "TASK";
    /** {@code resourceId} recorded when a patient's task list is read. */
    static final String LIST_RESOURCE_ID = "list";

    private static final Logger log = LoggerFactory.getLogger(WorkflowServiceImpl.class);

    private final WorkflowTaskRepository taskRepository;
    private final TaskEventPublisher eventPublisher;
    private final PatientClient patientClient;
    private final PatientAccessGuard patientAccessGuard;
    private final AuditPublisher auditPublisher;
    private final TransactionOperations transactions;

    /**
     * @param taskRepository     task persistence
     * @param eventPublisher     outbound event port
     * @param patientClient      HTTP client to patient-service
     * @param patientAccessGuard ownership rule with DENIED auditing
     * @param auditPublisher     audit event publisher
     * @param transactions       runs a consultation's save and outbox writes as one transaction
     */
    public WorkflowServiceImpl(WorkflowTaskRepository taskRepository, TaskEventPublisher eventPublisher,
                               PatientClient patientClient, PatientAccessGuard patientAccessGuard,
                               AuditPublisher auditPublisher, TransactionOperations transactions) {
        this.taskRepository = taskRepository;
        this.eventPublisher = eventPublisher;
        this.patientClient = patientClient;
        this.patientAccessGuard = patientAccessGuard;
        this.auditPublisher = auditPublisher;
        this.transactions = transactions;
    }

    @Override
    @Transactional
    public WorkflowTask recordImageUpload(ImageUploadedEvent event) {
        return recordFromEvent(event.eventId(), () -> WorkflowTask.fromEvent(event.eventId(), event.patientId(),
                event.imageId(), null, TaskType.IMAGE_UPLOAD, event.modality(), event.uploadedBy(),
                event.occurredAt()));
    }

    @Override
    @Transactional
    public WorkflowTask recordImageReview(ReportDraftedEvent event) {
        return recordFromEvent(event.eventId(), () -> WorkflowTask.fromEvent(event.eventId(), event.patientId(),
                event.imageId(), event.reportId(), TaskType.IMAGE_REVIEW, event.modality(), event.radiologistId(),
                event.occurredAt()));
    }

    @Override
    @Transactional
    public WorkflowTask recordReportConfirmation(ReportConfirmedEvent event) {
        return recordFromEvent(event.eventId(), () -> WorkflowTask.fromEvent(event.eventId(), event.patientId(),
                event.imageId(), event.reportId(), TaskType.REPORT_CONFIRMATION, event.modality(), event.doctorId(),
                event.occurredAt()));
    }

    /**
     * The patient check is an HTTP call and stays outside the transaction; the
     * task, its TaskRecordedEvent and the audit record then commit together
     * through the outbox (ADR-P4).
     */
    @Override
    public WorkflowTask recordConsultation(long patientId, String notes) {
        AuthenticatedUser caller = CurrentUser.get();
        requireActivePatient(patientId);
        long performedBy = caller.personId() != null ? caller.personId() : caller.userId(); // staff ID; admin: user ID
        WorkflowTask task = transactions.execute(status -> {
            WorkflowTask saved = taskRepository.save(
                    WorkflowTask.consultation(patientId, performedBy, trimToNull(notes), Instant.now())); // Traces: FR16
            announce(saved);
            audit(AuditAction.CREATE, saved.getId().toString(), patientId);
            return saved;
        });
        log.info("Consultation recorded taskId={} patientId={} performedBy={}", task.getId(), patientId, performedBy);
        return task;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkflowTask> listTasks(Long patientId, boolean oldestFirst) {
        AuthenticatedUser caller = CurrentUser.get();
        Long effectivePatientId = patientId;
        if (effectivePatientId == null) {
            if (!caller.isPatient()) {
                throw new ValidationException("patientId is required");
            }
            effectivePatientId = caller.personId(); // a patient only ever lists their own tasks
        }
        patientAccessGuard.checkAccess(effectivePatientId, RESOURCE_TYPE, LIST_RESOURCE_ID); // Traces: FR4
        List<WorkflowTask> tasks = oldestFirst
                ? taskRepository.findByPatientIdOrderByTimestampAsc(effectivePatientId)
                : taskRepository.findByPatientIdOrderByTimestampDesc(effectivePatientId); // Traces: FR12
        audit(AuditAction.READ, LIST_RESOURCE_ID, effectivePatientId); // Traces: FR15
        return tasks;
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowTask getTask(long taskId) {
        WorkflowTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new NotFoundException("Task " + taskId + " not found"));
        audit(AuditAction.READ, String.valueOf(taskId), task.getPatientId());
        return task;
    }

    /**
     * Idempotent consumer: a redelivered event finds its existing task and
     * creates nothing. The task is announced again; billing ignores a taskId
     * it has already charged. Kept with the outbox: it costs one duplicate
     * message and still covers tasks recorded before the outbox existed.
     */
    private WorkflowTask recordFromEvent(UUID sourceEventId, TaskFactory taskFactory) {
        Optional<WorkflowTask> existing = taskRepository.findBySourceEventId(sourceEventId);
        if (existing.isPresent()) {
            WorkflowTask task = existing.get();
            log.info("Duplicate event ignored eventId={} taskId={}", sourceEventId, task.getId());
            announce(task);
            return task;
        }
        WorkflowTask task = taskRepository.save(taskFactory.create()); // Traces: FR7
        log.info("Task recorded taskId={} patientId={} taskType={} eventId={}", task.getId(), task.getPatientId(),
                task.getTaskType(), sourceEventId);
        announce(task);
        return task;
    }

    /** Stores TaskRecordedEvent in the outbox; it is sent once the task's transaction commits (ADR-P4). */
    private void announce(WorkflowTask task) {
        TaskRecordedEvent event = TaskRecordedEvent.create(task.getId(), task.getPatientId(), task.getImageId(),
                task.getTaskType().name(), task.getModality(), task.getPerformedBy()); // Traces: FR10 (feeds billing)
        eventPublisher.publishTaskRecorded(event);
    }

    private void requireActivePatient(long patientId) {
        PatientExistsResponse patient;
        try {
            patient = patientClient.exists(patientId);
        } catch (RestClientException clientFailure) {
            throw new DownstreamServiceException("patient-service could not check the patient; please retry",
                    clientFailure);
        }
        if (patient == null || !patient.active()) {
            throw new NotFoundException("Patient " + patientId + " not found or not active");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void audit(AuditAction action, String resourceId, Long patientId) {
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        auditPublisher.publish(AuditEvent.create(caller == null ? null : caller.userId(),
                caller == null ? null : caller.role(), action, RESOURCE_TYPE, resourceId, patientId, SERVICE_NAME,
                AuditEvent.OUTCOME_SUCCESS));
    }

    /** Builds the task for one event; only called when the event is new. */
    @FunctionalInterface
    private interface TaskFactory {
        WorkflowTask create();
    }
}

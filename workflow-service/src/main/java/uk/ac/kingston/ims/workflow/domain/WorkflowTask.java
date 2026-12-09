/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowTask.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : One step in a patient's care (upload, review, confirmation,
 *               consultation). Immutable once recorded. sourceEventId makes
 *               event handling idempotent: a redelivered event finds its task.
 *  Design ref : CWK1 Fig. 3 (WorkflowTask), TRD 7.7
 *  Traces to  : FR7, FR8, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** JPA entity for table {@code workflow_task}. */
@Entity
@Table(name = "workflow_task", indexes = @Index(name = "idx_workflow_task_patient_time",
        columnList = "patient_id, task_timestamp"))
public class WorkflowTask {

    /** Upper bound on free-text notes. */
    public static final int MAX_NOTES_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "report_id")
    private Long reportId;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 30)
    private TaskType taskType;

    /** Modality name (MRI, CT, XRAY); null for consultations. */
    @Column(length = 10)
    private String modality;

    @Column(name = "performed_by", nullable = false)
    private Long performedBy;

    /** "timestamp" is a reserved word in SQL, hence the column name. */
    @Column(name = "task_timestamp", nullable = false)
    private Instant timestamp;

    @Column(length = MAX_NOTES_LENGTH)
    private String notes;

    /** ID of the event that created this task; null for manual tasks. Unique: idempotency. */
    @Column(name = "source_event_id", unique = true)
    private UUID sourceEventId;

    /** Required by JPA. */
    protected WorkflowTask() {
    }

    private WorkflowTask(long patientId, UUID imageId, Long reportId, TaskType taskType, String modality,
                         long performedBy, Instant timestamp, String notes, UUID sourceEventId) {
        this.patientId = patientId;
        this.imageId = imageId;
        this.reportId = reportId;
        this.taskType = Objects.requireNonNull(taskType, "taskType");
        this.modality = modality;
        this.performedBy = performedBy;
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp");
        this.notes = notes;
        this.sourceEventId = sourceEventId;
    }

    /**
     * A task recorded because another service published an event.
     *
     * @param sourceEventId ID of that event (idempotency key)
     * @param patientId     patient ID
     * @param imageId       image involved
     * @param reportId      report involved, or null
     * @param taskType      IMAGE_UPLOAD, IMAGE_REVIEW or REPORT_CONFIRMATION
     * @param modality      modality name
     * @param performedBy   staff ID
     * @param timestamp     when it happened (the event time)
     * @return the new, unsaved task
     */
    public static WorkflowTask fromEvent(UUID sourceEventId, long patientId, UUID imageId, Long reportId,
                                         TaskType taskType, String modality, long performedBy, Instant timestamp) {
        return new WorkflowTask(patientId, imageId, reportId, taskType, modality, performedBy, timestamp, null,
                Objects.requireNonNull(sourceEventId, "sourceEventId"));
    }

    /**
     * A consultation recorded by a doctor or admin (FR16).
     *
     * @param patientId   patient ID
     * @param performedBy staff ID (or admin user ID)
     * @param notes       optional notes (clinical text: never logged)
     * @param timestamp   when it happened
     * @return the new, unsaved task
     */
    public static WorkflowTask consultation(long patientId, long performedBy, String notes, Instant timestamp) {
        return new WorkflowTask(patientId, null, null, TaskType.CONSULTATION, null, performedBy, timestamp, notes,
                null);
    }

    /** @return task ID */
    public Long getId() {
        return id;
    }

    /** @return patient ID */
    public Long getPatientId() {
        return patientId;
    }

    /** @return image ID, may be null */
    public UUID getImageId() {
        return imageId;
    }

    /** @return report ID, may be null */
    public Long getReportId() {
        return reportId;
    }

    /** @return task type */
    public TaskType getTaskType() {
        return taskType;
    }

    /** @return modality name, null for consultations */
    public String getModality() {
        return modality;
    }

    /** @return staff ID of the performer */
    public Long getPerformedBy() {
        return performedBy;
    }

    /** @return when the task happened */
    public Instant getTimestamp() {
        return timestamp;
    }

    /** @return notes, may be null */
    public String getNotes() {
        return notes;
    }

    /** @return source event ID, null for manual tasks */
    public UUID getSourceEventId() {
        return sourceEventId;
    }
}

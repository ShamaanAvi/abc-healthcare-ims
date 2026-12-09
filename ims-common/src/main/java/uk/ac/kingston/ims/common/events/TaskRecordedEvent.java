/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : TaskRecordedEvent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Event contract published by workflow-service after a
 *               time-stamped task is saved; consumed by billing-service to
 *               create exactly one Charge per task.
 *  Design ref : CWK1 Fig. 4 and 5, Table 11 (tariff), TRD Section 5
 *  Traces to  : FR7, FR10, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable message: "a billable workflow task was recorded".
 *
 * @param eventId      unique ID of this event
 * @param occurredAt   when the task was recorded
 * @param taskId       ID of the workflow task (billing's idempotency key)
 * @param patientId    numeric patient ID
 * @param imageId      related image, or {@code null} for a consultation
 * @param taskType     IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION or CONSULTATION
 * @param modality     MRI, CT or XRAY, or {@code null} for a consultation
 * @param performedBy  staff ID of the person who performed the task
 */
public record TaskRecordedEvent(
        UUID eventId,
        Instant occurredAt,
        long taskId,
        long patientId,
        UUID imageId,
        String taskType,
        String modality,
        long performedBy) {

    /**
     * Creates a new event with a fresh ID and the current time.
     *
     * @param taskId      ID of the workflow task
     * @param patientId   numeric patient ID
     * @param imageId     related image ID, nullable
     * @param taskType    task type name
     * @param modality    modality name, nullable
     * @param performedBy staff ID of the performer
     * @return the new event
     */
    public static TaskRecordedEvent create(long taskId, long patientId, UUID imageId,
                                           String taskType, String modality, long performedBy) {
        return new TaskRecordedEvent(UUID.randomUUID(), Instant.now(), taskId, patientId,
                imageId, taskType, modality, performedBy);
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ReportDraftedEvent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Event contract published by diagnosis-service when a
 *               radiologist drafts a report; consumed by workflow-service to
 *               record an IMAGE_REVIEW task.
 *  Design ref : CWK1 Fig. 5 (report sequence), TRD Section 5
 *  Traces to  : FR7, FR8
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable message: "a diagnostic report was drafted for an image".
 * Findings and diagnosis text are deliberately not included (privacy).
 *
 * @param eventId        unique ID of this event (used for idempotency)
 * @param occurredAt     when the draft was saved
 * @param reportId       ID of the diagnostic report
 * @param imageId        ID of the reviewed image
 * @param patientId      numeric patient ID
 * @param modality       modality of the reviewed image (drives pricing)
 * @param radiologistId  staff ID of the radiologist
 */
public record ReportDraftedEvent(
        UUID eventId,
        Instant occurredAt,
        long reportId,
        UUID imageId,
        long patientId,
        String modality,
        long radiologistId) {

    /**
     * Creates a new event with a fresh ID and the current time.
     *
     * @param reportId      ID of the report
     * @param imageId       ID of the reviewed image
     * @param patientId     numeric patient ID
     * @param modality      imaging modality name
     * @param radiologistId staff ID of the radiologist
     * @return the new event
     */
    public static ReportDraftedEvent create(long reportId, UUID imageId, long patientId,
                                            String modality, long radiologistId) {
        return new ReportDraftedEvent(UUID.randomUUID(), Instant.now(), reportId, imageId,
                patientId, modality, radiologistId);
    }
}

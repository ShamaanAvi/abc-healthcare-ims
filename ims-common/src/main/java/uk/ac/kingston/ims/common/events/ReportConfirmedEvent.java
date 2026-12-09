/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ReportConfirmedEvent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Event contract published by diagnosis-service when a doctor
 *               confirms a report; consumed by workflow-service to record a
 *               REPORT_CONFIRMATION task.
 *  Design ref : CWK1 Fig. 5 (report sequence), TRD Section 5
 *  Traces to  : FR7, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable message: "a diagnostic report was confirmed by a doctor".
 *
 * @param eventId     unique ID of this event (used for idempotency)
 * @param occurredAt  when the report was confirmed
 * @param reportId    ID of the diagnostic report
 * @param imageId     ID of the reviewed image
 * @param patientId   numeric patient ID
 * @param modality    modality of the reviewed image (drives pricing)
 * @param doctorId    staff ID of the confirming doctor
 */
public record ReportConfirmedEvent(
        UUID eventId,
        Instant occurredAt,
        long reportId,
        UUID imageId,
        long patientId,
        String modality,
        long doctorId) {

    /**
     * Creates a new event with a fresh ID and the current time.
     *
     * @param reportId  ID of the report
     * @param imageId   ID of the reviewed image
     * @param patientId numeric patient ID
     * @param modality  imaging modality name
     * @param doctorId  staff ID of the confirming doctor
     * @return the new event
     */
    public static ReportConfirmedEvent create(long reportId, UUID imageId, long patientId,
                                              String modality, long doctorId) {
        return new ReportConfirmedEvent(UUID.randomUUID(), Instant.now(), reportId, imageId,
                patientId, modality, doctorId);
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImageUploadedEvent.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Event contract published by imaging-service after an image
 *               and its metadata are stored; consumed by workflow-service to
 *               record an IMAGE_UPLOAD task.
 *  Design ref : CWK1 Fig. 4 (upload sequence), TRD Section 5
 *  Traces to  : FR5, FR7
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable message: "an image was uploaded for a patient".
 * Carries IDs and classification only, never patient names (NFR2).
 *
 * @param eventId          unique ID of this event (used for idempotency)
 * @param occurredAt       when the upload completed
 * @param imageId          ID of the stored image
 * @param patientId        numeric patient ID (&gt;= 100000)
 * @param modality         MRI, CT or XRAY
 * @param diseaseCategory  disease classification of the image
 * @param uploadedBy       staff ID of the uploader
 */
public record ImageUploadedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID imageId,
        long patientId,
        String modality,
        String diseaseCategory,
        long uploadedBy) {

    /**
     * Creates a new event with a fresh ID and the current time.
     *
     * @param imageId         ID of the stored image
     * @param patientId       numeric patient ID
     * @param modality        imaging modality name
     * @param diseaseCategory disease category name
     * @param uploadedBy      staff ID of the uploader
     * @return the new event
     */
    public static ImageUploadedEvent create(UUID imageId, long patientId, String modality,
                                            String diseaseCategory, long uploadedBy) {
        return new ImageUploadedEvent(UUID.randomUUID(), Instant.now(), imageId, patientId,
                modality, diseaseCategory, uploadedBy);
    }
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ReportResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of one diagnostic report.
 *  Design ref : TRD 7.8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id            report ID
 * @param patientId     patient ID
 * @param imageId       reviewed image
 * @param modality      image modality
 * @param radiologistId drafting radiologist's staff ID
 * @param findings      findings text
 * @param diagnosis     diagnosis text
 * @param status        DRAFT or CONFIRMED
 * @param createdAt     drafting time
 * @param updatedAt     last change
 * @param confirmedBy   confirming doctor's staff ID, or null
 * @param confirmedAt   confirmation time, or null
 */
public record ReportResponse(
        Long id,
        Long patientId,
        UUID imageId,
        String modality,
        Long radiologistId,
        String findings,
        String diagnosis,
        String status,
        Instant createdAt,
        Instant updatedAt,
        Long confirmedBy,
        Instant confirmedAt) {
}

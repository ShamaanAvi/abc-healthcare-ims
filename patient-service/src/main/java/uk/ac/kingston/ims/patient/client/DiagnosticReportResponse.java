/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : DiagnosticReportResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The fields of diagnosis-service's ReportResponse that the
 *               history uses. Findings are not read (tolerant reader).
 *  Design ref : TRD 7.4.1, 7.8
 *  Traces to  : FR9, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id          report ID
 * @param imageId     reviewed image
 * @param modality    image modality
 * @param diagnosis   diagnosis text
 * @param status      DRAFT or CONFIRMED
 * @param createdAt   drafting time
 * @param confirmedAt confirmation time, or null
 */
public record DiagnosticReportResponse(Long id, UUID imageId, String modality, String diagnosis, String status,
                                       Instant createdAt, Instant confirmedAt) {
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : WorkflowTaskResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The fields of workflow-service's TaskResponse that the
 *               history uses (tolerant reader: other fields are ignored).
 *  Design ref : TRD 7.4.1, 7.7
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id        task ID
 * @param imageId   image involved, or null
 * @param reportId  report involved, or null
 * @param taskType  IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION or CONSULTATION
 * @param modality  MRI, CT, XRAY or null
 * @param timestamp when the task happened
 */
public record WorkflowTaskResponse(Long id, UUID imageId, Long reportId, String taskType, String modality,
                                   Instant timestamp) {
}

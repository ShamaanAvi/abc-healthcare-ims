/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : TaskResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of one workflow task (timeline entry).
 *  Design ref : TRD 7.7
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id          task ID
 * @param patientId   patient ID
 * @param imageId     image involved, or null
 * @param reportId    report involved, or null
 * @param taskType    IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION or CONSULTATION
 * @param modality    MRI, CT, XRAY or null
 * @param performedBy staff ID of the performer
 * @param timestamp   when the task happened
 * @param notes       notes, or null
 */
public record TaskResponse(
        Long id,
        Long patientId,
        UUID imageId,
        Long reportId,
        String taskType,
        String modality,
        Long performedBy,
        Instant timestamp,
        String notes) {
}

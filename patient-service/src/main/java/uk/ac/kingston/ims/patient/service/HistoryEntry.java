/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : HistoryEntry.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : One line of a patient's history, merged from workflow tasks,
 *               diagnostic reports and charges (API composition).
 *  Design ref : CWK1 Fig. 6 (history sequence), TRD 7.4.1
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * @param timestamp   when it happened
 * @param type        a task type (IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION,
 *                    CONSULTATION), {@code REPORT} or {@code CHARGE}
 * @param description short human-readable text
 * @param imageId     image involved, or null
 * @param taskId      workflow task, or null
 * @param reportId    diagnostic report, or null
 * @param amount      charge for this entry in GBP, or null
 */
public record HistoryEntry(Instant timestamp, String type, String description, UUID imageId, Long taskId,
                           Long reportId, BigDecimal amount) {

    /** Entry type for a diagnostic report. */
    public static final String TYPE_REPORT = "REPORT";
    /** Entry type for a charge whose task is not in the timeline (workflow unavailable). */
    public static final String TYPE_CHARGE = "CHARGE";
}

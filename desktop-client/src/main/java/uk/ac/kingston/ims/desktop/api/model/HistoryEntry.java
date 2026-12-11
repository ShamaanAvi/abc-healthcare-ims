/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : HistoryEntry.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : One line of a patient history (image, task with its charge,
 *               or report).
 *  Design ref : CWK1 Fig. 6 (API composition), TRD 7.4
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.api.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * History line.
 *
 * @param timestamp   when it happened
 * @param type        IMAGE_UPLOAD, IMAGE_REVIEW, REPORT_CONFIRMATION, CONSULTATION or REPORT
 * @param description short text from the composing service
 * @param amount      charge for a task, {@code null} for other lines
 */
public record HistoryEntry(Instant timestamp, String type, String description, BigDecimal amount) {
}

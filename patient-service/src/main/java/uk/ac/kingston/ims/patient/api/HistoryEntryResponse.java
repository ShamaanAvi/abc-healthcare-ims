/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : HistoryEntryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of one history entry.
 *  Design ref : CWK1 Fig. 6, TRD 7.4.1
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * @param timestamp   when it happened
 * @param type        task type, REPORT or CHARGE
 * @param description short text
 * @param imageId     image involved, or null
 * @param taskId      workflow task, or null
 * @param reportId    diagnostic report, or null
 * @param amount      charge in GBP, or null
 */
public record HistoryEntryResponse(Instant timestamp, String type, String description, UUID imageId, Long taskId,
                                   Long reportId, BigDecimal amount) {
}

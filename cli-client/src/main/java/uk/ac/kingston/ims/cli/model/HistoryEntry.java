/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : HistoryEntry.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : One dated line of a patient history (upload, review, report,
 *               charge...).
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One history entry, merged by patient-service from workflow, diagnosis and billing.
 *
 * @param timestamp   when it happened
 * @param type        entry type, for example IMAGE_UPLOAD or CHARGE
 * @param description short text
 * @param amount      charge amount in GBP, or {@code null}
 */
public record HistoryEntry(Instant timestamp, String type, String description, BigDecimal amount) {
}

/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : ChargeResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of one charge.
 *  Design ref : TRD 7.9
 *  Traces to  : FR10
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * @param id        charge ID
 * @param taskId    charged workflow task
 * @param taskType  task type
 * @param modality  modality, or null
 * @param amount    amount in GBP
 * @param createdAt when the task happened
 */
public record ChargeResponse(Long id, Long taskId, String taskType, String modality, BigDecimal amount,
                             Instant createdAt) {
}

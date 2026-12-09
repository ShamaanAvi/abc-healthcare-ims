/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : BillingAccountResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Body of billing-service GET /api/billing/patients/{id}
 *               (own copy of the JSON contract).
 *  Design ref : TRD 7.4.1, 7.9
 *  Traces to  : FR10, FR12
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * @param patientId patient ID
 * @param charges   the charges
 * @param totalCost sum in GBP
 */
public record BillingAccountResponse(long patientId, List<Charge> charges, BigDecimal totalCost) {

    /**
     * @param id        charge ID
     * @param taskId    charged workflow task
     * @param taskType  task type
     * @param modality  modality, or null
     * @param amount    amount in GBP
     * @param createdAt when the task happened
     */
    public record Charge(Long id, Long taskId, String taskType, String modality, BigDecimal amount,
                         Instant createdAt) {
    }
}

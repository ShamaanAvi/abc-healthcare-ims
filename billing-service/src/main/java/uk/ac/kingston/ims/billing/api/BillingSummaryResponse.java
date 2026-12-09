/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : BillingSummaryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : JSON view of the billing totals across all patients.
 *  Design ref : TRD 7.9
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import java.math.BigDecimal;

/**
 * @param totalCost      sum of every charge (GBP)
 * @param patientsBilled patients with at least one charge
 * @param chargeCount    number of charges
 */
public record BillingSummaryResponse(BigDecimal totalCost, long patientsBilled, long chargeCount) {
}

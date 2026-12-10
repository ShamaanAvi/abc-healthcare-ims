/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : BillingSummaryResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Body of GET /api/billing/summary (system-wide total cost).
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

import java.math.BigDecimal;

/**
 * Total of all charges in the system.
 *
 * @param totalCost      sum of all charges in GBP
 * @param patientsBilled number of patients with at least one charge
 * @param chargeCount    number of charges
 */
public record BillingSummaryResponse(BigDecimal totalCost, long patientsBilled, long chargeCount) {
}
